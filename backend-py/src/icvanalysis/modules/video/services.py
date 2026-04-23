import asyncio
import uuid
from datetime import datetime, timedelta
from pathlib import Path
from typing import Annotated

from fastapi import Depends, UploadFile
from loguru import logger
from sqlmodel import select
from sqlmodel.ext.asyncio.session import AsyncSession

from icvanalysis.infra import settings
from icvanalysis.infra.engine import get_db
from icvanalysis.infra.models import (
    LaserLidarFrame,
    LaserLidarFusionConfig,
    LaserLidarPoint,
    MmWaveObject,
    ProcessStatus,
    VideoFileRecord,
    VideoFrameRecord,
    VideoProcessRecord,
)
from icvanalysis.modules.laser.coordinate import FusionConfig, LaserFusionTransformer
from icvanalysis.modules.laser.matcher import FrameData as LaserFrameData
from icvanalysis.modules.laser.matcher import LaserFrameMatcher
from icvanalysis.modules.mmwave.matcher import TimeMatcher
from icvanalysis.modules.video.processor import FrameData as VideoFrameData
from icvanalysis.modules.video.processor import VideoFrameProcessor
from icvanalysis.modules.video.storage import image_storage_service

_worker_task: asyncio.Task | None = None
_worker_event = asyncio.Event()
_active_processor: VideoFrameProcessor | None = None

POLL_INTERVAL = 5

FRONT_CAMERA_ID = "正前"


async def _build_mmwave_matcher(session: AsyncSession, video_start: datetime, video_end: datetime) -> TimeMatcher | None:
    stmt = (
        select(MmWaveObject)
        .where(MmWaveObject.timestamp.is_not(None))  # type: ignore
        .where(MmWaveObject.timestamp >= video_start)  # type: ignore
        .where(MmWaveObject.timestamp <= video_end)  # type: ignore
        .order_by(MmWaveObject.timestamp.asc())  # type: ignore
    )
    result = await session.exec(stmt)
    objects = list(result.all())
    if not objects:
        return None
    logger.info("加载 {} 条毫米波雷达对象用于叠加", len(objects))
    return TimeMatcher.build(objects)


async def _build_laser_matcher(session: AsyncSession, video_start: datetime, video_end: datetime) -> tuple[LaserFrameMatcher | None, LaserFusionTransformer | None]:
    start_ts = video_start.timestamp()
    end_ts = video_end.timestamp()

    frame_stmt = (
        select(LaserLidarFrame)
        .where(LaserLidarFrame.timestamp_end.is_not(None))  # type: ignore
        .where(LaserLidarFrame.timestamp_start <= end_ts)  # type: ignore
        .where(LaserLidarFrame.timestamp_end >= start_ts)  # type: ignore
        .order_by(LaserLidarFrame.timestamp_start.asc())  # type: ignore
    )
    result = await session.exec(frame_stmt)
    frames = list(result.all())
    if not frames:
        return None, None

    frame_data_list: list[LaserFrameData] = []
    for f in frames:
        point_stmt = (
            select(LaserLidarPoint)
            .where(LaserLidarPoint.frame_id == f.id)
            .order_by(LaserLidarPoint.timestamp.asc())  # type: ignore
        )
        pt_result = await session.exec(point_stmt)
        points = list(pt_result.all())
        if not points:
            continue
        import numpy as np
        xyz = np.array([[p.x, p.y, p.z] for p in points], dtype=np.float32)
        intensities = np.array([p.intensity for p in points], dtype=np.float32)
        frame_data_list.append(LaserFrameData(
            frame_index=f.frame_index or 0,
            timestamp_start=f.timestamp_start or 0.0,
            timestamp_end=f.timestamp_end or 0.0,
            xyz=xyz,
            intensities=intensities,
        ))

    if not frame_data_list:
        return None, None

    logger.info("加载 {} 帧激光雷达数据用于叠加", len(frame_data_list))

    config_stmt = (
        select(LaserLidarFusionConfig)
        .where(LaserLidarFusionConfig.scan_id == frames[0].scan_id)
        .limit(1)
    )
    config_result = await session.exec(config_stmt)
    config_row = config_result.first()
    fusion_config = FusionConfig.from_db(config_row) if config_row else FusionConfig()

    return LaserFrameMatcher(frame_data_list), LaserFusionTransformer(fusion_config)


async def _poll_next_pending() -> VideoProcessRecord | None:
    """从数据库中取出最早的 PENDING 任务。"""
    from icvanalysis.infra.engine import db_session

    async with db_session() as session:
        stmt = (
            select(VideoProcessRecord)
            .where(VideoProcessRecord.status == ProcessStatus.PENDING)
            .order_by(VideoProcessRecord.created_at.asc())  # type: ignore
            .limit(1)
        )
        result = await session.exec(stmt)
        return result.first()


async def _process_record(record: VideoProcessRecord):
    """处理单个视频任务。"""
    from icvanalysis.infra.engine import db_session

    global _active_processor

    original_name = record.original_name
    video_path = record.video_path
    quality = record.compression_quality or settings.video_compression_quality
    frame_interval = record.frame_interval or settings.video_frame_interval
    file_mtime = record.file_mtime or None

    camera_id = original_name.rsplit(".", 1)[0] if "." in original_name else original_name

    mmwave_matcher: TimeMatcher | None = None
    laser_matcher: LaserFrameMatcher | None = None
    laser_transformer: LaserFusionTransformer | None = None
    video_start_ts: float | None = None
    if FRONT_CAMERA_ID in camera_id:
        try:
            import cv2
            cap = cv2.VideoCapture(video_path)
            if cap.isOpened():
                total_frames = cap.get(cv2.CAP_PROP_FRAME_COUNT)
                vid_fps = cap.get(cv2.CAP_PROP_FPS)
                duration_s = total_frames / vid_fps if vid_fps > 0 else 0
                cap.release()
                mtime_dt = datetime.fromtimestamp(file_mtime) if file_mtime else datetime.fromtimestamp(Path(video_path).stat().st_mtime)
                video_start = mtime_dt - timedelta(seconds=duration_s)
                video_end = mtime_dt
                video_start_ts = video_start.timestamp()
                if settings.mmwave_json_path:
                    mmwave_matcher = TimeMatcher.from_json(settings.mmwave_json_path)
                    if mmwave_matcher and not mmwave_matcher.empty:
                        logger.info("从外部 JSON 加载毫米波数据: {}", settings.mmwave_json_path)
                    else:
                        mmwave_matcher = None
                else:
                    async with db_session() as mm_session:
                        mmwave_matcher = await _build_mmwave_matcher(mm_session, video_start, video_end)
                if mmwave_matcher and not mmwave_matcher.empty:
                    logger.info("正前摄像头视频，已加载毫米波雷达数据用于叠加")
                else:
                    mmwave_matcher = None
                    logger.info("正前摄像头视频，但未找到匹配的毫米波雷达数据")
                async with db_session() as laser_session:
                    laser_matcher, laser_transformer = await _build_laser_matcher(laser_session, video_start, video_end)
                if laser_matcher and not laser_matcher.empty:
                    logger.info("正前摄像头视频，已加载激光雷达数据用于叠加")
                else:
                    laser_matcher = None
                    logger.info("正前摄像头视频，但未找到匹配的激光雷达数据")
        except Exception as e:
            logger.warning("加载传感器数据失败: {}", e)
            mmwave_matcher = None
            laser_matcher = None

    processor = VideoFrameProcessor(
        camera_id=camera_id,
        compression_quality=quality,
        frame_interval=frame_interval,
        file_mtime=file_mtime,
        mmwave_matcher=mmwave_matcher,
        laser_matcher=laser_matcher,
        laser_transformer=laser_transformer,
        video_start_ts=video_start_ts,
    )
    _active_processor = processor

    frame_buffer: list[list[VideoFrameData]] = []
    batch_size = 100

    def on_frame(variants: list[VideoFrameData]):
        frame_buffer.append(variants)

    try:
        async with db_session() as session:
            rec = await session.get(VideoProcessRecord, record.id)
            if not rec or rec.status != ProcessStatus.PENDING:
                return
            rec.status = ProcessStatus.PROCESSING
            rec.updated_at = datetime.now()
            session.add(rec)
            await session.commit()

            stats = await asyncio.to_thread(processor.process_video, video_path, on_frame)

            for i in range(0, len(frame_buffer), batch_size):
                batch = frame_buffer[i : i + batch_size]
                for variants in batch:
                    for fd in variants:
                        image_path = image_storage_service.store_image(
                            fd.camera_id, fd.image_bytes, fd.image_format,
                            variant=fd.variant, file_uuid=fd.frame_uuid,
                        )
                        if fd.variant == "main":
                            frame_record = VideoFrameRecord(
                                camera_id=fd.camera_id,
                                frame_number=fd.frame_number,
                                timestamp=fd.timestamp_ms,
                                frame_datetime=fd.frame_datetime,
                                image_format=fd.image_format,
                                width=fd.width,
                                height=fd.height,
                                image_path=image_path,
                                source_topic="local",
                                image_size=fd.image_size,
                                created_at=datetime.now(),
                            )
                            session.add(frame_record)
                await session.commit()
                logger.debug("批量写入 {} 条帧记录", len(batch))

            rec = await session.get(VideoProcessRecord, record.id)
            if rec and rec.status != ProcessStatus.CANCELLED:
                rec.status = ProcessStatus.COMPLETED
                rec.frame_count = stats.total_frames
                rec.extracted_count = stats.processed_frames
                rec.fps = stats.fps
                rec.duration_seconds = stats.duration_seconds
                rec.video_width = stats.video_width
                rec.video_height = stats.video_height
                rec.completed_at = datetime.now()
                rec.updated_at = datetime.now()
                session.add(rec)
                await session.commit()

    except Exception as e:
        logger.error("视频处理执行异常: {}", e)
        try:
            async with db_session() as session:
                rec = await session.get(VideoProcessRecord, record.id)
                if rec:
                    rec.status = ProcessStatus.FAILED
                    rec.error_message = str(e)
                    rec.updated_at = datetime.now()
                    session.add(rec)
                    await session.commit()
        except Exception:
            logger.error("更新失败状态时出错")
    finally:
        _active_processor = None


async def _processing_worker():
    """轮询数据库中的 PENDING 任务，逐个处理。"""
    while True:
        try:
            record = await _poll_next_pending()
            if record:
                await _process_record(record)
                continue
        except Exception as e:
            logger.error("Worker 轮询异常: {}", e)

        _worker_event.clear()
        try:
            await asyncio.wait_for(_worker_event.wait(), timeout=POLL_INTERVAL)
        except asyncio.TimeoutError:
            pass


def _ensure_worker():
    global _worker_task
    if _worker_task is None or _worker_task.done():
        _worker_task = asyncio.get_running_loop().create_task(_processing_worker())
    _worker_event.set()


class VideoProcessService:
    def __init__(self, session: Annotated[AsyncSession, Depends(get_db)]):
        self.session = session

    async def get_process(self, process_id: int) -> VideoProcessRecord | None:
        return await self.session.get(VideoProcessRecord, process_id)

    async def list_processes(self, status: str | None = None) -> list[VideoProcessRecord]:
        stmt = select(VideoProcessRecord).order_by(VideoProcessRecord.created_at.desc())  # type: ignore
        if status:
            stmt = stmt.where(VideoProcessRecord.status == status.upper())
        result = await self.session.exec(stmt)
        return list(result.all())

    async def upload_and_process(
        self,
        file: UploadFile,
        file_mtime: int,
        quality: int = 70,
        frame_interval: int = 1,
    ) -> VideoProcessRecord:
        video_dir = Path(settings.video_storage_path)
        video_dir.mkdir(parents=True, exist_ok=True)

        original_name = file.filename or "unknown.mp4"
        content = await file.read()

        existing_stmt = (
            select(VideoFileRecord)
            .where(VideoFileRecord.original_name == original_name)
            .order_by(VideoFileRecord.upload_time.desc())  # type: ignore
            .limit(1)
        )
        result = await self.session.exec(existing_stmt)
        existing_record = result.first()

        if existing_record:
            logger.info("检测到同名文件 '{}'，复用已有记录并重新处理", original_name)

            old_path = Path(existing_record.file_path)
            if old_path.exists():
                old_path.unlink()

            stored_name = existing_record.stored_name
            file_path = video_dir / stored_name
            file_path.write_bytes(content)

            existing_record.file_path = str(file_path)
            existing_record.file_size = len(content)
            existing_record.file_type = file.content_type
            existing_record.upload_time = datetime.now()
            self.session.add(existing_record)

            camera_id = original_name.rsplit(".", 1)[0] if "." in original_name else original_name
            old_frames_stmt = select(VideoFrameRecord).where(
                VideoFrameRecord.camera_id == camera_id,
                VideoFrameRecord.source_topic == "local",
            )
            old_frames_result = await self.session.exec(old_frames_stmt)
            old_frames = list(old_frames_result.all())
            for frame in old_frames:
                image_storage_service.delete_image(frame.image_path)
                thumb_path = frame.image_path.replace("/main/", "/thumbnail/")
                image_storage_service.delete_image(thumb_path)
                mmwave_path = frame.image_path.replace("/main/", "/mmwave/")
                image_storage_service.delete_image(mmwave_path)
                laser_path = frame.image_path.replace("/main/", "/laser/")
                image_storage_service.delete_image(laser_path)
                await self.session.delete(frame)

            video_record = existing_record
        else:
            stored_name = f"{uuid.uuid4()}{Path(original_name).suffix}"
            file_path = video_dir / stored_name
            file_path.write_bytes(content)

            video_record = VideoFileRecord(
                original_name=original_name,
                stored_name=stored_name,
                file_path=str(file_path),
                file_size=len(content),
                file_type=file.content_type,
                upload_time=datetime.now(),
            )
            self.session.add(video_record)

        await self.session.flush()
        assert video_record.id is not None

        process_record = VideoProcessRecord(
            video_file_id=video_record.id,
            original_name=original_name,
            stored_name=stored_name,
            video_path=str(file_path),
            compression_quality=quality,
            frame_interval=frame_interval,
            file_mtime=file_mtime,
            status=ProcessStatus.PENDING,
            created_at=datetime.now(),
        )
        self.session.add(process_record)
        await self.session.flush()

        assert process_record.id is not None

        _ensure_worker()
        return process_record

    async def cancel_processing(self, process_id: int) -> VideoProcessRecord | None:
        record = await self.session.get(VideoProcessRecord, process_id)
        if not record or record.status != ProcessStatus.PROCESSING:
            return record
        if _active_processor:
            _active_processor.cancel()
        record.status = ProcessStatus.CANCELLED
        record.updated_at = datetime.now()
        self.session.add(record)
        return record

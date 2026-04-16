import asyncio
from datetime import datetime
from typing import Annotated

from fastapi import Depends
from loguru import logger
from sqlmodel import select
from sqlmodel.ext.asyncio.session import AsyncSession

from icvanalysis.infra.engine import get_db
from icvanalysis.infra.models import ProcessStatus, VideoFileRecord, VideoFrameRecord, VideoProcessRecord
from icvanalysis.modules.video.processor import FrameData, VideoFrameProcessor
from icvanalysis.modules.video.storage import image_storage_service


class VideoFrameService:
    def __init__(self, session: Annotated[AsyncSession, Depends(get_db)]):
        self.session = session

    async def get_playback_frames(self, camera_id: str, start_time: datetime, end_time: datetime) -> list[VideoFrameRecord]:
        start_ms = int(start_time.timestamp() * 1000)
        end_ms = int(end_time.timestamp() * 1000)
        result = await self.session.exec(
            select(VideoFrameRecord)
            .where(VideoFrameRecord.camera_id == camera_id)
            .where(VideoFrameRecord.timestamp.between(start_ms, end_ms))  # type: ignore
            .order_by(VideoFrameRecord.timestamp)  # type: ignore
        )
        return list(result.all())

    async def count_frames(self, camera_id: str, start_time: datetime | None = None, end_time: datetime | None = None) -> int:
        stmt = select(VideoFrameRecord).where(VideoFrameRecord.camera_id == camera_id)
        if start_time and end_time:
            start_ms = int(start_time.timestamp() * 1000)
            end_ms = int(end_time.timestamp() * 1000)
            stmt = stmt.where(VideoFrameRecord.timestamp.between(start_ms, end_ms))  # type: ignore
        result = await self.session.exec(stmt)
        return len(result.all())

    async def delete_frame(self, frame_id: int) -> VideoFrameRecord | None:
        record = await self.session.get(VideoFrameRecord, frame_id)
        if not record:
            return None
        image_storage_service.delete_image(record.image_path)
        await self.session.delete(record)
        return record


class VideoProcessService:
    def __init__(self, session: Annotated[AsyncSession, Depends(get_db)]):
        self.session = session

    # 跟踪运行中的 processor 实例，用于取消
    _active_processors: dict[int, VideoFrameProcessor] = {}

    async def get_process(self, process_id: int) -> VideoProcessRecord | None:
        return await self.session.get(VideoProcessRecord, process_id)

    async def list_processes(self, status: str | None = None) -> list[VideoProcessRecord]:
        stmt = select(VideoProcessRecord).order_by(VideoProcessRecord.created_at.desc())  # type: ignore
        if status:
            stmt = stmt.where(VideoProcessRecord.status == status.upper())
        result = await self.session.exec(stmt)
        return list(result.all())

    async def start_processing(
        self,
        video_file_id: int,
        quality: int = 70,
        frame_interval: int = 1,
        target_width: int | None = None,
        target_height: int | None = None,
    ) -> VideoProcessRecord:
        video = await self.session.get(VideoFileRecord, video_file_id)
        if not video:
            raise ValueError("视频文件不存在")

        # 检查是否有正在处理的任务
        result = await self.session.exec(
            select(VideoProcessRecord)
            .where(VideoProcessRecord.video_file_id == video_file_id)
            .where(VideoProcessRecord.status == ProcessStatus.PROCESSING)
        )
        existing = result.first()
        if existing:
            raise ValueError("该视频正在处理中")

        record = VideoProcessRecord(
            video_file_id=video_file_id,
            original_name=video.original_name,
            stored_name=video.stored_name,
            video_path=video.file_path,
            compression_quality=quality,
            target_width=target_width,
            target_height=target_height,
            status=ProcessStatus.PENDING,
        )
        self.session.add(record)
        await self.session.flush()

        asyncio.create_task(self._run_processing(record.id, video.file_path, video.original_name, quality, frame_interval, target_width, target_height))
        return record

    async def cancel_processing(self, process_id: int) -> VideoProcessRecord | None:
        record = await self.session.get(VideoProcessRecord, process_id)
        if not record or record.status != ProcessStatus.PROCESSING:
            return record
        processor = self._active_processors.get(process_id)
        if processor:
            processor.cancel()
        record.status = ProcessStatus.CANCELLED
        record.updated_at = datetime.now()
        self.session.add(record)
        return record

    async def _run_processing(
        self,
        process_id: int,
        video_path: str,
        original_name: str,
        quality: int,
        frame_interval: int,
        target_width: int | None,
        target_height: int | None,
    ):
        from icvanalysis.infra.engine import db_session

        camera_id = original_name.rsplit(".", 1)[0] if "." in original_name else original_name

        target_resolution = None
        if target_width and target_height:
            target_resolution = (target_width, target_height)

        processor = VideoFrameProcessor(
            camera_id=camera_id,
            compression_quality=quality,
            target_resolution=target_resolution,
            frame_interval=frame_interval,
        )
        self._active_processors[process_id] = processor

        # 批量缓冲
        frame_buffer: list[FrameData] = []
        batch_size = 100

        def on_frame(fd: FrameData):
            frame_buffer.append(fd)

        try:
            async with db_session() as session:
                # 标记为处理中
                record = await session.get(VideoProcessRecord, process_id)
                if not record:
                    return
                record.status = ProcessStatus.PROCESSING
                record.updated_at = datetime.now()
                session.add(record)
                await session.commit()

                # 同步处理视频（在线程中运行）
                stats = await asyncio.to_thread(processor.process_video, video_path, on_frame)

                # 批量写入所有帧
                for i in range(0, len(frame_buffer), batch_size):
                    batch = frame_buffer[i : i + batch_size]
                    for fd in batch:
                        image_path = image_storage_service.store_image(fd.camera_id, fd.image_bytes, fd.image_format)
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
                        )
                        session.add(frame_record)
                    await session.commit()
                    logger.debug("批量写入 {} 条帧记录", len(batch))

                # 更新处理记录
                record = await session.get(VideoProcessRecord, process_id)
                if record and record.status != ProcessStatus.CANCELLED:
                    record.status = ProcessStatus.COMPLETED
                    record.frame_count = stats.total_frames
                    record.extracted_count = stats.processed_frames
                    record.fps = stats.fps
                    record.duration_seconds = stats.duration_seconds
                    record.video_width = stats.video_width
                    record.video_height = stats.video_height
                    record.completed_at = datetime.now()
                    record.updated_at = datetime.now()
                    session.add(record)
                    await session.commit()

        except Exception as e:
            logger.error("视频处理执行异常: {}", e)
            try:
                async with db_session() as session:
                    record = await session.get(VideoProcessRecord, process_id)
                    if record:
                        record.status = ProcessStatus.FAILED
                        record.error_message = str(e)
                        record.updated_at = datetime.now()
                        session.add(record)
                        await session.commit()
            except Exception:
                logger.error("更新失败状态时出错")
        finally:
            self._active_processors.pop(process_id, None)

import asyncio
import uuid
from datetime import datetime
from pathlib import Path
from typing import Annotated

from fastapi import Depends, UploadFile
from loguru import logger
from sqlmodel import select
from sqlmodel.ext.asyncio.session import AsyncSession

from icvanalysis.infra import settings
from icvanalysis.infra.engine import get_db
from icvanalysis.infra.models import ProcessStatus, VideoFileRecord, VideoFrameRecord, VideoProcessRecord
from icvanalysis.modules.video.processor import FrameData, VideoFrameProcessor
from icvanalysis.modules.video.storage import image_storage_service

_task_queue: asyncio.Queue[tuple[int, str, str, int, int, int]] = asyncio.Queue()
_worker_task: asyncio.Task | None = None
_active_processor: VideoFrameProcessor | None = None


async def _processing_worker():
    """单任务顺序处理 worker，从队列中逐个取出任务执行。"""
    from icvanalysis.infra.engine import db_session

    while True:
        process_id, video_path, original_name, file_mtime, quality, frame_interval = await _task_queue.get()
        global _active_processor

        camera_id = original_name.rsplit(".", 1)[0] if "." in original_name else original_name

        processor = VideoFrameProcessor(
            camera_id=camera_id,
            compression_quality=quality,
            frame_interval=frame_interval,
            file_mtime=file_mtime,
        )
        _active_processor = processor

        frame_buffer: list[list[FrameData]] = []
        batch_size = 100

        def on_frame(variants: list[FrameData]):
            frame_buffer.append(variants)

        try:
            async with db_session() as session:
                record = await session.get(VideoProcessRecord, process_id)
                if not record:
                    continue
                record.status = ProcessStatus.PROCESSING
                record.updated_at = datetime.now()
                session.add(record)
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
            _active_processor = None
            _task_queue.task_done()


def _ensure_worker():
    global _worker_task
    if _worker_task is None or _worker_task.done():
        _worker_task = asyncio.get_running_loop().create_task(_processing_worker())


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
        stored_name = f"{uuid.uuid4()}{Path(original_name).suffix}"
        file_path = video_dir / stored_name

        content = await file.read()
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
            status=ProcessStatus.PENDING,
            created_at=datetime.now(),
        )
        self.session.add(process_record)
        await self.session.flush()

        assert process_record.id is not None

        _ensure_worker()
        await _task_queue.put((
            process_record.id, str(file_path), original_name, file_mtime, quality, frame_interval,
        ))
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

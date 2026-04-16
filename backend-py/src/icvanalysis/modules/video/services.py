import asyncio
import uuid
from datetime import datetime
from enum import StrEnum

from loguru import logger
from pydantic import BaseModel

from icvanalysis.modules.video.processor import VideoFrameProcessor


class ProcessStatus(StrEnum):
    PENDING = "PENDING"
    PROCESSING = "PROCESSING"
    COMPLETED = "COMPLETED"
    FAILED = "FAILED"
    CANCELLED = "CANCELLED"


class ProcessTask(BaseModel):
    id: str
    video_path: str
    camera_id: str
    status: ProcessStatus = ProcessStatus.PENDING
    quality: int = 70
    frame_interval: int = 1
    target_width: int | None = None
    target_height: int | None = None
    error_message: str | None = None
    stats: dict | None = None
    created_at: str = ""
    updated_at: str | None = None
    completed_at: str | None = None


class VideoProcessService:
    def __init__(self):
        self._tasks: dict[str, ProcessTask] = {}
        self._processors: dict[str, VideoFrameProcessor] = {}

    def list_tasks(self, status: str | None = None) -> list[ProcessTask]:
        tasks = list(self._tasks.values())
        if status:
            tasks = [t for t in tasks if t.status == status.upper()]
        return sorted(tasks, key=lambda t: t.created_at, reverse=True)

    def get_task(self, task_id: str) -> ProcessTask | None:
        return self._tasks.get(task_id)

    async def start_processing(
        self,
        video_path: str,
        camera_id: str = "uploaded",
        quality: int = 70,
        frame_interval: int = 1,
        target_width: int | None = None,
        target_height: int | None = None,
    ) -> ProcessTask:
        task = ProcessTask(
            id=str(uuid.uuid4()),
            video_path=video_path,
            camera_id=camera_id,
            quality=quality,
            frame_interval=frame_interval,
            target_width=target_width,
            target_height=target_height,
            created_at=datetime.now().isoformat(),
        )
        self._tasks[task.id] = task
        asyncio.create_task(self._run(task))
        return task

    async def cancel_task(self, task_id: str) -> ProcessTask | None:
        task = self._tasks.get(task_id)
        if not task or task.status != ProcessStatus.PROCESSING:
            return task
        processor = self._processors.get(task_id)
        if processor:
            processor.cancel()
        task.status = ProcessStatus.CANCELLED
        task.updated_at = datetime.now().isoformat()
        return task

    async def _run(self, task: ProcessTask):
        target_resolution = None
        if task.target_width and task.target_height:
            target_resolution = (task.target_width, task.target_height)

        processor = VideoFrameProcessor(
            camera_id=task.camera_id,
            compression_quality=task.quality,
            target_resolution=target_resolution,
            frame_interval=task.frame_interval,
        )
        self._processors[task.id] = processor

        try:
            if not await asyncio.to_thread(processor.connect):
                task.status = ProcessStatus.FAILED
                task.error_message = "无法连接到 MQTT Broker"
                task.updated_at = datetime.now().isoformat()
                return

            task.status = ProcessStatus.PROCESSING
            task.updated_at = datetime.now().isoformat()

            stats = await asyncio.to_thread(processor.process_video, task.video_path)
            task.stats = stats

            if task.status == ProcessStatus.CANCELLED:
                return

            task.status = ProcessStatus.COMPLETED
            task.completed_at = datetime.now().isoformat()
        except Exception as e:
            logger.error("视频处理执行异常: {}", e)
            task.status = ProcessStatus.FAILED
            task.error_message = str(e)
        finally:
            task.updated_at = datetime.now().isoformat()
            await asyncio.to_thread(processor.disconnect)
            self._processors.pop(task.id, None)


video_process_service = VideoProcessService()

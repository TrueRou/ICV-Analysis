from fastapi import APIRouter, HTTPException, Query

from icvanalysis.api.schema.video import VideoProcessRequest, VideoProcessTaskPublic
from icvanalysis.infra.response import AppResponse, ResponseHandler
from icvanalysis.modules.video.services import video_process_service

router = APIRouter(prefix="/video", tags=["video"])


@router.post("/process", response_model=AppResponse[VideoProcessTaskPublic])
async def start_processing(body: VideoProcessRequest):
    """启动视频处理任务"""
    task = await video_process_service.start_processing(
        video_path=body.video_path,
        camera_id=body.camera_id,
        quality=body.quality,
        frame_interval=body.frame_interval,
        target_width=body.target_width,
        target_height=body.target_height,
    )
    return ResponseHandler.success(task)


@router.get("/processes", response_model=AppResponse[list[VideoProcessTaskPublic]])
async def list_processes(status: str | None = Query(default=None)):
    """获取处理任务列表"""
    return ResponseHandler.success(video_process_service.list_tasks(status))


@router.get("/processes/{task_id}", response_model=AppResponse[VideoProcessTaskPublic])
async def get_process(task_id: str):
    """获取处理任务状态"""
    task = video_process_service.get_task(task_id)
    if not task:
        raise HTTPException(status_code=404, detail="任务不存在")
    return ResponseHandler.success(task)


@router.post("/processes/{task_id}/cancel", response_model=AppResponse[VideoProcessTaskPublic])
async def cancel_process(task_id: str):
    """取消处理任务"""
    task = await video_process_service.cancel_task(task_id)
    if not task:
        raise HTTPException(status_code=404, detail="任务不存在")
    return ResponseHandler.success(task)

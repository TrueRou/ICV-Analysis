from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Query

from icvanalysis.api.schema.video import VideoProcessPublic, VideoProcessRequest
from icvanalysis.infra.response import AppResponse, ResponseHandler
from icvanalysis.modules.video.services import VideoProcessService

router = APIRouter(prefix="/video", tags=["video"])


@router.post("/process", response_model=AppResponse[VideoProcessPublic])
async def start_processing(
    body: VideoProcessRequest,
    srv: Annotated[VideoProcessService, Depends()] = None,
):
    """启动视频处理任务"""
    try:
        record = await srv.start_processing(
            video_file_id=body.video_file_id,
            quality=body.quality,
            frame_interval=body.frame_interval,
            target_width=body.target_width,
            target_height=body.target_height,
        )
        return ResponseHandler.success(record)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))


@router.get("/processes", response_model=AppResponse[list[VideoProcessPublic]])
async def list_processes(
    status: str | None = Query(default=None),
    srv: Annotated[VideoProcessService, Depends()] = None,
):
    """获取处理任务列表"""
    return ResponseHandler.success(await srv.list_processes(status))


@router.get("/processes/{process_id}", response_model=AppResponse[VideoProcessPublic])
async def get_process(
    process_id: int,
    srv: Annotated[VideoProcessService, Depends()] = None,
):
    """获取处理任务状态"""
    record = await srv.get_process(process_id)
    if not record:
        raise HTTPException(status_code=404, detail="任务不存在")
    return ResponseHandler.success(record)


@router.post("/processes/{process_id}/cancel", response_model=AppResponse[VideoProcessPublic])
async def cancel_process(
    process_id: int,
    srv: Annotated[VideoProcessService, Depends()] = None,
):
    """取消处理任务"""
    record = await srv.cancel_processing(process_id)
    if not record:
        raise HTTPException(status_code=404, detail="任务不存在")
    return ResponseHandler.success(record)

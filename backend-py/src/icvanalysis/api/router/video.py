from datetime import datetime
from pathlib import Path
from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Query
from fastapi.responses import FileResponse

from icvanalysis.api.schema.video import FrameCountResponse, VideoFramePublic, VideoProcessPublic, VideoProcessRequest
from icvanalysis.infra.response import AppResponse, ResponseHandler
from icvanalysis.modules.video.services import VideoFrameService, VideoProcessService
from icvanalysis.modules.video.storage import image_storage_service

router = APIRouter(prefix="/video", tags=["video"])


# ── 帧查询 ──


@router.get("/frames/{camera_id}/playback", response_model=AppResponse[list[VideoFramePublic]])
async def get_playback(
    camera_id: str,
    start_time: datetime = Query(...),
    end_time: datetime = Query(...),
    srv: Annotated[VideoFrameService, Depends()] = None,
):
    """按摄像头与时间范围查询回放帧列表"""
    frames = await srv.get_playback_frames(camera_id, start_time, end_time)
    return ResponseHandler.success(frames)


@router.get("/frames/image/{relative_path:path}")
async def get_frame_image(relative_path: str):
    """根据相对路径返回图片"""
    image_path = image_storage_service.get_image_path(relative_path)
    if not image_path.exists():
        raise HTTPException(status_code=404, detail="图片不存在")
    media_type = "image/png" if relative_path.endswith(".png") else "image/jpeg"
    return FileResponse(image_path, media_type=media_type)


@router.get("/frames/{camera_id}/count", response_model=AppResponse[FrameCountResponse])
async def count_frames(
    camera_id: str,
    start_time: datetime | None = Query(default=None),
    end_time: datetime | None = Query(default=None),
    srv: Annotated[VideoFrameService, Depends()] = None,
):
    """统计指定摄像头帧数量"""
    count = await srv.count_frames(camera_id, start_time, end_time)
    return ResponseHandler.success(FrameCountResponse(camera_id=camera_id, count=count))


@router.delete("/frames/{frame_id}", response_model=AppResponse[VideoFramePublic])
async def delete_frame(
    frame_id: int,
    srv: Annotated[VideoFrameService, Depends()] = None,
):
    """删除单条视频帧记录及其图片"""
    record = await srv.delete_frame(frame_id)
    if not record:
        raise HTTPException(status_code=404, detail="帧记录不存在")
    return ResponseHandler.success(record)


# ── 处理任务 ──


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

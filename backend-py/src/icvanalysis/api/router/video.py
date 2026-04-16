from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, HTTPException, Query, UploadFile

from icvanalysis.api.schema.video import VideoProcessPublic
from icvanalysis.infra.response import AppResponse, ResponseHandler
from icvanalysis.modules.video.services import VideoProcessService

router = APIRouter(prefix="/video", tags=["video"])


@router.post("/process", response_model=AppResponse[VideoProcessPublic])
async def start_processing(
    file: Annotated[UploadFile, File(description="视频文件")],
    srv: Annotated[VideoProcessService, Depends()],
    file_mtime_ms: int = Form(description="文件原始修改时间（毫秒时间戳）"),
    quality: int = Form(default=70, ge=1, le=100, description="JPEG 压缩质量"),
    frame_interval: int = Form(default=1, ge=1, description="抽帧间隔"),
    target_width: int | None = Form(default=None, description="目标宽度"),
    target_height: int | None = Form(default=None, description="目标高度"),
):
    """上传视频文件并启动处理任务"""
    try:
        record = await srv.upload_and_process(
            file=file,
            file_mtime_ms=file_mtime_ms,
            quality=quality,
            frame_interval=frame_interval,
            target_width=target_width,
            target_height=target_height,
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

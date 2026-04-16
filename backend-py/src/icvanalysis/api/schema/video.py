from pydantic import BaseModel, Field

from icvanalysis.modules.video.services import ProcessStatus


class VideoProcessRequest(BaseModel):
    video_path: str = Field(description="视频文件路径")
    camera_id: str = Field(default="uploaded", description="摄像头标识")
    quality: int = Field(default=70, ge=1, le=100, description="JPEG 压缩质量")
    frame_interval: int = Field(default=1, ge=1, description="抽帧间隔")
    target_width: int | None = Field(default=None, description="目标宽度")
    target_height: int | None = Field(default=None, description="目标高度")


class VideoProcessTaskPublic(BaseModel):
    id: str
    video_path: str
    camera_id: str
    status: ProcessStatus
    quality: int
    frame_interval: int
    target_width: int | None = None
    target_height: int | None = None
    error_message: str | None = None
    stats: dict | None = None
    created_at: str
    updated_at: str | None = None
    completed_at: str | None = None

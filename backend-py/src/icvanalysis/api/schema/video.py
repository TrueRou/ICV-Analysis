from datetime import datetime

from pydantic import BaseModel, Field


class VideoProcessRequest(BaseModel):
    video_file_id: int = Field(description="视频文件记录 ID")
    quality: int = Field(default=70, ge=1, le=100, description="JPEG 压缩质量")
    frame_interval: int = Field(default=1, ge=1, description="抽帧间隔")
    target_width: int | None = Field(default=None, description="目标宽度")
    target_height: int | None = Field(default=None, description="目标高度")


class VideoFramePublic(BaseModel):
    id: int
    camera_id: str
    frame_number: int
    timestamp: int
    frame_datetime: datetime
    image_format: str
    width: int
    height: int
    image_path: str
    image_size: int | None = None
    created_at: datetime


class VideoProcessPublic(BaseModel):
    id: int
    video_file_id: int
    original_name: str
    status: str
    frame_count: int | None = None
    extracted_count: int | None = None
    fps: float | None = None
    duration_seconds: float | None = None
    compression_quality: int | None = None
    error_message: str | None = None
    created_at: datetime
    updated_at: datetime | None = None
    completed_at: datetime | None = None


class FrameCountResponse(BaseModel):
    camera_id: str
    count: int

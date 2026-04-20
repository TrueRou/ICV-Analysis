from datetime import datetime

from pydantic import BaseModel, Field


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

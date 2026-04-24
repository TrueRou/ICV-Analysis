from datetime import datetime
from enum import StrEnum

from sqlalchemy import BigInteger, Column, DateTime, Double, Index, Integer, String, func
from sqlmodel import Field, SQLModel


class VideoFileRecord(SQLModel, table=True):
    __tablename__ = "tbl_video_file_record"
    __table_args__ = (
        Index("idx_upload_time", "upload_time"),
        Index("idx_file_type", "file_type"),
    )

    id: int | None = Field(default=None, sa_column=Column(BigInteger, primary_key=True, autoincrement=True))
    original_name: str = Field(sa_column=Column(String(255), nullable=False))
    stored_name: str = Field(sa_column=Column(String(255), nullable=False))
    file_path: str = Field(sa_column=Column(String(500), nullable=False))
    file_size: int = Field(sa_column=Column(BigInteger, nullable=False))
    file_type: str | None = Field(default=None, sa_column=Column(String(100)))
    description: str | None = Field(default=None, sa_column=Column(String(500)))
    duration: str | None = Field(default=None, sa_column=Column(String(20)))
    resolution: str | None = Field(default=None, sa_column=Column(String(50)))
    upload_time: datetime = Field(sa_column=Column(DateTime, nullable=False, server_default=func.now()))


class VideoFrameRecord(SQLModel, table=True):
    __tablename__ = "tbl_video_frame_record"
    __table_args__ = (
        Index("idx_camera_timestamp", "camera_id", "timestamp"),
        Index("idx_timestamp", "timestamp"),
    )

    id: int | None = Field(default=None, sa_column=Column(BigInteger, primary_key=True, autoincrement=True))
    camera_id: str = Field(sa_column=Column(String(64), nullable=False))
    frame_number: int = Field(sa_column=Column(BigInteger, nullable=False))
    timestamp: int = Field(sa_column=Column("timestamp", BigInteger, nullable=False))
    frame_datetime: datetime = Field(sa_column=Column("datetime", DateTime, nullable=False))
    image_format: str = Field(sa_column=Column(String(10), nullable=False))
    width: int = Field(sa_column=Column(Integer, nullable=False))
    height: int = Field(sa_column=Column(Integer, nullable=False))
    image_path: str = Field(sa_column=Column(String(512), nullable=False))
    source_topic: str = Field(default="", sa_column=Column(String(256), nullable=False))
    image_size: int | None = Field(default=None, sa_column=Column(BigInteger))
    created_at: datetime = Field(sa_column=Column(DateTime, nullable=False, server_default=func.now()))
    remark: str | None = Field(default=None, sa_column=Column(String(512)))


class ProcessStatus(StrEnum):
    PENDING = "PENDING"
    PROCESSING = "PROCESSING"
    COMPLETED = "COMPLETED"
    FAILED = "FAILED"
    CANCELLED = "CANCELLED"


class VideoProcessRecord(SQLModel, table=True):
    __tablename__ = "tbl_video_process_record"
    __table_args__ = (
        Index("idx_video_file_id", "video_file_id"),
        Index("idx_process_status", "status"),
        Index("idx_created_at", "created_at"),
    )

    id: int | None = Field(default=None, sa_column=Column(BigInteger, primary_key=True, autoincrement=True))
    video_file_id: int = Field(sa_column=Column(BigInteger, nullable=False))
    original_name: str = Field(sa_column=Column(String(255), nullable=False))
    stored_name: str = Field(sa_column=Column(String(255), nullable=False))
    video_path: str = Field(sa_column=Column(String(500), nullable=False))
    frame_count: int | None = Field(default=None, sa_column=Column(Integer))
    extracted_count: int | None = Field(default=None, sa_column=Column(Integer))
    fps: float | None = Field(default=None, sa_column=Column(Double))
    duration_seconds: float | None = Field(default=None, sa_column=Column(Double))
    video_width: int | None = Field(default=None, sa_column=Column(Integer))
    video_height: int | None = Field(default=None, sa_column=Column(Integer))
    codec_name: str | None = Field(default=None, sa_column=Column(String(50)))
    bitrate: int | None = Field(default=None, sa_column=Column(BigInteger))
    output_directory: str | None = Field(default=None, sa_column=Column(String(500)))
    compression_quality: int | None = Field(default=None, sa_column=Column(Integer))
    frame_interval: int | None = Field(default=None, sa_column=Column(Integer))
    file_mtime: int | None = Field(default=None, sa_column=Column(BigInteger))
    target_width: int | None = Field(default=None, sa_column=Column(Integer))
    target_height: int | None = Field(default=None, sa_column=Column(Integer))
    status: str = Field(sa_column=Column(String(20), nullable=False))
    error_message: str | None = Field(default=None, sa_column=Column(String(1000)))
    created_at: datetime = Field(sa_column=Column(DateTime, nullable=False, server_default=func.now()))
    updated_at: datetime | None = Field(default=None, sa_column=Column(DateTime))
    completed_at: datetime | None = Field(default=None, sa_column=Column(DateTime))


class MmWaveScan(SQLModel, table=True):
    __tablename__ = "tbl_mm_wave_scan"
    __table_args__ = (
        Index("idx_file_name", "file_name"),
        Index("idx_mm_scan_created_at", "created_at"),
    )

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    file_name: str | None = Field(default=None, sa_column=Column(String(255)))
    sensor_id: int | None = Field(default=None, sa_column=Column(Integer))
    total_frames: int | None = Field(default=None, sa_column=Column(Integer))
    objects_stored: int | None = Field(default=None, sa_column=Column(Integer))
    status: str | None = Field(default=None, sa_column=Column(String(20)))
    created_at: datetime = Field(sa_column=Column(DateTime, nullable=False, server_default=func.now()))


class MmWaveObject(SQLModel, table=True):
    __tablename__ = "tbl_mm_wave_object"
    __table_args__ = (
        Index("idx_mm_obj_scan_id", "scan_id"),
        Index("idx_mm_obj_timestamp", "timestamp"),
    )

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    scan_id: int = Field(sa_column=Column(Integer, nullable=False))
    timestamp: datetime | None = Field(default=None, sa_column=Column(DateTime(6)))
    created_at: datetime = Field(sa_column=Column(DateTime, nullable=False, server_default=func.now()))
    meas_counter: int | None = Field(default=None, sa_column=Column(Integer))
    nof_objects: int | None = Field(default=None, sa_column=Column(Integer))
    interface_version: int | None = Field(default=None, sa_column=Column(Integer))
    object_id: int | None = Field(default=None, sa_column=Column(Integer))
    dist_long: float | None = Field(default=None, sa_column=Column(Double))
    dist_lat: float | None = Field(default=None, sa_column=Column(Double))
    vrel_long: float | None = Field(default=None, sa_column=Column(Double))
    vrel_lat: float | None = Field(default=None, sa_column=Column(Double))
    rcs: float | None = Field(default=None, sa_column=Column(Double))
    dyn_prop: int | None = Field(default=None, sa_column=Column(Integer))
    # Object_2_Quality (0x60C)
    dist_long_rms: int | None = Field(default=None, sa_column=Column(Integer))
    dist_lat_rms: int | None = Field(default=None, sa_column=Column(Integer))
    vrel_long_rms: int | None = Field(default=None, sa_column=Column(Integer))
    vrel_lat_rms: int | None = Field(default=None, sa_column=Column(Integer))
    arel_long_rms: int | None = Field(default=None, sa_column=Column(Integer))
    arel_lat_rms: int | None = Field(default=None, sa_column=Column(Integer))
    orientation_rms: int | None = Field(default=None, sa_column=Column(Integer))
    prob_of_exist: int | None = Field(default=None, sa_column=Column(Integer))
    meas_state: int | None = Field(default=None, sa_column=Column(Integer))
    # Object_3_Extended (0x60D)
    arel_long: float | None = Field(default=None, sa_column=Column(Double))
    arel_lat: float | None = Field(default=None, sa_column=Column(Double))
    orientation_angle: float | None = Field(default=None, sa_column=Column(Double))
    object_length: float | None = Field(default=None, sa_column=Column(Double))
    object_width: float | None = Field(default=None, sa_column=Column(Double))
    object_class: int | None = Field(default=None, sa_column=Column(Integer))
    # Object_4_Warning (0x60E)
    collision_warning: int | None = Field(default=None, sa_column=Column(Integer))


class LaserLidarScan(SQLModel, table=True):
    __tablename__ = "tbl_laser_lidar_scan"
    __table_args__ = (
        Index("idx_laser_scan_created_at", "created_at"),
    )

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    capture_file: str | None = Field(default=None, sa_column=Column(String(255)))
    imported_frames: int | None = Field(default=None, sa_column=Column(Integer))
    imported_points: int | None = Field(default=None, sa_column=Column(Integer))
    downsample_ratio: int | None = Field(default=None, sa_column=Column(Integer))
    created_at: datetime = Field(sa_column=Column(DateTime(6), nullable=False, server_default=func.now()))


class LaserLidarFrame(SQLModel, table=True):
    __tablename__ = "tbl_laser_lidar_frame"
    __table_args__ = (
        Index("idx_laser_frame_scan_id", "scan_id"),
    )

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    scan_id: int = Field(sa_column=Column(Integer, nullable=False))
    frame_index: int | None = Field(default=None, sa_column=Column(Integer))
    point_count: int | None = Field(default=None, sa_column=Column(Integer))
    timestamp_start: float | None = Field(default=None, sa_column=Column(Double))
    timestamp_end: float | None = Field(default=None, sa_column=Column(Double))


class LaserLidarPoint(SQLModel, table=True):
    __tablename__ = "tbl_laser_lidar_point"
    __table_args__ = (
        Index("idx_laser_point_scan_id", "scan_id"),
        Index("idx_laser_point_frame_id", "frame_id"),
        Index("idx_laser_point_timestamp", "timestamp"),
    )

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    scan_id: int = Field(sa_column=Column(Integer, nullable=False))
    frame_id: int = Field(sa_column=Column(Integer, nullable=False))
    timestamp: float | None = Field(default=None, sa_column=Column(Double))
    x: float | None = Field(default=None, sa_column=Column(Double))
    y: float | None = Field(default=None, sa_column=Column(Double))
    z: float | None = Field(default=None, sa_column=Column(Double))
    intensity: int | None = Field(default=None, sa_column=Column(Integer))


class LaserLidarFusionConfig(SQLModel, table=True):
    __tablename__ = "tbl_laser_lidar_fusion_config"

    id: int | None = Field(default=None, sa_column=Column(Integer, primary_key=True, autoincrement=True))
    scan_id: int | None = Field(default=None, sa_column=Column(Integer))
    name: str = Field(default="default", sa_column=Column(String(100), nullable=False))
    yaw_deg: float = Field(default=-217.0, sa_column=Column(Double, nullable=False))
    pitch_deg: float = Field(default=-2.1, sa_column=Column(Double, nullable=False))
    roll_deg: float = Field(default=-1.1, sa_column=Column(Double, nullable=False))
    trans_x: float = Field(default=0.030, sa_column=Column(Double, nullable=False))
    trans_y: float = Field(default=-0.880, sa_column=Column(Double, nullable=False))
    trans_z: float = Field(default=0.620, sa_column=Column(Double, nullable=False))
    camera_fx: float = Field(default=2041.23, sa_column=Column(Double, nullable=False))
    camera_fy: float = Field(default=2038.77, sa_column=Column(Double, nullable=False))
    camera_cx: float = Field(default=997.69, sa_column=Column(Double, nullable=False))
    camera_cy: float = Field(default=544.68, sa_column=Column(Double, nullable=False))
    dist_k1: float = Field(default=-0.529, sa_column=Column(Double, nullable=False))
    dist_k2: float = Field(default=0.375, sa_column=Column(Double, nullable=False))
    dist_p1: float = Field(default=0.0, sa_column=Column(Double, nullable=False))
    dist_p2: float = Field(default=0.0, sa_column=Column(Double, nullable=False))
    dist_k3: float = Field(default=0.0, sa_column=Column(Double, nullable=False))
    point_size: int = Field(default=2, sa_column=Column(Integer, nullable=False))
    min_intensity: int = Field(default=10, sa_column=Column(Integer, nullable=False))
    min_distance: float = Field(default=0.0, sa_column=Column(Double, nullable=False))
    max_distance: float = Field(default=500.0, sa_column=Column(Double, nullable=False))
    filter_ground: bool = Field(default=False)
    ground_z_threshold: float = Field(default=-2.5, sa_column=Column(Double, nullable=False))
    created_at: datetime = Field(sa_column=Column(DateTime(6), nullable=False, server_default=func.now()))

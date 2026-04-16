"""create video tables

Revision ID: 001
Revises:
Create Date: 2026-04-16

"""
from typing import Sequence, Union

import sqlalchemy as sa

from alembic import op

revision: str = "001"
down_revision: Union[str, Sequence[str], None] = None
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "tbl_video_file_record",
        sa.Column("id", sa.BigInteger, primary_key=True, autoincrement=True),
        sa.Column("original_name", sa.String(255), nullable=False),
        sa.Column("stored_name", sa.String(255), nullable=False),
        sa.Column("file_path", sa.String(500), nullable=False),
        sa.Column("file_size", sa.BigInteger, nullable=False),
        sa.Column("file_type", sa.String(100)),
        sa.Column("description", sa.String(500)),
        sa.Column("duration", sa.String(20)),
        sa.Column("resolution", sa.String(50)),
        sa.Column("upload_time", sa.DateTime, nullable=False, server_default=sa.func.now()),
    )
    op.create_index("idx_upload_time", "tbl_video_file_record", ["upload_time"])
    op.create_index("idx_file_type", "tbl_video_file_record", ["file_type"])

    op.create_table(
        "tbl_video_frame_record",
        sa.Column("id", sa.BigInteger, primary_key=True, autoincrement=True),
        sa.Column("camera_id", sa.String(64), nullable=False),
        sa.Column("frame_number", sa.BigInteger, nullable=False),
        sa.Column("timestamp", sa.BigInteger, nullable=False),
        sa.Column("datetime", sa.DateTime, nullable=False),
        sa.Column("image_format", sa.String(10), nullable=False),
        sa.Column("width", sa.Integer, nullable=False),
        sa.Column("height", sa.Integer, nullable=False),
        sa.Column("image_path", sa.String(512), nullable=False),
        sa.Column("source_topic", sa.String(256), nullable=False),
        sa.Column("image_size", sa.BigInteger),
        sa.Column("created_at", sa.DateTime, nullable=False, server_default=sa.func.now()),
        sa.Column("remark", sa.String(512)),
    )
    op.create_index("idx_camera_timestamp", "tbl_video_frame_record", ["camera_id", "timestamp"])
    op.create_index("idx_timestamp", "tbl_video_frame_record", ["timestamp"])

    op.create_table(
        "tbl_video_process_record",
        sa.Column("id", sa.BigInteger, primary_key=True, autoincrement=True),
        sa.Column("video_file_id", sa.BigInteger, nullable=False),
        sa.Column("original_name", sa.String(255), nullable=False),
        sa.Column("stored_name", sa.String(255), nullable=False),
        sa.Column("video_path", sa.String(500), nullable=False),
        sa.Column("frame_count", sa.Integer),
        sa.Column("extracted_count", sa.Integer),
        sa.Column("fps", sa.Double),
        sa.Column("duration_seconds", sa.Double),
        sa.Column("video_width", sa.Integer),
        sa.Column("video_height", sa.Integer),
        sa.Column("codec_name", sa.String(50)),
        sa.Column("bitrate", sa.BigInteger),
        sa.Column("output_directory", sa.String(500)),
        sa.Column("compression_quality", sa.Integer),
        sa.Column("target_width", sa.Integer),
        sa.Column("target_height", sa.Integer),
        sa.Column("status", sa.String(20), nullable=False),
        sa.Column("error_message", sa.String(1000)),
        sa.Column("created_at", sa.DateTime, nullable=False, server_default=sa.func.now()),
        sa.Column("updated_at", sa.DateTime),
        sa.Column("completed_at", sa.DateTime),
    )
    op.create_index("idx_video_file_id", "tbl_video_process_record", ["video_file_id"])
    op.create_index("idx_process_status", "tbl_video_process_record", ["status"])
    op.create_index("idx_created_at", "tbl_video_process_record", ["created_at"])


def downgrade() -> None:
    op.drop_table("tbl_video_process_record")
    op.drop_table("tbl_video_frame_record")
    op.drop_table("tbl_video_file_record")

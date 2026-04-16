import os

from dotenv import load_dotenv

load_dotenv()

# environment
app_host = os.environ.get("UVICORN_HOST", "127.0.0.1")
app_port = int(os.environ.get("UVICORN_PORT", 8200))
app_debug = os.environ.get("ICV_DEBUG", "false").lower() == "true"
log_level = os.environ.get("ICV_LOG_LEVEL", "INFO")
storage_path = os.environ.get("ICV_STORAGE_PATH", "./.data")
image_storage_path = os.environ.get("ICV_IMAGE_STORAGE_PATH", "./uploads/images")
video_storage_path = os.environ.get("ICV_VIDEO_STORAGE_PATH", "./uploads/videos")

# database
database_url = os.environ.get("ICV_DATABASE_URL", "mysql+asyncmy://root@localhost:3306/icvanalysis")

# video processing defaults
video_compression_quality = int(os.environ.get("ICV_VIDEO_QUALITY", 70))
video_frame_interval = int(os.environ.get("ICV_VIDEO_FRAME_INTERVAL", 1))

import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv()

# environment
app_host = os.environ.get("UVICORN_HOST", "127.0.0.1")
app_port = int(os.environ.get("UVICORN_PORT", 8000))
app_debug = os.environ.get("ICV_DEBUG", "false").lower() == "true"
log_level = os.environ.get("ICV_LOG_LEVEL", "INFO")
storage_path = os.environ.get("ICV_STORAGE_PATH", "./.data")
image_storage_path = Path(storage_path) / "images"
video_storage_path = Path(storage_path) / "videos"

# database
database_url = os.environ.get("ICV_DATABASE_URL", "mysql+aiomysql://root@localhost:3306/icvanalysis")

# video processing defaults
video_compression_quality = int(os.environ.get("ICV_VIDEO_QUALITY", 70))
video_frame_interval = int(os.environ.get("ICV_VIDEO_FRAME_INTERVAL", 1))

# debug: load mmwave data from external JSON instead of database
mmwave_json_path = os.environ.get("ICV_MMWAVE_JSON_PATH", "")

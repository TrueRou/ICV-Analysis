import os

from dotenv import load_dotenv

load_dotenv()

# environment
app_host = os.environ.get("UVICORN_HOST", "127.0.0.1")
app_port = int(os.environ.get("UVICORN_PORT", 8200))
app_debug = os.environ.get("ICV_DEBUG", "false").lower() == "true"
log_level = os.environ.get("ICV_LOG_LEVEL", "INFO")
storage_path = os.environ.get("ICV_STORAGE_PATH", "./.data")

# mqtt
mqtt_broker_host = os.environ.get("ICV_MQTT_BROKER_HOST", "localhost")
mqtt_broker_port = int(os.environ.get("ICV_MQTT_BROKER_PORT", 1883))
mqtt_topic_prefix = os.environ.get("ICV_MQTT_TOPIC_PREFIX", "icv/video")
mqtt_qos = int(os.environ.get("ICV_MQTT_QOS", 1))

# video processing defaults
video_compression_quality = int(os.environ.get("ICV_VIDEO_QUALITY", 70))
video_frame_interval = int(os.environ.get("ICV_VIDEO_FRAME_INTERVAL", 1))

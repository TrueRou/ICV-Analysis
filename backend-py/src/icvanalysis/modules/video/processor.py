import base64
import json
import time
from datetime import datetime
from pathlib import Path
from typing import Tuple

import cv2
import numpy as np
import paho.mqtt.client as mqtt
from loguru import logger

from icvanalysis.infra import settings

CAMERA_POSITIONS = ["右前", "右后", "左前", "左后", "正前", "正后"]


def extract_camera_position(filename: str) -> str:
    for position in CAMERA_POSITIONS:
        if position in filename:
            return position
    name = Path(filename).stem
    parts = name.split("_")
    if len(parts) >= 2 and parts[1]:
        return parts[1]
    return name


class VideoFrameProcessor:
    def __init__(
        self,
        broker_host: str | None = None,
        broker_port: int | None = None,
        topic_prefix: str | None = None,
        camera_id: str = "uploaded",
        qos: int | None = None,
        compression_quality: int | None = None,
        target_resolution: Tuple[int, int] | None = None,
        frame_interval: int | None = None,
    ):
        self.broker_host = broker_host or settings.mqtt_broker_host
        self.broker_port = broker_port or settings.mqtt_broker_port
        self.topic_prefix = topic_prefix or settings.mqtt_topic_prefix
        self.camera_id = camera_id
        self.qos = qos if qos is not None else settings.mqtt_qos
        self.compression_quality = compression_quality or settings.video_compression_quality
        self.target_resolution = target_resolution
        self.frame_interval = frame_interval or settings.video_frame_interval

        self.client = mqtt.Client(client_id=f"video-processor-{int(time.time())}", protocol=mqtt.MQTTv311)
        self.client.on_connect = self._on_connect
        self.client.on_disconnect = self._on_disconnect
        self._connected = False

        self.stats: dict = {}
        self._cancelled = False

    def _on_connect(self, client, userdata, flags, rc, properties=None):
        if rc == 0:
            logger.info("已连接到 MQTT Broker: {}:{}", self.broker_host, self.broker_port)
            self._connected = True
        else:
            logger.error("MQTT 连接失败，返回码: {}", rc)
            self._connected = False

    def _on_disconnect(self, client, userdata, rc, properties=None):
        logger.warning("MQTT 连接断开，返回码: {}", rc)
        self._connected = False

    def connect(self) -> bool:
        try:
            logger.info("正在连接 MQTT Broker: {}:{}", self.broker_host, self.broker_port)
            self.client.connect(self.broker_host, self.broker_port, keepalive=60)
            self.client.loop_start()
            deadline = time.time() + 10
            while not self._connected and time.time() < deadline:
                time.sleep(0.1)
            return self._connected
        except Exception as e:
            logger.error("MQTT 连接异常: {}", e)
            return False

    def disconnect(self):
        self.client.loop_stop()
        self.client.disconnect()
        logger.info("已断开 MQTT 连接")

    def cancel(self):
        self._cancelled = True

    def _compress_frame(self, frame: np.ndarray) -> Tuple[bytes, int, int, int, int]:
        original_h, original_w = frame.shape[:2]
        if self.target_resolution:
            tw, th = self.target_resolution
            frame = cv2.resize(frame, (tw, th), interpolation=cv2.INTER_AREA)
            compressed_w, compressed_h = tw, th
        else:
            compressed_w, compressed_h = original_w, original_h

        success, encoded = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, self.compression_quality])
        if not success:
            raise RuntimeError("帧编码失败")

        data = encoded.tobytes()
        return data, original_w, original_h, len(data), frame.nbytes

    def _create_message(
        self, frame_no: int, timestamp_sec: float, image_data: bytes, orig_w: int, orig_h: int, comp_size: int, orig_size: int
    ) -> dict:
        return {
            "camera_id": self.camera_id,
            "frame_number": frame_no,
            "timestamp": timestamp_sec,
            "datetime": datetime.now().isoformat(),
            "image_format": "jpg",
            "width": orig_w,
            "height": orig_h,
            "compressed_width": orig_w if not self.target_resolution else self.target_resolution[0],
            "compressed_height": orig_h if not self.target_resolution else self.target_resolution[1],
            "original_size": orig_size,
            "compressed_size": comp_size,
            "compression_ratio": round(orig_size / comp_size, 2) if comp_size > 0 else 0,
            "quality": self.compression_quality,
            "image_data": base64.b64encode(image_data).decode("utf-8"),
        }

    def process_video(self, video_path: str) -> dict:
        path = Path(video_path)
        if not path.exists():
            raise FileNotFoundError(f"视频文件不存在: {path}")

        if self.camera_id in ("uploaded", "default"):
            self.camera_id = extract_camera_position(path.name)
            logger.info("从文件名提取摄像头位置: {}", self.camera_id)

        logger.info("开始处理视频: {} ({}MB)", path.name, f"{path.stat().st_size / 1024 / 1024:.2f}")

        cap = cv2.VideoCapture(str(path))
        if not cap.isOpened():
            raise RuntimeError(f"无法打开视频文件: {path}")

        total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        fps = cap.get(cv2.CAP_PROP_FPS)
        topic = f"{self.topic_prefix}/{self.camera_id}/frame"

        self.stats = {
            "total_frames": total_frames,
            "sent_frames": 0,
            "failed_frames": 0,
            "total_bytes": 0,
            "compressed_bytes": 0,
            "start_time": time.time(),
            "end_time": None,
        }
        self._cancelled = False

        frame_count = 0
        sent_count = 0
        failed_count = 0
        last_log_time = time.time()

        try:
            while not self._cancelled:
                ret, frame = cap.read()
                if not ret:
                    break

                frame_count += 1
                if frame_count % self.frame_interval != 0:
                    continue

                timestamp_sec = (frame_count / fps) if fps > 0 else time.time()

                try:
                    compressed, orig_w, orig_h, comp_size, orig_size = self._compress_frame(frame)
                    message = self._create_message(frame_count, timestamp_sec, compressed, orig_w, orig_h, comp_size, orig_size)
                    payload = json.dumps(message, ensure_ascii=False)
                    msg_info = self.client.publish(topic, payload, qos=self.qos)

                    if msg_info.rc == mqtt.MQTT_ERR_SUCCESS:
                        sent_count += 1
                        self.stats["sent_frames"] = sent_count
                        self.stats["total_bytes"] += orig_size
                        self.stats["compressed_bytes"] += comp_size

                        now = time.time()
                        if now - last_log_time >= 2.0:
                            elapsed = now - self.stats["start_time"]
                            progress = (frame_count / total_frames) * 100 if total_frames > 0 else 0
                            rate = sent_count / elapsed if elapsed > 0 else 0
                            logger.info("进度: {:.1f}% | 已发送: {} 帧 | 速度: {:.1f} fps", progress, sent_count, rate)
                            last_log_time = now
                    else:
                        failed_count += 1
                        self.stats["failed_frames"] = failed_count
                except Exception as e:
                    logger.warning("处理帧 {} 时出错: {}", frame_count, e)
                    failed_count += 1
                    self.stats["failed_frames"] = failed_count
        finally:
            cap.release()
            self.stats["end_time"] = time.time()

        elapsed = self.stats["end_time"] - self.stats["start_time"]
        logger.info("处理完成! 成功: {}, 失败: {}, 用时: {:.2f}s", sent_count, failed_count, elapsed)
        return self.stats

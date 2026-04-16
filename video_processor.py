#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import os
import sys
import json
import base64
import time
import argparse
import re
from datetime import datetime
from pathlib import Path
from typing import Optional, Tuple

import cv2
import numpy as np
import paho.mqtt.client as mqtt

if sys.platform == 'win32':
    import codecs
    sys.stdout = codecs.getwriter('utf-8')(sys.stdout.buffer, 'strict')
    sys.stderr = codecs.getwriter('utf-8')(sys.stderr.buffer, 'strict')

def extract_camera_position(filename: str) -> str:
    camera_positions = ['右前', '右后', '左前', '左后', '正前', '正后']
    for position in camera_positions:
        if position in filename:
            return position
    name_without_ext = Path(filename).stem
    parts = name_without_ext.split('_')
    if len(parts) >= 2:
        return parts[1] if parts[1] else name_without_ext
    return name_without_ext

class VideoFrameProcessor:
    def __init__(
        self, broker_host="localhost", broker_port=1883, topic_prefix="icv/video",
        camera_id="uploaded", qos=1, compression_quality=70,
        target_resolution=None, frame_interval=1
    ):
        self.broker_host = broker_host
        self.broker_port = broker_port
        self.topic_prefix = topic_prefix
        self.camera_id = camera_id
        self.qos = qos
        self.compression_quality = compression_quality
        self.target_resolution = target_resolution
        self.frame_interval = frame_interval

        self.client = mqtt.Client(client_id=f"video-processor-{int(time.time())}", protocol=mqtt.MQTTv311)
        self.client.on_connect = self._on_connect
        self.client.on_disconnect = self._on_disconnect
        self.client.on_publish = self._on_publish

        self.stats = {
            "total_frames": 0, "sent_frames": 0, "failed_frames": 0,
            "total_bytes": 0, "compressed_bytes": 0, "start_time": None, "end_time": None
        }
        self._connected = False

    def _on_connect(self, client, userdata, flags, rc):
        if rc == 0:
            print(f"[OK] 已连接到 MQTT Broker: {self.broker_host}:{self.broker_port}")
            self._connected = True
        else:
            print(f"[ERROR] MQTT 连接失败，返回码: {rc}")
            self._connected = False

    def _on_disconnect(self, client, userdata, rc):
        print(f"[WARN] MQTT 连接断开，返回码: {rc}")
        self._connected = False

    def _on_publish(self, client, userdata, mid):
        pass

    def connect(self) -> bool:
        try:
            print(f"[INFO] 正在连接 MQTT Broker: {self.broker_host}:{self.broker_port}")
            self.client.connect(self.broker_host, self.broker_port, keepalive=60)
            self.client.loop_start()
            timeout = 10
            start = time.time()
            while not self._connected and time.time() - start < timeout:
                time.sleep(0.1)
            return self._connected
        except Exception as e:
            print(f"[ERROR] MQTT 连接异常: {e}")
            return False

    def disconnect(self):
        self.client.loop_stop()
        self.client.disconnect()
        print("[INFO] 已断开 MQTT 连接")

    def _compress_frame(self, frame: np.ndarray, quality: int = 70) -> Tuple[bytes, int, int, int, int]:
        original_height, original_width = frame.shape[:2]
        if self.target_resolution:
            target_w, target_h = self.target_resolution
            frame = cv2.resize(frame, (target_w, target_h), interpolation=cv2.INTER_AREA)
            compressed_height, compressed_width = target_h, target_w
        else:
            compressed_width, compressed_height = original_width, original_height

        encode_params = [cv2.IMWRITE_JPEG_QUALITY, quality]
        success, encoded_frame = cv2.imencode('.jpg', frame, encode_params)

        if not success:
            raise RuntimeError("帧编码失败")

        compressed_bytes = encoded_frame.tobytes()
        original_size = frame.nbytes
        return compressed_bytes, original_width, original_height, len(compressed_bytes), original_size

    def _create_message(self, frame_no, timestamp_sec, image_data, original_width, original_height, compressed_size, original_size) -> dict:
        return {
            "camera_id": self.camera_id,
            "frame_number": frame_no,
            "timestamp": timestamp_sec,
            "datetime": datetime.now().isoformat(),
            "image_format": "jpg",
            "width": original_width,
            "height": original_height,
            "compressed_width": original_width if not self.target_resolution else self.target_resolution[0],
            "compressed_height": original_height if not self.target_resolution else self.target_resolution[1],
            "original_size": original_size,
            "compressed_size": compressed_size,
            "compression_ratio": round(original_size / compressed_size, 2) if compressed_size > 0 else 0,
            "quality": self.compression_quality,
            "image_data": base64.b64encode(image_data).decode('utf-8')
        }

    def process_video(self, video_path: str, send_rate: float = 0) -> dict:
        video_path = Path(video_path)
        if not video_path.exists():
            raise FileNotFoundError(f"视频文件不存在: {video_path}")

        if self.camera_id == 'uploaded' or self.camera_id == 'default':
            extracted_camera_id = extract_camera_position(video_path.name)
            self.camera_id = extracted_camera_id
            print(f"[INFO] 从文件名提取摄像头位置: {extracted_camera_id}")

        print(f"\n{'='*60}")
        print(f"[START] 开始处理视频: {video_path.name}")
        print(f"[PATH] 完整路径: {video_path.absolute()}")
        print(f"[SIZE] 文件大小: {video_path.stat().st_size / 1024 / 1024:.2f} MB")
        print(f"[CAMERA] 摄像头位置: {self.camera_id}")
        print(f"{'='*60}\n")

        cap = cv2.VideoCapture(str(video_path))
        if not cap.isOpened():
            raise RuntimeError(f"无法打开视频文件: {video_path}")

        total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        fps = cap.get(cv2.CAP_PROP_FPS)
        width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        duration = total_frames / fps if fps > 0 else 0

        self.stats["start_time"] = time.time()
        self.stats["total_frames"] = total_frames

        frame_count = 0
        sent_count = 0
        failed_count = 0
        last_progress_time = time.time()

        topic = f"{self.topic_prefix}/{self.camera_id}/frame"

        try:
            while True:
                ret, frame = cap.read()
                if not ret: break

                frame_count += 1
                if frame_count % self.frame_interval != 0: continue

                timestamp_sec = (frame_count / fps) if fps > 0 else (time.time())

                try:
                    compressed_data, orig_w, orig_h, comp_size, orig_size = self._compress_frame(frame, self.compression_quality)
                    message = self._create_message(
                        frame_no=frame_count, timestamp_sec=timestamp_sec, image_data=compressed_data,
                        original_width=orig_w, original_height=orig_h, compressed_size=comp_size, original_size=orig_size
                    )

                    payload = json.dumps(message, ensure_ascii=False)
                    msg_info = self.client.publish(topic, payload, qos=self.qos)

                    if msg_info.rc == mqtt.MQTT_ERR_SUCCESS:
                        sent_count += 1
                        self.stats["sent_frames"] = sent_count
                        self.stats["total_bytes"] += orig_size
                        self.stats["compressed_bytes"] += comp_size
                        current_time = time.time()
                        if current_time - last_progress_time >= 2.0:
                            elapsed = current_time - self.stats["start_time"]
                            progress = (frame_count / total_frames) * 100 if total_frames > 0 else 0
                            fps_current = sent_count / elapsed if elapsed > 0 else 0
                            print(f"[PROGRESS] 已发送: {sent_count} 帧 | 进度: {progress:.1f}% | 用时: {elapsed:.1f}s | 速度: {fps_current:.1f} fps")
                            last_progress_time = current_time
                    else:
                        failed_count += 1
                        self.stats["failed_frames"] = failed_count

                except Exception as e:
                    print(f"[WARN] 处理帧 {frame_count} 时出错: {e}")
                    failed_count += 1
                    self.stats["failed_frames"] = failed_count

        except KeyboardInterrupt:
            print("\n[WARN] 用户中断处理")
        finally:
            cap.release()
            self.stats["end_time"] = time.time()

        elapsed = self.stats["end_time"] - self.stats["start_time"]
        avg_rate = sent_count / elapsed if elapsed > 0 else 0
        print(f"\n[DONE] 处理完成! 成功: {sent_count}, 失败: {failed_count}, 用时: {elapsed:.2f}s, 平均速率: {avg_rate:.2f} fps\n")
        return self.stats

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('video_path')
    parser.add_argument('--broker', '-b', default='localhost')
    parser.add_argument('--port', '-p', type=int, default=1883)
    parser.add_argument('--camera-id', '-c', default='uploaded')
    parser.add_argument('--topic', '-t', default='icv/video')
    parser.add_argument('--quality', '-q', type=int, default=70)
    parser.add_argument('--width', '-w', type=int)
    parser.add_argument('--height', type=int)
    parser.add_argument('--interval', '-i', type=int, default=1)
    parser.add_argument('--rate', '-r', type=float, default=30.0)

    args = parser.parse_args()
    target_resolution = (args.width, args.height) if args.width and args.height else None

    processor = VideoFrameProcessor(
        broker_host=args.broker, broker_port=args.port, topic_prefix=args.topic,
        camera_id=args.camera_id, compression_quality=args.quality,
        target_resolution=target_resolution, frame_interval=args.interval
    )

    if not processor.connect():
        sys.exit(1)

    try:
        processor.process_video(args.video_path, send_rate=args.rate)
    except Exception as e:
        print(f"[ERROR] {e}")
    finally:
        processor.disconnect()

if __name__ == '__main__':
    main()

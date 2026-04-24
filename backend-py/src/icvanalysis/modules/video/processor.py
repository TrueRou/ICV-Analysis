import time
import uuid
from dataclasses import dataclass, field
from datetime import datetime, timedelta
from pathlib import Path
from typing import Callable

import cv2
import numpy as np
from loguru import logger

from icvanalysis.infra import settings
from icvanalysis.modules.laser.coordinate import LaserFusionTransformer
from icvanalysis.modules.laser.matcher import LaserFrameMatcher
from icvanalysis.modules.laser.renderer import draw_laser_overlay, LaserFrameContext
from icvanalysis.modules.mmwave.coordinate import MmWaveProjector
from icvanalysis.modules.mmwave.matcher import TimeMatcher
from icvanalysis.modules.mmwave.renderer import MmWaveFrameContext, draw_mmwave_overlay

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


@dataclass
class FrameVariantConfig:
    name: str
    resolution: tuple[int, int]
    quality: int
    enabled: bool = True
    transform: Callable[[np.ndarray], np.ndarray] | None = None


DEFAULT_VARIANTS = [
    FrameVariantConfig(name="main", resolution=(1280, 720), quality=80),
    FrameVariantConfig(name="thumbnail", resolution=(640, 360), quality=60),
]


@dataclass
class FrameData:
    camera_id: str
    frame_number: int
    timestamp_ms: int
    frame_datetime: datetime
    image_format: str
    width: int
    height: int
    image_bytes: bytes
    image_size: int
    frame_uuid: str = ""
    variant: str = "main"


@dataclass
class ProcessingStats:
    total_frames: int = 0
    processed_frames: int = 0
    failed_frames: int = 0
    fps: float = 0.0
    duration_seconds: float = 0.0
    video_width: int = 0
    video_height: int = 0
    start_time: float = field(default_factory=time.time)
    end_time: float | None = None


class VideoFrameProcessor:
    """读取视频文件，逐帧压缩，通过回调交给调用方存储。"""

    def __init__(
        self,
        camera_id: str = "uploaded",
        compression_quality: int | None = None,
        frame_interval: int | None = None,
        file_mtime: int | None = None,
        variants: list[FrameVariantConfig] | None = None,
        mmwave_matcher: TimeMatcher | None = None,
        laser_matcher: LaserFrameMatcher | None = None,
        laser_transformer: LaserFusionTransformer | None = None,
        video_start_ts: float | None = None,
    ):
        self.camera_id = camera_id
        self.compression_quality = compression_quality or settings.video_compression_quality
        self.frame_interval = frame_interval or settings.video_frame_interval
        self.file_mtime = file_mtime
        self.variants = variants or DEFAULT_VARIANTS
        self.mmwave_matcher = mmwave_matcher
        self.mmwave_transformer = MmWaveProjector() if mmwave_matcher else None
        self.laser_matcher = laser_matcher
        self.laser_transformer = laser_transformer
        self.video_start_ts = video_start_ts
        self._cancelled = False
        self._video_end_mtime_str = ""
        self._total_frames = 0

    def cancel(self):
        self._cancelled = True

    def _produce_variants(self, frame: np.ndarray, frame_uuid: str, camera_id: str,
                          frame_number: int, timestamp_ms: int, frame_datetime: datetime) -> list[FrameData]:
        results: list[FrameData] = []
        for vc in self.variants:
            if not vc.enabled:
                continue
            work = frame.copy()
            if vc.transform:
                work = vc.transform(work)
            tw, th = vc.resolution
            work = cv2.resize(work, (tw, th), interpolation=cv2.INTER_AREA)
            h, w = work.shape[:2]
            success, encoded = cv2.imencode(".jpg", work, [cv2.IMWRITE_JPEG_QUALITY, vc.quality])
            if not success:
                logger.warning("帧编码失败: variant={}", vc.name)
                continue
            image_bytes = encoded.tobytes()
            results.append(FrameData(
                camera_id=camera_id,
                frame_number=frame_number,
                timestamp_ms=timestamp_ms,
                frame_datetime=frame_datetime,
                image_format="jpg",
                width=w,
                height=h,
                image_bytes=image_bytes,
                image_size=len(image_bytes),
                frame_uuid=frame_uuid,
                variant=vc.name,
            ))
        return results

    def _produce_mmwave_variant(
        self, frame: np.ndarray, abs_ts_ms: int, frame_uuid: str,
        camera_id: str, frame_number: int, timestamp_ms: int, frame_datetime: datetime,
    ) -> FrameData | None:
        assert self.mmwave_matcher is not None and self.mmwave_transformer is not None
        result = self.mmwave_matcher.match(abs_ts_ms)
        if not result:
            return None
        objects, matched_ts_ms = result

        def _fmt_ts_ms(ts_ms: int) -> str:
            return datetime.fromtimestamp(ts_ms / 1000.0).strftime("%Y-%m-%d %H:%M:%S.%f")[:-3]

        ctx = MmWaveFrameContext(
            frame_number=frame_number,
            total_frames=self._total_frames,
            radar_frame_time=_fmt_ts_ms(matched_ts_ms),
            video_assumed_time=_fmt_ts_ms(abs_ts_ms),
            dt_ms=(matched_ts_ms - abs_ts_ms),
            video_end_mtime=self._video_end_mtime_str,
        )

        overlay = draw_mmwave_overlay(frame.copy(), objects, self.mmwave_transformer, ctx)
        tw, th = 1280, 720
        overlay = cv2.resize(overlay, (tw, th), interpolation=cv2.INTER_AREA)
        success, encoded = cv2.imencode(".jpg", overlay, [cv2.IMWRITE_JPEG_QUALITY, 80])
        if not success:
            return None
        image_bytes = encoded.tobytes()
        return FrameData(
            camera_id=camera_id, frame_number=frame_number,
            timestamp_ms=timestamp_ms, frame_datetime=frame_datetime,
            image_format="jpg", width=tw, height=th,
            image_bytes=image_bytes, image_size=len(image_bytes),
            frame_uuid=frame_uuid, variant="mmwave",
        )

    def _produce_laser_variant(
        self, frame: np.ndarray, abs_ts_s: float, frame_uuid: str,
        camera_id: str, frame_number: int, timestamp_ms: int, frame_datetime: datetime,
        fps: float,
    ) -> FrameData | None:
        assert self.laser_matcher is not None and self.laser_transformer is not None
        matched = self.laser_matcher.match(abs_ts_s)
        if not matched:
            return None
        ctx = LaserFrameContext(
            frame_index=frame_number,
            total_frames=self._total_frames,
            laser_frame_id=matched.frame_index,
            target_ts=abs_ts_s,
            fps=fps,
        )
        overlay, _ = draw_laser_overlay(
            frame.copy(), matched.xyz, matched.intensities,
            self.laser_transformer, laser_frame_index=matched.frame_index,
            ctx=ctx,
        )
        tw, th = 1280, 720
        overlay = cv2.resize(overlay, (tw, th), interpolation=cv2.INTER_AREA)
        success, encoded = cv2.imencode(".jpg", overlay, [cv2.IMWRITE_JPEG_QUALITY, 80])
        if not success:
            return None
        image_bytes = encoded.tobytes()
        return FrameData(
            camera_id=camera_id, frame_number=frame_number,
            timestamp_ms=timestamp_ms, frame_datetime=frame_datetime,
            image_format="jpg", width=tw, height=th,
            image_bytes=image_bytes, image_size=len(image_bytes),
            frame_uuid=frame_uuid, variant="laser",
        )

    def process_video(self, video_path: str, on_frame: Callable[[list[FrameData]], None]) -> ProcessingStats:
        """
        处理视频，每抽取一帧调用 on_frame 回调。

        这是同步阻塞方法，应在 asyncio.to_thread 中调用。
        """
        path = Path(video_path)
        if not path.exists():
            raise FileNotFoundError(f"视频文件不存在: {path}")

        if self.camera_id in ("uploaded", "default"):
            self.camera_id = extract_camera_position(path.name)
            logger.info("从文件名提取摄像头位置: {}", self.camera_id)

        cap = cv2.VideoCapture(str(path))
        if not cap.isOpened():
            raise RuntimeError(f"无法打开视频文件: {path}")

        total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        fps = cap.get(cv2.CAP_PROP_FPS)
        vid_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        vid_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        duration = total_frames / fps if fps > 0 else 0

        stats = ProcessingStats(
            total_frames=total_frames, fps=fps, duration_seconds=duration, video_width=vid_w, video_height=vid_h
        )
        self._cancelled = False

        # 文件修改时间即视频录制结束时间，反推每帧的实际时间
        if self.video_start_ts is not None:
            video_start_time = datetime.fromtimestamp(self.video_start_ts)
        elif self.file_mtime is not None:
            video_start_time = datetime.fromtimestamp(self.file_mtime) - timedelta(seconds=duration)
        else:
            video_start_time = datetime.fromtimestamp(path.stat().st_mtime) - timedelta(seconds=duration)

        logger.info("开始处理视频: {} ({:.2f}MB, {} 帧, {:.1f}fps)", path.name, path.stat().st_size / 1024 / 1024, total_frames, fps)

        if self.file_mtime is not None:
            _end_ts = self.file_mtime
        else:
            _end_ts = path.stat().st_mtime
        self._video_end_mtime_str = datetime.fromtimestamp(_end_ts).strftime("%Y-%m-%d %H:%M:%S.%f")[:-3]
        self._total_frames = total_frames

        frame_count = 0
        last_log_time = time.time()

        try:
            while not self._cancelled:
                ret, frame = cap.read()
                if not ret:
                    break

                frame_count += 1
                if frame_count % self.frame_interval != 0:
                    continue

                timestamp_ms = int((frame_count / fps) * 1000) if fps > 0 else int(time.time() * 1000)
                frame_seconds = frame_count / fps if fps > 0 else 0
                frame_dt = video_start_time + timedelta(seconds=frame_seconds)

                try:
                    frame_uuid = str(uuid.uuid4())
                    variants = self._produce_variants(
                        frame, frame_uuid, self.camera_id,
                        frame_count, timestamp_ms, frame_dt,
                    )
                    if self.mmwave_matcher:
                        abs_ts_ms = int((frame_dt.timestamp() - 1.5) * 1000)
                        mmwave_fd = self._produce_mmwave_variant(
                            frame, abs_ts_ms, frame_uuid, self.camera_id,
                            frame_count, timestamp_ms, frame_dt,
                        )
                        if mmwave_fd:
                            variants.append(mmwave_fd)
                    if self.laser_matcher:
                        laser_offset_s = 70 / fps if fps > 0 else 0
                        abs_ts_s = frame_dt.timestamp() - laser_offset_s
                        laser_fd = self._produce_laser_variant(
                            frame, abs_ts_s, frame_uuid, self.camera_id,
                            frame_count, timestamp_ms, frame_dt,
                            fps=fps,
                        )
                        if laser_fd:
                            variants.append(laser_fd)
                        elif frame_count <= self.frame_interval * 3:
                            logger.warning("laser variant 未生成: frame={}, abs_ts={:.3f}", frame_count, abs_ts_s)
                    if variants:
                        on_frame(variants)
                        stats.processed_frames += 1

                    now = time.time()
                    if now - last_log_time >= 2.0:
                        elapsed = now - stats.start_time
                        progress = (frame_count / total_frames) * 100 if total_frames > 0 else 0
                        rate = stats.processed_frames / elapsed if elapsed > 0 else 0
                        logger.info("进度: {:.1f}% | 已处理: {} 帧 | 速度: {:.1f} fps", progress, stats.processed_frames, rate)
                        last_log_time = now
                except Exception as e:
                    logger.opt(exception=True).warning("处理帧 {} 时出错: {}", frame_count, e)
                    stats.failed_frames += 1
        finally:
            cap.release()
            stats.end_time = time.time()

        elapsed = stats.end_time - stats.start_time
        logger.info("处理完成! 成功: {}, 失败: {}, 用时: {:.2f}s", stats.processed_frames, stats.failed_frames, elapsed)
        return stats

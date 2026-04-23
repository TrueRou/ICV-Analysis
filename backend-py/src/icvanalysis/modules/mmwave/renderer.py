from __future__ import annotations

import math
from dataclasses import dataclass, field

import cv2
import numpy as np

from icvanalysis.infra.models import MmWaveObject
from icvanalysis.modules.mmwave.coordinate import MmWaveProjector


@dataclass
class MmWaveFilterConfig:
    min_speed_mps: float = 0.05
    exclude_dyn_prop: set[int] = field(default_factory=lambda: {1, 3, 7})
    min_x_m: float = 1.0
    max_x_m: float = 180.0


@dataclass
class MmWaveFrameContext:
    frame_number: int = 0
    total_frames: int = 0
    radar_frame_time: str = ""
    video_assumed_time: str = ""
    dt_ms: float = 0.0
    total_objects: int = 0
    filtered_objects: int = 0
    video_end_mtime: str = ""


def filter_mmwave_objects(objects: list[MmWaveObject], config: MmWaveFilterConfig | None = None) -> list[MmWaveObject]:
    cfg = config or MmWaveFilterConfig()
    filtered: list[MmWaveObject] = []
    for obj in objects:
        if obj.dist_long is None or obj.dist_lat is None:
            continue
        if obj.dist_long < cfg.min_x_m or obj.dist_long > cfg.max_x_m:
            continue
        if obj.dyn_prop is not None and obj.dyn_prop in cfg.exclude_dyn_prop:
            continue
        vx = obj.vrel_long or 0.0
        vy = obj.vrel_lat or 0.0
        if math.hypot(vx, vy) < cfg.min_speed_mps:
            continue
        filtered.append(obj)
    return filtered


def _draw_bev(canvas: np.ndarray, objects: list[MmWaveObject]) -> None:
    pad = 10
    panel_w, panel_h = 360, 260
    x0, y0 = pad, pad
    x1, y1 = x0 + panel_w, y0 + panel_h

    cv2.rectangle(canvas, (x0, y0), (x1, y1), (20, 20, 20), -1)
    cv2.rectangle(canvas, (x0, y0), (x1, y1), (90, 90, 90), 1)

    cx = x0 + panel_w // 2
    cy = y1 - 20
    scale = 2.0

    cv2.circle(canvas, (cx, cy), 6, (255, 255, 255), -1)
    cv2.putText(canvas, "ego", (cx + 8, cy - 8), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (220, 220, 220), 1)

    for d in (20, 40, 60, 80, 100):
        y = int(cy - d * scale)
        if y > y0:
            cv2.line(canvas, (x0 + 5, y), (x1 - 5, y), (50, 50, 50), 1)
            cv2.putText(canvas, f"{d}m", (x1 - 45, y - 2), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (120, 120, 120), 1)

    for obj in objects:
        x_m = obj.dist_long or 0.0
        y_m = obj.dist_lat or 0.0
        if x_m < 0:
            continue
        px = int(cx - y_m * scale)
        py = int(cy - x_m * scale)
        if px < x0 or px > x1 or py < y0 or py > y1:
            continue
        cv2.circle(canvas, (px, py), 3, (0, 255, 255), -1)
        oid = obj.object_id if obj.object_id is not None else "?"
        cv2.putText(canvas, str(oid), (px + 4, py - 4), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (0, 255, 255), 1)


def _draw_camera_projection(
    frame: np.ndarray,
    objects: list[MmWaveObject],
    projector: MmWaveProjector,
) -> None:
    h, w = frame.shape[:2]
    for obj in objects:
        if obj.dist_long is None or obj.dist_lat is None:
            continue
        pt = projector.project(obj.dist_long, obj.dist_lat, image_width=w, image_height=h)
        if pt is None:
            continue
        u, v = pt
        cv2.circle(frame, (u, v), 5, (0, 0, 255), -1)
        oid = obj.object_id if obj.object_id is not None else "?"
        label = f"id={oid} x={obj.dist_long:.1f} y={obj.dist_lat:.1f}"
        cv2.putText(frame, label, (u + 8, max(20, v - 8)), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (0, 0, 255), 1)


def _draw_hud(
    frame: np.ndarray,
    ctx: MmWaveFrameContext,
    projector: MmWaveProjector,
) -> None:
    h = frame.shape[0]
    cfg = projector.config

    cv2.putText(
        frame,
        (
            f"xsgn={cfg.x_sign:+.0f} ysgn={cfg.y_sign:+.0f} yaw={cfg.yaw_deg:+.1f} "
            f"tx={cfg.tx_m:+.2f} ty={cfg.ty_m:+.2f} ub={cfg.u_bias_px:+.1f} vb={cfg.v_bias_px:+.1f}"
        ),
        (20, 24),
        cv2.FONT_HERSHEY_SIMPLEX, 0.52, (255, 255, 255), 1,
    )

    cv2.putText(
        frame,
        f"video_assumed_time: {ctx.video_assumed_time}",
        (20, h - 96),
        cv2.FONT_HERSHEY_SIMPLEX, 0.52, (0, 255, 255), 2,
    )

    cv2.putText(
        frame,
        "time_model=video_end_mtime_backtrack",
        (20, h - 74),
        cv2.FONT_HERSHEY_SIMPLEX, 0.55, (0, 255, 0), 2,
    )

    cv2.putText(
        frame,
        (
            f"dt={ctx.dt_ms:+.1f}ms objs={ctx.filtered_objects}/{ctx.total_objects} "
            f"video_end(mtime)={ctx.video_end_mtime}"
        ),
        (20, h - 52),
        cv2.FONT_HERSHEY_SIMPLEX, 0.55, (0, 255, 0), 2,
    )

    cv2.putText(
        frame,
        f"radar_frame_time: {ctx.radar_frame_time}",
        (20, h - 30),
        cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 2,
    )

    cv2.putText(
        frame,
        f"frame {ctx.frame_number}/{ctx.total_frames}",
        (20, h - 8),
        cv2.FONT_HERSHEY_SIMPLEX, 0.6, (255, 255, 255), 2,
    )


def draw_mmwave_overlay(
    frame: np.ndarray,
    objects: list[MmWaveObject],
    projector: MmWaveProjector,
    ctx: MmWaveFrameContext | None = None,
) -> np.ndarray:
    filtered = filter_mmwave_objects(objects)

    if ctx is not None:
        ctx.total_objects = len(objects)
        ctx.filtered_objects = len(filtered)

    _draw_camera_projection(frame, filtered, projector)
    _draw_bev(frame, filtered)

    if ctx is not None:
        _draw_hud(frame, ctx, projector)

    return frame

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone

import cv2
import numpy as np

from icvanalysis.modules.laser.coordinate import LaserFusionTransformer, ProjectionResult

_FONT = cv2.FONT_HERSHEY_SIMPLEX

COLOR_MODE = "intensity"
COLORMAP = cv2.COLORMAP_TURBO
POINT_RADIUS = 2

BEV_SIZE = 320
BEV_RANGE = 200.0


def _build_color_lut(colormap_id: int = COLORMAP) -> np.ndarray:
    gray = np.arange(256, dtype=np.uint8).reshape(1, 256)
    colored = cv2.applyColorMap(gray, colormap_id)
    return colored.reshape(256, 3)


_COLOR_LUT = _build_color_lut()


@dataclass
class LaserOverlayStats:
    input_points: int
    projected_points: int
    frame_index: int


@dataclass
class LaserFrameContext:
    frame_index: int = 0
    total_frames: int = 0
    laser_frame_id: int = -1
    target_ts: float = 0.0
    fps: float = 30.0


def _draw_points(
    frame: np.ndarray,
    proj: ProjectionResult,
    color_lut: np.ndarray = _COLOR_LUT,
) -> None:
    if len(proj.uv) == 0:
        return
    us = proj.uv[:, 0]
    vs = proj.uv[:, 1]
    h, w = frame.shape[:2]

    if COLOR_MODE == "intensity":
        cidx = np.clip(proj.intensities, 0, 255).astype(np.uint8)
    else:
        d_norm = np.clip(proj.distances / 500.0, 0, 1)
        cidx = (255 * (1.0 - d_norm)).astype(np.uint8)

    colors = color_lut[cidx]

    r = POINT_RADIUS
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dx * dx + dy * dy > r * r + 1:
                continue
            yy = np.clip(vs + dy, 0, h - 1)
            xx = np.clip(us + dx, 0, w - 1)
            frame[yy, xx] = colors


def _render_bev(
    xyz: np.ndarray,
    intensities: np.ndarray,
    R: np.ndarray,
    color_lut: np.ndarray = _COLOR_LUT,
) -> np.ndarray:
    bev = np.zeros((BEV_SIZE, BEV_SIZE, 3), dtype=np.uint8)
    xyz_rot = (R @ xyz.T).T

    scale = BEV_SIZE / (2.0 * BEV_RANGE)
    px = (BEV_SIZE // 2 - xyz_rot[:, 1] * scale).astype(np.int32)
    py = (BEV_SIZE - 1 - (xyz_rot[:, 0] * scale + BEV_SIZE // 2)).astype(np.int32)

    mask = (px >= 0) & (px < BEV_SIZE) & (py >= 0) & (py < BEV_SIZE)
    px, py = px[mask], py[mask]
    cidx = np.clip(intensities[mask], 0, 255).astype(np.uint8)
    colors = color_lut[cidx]
    bev[py, px] = colors

    cx, cy = BEV_SIZE // 2, BEV_SIZE - 1 - int(0 * scale + BEV_SIZE // 2)
    cy = np.clip(cy, 4, BEV_SIZE - 5)
    cv2.circle(bev, (cx, cy), 4, (0, 255, 255), -1)

    cv2.rectangle(bev, (0, 0), (BEV_SIZE - 1, BEV_SIZE - 1), (80, 80, 80), 1)
    cv2.putText(bev, "BEV", (5, 15), _FONT, 0.4, (200, 200, 200), 1, cv2.LINE_AA)

    return bev


def _draw_hud(
    frame: np.ndarray,
    ctx: LaserFrameContext,
    n_pts: int,
) -> None:
    h, w = frame.shape[:2]
    dt_bjs = datetime.fromtimestamp(ctx.target_ts, tz=timezone.utc) + timedelta(hours=8)
    time_str = dt_bjs.strftime('%H:%M:%S.%f')[:-3]
    progress = ctx.frame_index / max(ctx.total_frames - 1, 1)

    lines = [
        f"Frame: {ctx.frame_index}/{ctx.total_frames}  |  LiDAR: {ctx.laser_frame_id}  |  Pts: {n_pts}",
        f"Time(BJT): {time_str}  |  Progress: {progress*100:.1f}%",
    ]

    overlay = frame.copy()
    cv2.rectangle(overlay, (0, 0), (w, 70), (0, 0, 0), -1)
    cv2.addWeighted(overlay, 0.5, frame, 0.5, 0, frame)

    for i, line in enumerate(lines):
        cv2.putText(frame, line, (15, 25 + i * 25),
                    _FONT, 0.6, (0, 255, 0), 1, cv2.LINE_AA)

    bar_y = h - 8
    bar_w = int(w * progress)
    cv2.rectangle(frame, (0, bar_y), (bar_w, h), (0, 200, 0), -1)


def draw_laser_overlay(
    frame: np.ndarray,
    xyz: np.ndarray,
    intensities: np.ndarray,
    transformer: LaserFusionTransformer,
    laser_frame_index: int = -1,
    ctx: LaserFrameContext | None = None,
) -> tuple[np.ndarray, LaserOverlayStats]:
    h, w = frame.shape[:2]
    proj = transformer.project_points(xyz, intensities, (h, w))

    _draw_points(frame, proj)

    if len(xyz) > 0 and h > 75 + BEV_SIZE and w >= BEV_SIZE:
        bev = _render_bev(xyz, intensities, transformer.rotation_matrix)
        bev_y = 75
        frame[bev_y:bev_y + BEV_SIZE, 0:BEV_SIZE] = bev

    n_pts = len(proj.uv)
    if ctx is not None:
        ctx.laser_frame_id = laser_frame_index
        _draw_hud(frame, ctx, n_pts)

    stats = LaserOverlayStats(
        input_points=len(xyz),
        projected_points=n_pts,
        frame_index=laser_frame_index,
    )

    return frame, stats

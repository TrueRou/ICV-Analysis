from __future__ import annotations

from dataclasses import dataclass

import cv2
import numpy as np

from icvanalysis.modules.laser.coordinate import LaserFusionTransformer

_FONT = cv2.FONT_HERSHEY_SIMPLEX


@dataclass
class LaserOverlayStats:
    input_points: int
    projected_points: int
    frame_index: int


def draw_laser_overlay(
    frame: np.ndarray,
    xyz: np.ndarray,
    intensities: np.ndarray,
    transformer: LaserFusionTransformer,
    laser_frame_index: int = -1,
) -> tuple[np.ndarray, LaserOverlayStats]:
    h, w = frame.shape[:2]
    projected = transformer.project_points(xyz, intensities, (h, w))
    point_size = 8
    for u, v in projected:
        cv2.circle(frame, (u, v), point_size, (0, 0, 255), -1)

    stats = LaserOverlayStats(
        input_points=len(xyz),
        projected_points=len(projected),
        frame_index=laser_frame_index,
    )

    lines = [
        f"LiDAR Frame: {stats.frame_index}",
        f"Points: {stats.projected_points}/{stats.input_points}",
    ]
    y0 = 30
    for i, line in enumerate(lines):
        y = y0 + i * 30
        cv2.putText(frame, line, (20, y), _FONT, 0.7, (0, 255, 0), 2)

    return frame, stats

from __future__ import annotations

import cv2
import numpy as np

from icvanalysis.modules.laser.coordinate import LaserFusionTransformer


def draw_laser_overlay(
    frame: np.ndarray,
    xyz: np.ndarray,
    intensities: np.ndarray,
    transformer: LaserFusionTransformer,
) -> np.ndarray:
    h, w = frame.shape[:2]
    projected = transformer.project_points(xyz, intensities, (h, w))
    point_size = transformer.config.point_size
    for u, v in projected:
        cv2.circle(frame, (u, v), point_size, (0, 0, 255), -1)
    return frame

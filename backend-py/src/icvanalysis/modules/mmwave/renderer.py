from __future__ import annotations

import math

import cv2
import numpy as np

from icvanalysis.infra.models import MmWaveObject
from icvanalysis.modules.mmwave.coordinate import CoordinateTransformer

DYN_PROP_COLORS: dict[int, tuple[int, int, int]] = {
    0: (0, 255, 0),
    1: (255, 255, 0),
    2: (0, 0, 255),
    3: (255, 200, 0),
    4: (128, 128, 128),
    5: (255, 0, 255),
    6: (0, 255, 255),
    7: (100, 100, 100),
}

_DEFAULT_COLOR = (128, 128, 128)


def _simple_project(
    dist_long: float,
    dist_lat: float,
    w: int,
    h: int,
) -> tuple[float, float] | None:
    nx = dist_lat / 100.0
    ny = dist_long / 200.0
    cx = w * 0.5 + nx * w * 0.4
    cy = h * 0.8 - ny * h * 0.7
    return (max(0.0, min(cx, float(w))), max(0.0, min(cy, float(h))))


def draw_mmwave_overlay(
    frame: np.ndarray,
    objects: list[MmWaveObject],
    transformer: CoordinateTransformer,
) -> np.ndarray:
    h, w = frame.shape[:2]
    for obj in objects:
        if obj.dist_long is None or obj.dist_lat is None:
            continue

        color = DYN_PROP_COLORS.get(obj.dyn_prop, _DEFAULT_COLOR) if obj.dyn_prop is not None else _DEFAULT_COLOR
        distance = math.sqrt(obj.dist_long ** 2 + obj.dist_lat ** 2)

        pt = transformer.lidar_to_image(obj.dist_long, obj.dist_lat, image_width=w, image_height=h)
        if pt is None:
            pt = _simple_project(obj.dist_long, obj.dist_lat, w, h)
        if pt is None:
            continue

        cx, cy = int(pt[0]), int(pt[1])
        half = 20
        cv2.rectangle(frame, (cx - half, cy - half), (cx + half, cy + half), color, 2)
        cv2.circle(frame, (cx, cy), 3, color, -1)

        oid = obj.object_id if obj.object_id is not None else "?"
        label = f"ID:{oid} {distance:.1f}m"
        cv2.putText(frame, label, (cx - half, cy - half - 5), cv2.FONT_HERSHEY_SIMPLEX, 0.4, color, 1)

    return frame

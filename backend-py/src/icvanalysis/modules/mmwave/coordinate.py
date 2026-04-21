from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np


@dataclass
class CameraConfig:
    fx: float = 2041.23
    fy: float = 2038.77
    cx: float = 997.69
    cy: float = 544.68
    distortion_coeffs: list[float] = field(default_factory=lambda: [-0.529, 0.375, 0, 0, 0])
    lidar_position: tuple[float, float, float] = (0.0, 0.0, 0.585)
    camera_position: tuple[float, float, float] = (-0.015, -2.038, 1.698)

    @property
    def camera_matrix(self) -> np.ndarray:
        return np.array([
            [self.fx, 0, self.cx],
            [0, self.fy, self.cy],
            [0, 0, 1],
        ], dtype=np.float64)

    @property
    def dist_coeffs(self) -> np.ndarray:
        return np.array(self.distortion_coeffs, dtype=np.float64)


class CoordinateTransformer:
    def __init__(self, camera_config: CameraConfig | None = None):
        self.config = camera_config or CameraConfig()
        self.lidar_pos = np.array(self.config.lidar_position)
        self.camera_pos = np.array(self.config.camera_position)

    def lidar_to_image(
        self,
        dist_long: float,
        dist_lat: float,
        height: float = 0.0,
        image_width: int = 1920,
        image_height: int = 1080,
    ) -> tuple[float, float] | None:
        # coordinate system: (lateral, forward, height)
        world_point = self.lidar_pos + np.array([dist_lat, dist_long, height])
        relative = world_point - self.camera_pos
        camera_point = np.array([
            relative[0],
            -relative[2],
            relative[1],
        ])

        if camera_point[2] <= 0:
            return None

        x = camera_point[0] / camera_point[2]
        y = camera_point[1] / camera_point[2]

        r2 = x * x + y * y
        r4 = r2 * r2
        k1, k2, p1, p2, k3 = self.config.distortion_coeffs

        radial = 1 + k1 * r2 + k2 * r4 + k3 * r2 * r4
        x_d = x * radial + 2 * p1 * x * y + p2 * (r2 + 2 * x * x)
        y_d = y * radial + p1 * (r2 + 2 * y * y) + 2 * p2 * x * y

        u = self.config.fx * x_d + self.config.cx
        v = self.config.fy * y_d + self.config.cy

        margin = 500
        if -margin <= u <= image_width + margin and -margin <= v <= image_height + margin:
            return (max(0, min(u, image_width)), max(0, min(v, image_height)))
        return None

from __future__ import annotations

from dataclasses import dataclass
from math import cos, radians, sin


@dataclass
class MmWaveProjectionConfig:
    fx: float = 2041.23366196
    fy: float = 2038.76906929
    cx: float = 997.68672528
    cy: float = 544.68141109
    camera_height_m: float = 1.45
    x_sign: float = 1.0
    y_sign: float = 1.0
    yaw_deg: float = 4.0
    pitch_deg: float = -0.6
    tx_m: float = 0.0
    ty_m: float = 0.0
    u_bias_px: float = 100.0
    v_bias_px: float = 0.0


class MmWaveProjector:
    def __init__(self, config: MmWaveProjectionConfig | None = None):
        self.config = config or MmWaveProjectionConfig()
        yaw = radians(self.config.yaw_deg)
        self._cos_yaw = cos(yaw)
        self._sin_yaw = sin(yaw)
        pitch = radians(self.config.pitch_deg)
        self._cos_pitch = cos(pitch)
        self._sin_pitch = sin(pitch)

    def project(
        self,
        dist_long: float,
        dist_lat: float,
        image_width: int = 1920,
        image_height: int = 1080,
    ) -> tuple[int, int] | None:
        cfg = self.config
        xr = dist_long + cfg.tx_m
        yr = dist_lat + cfg.ty_m

        x_rot = self._cos_yaw * xr - self._sin_yaw * yr
        y_rot = self._sin_yaw * xr + self._cos_yaw * yr

        x_use = cfg.x_sign * x_rot
        y_use = cfg.y_sign * y_rot

        if x_use <= 0.5:
            return None

        denom = cfg.camera_height_m * self._sin_pitch + x_use * self._cos_pitch
        if denom <= 0.1:
            return None

        u = int(cfg.cx - (y_use * cfg.fx / denom) + cfg.u_bias_px)
        v = int(cfg.cy + ((cfg.camera_height_m * self._cos_pitch - x_use * self._sin_pitch) * cfg.fy / denom) + cfg.v_bias_px)

        if u < 0 or u >= image_width or v < 0 or v >= image_height:
            return None

        return (u, v)

from __future__ import annotations

import math
from dataclasses import dataclass

import cv2
import numpy as np
from loguru import logger

from icvanalysis.infra.models import LaserLidarFusionConfig


@dataclass
class ProjectionResult:
    uv: np.ndarray
    intensities: np.ndarray
    distances: np.ndarray


@dataclass
class FusionConfig:
    yaw_deg: float = -217.0
    pitch_deg: float = -2.1
    roll_deg: float = -1.1
    trans_x: float = 0.030
    trans_y: float = -0.880
    trans_z: float = 0.620
    camera_fx: float = 2041.23
    camera_fy: float = 2038.77
    camera_cx: float = 997.69
    camera_cy: float = 544.68
    dist_k1: float = -0.529
    dist_k2: float = 0.375
    dist_p1: float = 0.0
    dist_p2: float = 0.0
    dist_k3: float = 0.0
    point_size: int = 2
    min_intensity: int = 10
    min_distance: float = 0.0
    max_distance: float = 500.0
    filter_ground: bool = False
    ground_z_threshold: float = -2.5

    @classmethod
    def from_db(cls, row: LaserLidarFusionConfig) -> FusionConfig:
        return cls(
            yaw_deg=row.yaw_deg, pitch_deg=row.pitch_deg, roll_deg=row.roll_deg,
            trans_x=row.trans_x, trans_y=row.trans_y, trans_z=row.trans_z,
            camera_fx=row.camera_fx, camera_fy=row.camera_fy,
            camera_cx=row.camera_cx, camera_cy=row.camera_cy,
            dist_k1=row.dist_k1, dist_k2=row.dist_k2,
            dist_p1=row.dist_p1, dist_p2=row.dist_p2, dist_k3=row.dist_k3,
            point_size=row.point_size, min_intensity=row.min_intensity,
            min_distance=row.min_distance, max_distance=row.max_distance,
            filter_ground=bool(row.filter_ground), ground_z_threshold=row.ground_z_threshold,
        )


def _rotation_matrix(roll: float, pitch: float, yaw: float) -> np.ndarray:
    r, p, y = math.radians(roll), math.radians(pitch), math.radians(yaw)
    rx = np.array([[1, 0, 0], [0, math.cos(r), -math.sin(r)], [0, math.sin(r), math.cos(r)]])
    ry = np.array([[math.cos(p), 0, math.sin(p)], [0, 1, 0], [-math.sin(p), 0, math.cos(p)]])
    rz = np.array([[math.cos(y), -math.sin(y), 0], [math.sin(y), math.cos(y), 0], [0, 0, 1]])
    return rz @ ry @ rx


class LaserFusionTransformer:
    def __init__(self, config: FusionConfig | None = None):
        self.config = config or FusionConfig()
        c = self.config
        self._R = _rotation_matrix(c.roll_deg, c.pitch_deg, c.yaw_deg)
        self._K = np.array([[c.camera_fx, 0, c.camera_cx],
                            [0, c.camera_fy, c.camera_cy],
                            [0, 0, 1]], dtype=np.float32)
        self._dist = np.array([c.dist_k1, c.dist_k2, c.dist_p1, c.dist_p2, c.dist_k3], dtype=np.float32)

    @property
    def rotation_matrix(self) -> np.ndarray:
        return self._R

    def project_points(
        self,
        xyz: np.ndarray,
        intensities: np.ndarray,
        frame_shape: tuple[int, int] = (720, 1280),
    ) -> ProjectionResult:
        empty = ProjectionResult(
            uv=np.empty((0, 2), dtype=np.int32),
            intensities=np.empty(0, dtype=np.float32),
            distances=np.empty(0, dtype=np.float32),
        )
        diag = not hasattr(self, '_diag_logged')
        if diag:
            self._diag_logged = True

        if len(xyz) == 0:
            if diag:
                logger.warning("[laser diag] input xyz is empty")
            return empty

        c = self.config
        rotated = (self._R @ xyz.T).T.astype(np.float32)
        dist = np.linalg.norm(rotated, axis=1)
        mask = (dist > c.min_distance) & (dist < c.max_distance) & (intensities > c.min_intensity)
        if c.filter_ground:
            mask &= rotated[:, 2] > c.ground_z_threshold

        if diag:
            n_total = len(xyz)
            n_dist = int(((dist > c.min_distance) & (dist < c.max_distance)).sum())
            n_int = int((intensities > c.min_intensity).sum())
            n_after_mask = int(mask.sum())
            logger.info(
                "[laser diag] input={} pts, frame_shape={}, yaw={}, "
                "after dist filter={}, after intensity filter={}, after combined mask={}",
                n_total, frame_shape, c.yaw_deg, n_dist, n_int, n_after_mask,
            )

        xyz_f = rotated[mask]
        int_f = intensities[mask].astype(np.float32)
        dist_f = dist[mask]
        if len(xyz_f) == 0:
            return empty

        xyz_f[:, 0] -= c.trans_x
        xyz_f[:, 1] -= c.trans_y
        xyz_f[:, 2] -= c.trans_z

        pts_cam = np.empty_like(xyz_f)
        pts_cam[:, 0] = xyz_f[:, 0]
        pts_cam[:, 1] = -xyz_f[:, 2]
        pts_cam[:, 2] = xyz_f[:, 1]

        front_mask = pts_cam[:, 2] > 1.0
        pts_cam = pts_cam[front_mask]
        int_f = int_f[front_mask]
        dist_f = dist_f[front_mask]
        if diag:
            logger.info("[laser diag] after front filter={}", len(pts_cam))

        if len(pts_cam) == 0:
            return empty

        h, w = frame_shape
        img_pts, _ = cv2.projectPoints(
            pts_cam.astype(np.float64), np.zeros(3), np.zeros(3), self._K, self._dist)
        img_pts = img_pts.reshape(-1, 2)

        us = img_pts[:, 0].astype(np.int32)
        vs = img_pts[:, 1].astype(np.int32)
        bounds = (us >= 0) & (us < w) & (vs >= 0) & (vs < h)

        if diag:
            logger.info("[laser diag] after bounds filter={} (image {}x{})", int(bounds.sum()), w, h)

        return ProjectionResult(
            uv=np.column_stack([us[bounds], vs[bounds]]),
            intensities=int_f[bounds],
            distances=dist_f[bounds],
        )

"""
雷达可视化模块 - 在视频上绘制检测光点
"""
import os
import cv2
import numpy as np
from datetime import datetime
from typing import List, Optional, Tuple
from dataclasses import dataclass, field
from service.data_access import LidarObject


@dataclass
class CameraConfig:
    """相机配置参数"""
    # 相机内参
    fx: float = 2041.23
    fy: float = 2038.77
    cx: float = 997.69
    cy: float = 544.68

    # 畸变系数 [k1, k2, p1, p2, k3]
    distortion_coeffs: List[float] = field(default_factory=lambda: [-0.529, 0.375, 0, 0, 0])

    # 雷达在世界坐标系中的位置 (米)
    lidar_position: Tuple[float, float, float] = (0.0, 0.0, 0.585)

    # 相机在世界坐标系中的位置 (米)
    camera_position: Tuple[float, float, float] = (-0.015, -2.038, 1.698)

    # 雷达相对于相机的偏航角（度），用于修正安装朝向偏差
    lidar_heading_offset_deg: float = 0.0

    # 相机俯仰角（度），绕相机x轴旋转，向下倾斜为负值
    camera_pitch_deg: float = -3.0

    @classmethod
    def from_json(cls, json_path: str) -> "CameraConfig":
        """从JSON文件加载配置"""
        import json
        with open(json_path, 'r', encoding='utf-8') as f:
            data = json.load(f)

        intrinsics = data.get('camera_intrinsics', {})
        return cls(
            fx=intrinsics.get('fx', 2041.23),
            fy=intrinsics.get('fy', 2038.77),
            cx=intrinsics.get('cx', 997.69),
            cy=intrinsics.get('cy', 544.68),
            distortion_coeffs=data.get('distortion_coefficients', [-0.529, 0.375, 0, 0, 0]),
            camera_position=tuple(data.get('camera_position', [-0.015, -2.038, 1.698])),
            lidar_position=tuple(data.get('lidar_position', [0.0, 0.0, 0.585])),
            lidar_heading_offset_deg=data.get('lidar_heading_offset_deg', 0.0),
            camera_pitch_deg=data.get('camera_pitch_deg', 0.0)
        )

    @property
    def camera_matrix(self) -> np.ndarray:
        """相机内参矩阵（float32，与 OpenCV 兼容）"""
        return np.array([
            [self.fx, 0, self.cx],
            [0, self.fy, self.cy],
            [0, 0, 1]
        ], dtype=np.float32)

    @property
    def dist_coeffs(self) -> np.ndarray:
        """畸变系数（float32，与 OpenCV 兼容）"""
        return np.array(self.distortion_coeffs, dtype=np.float32)


class CoordinateTransformer:
    """
    坐标转换器
    将雷达坐标系下的目标位置转换到相机图像坐标系
    坐标系定义：
    - 雷达坐标系: x=纵向(前方为正), y=横向(左侧为正), z=高度(向上为正)
    - 相机坐标系: x=右, y=下, z=前(光轴方向)
    - 图像坐标系: 原点在左上角, x=右, y=下
    """

    def __init__(self, camera_config: Optional[CameraConfig] = None):
        if camera_config is None:
            config_path = os.path.join(
                os.path.dirname(os.path.dirname(os.path.dirname(__file__))),
                'config', 'camera_config.json'
            )
            if os.path.exists(config_path):
                self.config = CameraConfig.from_json(config_path)
            else:
                self.config = CameraConfig()
        else:
            self.config = camera_config

        self.lidar_pos = np.array(self.config.lidar_position)
        self.camera_pos = np.array(self.config.camera_position)

    def lidar_to_world(
        self,
        dist_long: float,
        dist_lat: float,
        height: float = 0.0
    ) -> np.ndarray:
        """雷达坐标系 -> 世界坐标系 """
        world_point = np.array([
            self.lidar_pos[0] + dist_long,
            self.lidar_pos[1] + dist_lat,
            height
        ])
        return world_point

    def world_to_camera(self, world_point: np.ndarray) -> np.ndarray:
        """世界坐标系 -> 相机坐标系（坐标轴旋转 + 偏航角修正 + 俯仰角修正）"""
        relative = world_point - self.camera_pos

        # 偏航角旋转（在水平面内，绕垂直轴）
        yaw = np.radians(self.config.lidar_heading_offset_deg)
        cos_y, sin_y = np.cos(yaw), np.sin(yaw)

        # 在雷达水平面内旋转 relative[0](前) 和 relative[1](左)
        rx = relative[0] * cos_y - relative[1] * sin_y
        ry = relative[0] * sin_y + relative[1] * cos_y

        # 坐标轴变换：世界 -> 相机
        # 世界: x=前, y=左, z=上
        # 相机: x=右, y=下, z=前
        camera_point = np.array([
            -ry,           # x = -左 = 右
            relative[2],   # y = 上（高度方向，相机y向下为正，此处暂不取反以保持与历史行为一致）
            rx             # z = 前（偏航旋转后的前方向，光轴）
        ], dtype=np.float32)

        # 俯仰角旋转（绕相机x轴，向下倾斜为负角度）
        pitch = np.radians(self.config.camera_pitch_deg)
        cos_p, sin_p = np.cos(pitch), np.sin(pitch)
        y_p = camera_point[1] * cos_p - camera_point[2] * sin_p
        z_p = camera_point[1] * sin_p + camera_point[2] * cos_p

        return np.array([
            camera_point[0],
            y_p,
            z_p
        ], dtype=np.float32)

    def camera_to_image(
        self,
        camera_point: np.ndarray,
        image_width: int = 1920,
        image_height: int = 1080
    ) -> Optional[Tuple[float, float]]:
        """相机坐标系 -> 图像坐标系（使用 OpenCV projectPoints）"""
        # 只显示相机前方至少1米的点
        if camera_point[2] <= 1.0:
            return None

        # 使用 OpenCV projectPoints 进行投影和畸变校正
        # objectPoints 已在相机坐标系中，rvec/tvec 设为 0
        object_points = np.array([[camera_point]], dtype=np.float32)
        image_points, _ = cv2.projectPoints(
            object_points,
            np.zeros(3, dtype=np.float32),
            np.zeros(3, dtype=np.float32),
            self.config.camera_matrix,
            self.config.dist_coeffs
        )

        u, v = image_points[0][0]

        # 检查是否在图像范围内
        if 0 <= u <= image_width and 0 <= v <= image_height:
            return (float(u), float(v))

        return None

    def lidar_to_image(
        self,
        dist_long: float,
        dist_lat: float,
        height: float = 0.0,
        image_width: int = 1920,
        image_height: int = 1080
    ) -> Optional[Tuple[float, float]]:
        """雷达坐标 -> 图像坐标（完整四步转换）"""
        world_point = self.lidar_to_world(dist_long, dist_lat, height)
        camera_point = self.world_to_camera(world_point)
        return self.camera_to_image(camera_point, image_width, image_height)


@dataclass
class LidarOverlayConfig:
    """雷达叠加显示配置"""
    # 默认目标相对于地面的绝对高度（米）
    # 毫米波雷达通常检测车辆前保险杠/中心，高度约 0.3~0.5m
    default_object_height: float = 0.5


class LidarOverlayRenderer:
    """
    雷达叠加渲染器
    """

    def __init__(self, config: Optional[LidarOverlayConfig] = None):
        self.config = config or LidarOverlayConfig()
        self.coord_transformer = CoordinateTransformer()
        self._current_objects: List[LidarObject] = []
        self._current_time: Optional[datetime] = None

    def set_current_objects(self, objects: List[LidarObject], current_time: Optional[datetime] = None):
        """设置当前要渲染的对象"""
        self._current_objects = objects
        self._current_time = current_time

    def render(
        self,
        frame: np.ndarray,
        objects: List[LidarObject],
        current_time: Optional[datetime] = None
    ) -> np.ndarray:
        """在视频帧上渲染雷达检测光点  """
        result = frame.copy()
        h, w = result.shape[:2]
        result = self._draw_objects_on_frame(result, objects, w, h)
        return result

    def _draw_objects_on_frame(
        self,
        frame: np.ndarray,
        objects: List[LidarObject],
        image_width: int,
        image_height: int
    ) -> np.ndarray:
        """在视频帧上绘制目标光点"""
        for obj in objects:
            color = (0, 255, 0)  # 固定绿色光点

            # 四步坐标转换：雷达 -> 世界 -> 相机 -> 图像
            center_point = self.coord_transformer.lidar_to_image(
                dist_long=obj.dist_long,
                dist_lat=obj.dist_lat,
                height=self.config.default_object_height,
                image_width=image_width,
                image_height=image_height
            )

            # 如果投影失败（目标在后方或超出视野），跳过不显示
            if center_point is None:
                continue

            cx, cy = int(center_point[0]), int(center_point[1])

            # 绘制检测光点（实心圆 + 外圈）
            cv2.circle(frame, (cx, cy), 5, color, -1)
            cv2.circle(frame, (cx, cy), 8, color, 2)

            # 绘制标签（ID和距离）
            distance = np.sqrt(obj.dist_long**2 + obj.dist_lat**2)
            label = f"ID:{obj.object_id} {distance:.1f}m"
            cv2.putText(
                frame, label, (cx + 10, cy - 10),
                cv2.FONT_HERSHEY_SIMPLEX, 0.5, color, 2
            )

        return frame



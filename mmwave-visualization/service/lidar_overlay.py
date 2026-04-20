# -*- coding: utf-8 -*-
"""
雷达可视化模块 - 在视频上绘制检测效果
"""
import os
import cv2
import numpy as np
from datetime import datetime, timedelta
from typing import List, Optional, Tuple, Dict
from dataclasses import dataclass, field
from config.config import LidarConfig
from service.data_access import LidarObject


@dataclass
class CameraConfig:
    """
    相机配置参数
    
    根据README.md中的相机标定参数
    """
    # 相机内参
    fx: float = 2041.23  # 焦距x (像素)
    fy: float = 2038.77  # 焦距y (像素)
    cx: float = 997.69   # 主点x (像素)
    cy: float = 544.68   # 主点y (像素)
    
    # 畸变系数 [k1, k2, p1, p2, k3]
    distortion_coeffs: List[float] = field(default_factory=lambda: [-0.529, 0.375, 0, 0, 0])
    
    # 雷达在世界坐标系中的位置 (米)
    # 实际毫米波雷达坐标（0，0，58.5）单位cm
    lidar_position: Tuple[float, float, float] = (0.0, 0.0, 0.585)
    
    # 相机在世界坐标系中的位置 (米)
    # 实际摄像头坐标（-1.5，-203.8，169.8）单位cm
    camera_position: Tuple[float, float, float] = (-0.015, -2.038, 1.698)
    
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
            lidar_position=tuple(data.get('lidar_position', [0.0, 0.0, 0.585]))
        )
    
    @property
    def camera_matrix(self) -> np.ndarray:
        """相机内参矩阵"""
        return np.array([
            [self.fx, 0, self.cx],
            [0, self.fy, self.cy],
            [0, 0, 1]
        ], dtype=np.float64)
    
    @property
    def dist_coeffs(self) -> np.ndarray:
        """畸变系数"""
        return np.array(self.distortion_coeffs, dtype=np.float64)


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
            # 尝试从config/camera_config.json加载
            config_path = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(__file__))), 'config', 'camera_config.json')
            if os.path.exists(config_path):
                self.config = CameraConfig.from_json(config_path)
            else:
                self.config = CameraConfig()
        else:
            self.config = camera_config
        
        # 计算相机相对于雷达的位置偏移
        self.lidar_pos = np.array(self.config.lidar_position)
        self.camera_pos = np.array(self.config.camera_position)
        self.offset = self.camera_pos - self.lidar_pos
    
    def lidar_to_world(
        self, 
        dist_long: float, 
        dist_lat: float, 
        height: float = 0.0
    ) -> np.ndarray:
        """
        雷达坐标系转世界坐标系
        
        Args:
            dist_long: 纵向距离 (米)，前方为正
            dist_lat: 横向距离 (米)，右侧为正（与雷达数据一致）
            height: 高度 (米)，默认为0
        
        Returns:
            世界坐标系中的位置 [x, y, z]
        """
        # 雷达坐标系下的目标位置 [前, 右, 上]
        lidar_point = np.array([dist_long, dist_lat, height])
        # 加上雷达在世界坐标系中的位置
        world_point = self.lidar_pos + lidar_point
        return world_point
    
    def world_to_camera(self, world_point: np.ndarray) -> np.ndarray:
        """
        世界坐标系转相机坐标系
        
        Args:
            world_point: 世界坐标系中的位置 [x, y, z]
        
        Returns:
            相机坐标系中的位置 [x, y, z]
        """
        # 相机坐标系相对于世界坐标系的偏移
        # 注意：需要考虑坐标轴变换
        # 假设：世界坐标系 x=前, y=右, z=上（与雷达坐标系一致）
        #       相机坐标系 x=右, y=下, z=前
        
        # 相对于相机的位置
        relative = world_point - self.camera_pos
        
        # 坐标轴变换：世界 -> 相机
        # 世界x(前) -> 相机z(前)
        # 世界y(右) -> 相机x(右)
        # 世界z(上) -> 相机-y(下)
        camera_point = np.array([
            relative[1],   # x = y_world (右为正)
            -relative[2],  # y = -z_world (下为正)
            relative[0]    # z = x_world (前为正)
        ])
        
        return camera_point
    
    def camera_to_image(
        self, 
        camera_point: np.ndarray,
        image_width: int = 1920,
        image_height: int = 1080
    ) -> Optional[Tuple[float, float]]:
        """
        相机坐标系转图像坐标系（考虑畸变）
        
        Args:
            camera_point: 相机坐标系中的位置 [x, y, z]
            image_width: 图像宽度
            image_height: 图像高度
        
        Returns:
            图像坐标 或 None（如果在相机后方或超出图像范围）
        """
        if camera_point[2] <= 0:
            # 目标在相机后方
            return None
        
        # 投影到归一化图像平面
        x = camera_point[0] / camera_point[2]
        y = camera_point[1] / camera_point[2]
        
        # 应用畸变
        r2 = x * x + y * y
        r4 = r2 * r2
        
        k1, k2, p1, p2, k3 = self.config.distortion_coeffs
        
        # 径向畸变
        radial_distortion = 1 + k1 * r2 + k2 * r4 + k3 * r2 * r4
        
        # 切向畸变
        x_distorted = x * radial_distortion + 2 * p1 * x * y + p2 * (r2 + 2 * x * x)
        y_distorted = y * radial_distortion + p1 * (r2 + 2 * y * y) + 2 * p2 * x * y
        
        # 转换到像素坐标
        u = self.config.fx * x_distorted + self.config.cx
        v = self.config.fy * y_distorted + self.config.cy
        
        # 检查是否在图像范围内
        if 0 <= u <= image_width and 0 <= v <= image_height:
            return (u, v)
        
        return None
    
    def lidar_to_image(
        self,
        dist_long: float,
        dist_lat: float,
        height: float = 0.0,
        image_width: int = 1920,
        image_height: int = 1080
    ) -> Optional[Tuple[float, float]]:
        """
        直接将雷达坐标转换到图像坐标
        
        Args:
            dist_long: 纵向距离 (米)
            dist_lat: 横向距离 (米)
            height: 高度 (米)
            image_width: 图像宽度
            image_height: 图像高度
        
        Returns:
            图像坐标 或 None
        """
        # 雷达 -> 世界
        world_point = self.lidar_to_world(dist_long, dist_lat, height)
        
        # 世界 -> 相机
        camera_point = self.world_to_camera(world_point)
        
        # 相机 -> 图像
        return self.camera_to_image(camera_point, image_width, image_height)
    
    def project_bbox_to_image(
        self,
        dist_long: float,
        dist_lat: float,
        obj_length: float,
        obj_width: float,
        orientation_angle: float,
        height: float = 0.0,
        image_width: int = 1920,
        image_height: int = 1080
    ) -> Optional[List[Tuple[float, float]]]:
        """
        将目标边界框投影到图像
        
        Args:
            dist_long: 目标中心纵向距离
            dist_lat: 目标中心横向距离
            obj_length: 目标长度 (米)
            obj_width: 目标宽度 (米)
            orientation_angle: 方向角 (度)
            height: 目标高度 (米)
            image_width: 图像宽度
            image_height: 图像高度
        
        Returns:
            四个角点的图像坐标列表，或None
        """
        # 计算目标四个角点在雷达坐标系中的位置
        angle_rad = np.radians(orientation_angle)
        half_l = obj_length / 2
        half_w = obj_width / 2
        
        # 目标局部坐标系的四个角点
        corners_local = np.array([
            [half_l, half_w],   # 右前
            [half_l, -half_w],  # 左前
            [-half_l, -half_w], # 左后
            [-half_l, half_w]   # 右后
        ])
        
        # 旋转矩阵
        cos_a, sin_a = np.cos(angle_rad), np.sin(angle_rad)
        rotation = np.array([
            [cos_a, -sin_a],
            [sin_a, cos_a]
        ])
        
        # 旋转后的角点
        corners_rotated = corners_local @ rotation.T
        
        # 加上目标中心位置
        corners_lidar = corners_rotated + np.array([dist_long, dist_lat])
        
        # 投影每个角点到图像
        image_corners = []
        center_projected = None
        
        for corner in corners_lidar:
            img_point = self.lidar_to_image(
                corner[0], corner[1], height,
                image_width, image_height
            )
            if img_point:
                image_corners.append(img_point)
            
        # 如果没有角点投影成功，尝试投影中心点
        if not image_corners:
            center = self.lidar_to_image(
                dist_long, dist_lat, height,
                image_width, image_height
            )
            if center:
                center_projected = center
        
        
        if image_corners:
            return image_corners
        elif center_projected:
            return [center_projected]
        return None


@dataclass
class LidarOverlayConfig:
    """雷达叠加显示配置"""
    # 叠加画布大小
    overlay_width: int = 400
    overlay_height: int = 300
    
    # 雷达视野范围 (米)
    range_long: float = 100.0  # 纵向距离范围
    range_lat: float = 40.0    # 横向距离范围
    
    # 显示位置
    position: str = "bottom-left"  # bottom-left, bottom-right, top-left, top-right
    
    # 是否显示轨迹
    show_trails: bool = True
    trail_length: int = 10  # 轨迹长度（帧数）
    
    # 是否显示速度矢量
    show_velocity: bool = True
    
    # 是否显示目标框
    show_bbox: bool = True
    
    # 是否显示标签
    show_labels: bool = True
    
    # 轨迹插值配置
    enable_interpolation: bool = True  # 启用轨迹插值
    interpolation_window_ms: int = 100  # 插值时间窗口（毫秒）
    
    # 是否在视频帧上直接绘制目标框（使用相机参数）
    draw_bbox_on_frame: bool = True
    
    # 默认目标高度（米）
    default_object_height: float = 0.5
    
    # 默认目标尺寸（当数据库中无尺寸信息时使用，单位：米）
    default_object_length: float = 4.5  # 默认车长
    default_object_width: float = 1.8   # 默认车宽
    
    # 简化框配置（像素）
    simple_bbox_min_size: int = 20      # 最小框大小
    simple_bbox_max_size: int = 100     # 最大框大小
    simple_bbox_base_distance: float = 10.0  # 基准距离（米）


class ObjectTrajectoryTracker:
    """
    Object轨迹追踪器
    
    根据数据库中同一object_id的多个时间戳数据，
    通过插值计算任意时间点的目标位置和状态
    """
    
    def __init__(self, trajectory: List[LidarObject]):
        """
        初始化轨迹追踪器
        
        Args:
            trajectory: 按时间排序的同一Object的雷达数据列表
        """
        self.trajectory = sorted(trajectory, key=lambda x: x.timestamp)
        self.object_id = trajectory[0].object_id if trajectory else None
        
        # 提取时间戳列表（转换为毫秒时间戳）
        self.timestamps = []
        for obj in self.trajectory:
            if obj.timestamp:
                ts_ms = obj.timestamp.timestamp() * 1000
                self.timestamps.append(ts_ms)
    
    def get_state_at_time(self, target_time: datetime) -> Optional[LidarObject]:
        """
        获取指定时间点的Object状态（通过线性插值）
        
        Args:
            target_time: 目标时间点
        
        Returns:
            插值后的LidarObject，如果超出轨迹范围返回None
        """
        if not self.trajectory or not target_time:
            return None
        
        target_ms = target_time.timestamp() * 1000
        
        # 检查是否在轨迹范围内
        if target_ms < self.timestamps[0] or target_ms > self.timestamps[-1]:
            return None
        
        # 找到相邻的两个数据点
        for i in range(len(self.timestamps) - 1):
            t1, t2 = self.timestamps[i], self.timestamps[i + 1]
            if t1 <= target_ms <= t2:
                # 计算插值比例
                if t2 == t1:
                    ratio = 0
                else:
                    ratio = (target_ms - t1) / (t2 - t1)
                
                # 线性插值计算位置和速度
                obj1, obj2 = self.trajectory[i], self.trajectory[i + 1]
                
                return self._interpolate_objects(obj1, obj2, ratio, target_time)
        
        return None
    
    def _interpolate_objects(
        self, 
        obj1: LidarObject, 
        obj2: LidarObject, 
        ratio: float,
        target_time: datetime
    ) -> LidarObject:
        """
        在两个Object状态之间进行线性插值
        
        Args:
            obj1: 起始状态
            obj2: 结束状态
            ratio: 插值比例 (0-1)
            target_time: 目标时间戳
        
        Returns:
            插值后的Object
        """
        def lerp(a, b, t):
            """线性插值"""
            if a is None or b is None:
                return a if a is not None else b
            return a + (b - a) * t
        
        # 创建新的Object（插值结果）
        return LidarObject(
            id=obj1.id,
            scan_id=obj1.scan_id,
            timestamp=target_time,
            created_at=obj1.created_at,
            
            meas_counter=obj1.meas_counter,
            nof_objects=obj1.nof_objects,
            interface_version=obj1.interface_version,
            
            object_id=obj1.object_id,
            
            # 位置插值
            dist_long=lerp(obj1.dist_long, obj2.dist_long, ratio),
            dist_lat=lerp(obj1.dist_lat, obj2.dist_lat, ratio),
            
            # 速度插值
            vrel_long=lerp(obj1.vrel_long, obj2.vrel_long, ratio),
            vrel_lat=lerp(obj1.vrel_lat, obj2.vrel_lat, ratio),
            
            # RCS插值
            rcs=lerp(obj1.rcs, obj2.rcs, ratio),
            
            # 动态属性取最近值
            dyn_prop=obj1.dyn_prop if ratio < 0.5 else obj2.dyn_prop,
            
            # RMS值取最近值
            dist_long_rms=obj1.dist_long_rms if ratio < 0.5 else obj2.dist_long_rms,
            dist_lat_rms=obj1.dist_lat_rms if ratio < 0.5 else obj2.dist_lat_rms,
            vrel_long_rms=obj1.vrel_long_rms if ratio < 0.5 else obj2.vrel_long_rms,
            vrel_lat_rms=obj1.vrel_lat_rms if ratio < 0.5 else obj2.vrel_lat_rms,
            arel_long_rms=obj1.arel_long_rms if ratio < 0.5 else obj2.arel_long_rms,
            arel_lat_rms=obj1.arel_lat_rms if ratio < 0.5 else obj2.arel_lat_rms,
            orientation_rms=obj1.orientation_rms if ratio < 0.5 else obj2.orientation_rms,
            
            # 存在概率和测量状态取最近值
            prob_of_exist=obj1.prob_of_exist if ratio < 0.5 else obj2.prob_of_exist,
            meas_state=obj1.meas_state if ratio < 0.5 else obj2.meas_state,
            
            # 加速度插值
            arel_long=lerp(obj1.arel_long, obj2.arel_long, ratio),
            arel_lat=lerp(obj1.arel_lat, obj2.arel_lat, ratio),
            
            # 方向角插值（处理角度环绕）
            orientation_angle=self._lerp_angle(
                obj1.orientation_angle, obj2.orientation_angle, ratio
            ),
            
            # 尺寸插值
            object_length=lerp(obj1.object_length, obj2.object_length, ratio),
            object_width=lerp(obj1.object_width, obj2.object_width, ratio),
            
            # 分类取最近值
            object_class=obj1.object_class if ratio < 0.5 else obj2.object_class,
            
            # 碰撞预警取最近值
            collision_warning=obj1.collision_warning if ratio < 0.5 else obj2.collision_warning,
        )
    
    def _lerp_angle(self, a1: float, a2: float, t: float) -> float:
        """
        角度线性插值（处理-180到180的环绕）
        
        Args:
            a1: 起始角度
            a2: 结束角度
            t: 插值比例
        
        Returns:
            插值后的角度
        """
        if a1 is None or a2 is None:
            return a1 if a1 is not None else a2
        
        # 处理角度差
        diff = a2 - a1
        while diff > 180:
            diff -= 360
        while diff < -180:
            diff += 360
        
        result = a1 + diff * t
        # 归一化到-180到180
        while result > 180:
            result -= 360
        while result < -180:
            result += 360
        
        return result
    
    def get_trajectory_points(self) -> List[Tuple[float, float]]:
        """
        获取轨迹的所有位置点
        
        Returns:
            List[(dist_long, dist_lat)]
        """
        return [(obj.dist_long, obj.dist_lat) for obj in self.trajectory]


class LidarOverlayRenderer:
    """
    雷达叠加渲染器
    
    在视频帧上绘制雷达检测效果
    """
    
    def __init__(self, config: Optional[LidarOverlayConfig] = None):
        self.config = config or LidarOverlayConfig()
        self.lidar_config = LidarConfig()
        
        # 坐标转换器（雷达坐标 -> 图像坐标）
        self.coord_transformer = CoordinateTransformer()
        
        # 目标轨迹历史（用于显示轨迹线）
        self._trail_history: dict = {}  # object_id -> List[(x, y)]
        
        # Object轨迹追踪器
        self._trajectory_trackers: Dict[int, ObjectTrajectoryTracker] = {}
        
        # 当前渲染对象
        self._current_objects: List[LidarObject] = []
        self._current_time: Optional[datetime] = None
    
    def set_current_objects(self, objects: List[LidarObject], current_time: Optional[datetime] = None):
        """
        设置当前要渲染的对象
        
        Args:
            objects: 当前对象列表
            current_time: 当前时间
        """
        self._current_objects = objects
        self._current_time = current_time
    
    def set_trajectories(self, trajectories: Dict[int, List[LidarObject]]):
        """
        设置所有Object的轨迹数据
        
        Args:
            trajectories: Dict[object_id, List[LidarObject]]
        """
        self._trajectory_trackers = {}
        for obj_id, trajectory in trajectories.items():
            if trajectory:
                self._trajectory_trackers[obj_id] = ObjectTrajectoryTracker(trajectory)
    
    def get_objects_at_time(self, target_time: datetime) -> List[LidarObject]:
        """
        获取指定时间点的所有Object状态（通过轨迹插值）
        
        Args:
            target_time: 目标时间点
        
        Returns:
            插值后的Object列表
        """
        result = []
        for tracker in self._trajectory_trackers.values():
            obj = tracker.get_state_at_time(target_time)
            if obj:
                result.append(obj)
        return result
    
    def render(
        self, 
        frame: np.ndarray, 
        objects: List[LidarObject],
        current_time: Optional[datetime] = None
    ) -> np.ndarray:
        """
        在视频帧上渲染雷达检测效果
        
        Args:
            frame: 原始视频帧
            objects: 当前帧的雷达目标列表
            current_time: 当前时间点（用于轨迹插值）
        
        Returns:
            渲染后的视频帧
        """
        result = frame.copy()
        h, w = result.shape[:2]
        
        # 如果提供了时间且启用了插值，使用插值后的状态
        if current_time and self.config.enable_interpolation and self._trajectory_trackers:
            interpolated_objects = self.get_objects_at_time(current_time)
            if interpolated_objects:
                objects = interpolated_objects
        
        # 在视频帧上直接绘制目标框（使用相机参数）
        if self.config.draw_bbox_on_frame:
            result = self._draw_objects_on_frame(result, objects, w, h)
        
        
        # 绘制雷达俯视图叠加层
        overlay = self._create_lidar_overlay(objects)
        
        # 将叠加层合并到视频帧
        result = self._blend_overlay(result, overlay)
        
        return result
    
    def _draw_objects_on_frame(
        self, 
        frame: np.ndarray,
        objects: List[LidarObject],
        image_width: int,
        image_height: int
    ) -> np.ndarray:
        """
        在视频帧上直接绘制目标检测框
        
        使用相机参数将雷达坐标转换到图像坐标，
        在准确位置绘制目标边界框。
        
        Args:
            frame: 视频帧
            objects: 雷达目标列表
            image_width: 图像宽度
            image_height: 图像高度
        
        Returns:
            绘制后的视频帧
        """
        import logging
        logger = logging.getLogger(__name__)
        
        logger.info(f"Processing {len(objects)} objects for overlay")
        
        for obj in objects:
            # 获取目标中心在图像中的位置
            center_point = self.coord_transformer.lidar_to_image(
                dist_long=obj.dist_long,
                dist_lat=obj.dist_lat,
                height=self.config.default_object_height,
                image_width=image_width,
                image_height=image_height
            )
            
            if center_point is None:
                logger.warning(f"Object {obj.object_id}: center projection failed (dist_long={obj.dist_long}, dist_lat={obj.dist_lat})")
                continue
            
            logger.debug(f"Object {obj.object_id}: center at {center_point}, dist=({obj.dist_long}, {obj.dist_lat})")
            
            # 获取目标颜色
            color = self._get_object_color(obj)
            
            # 计算目标框的缩放（基于距离）
            distance = np.sqrt(obj.dist_long**2 + obj.dist_lat**2)
            scale = max(0.5, min(2.0, 50.0 / max(distance, 1.0)))
            
            # 绘制目标边界框
            # 检查是否有有效的尺寸信息（处理None和0的情况）
            has_valid_size = (
                obj.object_length is not None and 
                obj.object_width is not None and
                obj.object_length > 0 and 
                obj.object_width > 0
            )
            
            if has_valid_size:
                corners = self.coord_transformer.project_bbox_to_image(
                    dist_long=obj.dist_long,
                    dist_lat=obj.dist_lat,
                    obj_length=obj.object_length,
                    obj_width=obj.object_width,
                    orientation_angle=obj.orientation_angle,
                    height=self.config.default_object_height,
                    image_width=image_width,
                    image_height=image_height
                )
                
                if corners and len(corners) >= 3:
                    # 绘制多边形边界框
                    pts = np.array(corners, dtype=np.int32)
                    cv2.polylines(frame, [pts], True, color, 2)
                elif corners and len(corners) == 1:
                    # 只有一个点，绘制点
                    cx, cy = int(corners[0][0]), int(corners[0][1])
                    cv2.circle(frame, (cx, cy), 5, color, -1)
                else:
                    # 如果边界框投影失败，使用中心点绘制简化框
                    self._draw_simple_bbox(frame, center_point, obj, color, scale)
            else:
                # 没有尺寸信息，绘制简化框（使用默认尺寸）
                self._draw_simple_bbox(frame, center_point, obj, color, scale, use_default_size=True)
            
            # 绘制目标中心点
            cx, cy = int(center_point[0]), int(center_point[1])
            cv2.circle(frame, (cx, cy), 4, color, -1)
            cv2.circle(frame, (cx, cy), 6, (255, 255, 255), 1)
            
            # 绘制速度矢量
            if self.config.show_velocity:
                vel_scale = 10 * scale
                vx = int(obj.vrel_long * vel_scale)
                vy = int(-obj.vrel_lat * vel_scale)  # 图像y轴向下
                cv2.arrowedLine(
                    frame, (cx, cy), (cx + vx, cy + vy),
                    (0, 255, 255), 2, tipLength=0.3
                )
            
            # 绘制标签
            if self.config.show_labels:
                label = f"ID:{obj.object_id}"
                if obj.object_class:
                    class_name = self.lidar_config.OBJECT_CLASS_VALUES.get(
                        int(obj.object_class), "?"
                    )
                    label += f" {class_name}"
                
                # 添加距离信息
                label += f" {distance:.1f}m"
                
                cv2.putText(
                    frame, label, (cx + 8, cy - 8),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.5, (255, 255, 255), 1
                )
        
        return frame
    
    def _draw_simple_bbox(
        self,
        frame: np.ndarray,
        center: Tuple[float, float],
        obj: LidarObject,
        color: Tuple[int, int, int],
        scale: float,
        use_default_size: bool = False
    ):
        """
        绘制简化边界框（当无法投影完整边界框时使用）
        
        Args:
            frame: 视频帧
            center: 中心点图像坐标
            obj: 目标对象
            color: 颜色
            scale: 缩放比例
            use_default_size: 是否使用默认尺寸（无尺寸信息时使用）
        """
        cx, cy = int(center[0]), int(center[1])
        
        if use_default_size:
            # 使用默认尺寸投影边界框
            corners = self.coord_transformer.project_bbox_to_image(
                dist_long=obj.dist_long,
                dist_lat=obj.dist_lat,
                obj_length=self.config.default_object_length,
                obj_width=self.config.default_object_width,
                orientation_angle=obj.orientation_angle if obj.orientation_angle is not None else 0.0,
                height=self.config.default_object_height,
                image_width=frame.shape[1],
                image_height=frame.shape[0]
            )
            
            if corners and len(corners) >= 3:
                # 使用投影后的多边形边界框
                pts = np.array(corners, dtype=np.int32)
                cv2.polylines(frame, [pts], True, color, 2)
                return
            # 只有中心点可投影时，继续使用简化框绘制默认尺寸检测框
        
        # 根据距离估算框大小（像素级简化框）
        distance = np.sqrt(obj.dist_long**2 + obj.dist_lat**2)
        box_size = int(
            max(
                self.config.simple_bbox_min_size * 2,  # 增大最小尺寸
                self.config.simple_bbox_max_size / max(distance / self.config.simple_bbox_base_distance, 1.0)
            ) * scale
        )
        
        # 限制最大尺寸
        box_size = min(box_size, self.config.simple_bbox_max_size * 2)  # 增大最大尺寸
        
        half_size = box_size // 2
        x1, y1 = cx - half_size, cy - half_size
        x2, y2 = cx + half_size, cy + half_size
        
        # 绘制矩形框
        cv2.rectangle(frame, (x1, y1), (x2, y2), color, 2)
        
        # 绘制对角线（表示这是简化框）
        cv2.line(frame, (x1, y1), (x2, y2), color, 1)
        cv2.line(frame, (x1, y2), (x2, y1), color, 1)
    
    def _get_object_color(self, obj: LidarObject) -> Tuple[int, int, int]:
        """
        根据目标属性获取颜色
        
        Args:
            obj: 目标对象
        
        Returns:
            BGR颜色元组
        """
        if obj.dyn_prop in self.lidar_config.DYN_PROP_VALUES:
            return self.lidar_config.DYN_PROP_VALUES[obj.dyn_prop][1]
        return (128, 128, 128)
    
    def _create_lidar_overlay(self, objects: List[LidarObject]) -> np.ndarray:
        """
        创建雷达俯视图叠加层
        
        Args:
            objects: 雷达目标列表
        
        Returns:
            雷达俯视图图像
        """
        width = self.config.overlay_width
        height = self.config.overlay_height
        
        # 创建透明叠加层
        overlay = np.zeros((height, width, 4), dtype=np.uint8)
        
        # 绘制背景
        cv2.rectangle(overlay, (0, 0), (width, height), (20, 20, 30, 200), -1)
        
        # 绘制网格
        self._draw_grid(overlay)
        
        # 绘制雷达位置（中心底部）
        lidar_pos = (width // 2, height - 20)
        cv2.circle(overlay, lidar_pos, 5, (0, 255, 0, 255), -1)
        cv2.putText(overlay, "RADAR", (lidar_pos[0] - 20, lidar_pos[1] + 20),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.4, (0, 255, 0, 255), 1)
        
        # 更新轨迹历史
        self._update_trails(objects)
        
        # 绘制目标
        for obj in objects:
            self._draw_object(overlay, obj, lidar_pos)
        
        # 绘制统计信息
        self._draw_stats(overlay, objects)
        
        return overlay
    
    def _draw_grid(self, overlay: np.ndarray):
        """绘制距离网格"""
        height, width = overlay.shape[:2]
        range_long = self.config.range_long
        range_lat = self.config.range_lat
        
        # 绘制距离环
        distances = [10, 20, 50, 100]
        for dist in distances:
            if dist > range_long:
                continue
            radius = int((dist / range_long) * (height - 40))
            center = (width // 2, height - 20)
            cv2.circle(overlay, center, radius, (100, 100, 100, 150), 1)
            # 标注距离
            label_pos = (center[0] + radius + 5, center[1] - radius)
            if 0 < label_pos[0] < width and 0 < label_pos[1] < height:
                cv2.putText(overlay, f"{dist}m", label_pos,
                            cv2.FONT_HERSHEY_SIMPLEX, 0.3, (150, 150, 150, 255), 1)
        
        # 绘制方向线
        center = (width // 2, height - 20)
        for angle in [-45, -30, -15, 0, 15, 30, 45]:
            rad = np.radians(angle - 90)  # 转换为标准坐标系
            end_x = int(center[0] + 100 * np.cos(rad))
            end_y = int(center[1] + 100 * np.sin(rad))
            cv2.line(overlay, center, (end_x, end_y), (80, 80, 80, 100), 1)
    
    def _update_trails(self, objects: List[LidarObject]):
        """更新目标轨迹历史"""
        current_ids = set(obj.object_id for obj in objects)
        
        # 移除已消失的目标
        for obj_id in list(self._trail_history.keys()):
            if obj_id not in current_ids:
                del self._trail_history[obj_id]
        
        # 更新现有目标的轨迹
        for obj in objects:
            if obj.object_id not in self._trail_history:
                self._trail_history[obj.object_id] = []
            
            # 转换坐标
            x, y = self._world_to_overlay(obj.dist_long, obj.dist_lat)
            self._trail_history[obj.object_id].append((x, y))
            
            # 限制轨迹长度
            if len(self._trail_history[obj.object_id]) > self.config.trail_length:
                self._trail_history[obj.object_id].pop(0)
    
    def _draw_object(
        self, 
        overlay: np.ndarray, 
        obj: LidarObject,
        lidar_pos: Tuple[int, int]
    ):
        """
        绘制单个目标
        
        Args:
            overlay: 叠加层图像
            obj: 雷达目标
            lidar_pos: 雷达在图像上的位置
        """
        # 转换世界坐标到图像坐标
        x, y = self._world_to_overlay(obj.dist_long, obj.dist_lat)
        
        # 检查是否在可视范围内
        height, width = overlay.shape[:2]
        if not (0 <= x < width and 0 <= y < height):
            return
        
        # 获取目标颜色
        color = self._get_object_color(obj)
        
        # 绘制轨迹
        if self.config.show_trails and obj.object_id in self._trail_history:
            trail = self._trail_history[obj.object_id]
            for i in range(1, len(trail)):
                alpha = int(255 * i / len(trail) * 0.5)
                trail_color = (*color[:3], alpha)
                cv2.line(overlay, trail[i-1], trail[i], trail_color, 1)
        
        # 绘制速度矢量
        if self.config.show_velocity:
            vel_scale = 5  # 速度矢量缩放
            vx = int(obj.vrel_long * vel_scale)
            vy = int(-obj.vrel_lat * vel_scale)  # y轴翻转
            cv2.arrowedLine(overlay, (x, y), (x + vx, y + vy), 
                           (*color[:3], 255), 1, tipLength=0.3)
        
        # 绘制目标点
        cv2.circle(overlay, (x, y), 4, (*color[:3], 255), -1)
        cv2.circle(overlay, (x, y), 6, (255, 255, 255, 200), 1)
        
        # 绘制目标框
        if self.config.show_bbox:
            self._draw_bbox(overlay, obj, x, y, color)
        
        # 绘制标签
        if self.config.show_labels:
            label = f"ID:{obj.object_id}"
            cv2.putText(overlay, label, (x + 8, y - 5),
                        cv2.FONT_HERSHEY_SIMPLEX, 0.35, (255, 255, 255, 255), 1)
    
    def _draw_bbox(
        self, 
        overlay: np.ndarray, 
        obj: LidarObject,
        x: int, 
        y: int, 
        color: Tuple[int, int, int, int]
    ):
        """绘制目标边界框"""
        height, width = overlay.shape[:2]
        
        if obj.object_length > 0 and obj.object_width > 0:
            # 将目标尺寸转换为像素
            length_px = max(10, int(obj.object_length * (height - 40) / self.config.range_long))
            width_px = max(8, int(obj.object_width * width / (2 * self.config.range_lat)))
            
            # 考虑方向角
            angle = np.radians(obj.orientation_angle)
            cos_a, sin_a = np.cos(angle), np.sin(angle)
            half_l, half_w = length_px / 2, width_px / 2
            
            corners = [
                (x + half_l * cos_a - half_w * sin_a, y + half_l * sin_a + half_w * cos_a),
                (x - half_l * cos_a - half_w * sin_a, y - half_l * sin_a + half_w * cos_a),
                (x - half_l * cos_a + half_w * sin_a, y - half_l * sin_a - half_w * cos_a),
                (x + half_l * cos_a + half_w * sin_a, y + half_l * sin_a - half_w * cos_a),
            ]
            pts = np.array(corners, dtype=np.int32)
            cv2.polylines(overlay, [pts], True, (*color[:3], 255), 2)
        else:
            # 未提供尺寸时，绘制固定大小的方框
            box_size = 12
            pt1 = (max(0, x - box_size), max(0, y - box_size))
            pt2 = (min(width - 1, x + box_size), min(height - 1, y + box_size))
            cv2.rectangle(overlay, pt1, pt2, (*color[:3], 255), 2)
    
    def _draw_stats(self, overlay: np.ndarray, objects: List[LidarObject]):
        """绘制统计信息"""
        # 目标数量
        cv2.putText(overlay, f"Objects: {len(objects)}", (10, 20),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.5, (255, 255, 255, 255), 1)
        
        # 碰撞预警数量
        warning_count = sum(1 for obj in objects if obj.collision_warning)
        if warning_count > 0:
            cv2.putText(overlay, f"WARNING: {warning_count}", (10, 40),
                        cv2.FONT_HERSHEY_SIMPLEX, 0.5, (0, 0, 255, 255), 1)
    
    def _world_to_overlay(self, dist_long: float, dist_lat: float) -> Tuple[int, int]:
        """
        将世界坐标转换为叠加层坐标
        
        Args:
            dist_long: 纵向距离 (米)
            dist_lat: 横向距离 (米)
        
        Returns:
            (x, y) 叠加层像素坐标
        """
        height, width = self.config.overlay_height, self.config.overlay_width
        
        # y轴：纵向距离，向上为正（图像坐标系向下为正，所以取反）
        y = int(height - 20 - (dist_long / self.config.range_long) * (height - 40))
        
        # x轴：横向距离，向右为正
        x = int(width // 2 + (dist_lat / self.config.range_lat) * width // 2)
        
        return (x, y)
    
    def _get_object_color(self, obj: LidarObject) -> Tuple[int, int, int, int]:
        """根据目标属性获取颜色"""
        if obj.dyn_prop in self.lidar_config.DYN_PROP_VALUES:
            rgb = self.lidar_config.DYN_PROP_VALUES[obj.dyn_prop][1]
            return (*rgb, 255)
        return (128, 128, 128, 255)
    
    def _blend_overlay(self, frame: np.ndarray, overlay: np.ndarray) -> np.ndarray:
        """
        将叠加层混合到视频帧
        
        Args:
            frame: 视频帧 (BGR)
            overlay: 叠加层 (BGRA)
        
        Returns:
            混合后的视频帧
        """
        height, width = frame.shape[:2]
        oh, ow = overlay.shape[:2]
        
        # 确定叠加位置
        if self.config.position == "bottom-left":
            x, y = 10, height - oh - 10
        elif self.config.position == "bottom-right":
            x, y = width - ow - 10, height - oh - 10
        elif self.config.position == "top-left":
            x, y = 10, 10
        elif self.config.position == "top-right":
            x, y = width - ow - 10, 10
        else:
            x, y = 10, height - oh - 10
        
        # 确保在帧范围内
        x = max(0, min(x, width - ow))
        y = max(0, min(y, height - oh))
        
        # 提取ROI
        roi = frame[y:y+oh, x:x+ow]
        
        # Alpha混合
        alpha = overlay[:, :, 3:4] / 255.0
        roi[:] = (roi * (1 - alpha) + overlay[:, :, :3] * alpha).astype(np.uint8)
        
        return frame
    
    def clear_trails(self):
        """清除轨迹历史"""
        self._trail_history.clear()


class ObjectParameterRenderer:
    """
    Object参数渲染器
    
    在视频帧上绘制Object参数面板
    """
    
    def __init__(self):
        self.lidar_config = LidarConfig()
    
    def render_parameters_panel(
        self, 
        frame: np.ndarray, 
        objects: List[LidarObject],
        position: str = "right"
    ) -> np.ndarray:
        """
        渲染参数面板
        
        Args:
            frame: 视频帧
            objects: 雷达目标列表
            position: 面板位置
        
        Returns:
            渲染后的视频帧
        """
        if not objects:
            return frame
        
        # 参数定义
        params = [
            ("ID", "object_id", None),
            ("纵向距离(m)", "dist_long", ".2f"),
            ("横向距离(m)", "dist_lat", ".2f"),
            ("纵向速度(m/s)", "vrel_long", ".2f"),
            ("横向速度(m/s)", "vrel_lat", ".2f"),
            ("RCS(dBm²)", "rcs", ".1f"),
            ("动态属性", "dyn_prop", "enum", self.lidar_config.DYN_PROP_VALUES),
            ("纵向加速度", "arel_long", ".2f"),
            ("横向加速度", "arel_lat", ".2f"),
            ("方向角(°)", "orientation_angle", ".1f"),
            ("长度(m)", "object_length", ".2f"),
            ("宽度(m)", "object_width", ".2f"),
            ("分类", "object_class", "enum", self.lidar_config.OBJECT_CLASS_VALUES),
            ("存在概率", "prob_of_exist", "enum", self.lidar_config.PROB_OF_EXIST_VALUES),
            ("测量状态", "meas_state", "enum", self.lidar_config.MEAS_STATE_VALUES),
        ]
        
        # 计算面板尺寸
        panel_width = 200 * len(objects)
        row_height = 25
        header_height = 30
        panel_height = header_height + len(params) * row_height
        
        # 创建面板
        panel = np.zeros((panel_height, panel_width, 3), dtype=np.uint8)
        panel[:] = (30, 30, 40)  # 深灰背景
        
        # 绘制表头
        for i, obj in enumerate(objects):
            x = i * 200 + 100
            cv2.putText(panel, f"Object {obj.object_id}", (x - 40, 20),
                        cv2.FONT_HERSHEY_SIMPLEX, 0.5, (100, 200, 255), 1)
            
            # 分隔线
            if i > 0:
                cv2.line(panel, (i * 200, 0), (i * 200, panel_height), (80, 80, 80), 1)
        
        # 绘制参数
        for row_idx, (param_name, attr_name, *format_info) in enumerate(params):
            y = header_height + row_idx * row_height + 18
            
            # 参数名
            cv2.putText(panel, param_name, (5, y),
                        cv2.FONT_HERSHEY_SIMPLEX, 0.4, (200, 200, 200), 1)
            
            # 各Object的值
            for col_idx, obj in enumerate(objects):
                value = getattr(obj, attr_name, None)
                if value is None:
                    text = "-"
                elif format_info[0] == "enum" and len(format_info) > 1:
                    enum_dict = format_info[1]
                    text = enum_dict.get(int(value), str(value))
                elif format_info[0]:
                    text = f"{value:{format_info[0]}}"
                else:
                    text = str(value)
                
                x = col_idx * 200 + 105
                cv2.putText(panel, text, (x, y),
                            cv2.FONT_HERSHEY_SIMPLEX, 0.4, (255, 255, 255), 1)
        
        # 将面板添加到帧
        result = frame.copy()
        fh, fw = result.shape[:2]
        ph, pw = panel.shape[:2]
        
        # 在底部添加面板
        if ph < fh:
            new_frame = np.zeros((fh + ph, fw, 3), dtype=np.uint8)
            new_frame[:fh, :] = result
            new_frame[fh:, :pw] = panel
            return new_frame
        
        return result

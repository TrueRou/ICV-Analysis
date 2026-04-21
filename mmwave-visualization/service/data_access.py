# -*- coding: utf-8 -*-
"""
数据访问层 - 从MySQL获取毫米波雷达Object数据
"""
import pymysql
from datetime import datetime
from typing import List, Optional, Dict, Any
from dataclasses import dataclass
from config.config import DatabaseConfig


@dataclass
class LidarObject:
    """雷达检测目标数据结构"""
    id: int
    scan_id: int
    timestamp: datetime
    created_at: datetime   # 数据库记录创建时间
    
    # Object_0_Status (0x60A)
    meas_counter: int
    nof_objects: int
    interface_version: int
    
    # Object_1_General (0x60B)
    object_id: int
    dist_long: float       # 纵向距离(m)
    dist_lat: float        # 横向距离(m)
    vrel_long: float       # 纵向相对速度(m/s)
    vrel_lat: float        # 横向相对速度(m/s)
    rcs: float             # 雷达截面积(dBm²)
    dyn_prop: int          # 动态属性
    
    # Object_2_Quality (0x60C)
    dist_long_rms: int
    dist_lat_rms: int
    vrel_long_rms: int
    vrel_lat_rms: int
    arel_long_rms: int
    arel_lat_rms: int
    orientation_rms: int
    prob_of_exist: int
    meas_state: int
    
    # Object_3_Extended (0x60D)
    arel_long: float       # 纵向加速度(m/s²)
    arel_lat: float        # 横向加速度(m/s²)
    orientation_angle: float  # 方向角(°)
    object_length: float   # 目标长度(m)
    object_width: float    # 目标宽度(m)
    object_class: int      # 目标分类
    
    # Object_4_Warning (0x60E)
    collision_warning: int

    def to_dict(self) -> Dict[str, Any]:
        """转换为字典"""
        return {
            'id': self.id,
            'scan_id': self.scan_id,
            'timestamp': self.timestamp.isoformat() if self.timestamp else None,
            'meas_counter': self.meas_counter,
            'nof_objects': self.nof_objects,
            'interface_version': self.interface_version,
            'object_id': self.object_id,
            'dist_long': self.dist_long,
            'dist_lat': self.dist_lat,
            'vrel_long': self.vrel_long,
            'vrel_lat': self.vrel_lat,
            'rcs': self.rcs,
            'dyn_prop': self.dyn_prop,
            'dist_long_rms': self.dist_long_rms,
            'dist_lat_rms': self.dist_lat_rms,
            'vrel_long_rms': self.vrel_long_rms,
            'vrel_lat_rms': self.vrel_lat_rms,
            'arel_long_rms': self.arel_long_rms,
            'arel_lat_rms': self.arel_lat_rms,
            'orientation_rms': self.orientation_rms,
            'prob_of_exist': self.prob_of_exist,
            'meas_state': self.meas_state,
            'arel_long': self.arel_long,
            'arel_lat': self.arel_lat,
            'orientation_angle': self.orientation_angle,
            'object_length': self.object_length,
            'object_width': self.object_width,
            'object_class': self.object_class,
            'collision_warning': self.collision_warning,
        }


class DatabaseManager:
    """数据库管理器"""
    
    def __init__(self, config: Optional[DatabaseConfig] = None):
        self.config = config or DatabaseConfig()
        self._connection = None
    
    def connect(self) -> bool:
        """连接数据库"""
        try:
            self._connection = pymysql.connect(
                host=self.config.host,
                port=self.config.port,
                user=self.config.user,
                password=self.config.password,
                database=self.config.database,
                charset=self.config.charset,
                cursorclass=pymysql.cursors.DictCursor
            )
            return True
        except Exception as e:
            print(f"数据库连接失败: {e}")
            return False
    
    def disconnect(self):
        """断开数据库连接"""
        if self._connection:
            self._connection.close()
            self._connection = None
    
    def is_connected(self) -> bool:
        """检查是否已连接"""
        return self._connection is not None and self._connection.open
    
    def _ensure_connection(self):
        """确保数据库连接"""
        if not self.is_connected():
            if not self.connect():
                raise ConnectionError("无法连接到数据库")
    
    def get_scan_list(self) -> List[Dict[str, Any]]:
        """获取所有扫描记录列表"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT id, file_name, sensor_id, total_frames, 
                       objects_stored, status, created_at
                FROM tbl_mm_wave_scan
                ORDER BY created_at DESC
            """
            cursor.execute(sql)
            return cursor.fetchall()
    
    def get_scan_info(self, scan_id: int) -> Optional[Dict[str, Any]]:
        """获取指定扫描记录信息"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT id, file_name, sensor_id, total_frames, 
                       objects_stored, status, created_at, video_file_path
                FROM tbl_mm_wave_scan
                WHERE id = %s
            """
            cursor.execute(sql, (scan_id,))
            return cursor.fetchone()
    
    def get_video_path_by_scan_id(self, scan_id: int) -> Optional[str]:
        """根据scan_id获取对应的视频文件路径"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT video_file_path FROM tbl_mm_wave_scan
                WHERE id = %s AND video_file_path IS NOT NULL
            """
            cursor.execute(sql, (scan_id,))
            result = cursor.fetchone()
            if result and result['video_file_path']:
                return result['video_file_path']
            return None
    
    def get_time_range(self, scan_id: int) -> Optional[tuple]:
        """获取指定扫描的时间范围"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT MIN(timestamp) as start_time, 
                       MAX(timestamp) as end_time
                FROM tbl_mm_wave_object
                WHERE scan_id = %s AND timestamp IS NOT NULL
            """
            cursor.execute(sql, (scan_id,))
            result = cursor.fetchone()
            if result and result['start_time']:
                return (result['start_time'], result['end_time'])
            return None
    
    def get_objects_at_timestamp(
        self, 
        scan_id: int, 
        timestamp: datetime,
        tolerance_ms: int = 50
    ) -> List[LidarObject]:
        """
        获取指定时间戳的所有Object
        
        Args:
            scan_id: 扫描记录ID
            timestamp: 目标时间戳
            tolerance_ms: 时间容差(毫秒)
        
        Returns:
            该时间点的所有Object列表
        """
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s
                AND timestamp IS NOT NULL
                AND ABS(TIMESTAMPDIFF(MICROSECOND, timestamp, %s)) <= %s
                ORDER BY object_id
            """
            cursor.execute(sql, (scan_id, timestamp, tolerance_ms * 1000))
            rows = cursor.fetchall()
            return [self._row_to_object(row) for row in rows]
    
    def get_objects_by_time_range(
        self,
        scan_id: int,
        start_time: datetime,
        end_time: datetime
    ) -> List[LidarObject]:
        """获取时间范围内的所有Object"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s
                AND timestamp IS NOT NULL
                AND timestamp BETWEEN %s AND %s
                ORDER BY timestamp, object_id
            """
            cursor.execute(sql, (scan_id, start_time, end_time))
            rows = cursor.fetchall()
            return [self._row_to_object(row) for row in rows]
    
    def get_all_objects_grouped(self, scan_id: int) -> Dict[datetime, List[LidarObject]]:
        """获取扫描记录中所有Object，按时间戳分组"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s
                AND timestamp IS NOT NULL
                ORDER BY timestamp, object_id
            """
            cursor.execute(sql, (scan_id,))
            rows = cursor.fetchall()
            
            result = {}
            for row in rows:
                obj = self._row_to_object(row)
                ts = obj.timestamp
                if ts not in result:
                    result[ts] = []
                result[ts].append(obj)
            return result
    
    def get_measurement_counters(self, scan_id: int) -> List[int]:
        """获取扫描记录中所有的测量计数器值"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT DISTINCT meas_counter 
                FROM tbl_mm_wave_object 
                WHERE scan_id = %s AND meas_counter IS NOT NULL
                ORDER BY meas_counter
            """
            cursor.execute(sql, (scan_id,))
            return [row['meas_counter'] for row in cursor.fetchall()]
    
    def get_objects_by_meas_counter(
        self, 
        scan_id: int, 
        meas_counter: int
    ) -> List[LidarObject]:
        """根据测量计数器获取Object"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s AND meas_counter = %s
                ORDER BY object_id
            """
            cursor.execute(sql, (scan_id, meas_counter))
            rows = cursor.fetchall()
            return [self._row_to_object(row) for row in rows]
    
    def get_object_trajectory(
        self, 
        scan_id: int, 
        object_id: int
    ) -> List[LidarObject]:
        """
        获取指定Object的完整轨迹
        
        根据scan_id和object_id，获取该Object所有时间戳的数据，
        按时间顺序排列，用于追踪目标的运动轨迹。
        
        Args:
            scan_id: 扫描记录ID
            object_id: Object ID
        
        Returns:
            按时间排序的LidarObject列表
        """
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s AND object_id = %s
                AND timestamp IS NOT NULL
                ORDER BY timestamp ASC
            """
            cursor.execute(sql, (scan_id, object_id))
            rows = cursor.fetchall()
            return [self._row_to_object(row) for row in rows]
    
    def get_all_object_ids(self, scan_id: int) -> List[int]:
        """
        获取扫描记录中所有的Object ID
        
        Args:
            scan_id: 扫描记录ID
        
        Returns:
            所有出现过的Object ID列表（去重排序）
        """
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT DISTINCT object_id 
                FROM tbl_mm_wave_object 
                WHERE scan_id = %s AND object_id IS NOT NULL
                ORDER BY object_id
            """
            cursor.execute(sql, (scan_id,))
            return [row['object_id'] for row in cursor.fetchall()]
    
    def get_object_trajectories(
        self, 
        scan_id: int
    ) -> Dict[int, List[LidarObject]]:
        """
        获取所有Object的轨迹数据
        
        Args:
            scan_id: 扫描记录ID
        
        Returns:
            Dict[object_id, List[LidarObject]] - 每个Object的轨迹
        """
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT * FROM tbl_mm_wave_object
                WHERE scan_id = %s AND timestamp IS NOT NULL
                ORDER BY object_id, timestamp ASC
            """
            cursor.execute(sql, (scan_id,))
            rows = cursor.fetchall()
            
            result = {}
            for row in rows:
                obj = self._row_to_object(row)
                obj_id = obj.object_id
                if obj_id not in result:
                    result[obj_id] = []
                result[obj_id].append(obj)
            return result
    
    def _row_to_object(self, row: Dict[str, Any]) -> LidarObject:
        """将数据库行转换为LidarObject"""
        return LidarObject(
            id=row['id'],
            scan_id=row['scan_id'],
            timestamp=row['timestamp'],
            created_at=row['created_at'],
            meas_counter=row.get('meas_counter', 0),
            nof_objects=row.get('nof_objects', 0),
            interface_version=row.get('interface_version', 0),
            object_id=row.get('object_id', 0),
            dist_long=row.get('dist_long', 0.0),
            dist_lat=row.get('dist_lat', 0.0),
            vrel_long=row.get('vrel_long', 0.0),
            vrel_lat=row.get('vrel_lat', 0.0),
            rcs=row.get('rcs', 0.0),
            dyn_prop=row.get('dyn_prop', 0),
            dist_long_rms=row.get('dist_long_rms', 0),
            dist_lat_rms=row.get('dist_lat_rms', 0),
            vrel_long_rms=row.get('vrel_long_rms', 0),
            vrel_lat_rms=row.get('vrel_lat_rms', 0),
            arel_long_rms=row.get('arel_long_rms', 0),
            arel_lat_rms=row.get('arel_lat_rms', 0),
            orientation_rms=row.get('orientation_rms', 0),
            prob_of_exist=row.get('prob_of_exist', 0),
            meas_state=row.get('meas_state', 0),
            arel_long=row.get('arel_long', 0.0),
            arel_lat=row.get('arel_lat', 0.0),
            orientation_angle=row.get('orientation_angle', 0.0),
            object_length=row.get('object_length', 0.0),
            object_width=row.get('object_width', 0.0),
            object_class=row.get('object_class', 0),
            collision_warning=row.get('collision_warning', 0),
        )
    
    def __enter__(self):
        self.connect()
        return self
    
    def __exit__(self, exc_type, exc_val, exc_tb):
        self.disconnect()

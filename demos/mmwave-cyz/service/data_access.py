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
    """雷达检测目标数据结构（需求：timestamp, object_id, dist_long, dist_lat）"""
    id: int
    scan_id: int
    timestamp: datetime
    object_id: int
    dist_long: float       # 纵向距离(m)
    dist_lat: float        # 横向距离(m)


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
        """获取指定时间戳的所有Object"""
        self._ensure_connection()
        with self._connection.cursor() as cursor:
            sql = """
                SELECT id, scan_id, timestamp, object_id, dist_long, dist_lat
                FROM tbl_mm_wave_object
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
                SELECT id, scan_id, timestamp, object_id, dist_long, dist_lat
                FROM tbl_mm_wave_object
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
                SELECT id, scan_id, timestamp, object_id, dist_long, dist_lat
                FROM tbl_mm_wave_object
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
    
    def _row_to_object(self, row: Dict[str, Any]) -> LidarObject:
        """将数据库行转换为LidarObject"""
        return LidarObject(
            id=row['id'],
            scan_id=row['scan_id'],
            timestamp=row['timestamp'],
            object_id=row.get('object_id', 0),
            dist_long=row.get('dist_long', 0.0),
            dist_lat=row.get('dist_lat', 0.0),
        )
    
    def __enter__(self):
        self.connect()
        return self
    
    def __exit__(self, exc_type, exc_val, exc_tb):
        self.disconnect()

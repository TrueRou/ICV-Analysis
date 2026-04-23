"""
视频时间解析模块 - 解析视频开始录制时间
"""
import os
import re
from datetime import datetime, timedelta
from typing import Optional, Tuple
import cv2


class VideoTimeParser:
    """视频时间解析器"""
    
    def __init__(self):
        self._start_time: Optional[datetime] = None
        self._video_path: Optional[str] = None
        self._parse_source: Optional[str] = None  # filename, metadata, filesystem, manual
    
    
    def parse_from_metadata(self, video_path: str) -> Optional[datetime]:
        """从视频元数据解析创建时间"""
        try:
            # 使用OpenCV获取视频信息
            cap = cv2.VideoCapture(video_path)
            if not cap.isOpened():
                return None
            
            # 尝试获取元数据中的创建时间
            # 注意：OpenCV不直接支持元数据读取，这里返回None
            # 如需支持，可使用ffmpeg或hachoir等库
            cap.release()
            return None
            
        except Exception:
            return None
    
    def get_video_info(self, video_path: str) -> dict:
        """获取视频信息 """
        cap = cv2.VideoCapture(video_path)
        if not cap.isOpened():
            raise ValueError(f"无法打开视频文件: {video_path}")
        
        fps = cap.get(cv2.CAP_PROP_FPS)
        frame_count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        duration = frame_count / fps if fps > 0 else 0
        
        cap.release()
        
        return {
            'fps': fps,
            'frame_count': frame_count,
            'width': width,
            'height': height,
            'duration': duration,  # 秒
            'duration_ms': duration * 1000,  # 毫秒
        }
    
    def set_video(self, video_path: str, 
                  start_time: Optional[datetime] = None) -> Tuple[bool, Optional[datetime]]:
        """设置视频并解析开始时间"""
        if not os.path.exists(video_path):
            return False, None
        
        self._video_path = video_path
        self._start_time = None
        self._parse_source = None
        
        if start_time:
            self._start_time = start_time
            self._parse_source = "manual"
            return True, start_time

        
        # 尝试从元数据解析
        parsed_time = self.parse_from_metadata(video_path)
        if parsed_time:
            self._start_time = parsed_time
            self._parse_source = "metadata"
            return True, parsed_time
        
        # 尝试根据文件修改时间与视频时长推算开始时间
        parsed_time = self.parse_from_filesystem(video_path)
        if parsed_time:
            self._start_time = parsed_time
            self._parse_source = "filesystem"
            return True, parsed_time
        
        return False, None
    
    def parse_from_filesystem(self, video_path: str) -> Optional[datetime]:
        """根据文件修改时间和视频时长推算开始录制时间"""
        try:
            info = self.get_video_info(video_path)
            duration = info.get('duration', 0)
            if duration <= 0:
                return None

            mod_ts = os.path.getmtime(video_path)
            mod_time = datetime.fromtimestamp(mod_ts)
            start_time = mod_time - timedelta(seconds=duration)
            return start_time
        except Exception:
            return None

    def get_time_at_frame(self, frame_number: int, fps: float) -> Optional[datetime]:
        """获取指定帧对应的时间"""
        if self._start_time is None:
            return None
        
        from datetime import timedelta
        elapsed = timedelta(seconds=frame_number / fps)
        return self._start_time + elapsed
    
    def get_time_at_position(self, position_ms: int) -> Optional[datetime]:
        """获取指定播放位置对应的时间"""
        if self._start_time is None:
            return None
        
        from datetime import timedelta
        elapsed = timedelta(milliseconds=position_ms)
        return self._start_time + elapsed
    
    def get_start_time(self) -> Optional[datetime]:
        """获取视频开始时间"""
        return self._start_time
    
    def get_source(self) -> Optional[str]:
        """获取开始时间的来源"""
        return self._parse_source
    
    def set_start_time(self, start_time: datetime):
        """手动设置开始时间"""
        self._start_time = start_time
        self._parse_source = "manual"



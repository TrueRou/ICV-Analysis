# -*- coding: utf-8 -*-
"""
视频时间解析模块 - 解析视频开始录制时间
"""
import os
import re
from datetime import datetime, timedelta
from typing import Optional, Tuple
import cv2


class VideoTimeParser:
    """
    视频时间解析器
    
    支持从以下来源解析视频开始录制时间：
    1. 视频文件名中的时间戳（支持多种格式）
    2. 视频元数据（如果存在）
    3. 手动设置
    """
    
    # 常见的时间戳文件名模式
    FILENAME_PATTERNS = [
        # 格式: 2024-01-15_10-30-45.mp4 或 2024_01_15_10_30_45.mp4
        (r'(\d{4})[-_](\d{2})[-_](\d{2})[-_](\d{2})[-_](\d{2})[-_](\d{2})', 
         '%Y-%m-%d-%H-%M-%S'),
        # 格式: 20240115_103045.mp4
        (r'(\d{8})[-_](\d{6})', '%Y%m%d-%H%M%S'),
        # 格式: 20240115103045.mp4
        (r'(\d{14})', '%Y%m%d%H%M%S'),
        # 格式: VID_20240115_103045.mp4 (Android)
        (r'VID[-_]?(\d{8})[-_](\d{6})', '%Y%m%d-%H%M%S'),
        # 格式: IMG_20240115_103045.mp4 (iOS)
        (r'IMG[-_]?(\d{8})[-_](\d{6})', '%Y%m%d-%H%M%S'),
        # 格式: 202401151030.mp4 (缺少秒)
        (r'(\d{12})', '%Y%m%d%H%M'),
        # 格式: REC_20240115_103045.mp4
        (r'REC[-_]?(\d{8})[-_](\d{6})', '%Y%m%d-%H%M%S'),
    ]
    
    def __init__(self):
        self._start_time: Optional[datetime] = None
        self._video_path: Optional[str] = None
        self._parse_source: Optional[str] = None  # filename, metadata, filesystem, manual
    

    
    def parse_from_filename(self, filename: str) -> Optional[datetime]:
        """
        从文件名解析时间戳
        
        Args:
            filename: 视频文件名
        
        Returns:
            解析出的开始时间，失败返回None
        """
        basename = os.path.basename(filename)
        name_without_ext = os.path.splitext(basename)[0]
        
        for pattern, date_format in self.FILENAME_PATTERNS:
            match = re.search(pattern, name_without_ext)
            if match:
                try:
                    # 根据匹配组数量决定如何组合时间字符串
                    groups = match.groups()
                    if len(groups) == 1:
                        time_str = groups[0]
                    elif len(groups) == 2:
                        time_str = f"{groups[0]}-{groups[1]}"
                    elif len(groups) == 6:
                        time_str = '-'.join(groups)
                    else:
                        continue
                    
                    # 根据模式调整格式
                    if len(groups) == 6:
                        date_format = '%Y-%m-%d-%H-%M-%S'
                    
                    return datetime.strptime(time_str, date_format)
                except ValueError:
                    continue
        
        return None
    
    def parse_from_metadata(self, video_path: str) -> Optional[datetime]:
        """
        从视频元数据解析创建时间
        
        Args:
            video_path: 视频文件路径
        
        Returns:
            解析出的开始时间，失败返回None
        """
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
        """
        获取视频信息
        
        Args:
            video_path: 视频文件路径
        
        Returns:
            包含fps、时长、帧数等信息的字典
        """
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
        """
        设置视频并解析开始时间
        
        Args:
            video_path: 视频文件路径
            start_time: 手动指定的开始时间（可选）
        
        Returns:
            (是否成功, 解析出的开始时间)
        """
        if not os.path.exists(video_path):
            return False, None
        
        self._video_path = video_path
        self._start_time = None
        self._parse_source = None
        
        if start_time:
            self._start_time = start_time
            self._parse_source = "manual"
            return True, start_time
        
        # 尝试从文件名解析
        parsed_time = self.parse_from_filename(video_path)
        if parsed_time:
            self._start_time = parsed_time
            self._parse_source = "filename"
            return True, parsed_time
        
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
        """
        根据文件修改时间和视频时长推算开始录制时间

        Args:
            video_path: 视频文件路径

        Returns:
            推算出的开始时间，失败返回None
        """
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
        """
        获取指定帧对应的时间
        
        Args:
            frame_number: 帧号（0-indexed）
            fps: 视频帧率
        
        Returns:
            该帧对应的时间
        """
        if self._start_time is None:
            return None
        
        from datetime import timedelta
        elapsed = timedelta(seconds=frame_number / fps)
        return self._start_time + elapsed
    
    def get_time_at_position(self, position_ms: int) -> Optional[datetime]:
        """
        获取指定播放位置对应的时间
        
        Args:
            position_ms: 播放位置（毫秒）
        
        Returns:
            该位置对应的时间
        """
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


class VideoPlayer:
    """视频播放器封装类"""
    
    def __init__(self, video_path: str):
        self.video_path = video_path
        self.cap: Optional[cv2.VideoCapture] = None
        self.fps: float = 0
        self.frame_count: int = 0
        self.width: int = 0
        self.height: int = 0
        self.current_frame: int = 0
        self.playback_speed: float = 1.0
        self.is_playing: bool = False
    
    def open(self) -> bool:
        """打开视频文件"""
        self.cap = cv2.VideoCapture(self.video_path)
        if not self.cap.isOpened():
            return False
        
        self.fps = self.cap.get(cv2.CAP_PROP_FPS)
        self.frame_count = int(self.cap.get(cv2.CAP_PROP_FRAME_COUNT))
        self.width = int(self.cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        self.height = int(self.cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        self.current_frame = 0
        
        return True
    
    def close(self):
        """关闭视频文件"""
        if self.cap:
            self.cap.release()
            self.cap = None
    
    def read_frame(self) -> Tuple[bool, Optional[any]]:
        """读取下一帧"""
        if not self.cap:
            return False, None
        
        ret, frame = self.cap.read()
        if ret:
            self.current_frame = int(self.cap.get(cv2.CAP_PROP_POS_FRAMES))
        
        return ret, frame
    
    def seek_frame(self, frame_number: int) -> bool:
        """跳转到指定帧"""
        if not self.cap:
            return False
        
        self.cap.set(cv2.CAP_PROP_POS_FRAMES, frame_number)
        self.current_frame = frame_number
        return True
    
    def seek_position(self, position_ms: int) -> bool:
        """跳转到指定位置（毫秒）"""
        if not self.cap:
            return False
        
        self.cap.set(cv2.CAP_PROP_POS_MSEC, position_ms)
        self.current_frame = int(self.cap.get(cv2.CAP_PROP_POS_FRAMES))
        return True
    
    def get_position_ms(self) -> int:
        """获取当前播放位置（毫秒）"""
        if not self.cap:
            return 0
        return int(self.cap.get(cv2.CAP_PROP_POS_MSEC))
    
    def get_progress(self) -> float:
        """获取播放进度（0-1）"""
        if self.frame_count == 0:
            return 0
        return self.current_frame / self.frame_count
    
    def set_speed(self, speed: float):
        """设置播放速度"""
        self.playback_speed = max(0.1, min(4.0, speed))
    
    def get_duration_ms(self) -> int:
        """获取视频时长（毫秒）"""
        if self.fps <= 0:
            return 0
        return int(self.frame_count / self.fps * 1000)
    
    def __enter__(self):
        self.open()
        return self
    
    def __exit__(self, exc_type, exc_val, exc_tb):
        self.close()

"""
视频播放器组件
"""
import sys
import os
from typing import Optional

from PyQt5.QtWidgets import (
    QWidget, QVBoxLayout, QLabel, QPushButton, QSlider, QHBoxLayout,
    QComboBox, QFrame
)
from PyQt5.QtCore import Qt, QTimer, pyqtSignal, QThread, QMutex
from PyQt5.QtGui import QImage, QPixmap

import cv2
import numpy as np

# 添加服务模块路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from service.video_parser import VideoTimeParser


class VideoThread(QThread):
    """视频播放线程"""
    frame_ready = pyqtSignal(np.ndarray, int)  # 帧, 当前位置ms
    playback_finished = pyqtSignal()

    def __init__(self, video_path: str):
        super().__init__()
        self.video_path = video_path
        self.cap = None
        self.is_running = False
        self.is_paused = False
        self.playback_speed = 1.0
        self.current_frame = 0
        self.total_frames = 0
        self.fps = 30.0
        self.mutex = QMutex()

    def run(self):
        """线程主函数"""
        self.cap = cv2.VideoCapture(self.video_path)
        if not self.cap.isOpened():
            return

        self.fps = self.cap.get(cv2.CAP_PROP_FPS)
        self.total_frames = int(self.cap.get(cv2.CAP_PROP_FRAME_COUNT))
        self.is_running = True

        while self.is_running:
            if self.is_paused:
                self.msleep(50)
                continue

            ret, frame = self.cap.read()
            if not ret:
                self.playback_finished.emit()
                break

            self.current_frame = int(self.cap.get(cv2.CAP_PROP_POS_FRAMES))
            current_ms = int(self.cap.get(cv2.CAP_PROP_POS_MSEC))

            self.frame_ready.emit(frame.copy(), current_ms)

            # 根据播放速度调整延迟
            delay = int(1000 / self.fps / self.playback_speed)
            self.msleep(max(1, delay))

        if self.cap:
            self.cap.release()

    def pause(self):
        """暂停"""
        self.is_paused = True

    def resume(self):
        """继续"""
        self.is_paused = False

    def stop(self):
        """停止"""
        self.is_running = False
        self.wait()

    def seek(self, position_ms: int):
        """跳转到指定位置"""
        self.mutex.lock()
        if self.cap:
            self.cap.set(cv2.CAP_PROP_POS_MSEC, position_ms)
        self.mutex.unlock()

    def seek_frame(self, frame_number: int):
        """跳转到指定帧"""
        self.mutex.lock()
        if self.cap:
            self.cap.set(cv2.CAP_PROP_POS_FRAMES, frame_number)
        self.mutex.unlock()

    def set_speed(self, speed: float):
        """设置播放速度"""
        self.playback_speed = speed

    def get_progress(self) -> float:
        """获取播放进度"""
        if self.total_frames == 0:
            return 0
        return self.current_frame / self.total_frames

    def get_position_ms(self) -> int:
        """获取当前位置（毫秒）"""
        if self.cap:
            return int(self.cap.get(cv2.CAP_PROP_POS_MSEC))
        return 0

    def get_duration_ms(self) -> int:
        """获取视频时长（毫秒）"""
        if self.fps > 0:
            return int(self.total_frames / self.fps * 1000)
        return 0


class VideoPlayerWidget(QWidget):
    """视频播放器组件"""
    video_loaded = pyqtSignal(str, int)  # 视频路径, 时长ms
    position_changed = pyqtSignal(int)  # 当前位置ms

    def __init__(self):
        super().__init__()
        self.video_thread = None
        self.video_path = None
        self.video_start_time = None
        self.is_playing = False
        self.overlay_renderer = None  # 叠加渲染器
        
        # 位置信号节流：每50ms才发送一次position_changed
        self._last_reported_position_ms = -1
        self._position_report_interval_ms = 50
        
        # 当前绝对时间（由外部设置）
        self._current_absolute_time = None

        self.init_ui()

    def set_overlay_renderer(self, renderer):
        """设置叠加渲染器"""
        self.overlay_renderer = renderer

    def init_ui(self):
        """初始化UI"""
        layout = QVBoxLayout()

        # 视频显示区域
        self.video_label = QLabel()
        self.video_label.setMinimumSize(800, 600)
        self.video_label.setAlignment(Qt.AlignCenter)
        self.video_label.setStyleSheet("QLabel { background-color: black; }")
        layout.addWidget(self.video_label)

        # 控制面板
        control_layout = QHBoxLayout()

        # 播放/暂停按钮
        self.play_button = QPushButton("播放")
        self.play_button.clicked.connect(self.toggle_playback)
        control_layout.addWidget(self.play_button)

        # 停止按钮
        self.stop_button = QPushButton("停止")
        self.stop_button.clicked.connect(self.stop_playback)
        control_layout.addWidget(self.stop_button)

        # 进度条
        self.progress_slider = QSlider(Qt.Horizontal)
        self.progress_slider.setRange(0, 100)
        # 使用sliderPressed和valueChanged来处理拖动和点击
        self.progress_slider.sliderPressed.connect(self._on_slider_pressed)
        self.progress_slider.sliderReleased.connect(self._on_slider_released)
        self.progress_slider.valueChanged.connect(self._on_slider_value_changed)
        self._slider_dragging = False  # 标记是否正在拖动
        control_layout.addWidget(self.progress_slider)

        # 速度选择
        self.speed_combo = QComboBox()
        self.speed_combo.addItems(["0.25x", "0.5x", "1x", "2x", "4x"])
        self.speed_combo.setCurrentText("1x")
        self.speed_combo.currentTextChanged.connect(self.change_speed)
        control_layout.addWidget(self.speed_combo)

        layout.addLayout(control_layout)

        # 时间显示
        time_layout = QHBoxLayout()
        self.time_label = QLabel("00:00:00 / 00:00:00")
        time_layout.addWidget(self.time_label)
        
        # 绝对时间戳显示（雷达数据时间）
        self.timestamp_label = QLabel("雷达时间: --")
        self.timestamp_label.setStyleSheet("QLabel { color: #42a2da; font-weight: bold; }")
        time_layout.addWidget(self.timestamp_label)
        
        time_layout.addStretch()
        layout.addLayout(time_layout)

        self.setLayout(layout)

    def load_video(self, video_path: str):
        """加载视频"""
        self.video_path = video_path
        self._last_reported_position_ms = -1

        # 解析视频开始时间
        parser = VideoTimeParser()
        success, parsed_time = parser.set_video(video_path)
        self.video_start_time = parsed_time if success else None

        # 启动视频线程
        if self.video_thread:
            self.video_thread.stop()

        self.video_thread = VideoThread(video_path)
        self.video_thread.frame_ready.connect(self.on_frame_ready)
        self.video_thread.playback_finished.connect(self.on_playback_finished)

        # 获取视频信息
        cap = cv2.VideoCapture(video_path)
        if cap.isOpened():
            fps = cap.get(cv2.CAP_PROP_FPS)
            frame_count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
            duration_ms = int(frame_count / fps * 1000) if fps > 0 else 0
            cap.release()

            self.video_loaded.emit(video_path, duration_ms)
            self.update_time_display(0, duration_ms)
            self._update_timestamp_display(0)

    def toggle_playback(self):
        """切换播放/暂停"""
        if not self.video_thread:
            return

        if self.is_playing:
            self.video_thread.pause()
            self.play_button.setText("播放")
        else:
            if not self.video_thread.isRunning():
                self.video_thread.start()
            else:
                self.video_thread.resume()
            self.play_button.setText("暂停")

        self.is_playing = not self.is_playing

    def stop_playback(self):
        """停止播放"""
        if self.video_thread:
            self.video_thread.stop()
            self.video_thread = None

        self.is_playing = False
        self.play_button.setText("播放")
        self.progress_slider.setValue(0)
        self.update_time_display(0, 0)

    def _on_slider_pressed(self):
        """进度条被按下（开始拖动）"""
        self._slider_dragging = True
        # 暂停播放以便拖动
        if self.is_playing and self.video_thread:
            self.video_thread.pause()
    
    def _on_slider_released(self):
        """进度条被释放（结束拖动）"""
        if self.video_thread:
            position = self.progress_slider.value()
            duration = self.video_thread.get_duration_ms()
            position_ms = int(position / 100 * duration)
            self.video_thread.seek(position_ms)
            
            # 更新显示
            self.update_time_display(position_ms, duration)
            
        self._slider_dragging = False
        # 如果之前正在播放，恢复播放
        if self.is_playing and self.video_thread:
            self.video_thread.resume()
    
    def _on_slider_value_changed(self, value: int):
        """进度条值改变（拖动过程中）"""
        if self._slider_dragging and self.video_thread:
            # 拖动时实时更新时间显示
            duration = self.video_thread.get_duration_ms()
            position_ms = int(value / 100 * duration)
            self.update_time_display(position_ms, duration)
    
    def seek_video(self, position: int):
        """跳转视频（外部调用）"""
        if self.video_thread:
            duration = self.video_thread.get_duration_ms()
            position_ms = int(position / 100 * duration)
            self.video_thread.seek(position_ms)

    def change_speed(self, speed_text: str):
        """改变播放速度"""
        speed_map = {
            "0.25x": 0.25,
            "0.5x": 0.5,
            "1x": 1.0,
            "2x": 2.0,
            "4x": 4.0
        }
        speed = speed_map.get(speed_text, 1.0)
        if self.video_thread:
            self.video_thread.set_speed(speed)

    def on_frame_ready(self, frame: np.ndarray, position_ms: int):
        """帧准备好"""
        # 显示帧（包含雷达叠加）
        self.display_frame(frame, position_ms)

        # 更新进度（仅在非拖动状态下更新进度条）
        if self.video_thread and not self._slider_dragging:
            duration = self.video_thread.get_duration_ms()
            progress = int(position_ms / duration * 100) if duration > 0 else 0
            self.progress_slider.setValue(progress)

        # 节流发送position_changed信号（每50ms一次），避免主线程卡顿
        if abs(position_ms - self._last_reported_position_ms) >= self._position_report_interval_ms:
            self._last_reported_position_ms = position_ms
            self.position_changed.emit(position_ms)

        # 更新时间显示
        if self.video_thread:
            self.update_time_display(position_ms, self.video_thread.get_duration_ms())
            self._update_timestamp_display(position_ms)

    def on_playback_finished(self):
        """播放完成"""
        self.is_playing = False
        self.play_button.setText("播放")

    def display_frame(self, frame: np.ndarray, position_ms: int):
        """显示帧（包含雷达叠加）"""
        # 如果有叠加渲染器，应用渲染
        if self.overlay_renderer and hasattr(self.overlay_renderer, '_current_objects'):
            frame = self.overlay_renderer.render(
                frame, self.overlay_renderer._current_objects, self.overlay_renderer._current_time
            )

        rgb_image = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        h, w, ch = rgb_image.shape
        bytes_per_line = ch * w
        qt_image = QImage(rgb_image.data, w, h, bytes_per_line, QImage.Format_RGB888)
        pixmap = QPixmap.fromImage(qt_image)

        # 缩放到标签大小（使用FastTransformation提高性能）
        scaled_pixmap = pixmap.scaled(
            self.video_label.size(), Qt.KeepAspectRatio, Qt.FastTransformation
        )
        self.video_label.setPixmap(scaled_pixmap)

    def update_time_display(self, current_ms: int, total_ms: int):
        """更新时间显示"""
        current_str = self.format_time(current_ms)
        total_str = self.format_time(total_ms)
        self.time_label.setText(f"{current_str} / {total_str}")
    
    def _update_timestamp_display(self, position_ms: int):
        """更新绝对时间戳显示"""
        if self.video_start_time:
            from datetime import timedelta
            current_time = self.video_start_time + timedelta(milliseconds=position_ms)
            self.timestamp_label.setText(
                f"雷达时间: {current_time.strftime('%Y-%m-%d %H:%M:%S.%f')[:-3]}"
            )
        else:
            self.timestamp_label.setText("雷达时间: --")

    @staticmethod
    def format_time(ms: int) -> str:
        """格式化时间"""
        seconds = ms // 1000
        hours = seconds // 3600
        minutes = (seconds % 3600) // 60
        seconds = seconds % 60
        return f"{hours:02d}:{minutes:02d}:{seconds:02d}"
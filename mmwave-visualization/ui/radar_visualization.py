# -*- coding: utf-8 -*-
"""
毫米波雷达可视化主界面
"""
import sys
import os
from datetime import datetime, timedelta
from typing import Optional, List, Dict
from collections import OrderedDict

from PyQt5.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QSlider, QComboBox, QSpinBox, QDoubleSpinBox,
    QGroupBox, QTableWidget, QTableWidgetItem, QHeaderView, QSplitter,
    QFileDialog, QMessageBox, QDialog, QDateTimeEdit, QFrame, QScrollArea,
    QGridLayout, QProgressBar, QStatusBar, QLineEdit
)
from PyQt5.QtCore import Qt, QTimer, pyqtSignal, QThread, QMutex, QUrl
from PyQt5.QtGui import QImage, QPixmap, QFont, QColor, QPalette

import cv2
import numpy as np

# 添加服务模块路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from service.config import DatabaseConfig, RadarConfig
from service.data_access import DatabaseManager, RadarObject
from service.video_parser import VideoTimeParser, VideoPlayer
from service.radar_overlay import RadarOverlayRenderer, RadarOverlayConfig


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


class ObjectParameterPanel(QWidget):
    """
    Object参数显示面板
    
    所有Object上下排列，每个Object一行，参数横向排列（类似表格，可左右滑动）
    保留所有检测过的Object（不删除）
    """
    
    # 参数定义：显示名称、属性名、格式类型、单位（可选）
    PARAMS = [
        ("数据库ID", "id", None),
        ("扫描ID", "scan_id", None),
        ("时间戳", "timestamp", "datetime"),
        ("创建时间", "created_at", "datetime"),
        ("Object ID", "object_id", None),
        ("测量计数", "meas_counter", None),
        ("对象数量", "nof_objects", None),
        ("接口版本", "interface_version", None),
        ("纵向距离", "dist_long", ".2f", "m"),
        ("横向距离", "dist_lat", ".2f", "m"),
        ("纵向速度", "vrel_long", ".2f", "m/s"),
        ("横向速度", "vrel_lat", ".2f", "m/s"),
        ("纵向加速度", "arel_long", ".2f", "m/s²"),
        ("横向加速度", "arel_lat", ".2f", "m/s²"),
        ("RCS", "rcs", ".1f", "dBm²"),
        ("动态属性", "dyn_prop", "dyn_prop"),
        ("目标分类", "object_class", "object_class"),
        ("长度", "object_length", ".2f", "m"),
        ("宽度", "object_width", ".2f", "m"),
        ("方向角", "orientation_angle", ".1f", "°"),
        ("存在概率", "prob_of_exist", "prob_of_exist"),
        ("测量状态", "meas_state", "meas_state"),
        ("纵向距离RMS", "dist_long_rms", None),
        ("横向距离RMS", "dist_lat_rms", None),
        ("纵向速度RMS", "vrel_long_rms", None),
        ("横向速度RMS", "vrel_lat_rms", None),
        ("纵向加速度RMS", "arel_long_rms", None),
        ("横向加速度RMS", "arel_lat_rms", None),
        ("方向角RMS", "orientation_rms", None),
        ("碰撞预警", "collision_warning", None),
    ]
    
    def __init__(self, parent=None):
        super().__init__(parent)
        self.radar_config = RadarConfig()
        self.current_objects: List[RadarObject] = []
        self.all_object_ids: set = set()  # 记录所有出现过的Object ID
        self.object_widgets: Dict[int, QWidget] = {}  # Object ID -> 行Widget
        self.object_values: Dict[int, Dict[str, QLabel]] = {}  # Object ID -> {attr -> QLabel}
        
        # 保存每个Object上一次的数据（用于未检测时保留）
        self.last_object_data: Dict[int, RadarObject] = {}
        # 本次更新中数据有变化的Object ID
        self.changed_object_ids: set = set()
        # 本次新增的Object ID
        self.new_object_ids: set = set()
        
        self._init_ui()
    
    def _init_ui(self):
        """初始化UI"""
        self.main_layout = QVBoxLayout(self)
        self.main_layout.setContentsMargins(5, 5, 5, 5)
        self.main_layout.setSpacing(2)
        
        # 先创建Object列表区域（可滚动）
        self.scroll_area = QScrollArea()
        self.scroll_area.setWidgetResizable(True)
        self.scroll_area.setHorizontalScrollBarPolicy(Qt.ScrollBarAsNeeded)
        self.scroll_area.setVerticalScrollBarPolicy(Qt.ScrollBarAsNeeded)
        
        # 滚动内容容器
        self.scroll_content = QWidget()
        self.scroll_layout = QVBoxLayout(self.scroll_content)
        self.scroll_layout.setContentsMargins(0, 0, 0, 0)
        self.scroll_layout.setSpacing(0)
        self.scroll_layout.addStretch()  # 底部弹簧
        
        self.scroll_area.setWidget(self.scroll_content)
        
        # 创建表头区域（固定）- 在scroll_area创建之后
        header_widget = self._create_header()
        self.main_layout.addWidget(header_widget)
        
        self.main_layout.addWidget(self.scroll_area, 1)
    
    def _create_header(self) -> QWidget:
        """创建表头"""
        header_widget = QFrame()
        header_widget.setFrameStyle(QFrame.Box | QFrame.Raised)
        header_widget.setFixedHeight(35)
        header_widget.setStyleSheet("""
            QFrame {
                background-color: rgb(60, 60, 70);
                border: 1px solid rgb(100, 100, 100);
            }
            QLabel {
                color: white;
                font-weight: bold;
                font-size: 11px;
            }
        """)
        
        # 使用水平滚动区域包裹表头
        header_scroll = QScrollArea()
        header_scroll.setWidgetResizable(True)
        header_scroll.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)  # 表头不显示滚动条，与内容同步
        header_scroll.setVerticalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        header_scroll.setFrameShape(QFrame.NoFrame)
        header_scroll.setMaximumHeight(35)
        
        header_content = QWidget()
        header_layout = QHBoxLayout(header_content)
        header_layout.setContentsMargins(5, 2, 5, 2)
        header_layout.setSpacing(10)
        
        for param_name, attr, *rest in self.PARAMS:
            label = QLabel(param_name)
            label.setFixedWidth(100)
            label.setAlignment(Qt.AlignCenter)
            header_layout.addWidget(label)
        
        header_layout.addStretch()
        header_scroll.setWidget(header_content)
        
        # 保存表头滚动区域引用，用于与内容同步
        self.header_scroll = header_scroll
        self.header_content = header_content
        
        # 同步表头和内容的水平滚动
        self.scroll_area.horizontalScrollBar().valueChanged.connect(
            header_scroll.horizontalScrollBar().setValue
        )
        
        return header_scroll
    
    def update_objects(self, objects: List[RadarObject]):
        """
        更新显示的Objects
        
        1. 保留所有检测过的Object（不删除）
        2. 添加新检测到的Object，按object_id排序插入
        3. 更新当前检测到的Object值
        4. 未检测到的Object保留上一时间戳数据，并标记为非活跃
        5. 新增或数据变化的Object颜色突出
        """
        # 重置本次更新标记
        self.changed_object_ids = set()
        self.new_object_ids = set()
        
        # 获取当前Object IDs
        current_ids = set(obj.object_id for obj in objects)
        
        # 找出新出现的Object ID
        new_ids = current_ids - self.all_object_ids
        self.all_object_ids.update(current_ids)
        
        # 记录新增的Object ID
        self.new_object_ids = new_ids.copy()
        
        # 按排序顺序为新Object创建行
        for obj_id in sorted(new_ids):
            # 创建新的Object行
            widget = self._create_object_row(obj_id)
            self.object_widgets[obj_id] = widget
            
            # 找到正确的插入位置（保持object_id排序）
            insert_index = self._get_insert_index(obj_id)
            self.scroll_layout.insertWidget(insert_index, widget)
        
        # 更新当前检测到的Object值，检测数据变化
        for obj in objects:
            self._update_object_row(obj.object_id, obj, is_detected=True)
        
        # 将未检测到的Object标记为非活跃（保留上次数据）
        for obj_id in self.all_object_ids - current_ids:
            if obj_id in self.object_widgets:
                self._mark_row_inactive(obj_id)
        
        # 更新高亮显示
        self._update_highlight()
    
    def _get_insert_index(self, new_obj_id: int) -> int:
        """
        获取新Object行应该插入的位置索引
        保持object_id从小到大排序
        
        Args:
            new_obj_id: 新Object的ID
        
        Returns:
            插入位置索引
        """
        # 获取当前所有已显示的Object ID（不包括弹簧）
        displayed_ids = sorted(self.object_widgets.keys())
        
        # 找到第一个比new_obj_id大的ID的位置
        for i, obj_id in enumerate(displayed_ids):
            if obj_id > new_obj_id:
                return i
        
        # 如果没有更大的ID，插入到弹簧之前（即最后）
        return len(displayed_ids)
    
    def _create_object_row(self, object_id: int) -> QWidget:
        """创建单个Object的行"""
        widget = QFrame()
        widget.setFrameStyle(QFrame.Box)
        widget.setFixedHeight(32)
        widget.setStyleSheet("""
            QFrame {
                background-color: rgb(40, 40, 45);
                border: 1px solid rgb(80, 80, 80);
            }
            QLabel {
                color: white;
                font-size: 10px;
            }
        """)
        
        # 使用水平布局，所有参数横向排列
        layout = QHBoxLayout(widget)
        layout.setContentsMargins(5, 2, 5, 2)
        layout.setSpacing(10)
        
        # 存储值标签的引用
        value_labels = {}
        
        for param_name, attr, *rest in self.PARAMS:
            value_label = QLabel("-")
            value_label.setFixedWidth(100)
            value_label.setAlignment(Qt.AlignCenter)
            value_label.setObjectName(f"value_{attr}")
            
            # 根据参数类型设置特殊样式
            if attr == "object_id":
                value_label.setStyleSheet("font-weight: bold; color: #FFD700;")
            
            layout.addWidget(value_label)
            value_labels[attr] = value_label
        
        layout.addStretch()
        
        self.object_values[object_id] = value_labels
        return widget
    
    def _update_object_row(self, object_id: int, obj: RadarObject, is_detected: bool = True):
        """
        更新Object行的值
        
        Args:
            object_id: Object ID
            obj: 新的Object数据
            is_detected: 是否被检测到
        """
        if object_id not in self.object_values:
            return
        
        value_labels = self.object_values[object_id]
        
        # 检测数据是否变化
        has_changed = False
        if object_id in self.last_object_data:
            last_obj = self.last_object_data[object_id]
            has_changed = self._detect_data_change(last_obj, obj)
        elif object_id in self.new_object_ids:
            # 新增的Object，标记为有变化
            has_changed = True
        
        if has_changed:
            self.changed_object_ids.add(object_id)
        
        # 保存本次数据
        self.last_object_data[object_id] = obj
        
        for param_name, attr, *rest in self.PARAMS:
            if attr not in value_labels:
                continue
            
            format_type = rest[0] if rest else None
            unit = rest[1] if len(rest) > 1 else None
            
            value = getattr(obj, attr, None)
            value_text = self._format_value(value, format_type, attr)
            if unit:
                value_text = f"{value_text} {unit}"
            
            value_labels[attr].setText(value_text)
        
    
    def _detect_data_change(self, old_obj: RadarObject, new_obj: RadarObject) -> bool:
        """
        检测Object数据是否发生变化
        
        Args:
            old_obj: 上一时间戳的数据
            new_obj: 当前时间戳的数据
        
        Returns:
            True if data changed
        """
        # 检测关键参数变化
        key_attrs = ['dist_long', 'dist_lat', 'vrel_long', 'vrel_lat', 
                     'object_length', 'object_width', 'orientation_angle',
                     'dyn_prop', 'object_class']
        
        for attr in key_attrs:
            old_val = getattr(old_obj, attr, None)
            new_val = getattr(new_obj, attr, None)
            
            # 数值类型比较（考虑浮点误差）
            if isinstance(old_val, float) or isinstance(new_val, float):
                if old_val is None or new_val is None:
                    if old_val != new_val:
                        return True
                elif abs(old_val - new_val) > 0.01:
                    return True
            else:
                if old_val != new_val:
                    return True
        
        return False
    
    def _mark_row_inactive(self, object_id: int):
        """
        标记Object行为非活跃状态（未检测到）
        保留上次的数据，但改变样式
        
        Args:
            object_id: Object ID
        """
        if object_id not in self.object_widgets:
            return
        
        # 设置非活跃样式（灰色边框，保留数据）
        self.object_widgets[object_id].setStyleSheet("""
            QFrame {
                background-color: rgb(35, 35, 40);
                border: 1px solid rgb(70, 70, 70);
            }
            QLabel {
                color: rgb(150, 150, 150);
                font-size: 10px;
            }
        """)
    
    def _update_highlight(self):
        """
        更新高亮显示
        新增和有变化的Object用颜色突出
        """
        for obj_id in self.object_widgets:
            widget = self.object_widgets[obj_id]
            
            if obj_id in self.new_object_ids:
                # 新增的Object - 绿色高亮
                widget.setStyleSheet("""
                    QFrame {
                        background-color: rgb(30, 60, 30);
                        border: 2px solid rgb(0, 200, 0);
                    }
                    QLabel {
                        color: rgb(150, 255, 150);
                        font-size: 10px;
                    }
                """)
            elif obj_id in self.changed_object_ids:
                # 数据变化的Object - 蓝色高亮
                widget.setStyleSheet("""
                    QFrame {
                        background-color: rgb(30, 40, 60);
                        border: 2px solid rgb(100, 150, 255);
                    }
                    QLabel {
                        color: rgb(180, 200, 255);
                        font-size: 10px;
                    }
                """)
    
    def _clear_object_row(self, object_id: int):
        """清空Object行的值（Object未检测到）"""
        if object_id not in self.object_values:
            return
        
        value_labels = self.object_values[object_id]
        
        for param_name, attr, *rest in self.PARAMS:
            if attr in value_labels:
                value_labels[attr].setText("-")
        
        # 重置行样式
        if object_id in self.object_widgets:
            self.object_widgets[object_id].setStyleSheet("""
                QFrame {
                    background-color: rgb(30, 30, 35);
                    border: 1px solid rgb(60, 60, 60);
                }
                QLabel {
                    color: gray;
                    font-size: 10px;
                }
            """)
    
    def _update_row_style(self, object_id: int, dyn_prop: int):
        """根据动态属性更新行样式"""
        if object_id not in self.object_widgets:
            return
        
        # 获取动态属性对应的颜色
        if dyn_prop in self.radar_config.DYN_PROP_VALUES:
            color = self.radar_config.DYN_PROP_VALUES[dyn_prop][1]
            bg_color = f"rgb({color[2] // 3}, {color[1] // 3}, {color[0] // 3})"  # 深色背景
            border_color = f"rgb({color[2]}, {color[1]}, {color[0]})"
        else:
            bg_color = "rgb(40, 40, 45)"
            border_color = "rgb(80, 80, 80)"
        
        self.object_widgets[object_id].setStyleSheet(f"""
            QFrame {{
                background-color: {bg_color};
                border: 1px solid {border_color};
            }}
            QLabel {{
                color: white;
                font-size: 10px;
            }}
        """)
    
    def _format_value(self, value, format_type: str, attr: str) -> str:
        """格式化参数值"""
        if value is None:
            return "-"
        
        if format_type == "datetime":
            if isinstance(value, datetime):
                return value.strftime("%H:%M:%S.%f")[:-3]
            return str(value)
        
        if format_type == "dyn_prop":
            result = self.radar_config.DYN_PROP_VALUES.get(int(value))
            return result[0] if isinstance(result, tuple) else str(result)
        
        if format_type == "object_class":
            return self.radar_config.OBJECT_CLASS_VALUES.get(int(value), str(value))
        
        if format_type == "prob_of_exist":
            return self.radar_config.PROB_OF_EXIST_VALUES.get(int(value), str(value))
        
        if format_type == "meas_state":
            return self.radar_config.MEAS_STATE_VALUES.get(int(value), str(value))
        
        if format_type and format_type.startswith("."):
            return f"{value:{format_type}}"
        
        return str(value)
    
    def clear(self):
        """清除所有显示"""
        for widget in self.object_widgets.values():
            widget.deleteLater()
        self.object_widgets.clear()
        self.object_values.clear()
        self.all_object_ids.clear()


class VideoTimeSettingDialog(QDialog):
    """视频开始时间设置对话框"""
    
    def __init__(self, filename: str, parent=None):
        super().__init__(parent)
        self.setWindowTitle("设置视频开始时间")
        self.setMinimumWidth(400)
        
        layout = QVBoxLayout(self)
        
        # 文件名显示
        layout.addWidget(QLabel(f"视频文件: {os.path.basename(filename)}"))
        
        # 尝试解析的文件名时间和文件修改时间推算时间
        parser = VideoTimeParser()
        parsed_time = parser.parse_from_filename(filename)
        file_time = parser.parse_from_filesystem(filename)
        
        if parsed_time:
            layout.addWidget(QLabel(f"从文件名解析: {parsed_time.strftime('%Y-%m-%d %H:%M:%S')}"))
        if file_time:
            layout.addWidget(QLabel(f"从文件修改时间推算: {file_time.strftime('%Y-%m-%d %H:%M:%S')}"))
        
        # 时间选择器
        layout.addWidget(QLabel("请设置视频实际开始录制时间:"))
        
        self.datetime_edit = QDateTimeEdit()
        self.datetime_edit.setCalendarPopup(True)
        self.datetime_edit.setDisplayFormat("yyyy-MM-dd HH:mm:ss.zzz")
        self.datetime_edit.setDateTime(
            parsed_time if parsed_time else (file_time if file_time else datetime.now())
        )
        layout.addWidget(self.datetime_edit)
        
        # 按钮
        btn_layout = QHBoxLayout()
        ok_btn = QPushButton("确定")
        ok_btn.clicked.connect(self.accept)
        cancel_btn = QPushButton("取消")
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(ok_btn)
        btn_layout.addWidget(cancel_btn)
        layout.addLayout(btn_layout)
    
    def get_datetime(self) -> datetime:
        """获取设置的时间"""
        return self.datetime_edit.dateTime().toPyDateTime()


class RadarVisualizationWindow(QMainWindow):
    """毫米波雷达可视化主窗口"""
    
    def __init__(self):
        super().__init__()
        
        # 配置
        self.db_config = DatabaseConfig()
        self.radar_config = RadarConfig()
        self.overlay_config = RadarOverlayConfig()
        
        # 数据库管理器
        self.db_manager: Optional[DatabaseManager] = None
        
        # 视频相关
        self.video_thread: Optional[VideoThread] = None
        self.video_path: Optional[str] = None
        self.video_start_time: Optional[datetime] = None
        self.video_time_parser = VideoTimeParser()
        
        # 雷达数据
        self.current_scan_id: Optional[int] = None
        self.radar_objects_by_time: Dict[datetime, List[RadarObject]] = {}
        self.radar_objects_by_meas: Dict[int, List[RadarObject]] = {}
        self.all_timestamps: List[datetime] = []
        self.all_meas_counters: List[int] = []
        
        # 渲染器
        self.overlay_renderer = RadarOverlayRenderer(self.overlay_config)
        
        # 播放状态
        self.is_playing = False
        self.current_position_ms = 0
        
        self._init_ui()
        self._connect_signals()
    
    def _init_ui(self):
        """初始化UI"""
        self.setWindowTitle("毫米波雷达可视化系统")
        self.setMinimumSize(1400, 900)
        
        # 中央部件
        central = QWidget()
        self.setCentralWidget(central)
        main_layout = QVBoxLayout(central)
        
        # 顶部控制栏
        top_panel = self._create_top_panel()
        main_layout.addWidget(top_panel)
        
        # 主内容区域
        splitter = QSplitter(Qt.Vertical)
        
        # 视频显示区域
        video_widget = self._create_video_widget()
        splitter.addWidget(video_widget)
        
        # Object参数面板
        self.object_panel = ObjectParameterPanel()
        self.object_panel.setMinimumHeight(300)
        self.object_panel.setMaximumHeight(400)
        splitter.addWidget(self.object_panel)
        
        # 设置分割比例
        splitter.setSizes([600, 300])
        
        main_layout.addWidget(splitter, 1)
        
        # 底部播放控制
        control_panel = self._create_control_panel()
        main_layout.addWidget(control_panel)
        
        # 状态栏
        self.status_bar = QStatusBar()
        self.setStatusBar(self.status_bar)
        self.status_bar.showMessage("就绪")
    
    def _create_top_panel(self) -> QWidget:
        """创建顶部控制面板"""
        panel = QFrame()
        panel.setFrameStyle(QFrame.StyledPanel)
        layout = QHBoxLayout(panel)
        
        # 数据库连接
        db_group = QGroupBox("数据库连接")
        db_layout = QHBoxLayout(db_group)
        
        self.db_host_edit = QLineEdit(self.db_config.host)
        self.db_host_edit.setPlaceholderText("主机")
        self.db_host_edit.setMaximumWidth(100)
        
        self.db_port_spin = QSpinBox()
        self.db_port_spin.setRange(1, 65535)
        self.db_port_spin.setValue(self.db_config.port)
        self.db_port_spin.setMaximumWidth(80)
        
        self.db_user_edit = QLineEdit(self.db_config.user)
        self.db_user_edit.setPlaceholderText("用户名")
        self.db_user_edit.setMaximumWidth(80)
        
        self.db_pass_edit = QLineEdit()
        self.db_pass_edit.setPlaceholderText("密码")
        self.db_pass_edit.setEchoMode(QLineEdit.Password)
        self.db_pass_edit.setMaximumWidth(100)
        
        self.db_name_edit = QLineEdit(self.db_config.database)
        self.db_name_edit.setPlaceholderText("数据库名")
        self.db_name_edit.setMaximumWidth(100)
        
        self.connect_btn = QPushButton("连接")
        self.connect_btn.clicked.connect(self._on_connect_db)
        
        db_layout.addWidget(QLabel("主机:"))
        db_layout.addWidget(self.db_host_edit)
        db_layout.addWidget(QLabel("端口:"))
        db_layout.addWidget(self.db_port_spin)
        db_layout.addWidget(QLabel("用户:"))
        db_layout.addWidget(self.db_user_edit)
        db_layout.addWidget(QLabel("密码:"))
        db_layout.addWidget(self.db_pass_edit)
        db_layout.addWidget(QLabel("数据库:"))
        db_layout.addWidget(self.db_name_edit)
        db_layout.addWidget(self.connect_btn)
        
        layout.addWidget(db_group)
        
        # 扫描记录选择
        scan_group = QGroupBox("扫描记录")
        scan_layout = QHBoxLayout(scan_group)
        
        self.scan_combo = QComboBox()
        self.scan_combo.setMinimumWidth(200)
        self.scan_combo.currentIndexChanged.connect(self._on_scan_selected)
        
        scan_layout.addWidget(QLabel("扫描记录:"))
        scan_layout.addWidget(self.scan_combo)
        
        layout.addWidget(scan_group)
        
        # 视频选择
        video_group = QGroupBox("视频")
        video_layout = QHBoxLayout(video_group)
        
        self.select_video_btn = QPushButton("选择视频")
        self.select_video_btn.clicked.connect(self._on_select_video)
        
        self.video_info_label = QLabel("未选择视频")
        self.video_info_label.setMinimumWidth(200)
        
        self.set_time_btn = QPushButton("设置开始时间")
        self.set_time_btn.clicked.connect(self._on_set_video_time)
        self.set_time_btn.setEnabled(False)
        
        video_layout.addWidget(self.select_video_btn)
        video_layout.addWidget(self.video_info_label)
        video_layout.addWidget(self.set_time_btn)
        
        layout.addWidget(video_group)
        
        return panel
    
    def _create_video_widget(self) -> QWidget:
        """创建视频显示区域"""
        widget = QWidget()
        layout = QVBoxLayout(widget)
        layout.setContentsMargins(0, 0, 0, 0)
        
        # 视频显示标签
        self.video_label = QLabel()
        self.video_label.setAlignment(Qt.AlignCenter)
        self.video_label.setMinimumSize(800, 500)
        self.video_label.setStyleSheet("background-color: #1a1a2e;")
        self.video_label.setText("请选择视频文件")
        self.video_label.setFont(QFont("Arial", 16))
        
        layout.addWidget(self.video_label)
        
        return widget
    
    def _create_control_panel(self) -> QWidget:
        """创建播放控制面板"""
        panel = QFrame()
        panel.setFrameStyle(QFrame.StyledPanel)
        layout = QVBoxLayout(panel)
        
        # 进度条
        progress_layout = QHBoxLayout()
        
        self.time_label = QLabel("00:00:00")
        self.time_label.setMinimumWidth(80)
        
        self.progress_slider = QSlider(Qt.Horizontal)
        self.progress_slider.setRange(0, 1000)
        self.progress_slider.setValue(0)
        self.progress_slider.sliderMoved.connect(self._on_seek)
        self.progress_slider.sliderPressed.connect(self._on_slider_pressed)
        self.progress_slider.sliderReleased.connect(self._on_slider_released)
        
        self.duration_label = QLabel("00:00:00")
        self.duration_label.setMinimumWidth(80)
        
        progress_layout.addWidget(self.time_label)
        progress_layout.addWidget(self.progress_slider)
        progress_layout.addWidget(self.duration_label)
        
        layout.addLayout(progress_layout)
        
        # 控制按钮
        control_layout = QHBoxLayout()
        
        self.play_btn = QPushButton("播放")
        self.play_btn.clicked.connect(self._on_play_pause)
        self.play_btn.setEnabled(False)
        
        self.stop_btn = QPushButton("停止")
        self.stop_btn.clicked.connect(self._on_stop)
        self.stop_btn.setEnabled(False)
        
        self.speed_label = QLabel("播放速度:")
        self.speed_combo = QComboBox()
        self.speed_combo.addItems(["0.25x", "0.5x", "1.0x", "1.5x", "2.0x", "4.0x"])
        self.speed_combo.setCurrentIndex(2)
        self.speed_combo.currentIndexChanged.connect(self._on_speed_change)
        
        self.frame_info_label = QLabel("帧: 0/0")
        
        control_layout.addStretch()
        control_layout.addWidget(self.play_btn)
        control_layout.addWidget(self.stop_btn)
        control_layout.addSpacing(20)
        control_layout.addWidget(self.speed_label)
        control_layout.addWidget(self.speed_combo)
        control_layout.addSpacing(20)
        control_layout.addWidget(self.frame_info_label)
        control_layout.addStretch()
        
        layout.addLayout(control_layout)
        
        return panel
    
    def _connect_signals(self):
        """连接信号"""
        self._slider_pressed = False
    
    def _on_connect_db(self):
        """连接数据库"""
        config = DatabaseConfig(
            host=self.db_host_edit.text(),
            port=self.db_port_spin.value(),
            user=self.db_user_edit.text(),
            password=self.db_pass_edit.text(),
            database=self.db_name_edit.text(),
        )
        
        self.db_manager = DatabaseManager(config)
        
        if self.db_manager.connect():
            self.status_bar.showMessage("数据库连接成功", 3000)
            self._load_scan_list()
        else:
            QMessageBox.warning(self, "错误", "数据库连接失败，请检查配置")
    
    def _load_scan_list(self):
        """加载扫描记录列表"""
        if not self.db_manager:
            return
        
        scans = self.db_manager.get_scan_list()
        self.scan_combo.clear()
        
        for scan in scans:
            text = f"ID:{scan['id']} - {scan['file_name']} ({scan['objects_stored']} objects)"
            self.scan_combo.addItem(text, scan['id'])
    
    def _on_scan_selected(self, index: int):
        """选择扫描记录"""
        if index < 0:
            return
        
        self.current_scan_id = self.scan_combo.currentData()
        
        if not self.current_scan_id:
            return
        
        # 加载雷达数据
        self._load_radar_data()
    
    def _load_radar_data(self):
        """加载雷达数据"""
        if not self.db_manager or not self.current_scan_id:
            return
        
        self.status_bar.showMessage("正在加载雷达数据...")
        QApplication.processEvents()
        
        # 获取时间范围
        time_range = self.db_manager.get_time_range(self.current_scan_id)
        
        if time_range:
            start_time, end_time = time_range
            self.status_bar.showMessage(
                f"数据时间范围: {start_time} ~ {end_time}"
            )
        
        # 获取所有Object按时间分组（用于时间点查询）
        self.radar_objects_by_time = self.db_manager.get_all_objects_grouped(
            self.current_scan_id
        )
        
        # 提取所有时间戳
        self.all_timestamps = sorted(self.radar_objects_by_time.keys())
        
        # 按测量计数器分组
        self.all_meas_counters = self.db_manager.get_measurement_counters(
            self.current_scan_id
        )
        
        self.radar_objects_by_meas = {}
        for mc in self.all_meas_counters:
            self.radar_objects_by_meas[mc] = self.db_manager.get_objects_by_meas_counter(
                self.current_scan_id, mc
            )
        
        # 获取所有Object的轨迹数据（用于插值）
        self.object_trajectories = self.db_manager.get_object_trajectories(
            self.current_scan_id
        )
        
        # 设置轨迹数据到渲染器
        self.overlay_renderer.set_trajectories(self.object_trajectories)
        
        # 获取所有Object ID列表
        self.all_object_ids = self.db_manager.get_all_object_ids(self.current_scan_id)
        
        self.status_bar.showMessage(
            f"已加载 {len(self.all_timestamps)} 个时间点, "
            f"{len(self.all_meas_counters)} 个测量周期, "
            f"{len(self.object_trajectories)} 个Object轨迹"
        )
    
    def _on_select_video(self):
        """选择视频文件"""
        file_path, _ = QFileDialog.getOpenFileName(
            self, "选择视频文件", "",
            "视频文件 (*.mp4 *.avi *.mkv *.mov *.wmv);;所有文件 (*)"
        )
        
        if not file_path:
            return
        
        self.video_path = file_path
        
        # 尝试解析开始时间
        success, parsed_time = self.video_time_parser.set_video(file_path)
        source = self.video_time_parser.get_source()
        source_text = ""
        if source == "filename":
            source_text = "(来自文件名)"
        elif source == "metadata":
            source_text = "(来自视频元数据)"
        elif source == "filesystem":
            source_text = "(根据文件修改时间和视频时长推算)"
        elif source == "manual":
            source_text = "(手动设置)"
        
        if success and parsed_time:
            self.video_start_time = parsed_time
            self.video_info_label.setText(
                f"{os.path.basename(file_path)}\n开始时间: {parsed_time} {source_text}"
            )
        else:
            self.video_info_label.setText(
                f"{os.path.basename(file_path)}\n无法解析开始时间"
            )
        
        self.set_time_btn.setEnabled(True)
        self.play_btn.setEnabled(True)
        self.stop_btn.setEnabled(True)
        
        # 获取视频信息
        video_info = self.video_time_parser.get_video_info(file_path)
        duration = video_info['duration']
        self.duration_label.setText(self._format_time(int(duration * 1000)))
        self.frame_info_label.setText(f"帧: 0/{video_info['frame_count']}")
        
        # 初始化视频线程
        self._init_video_thread()
    
    def _init_video_thread(self):
        """初始化视频播放线程"""
        if self.video_thread:
            self.video_thread.stop()
        
        self.video_thread = VideoThread(self.video_path)
        self.video_thread.frame_ready.connect(self._on_frame_ready)
        self.video_thread.playback_finished.connect(self._on_playback_finished)
    
    def _on_set_video_time(self):
        """设置视频开始时间"""
        if not self.video_path:
            return
        
        dialog = VideoTimeSettingDialog(self.video_path, self)
        if dialog.exec_() == QDialog.Accepted:
            self.video_start_time = dialog.get_datetime()
            self.video_time_parser.set_start_time(self.video_start_time)
            self.video_info_label.setText(
                f"{os.path.basename(self.video_path)}\n开始时间: {self.video_start_time}"
            )
    
    def _on_play_pause(self):
        """播放/暂停"""
        if not self.video_thread:
            return
        
        if self.is_playing:
            self.video_thread.pause()
            self.play_btn.setText("播放")
            self.is_playing = False
        else:
            if not self.video_thread.isRunning():
                self.video_thread.start()
            else:
                self.video_thread.resume()
            self.play_btn.setText("暂停")
            self.is_playing = True
    
    def _on_stop(self):
        """停止播放"""
        if self.video_thread:
            self.video_thread.stop()
            self._init_video_thread()
        
        self.is_playing = False
        self.play_btn.setText("播放")
        self.progress_slider.setValue(0)
        self.time_label.setText("00:00:00")
    
    def _on_speed_change(self, index: int):
        """改变播放速度"""
        speeds = [0.25, 0.5, 1.0, 1.5, 2.0, 4.0]
        speed = speeds[index]
        
        if self.video_thread:
            self.video_thread.set_speed(speed)
    
    def _on_seek(self, value: int):
        """跳转播放位置"""
        if not self.video_thread or not self.video_thread.total_frames:
            return
        
        # 计算目标帧
        target_frame = int(value / 1000 * self.video_thread.total_frames)
        
        if self.video_thread.isRunning():
            self.video_thread.seek_frame(target_frame)
        else:
            # 直接读取并显示帧
            cap = cv2.VideoCapture(self.video_path)
            cap.set(cv2.CAP_PROP_POS_FRAMES, target_frame)
            ret, frame = cap.read()
            cap.release()
            
            if ret:
                self._display_frame(frame, int(target_frame / self.video_thread.fps * 1000))
    
    def _on_slider_pressed(self):
        """进度条按下"""
        self._slider_pressed = True
    
    def _on_slider_released(self):
        """进度条释放"""
        self._slider_pressed = False
    
    def _on_frame_ready(self, frame: np.ndarray, position_ms: int):
        """帧准备好"""
        self._display_frame(frame, position_ms)
    
    def _display_frame(self, frame: np.ndarray, position_ms: int):
        """显示帧"""
        # 更新进度
        if not self._slider_pressed and self.video_thread:
            progress = int(self.video_thread.get_progress() * 1000)
            self.progress_slider.setValue(progress)
        
        self.current_position_ms = position_ms
        self.time_label.setText(self._format_time(position_ms))
        
        # 更新帧信息
        if self.video_thread:
            self.frame_info_label.setText(
                f"帧: {self.video_thread.current_frame}/{self.video_thread.total_frames}"
            )
        
        # 计算当前视频时间
        current_time = None
        if self.video_start_time:
            current_time = self.video_start_time + timedelta(milliseconds=position_ms)
        
        # 获取当前时间的雷达数据（使用轨迹插值）
        current_objects = self._get_objects_at_video_time(position_ms)
        
        # 更新Object参数面板
        self.object_panel.update_objects(current_objects)
        
        # 渲染雷达叠加（传入当前时间用于插值）
        frame = self.overlay_renderer.render(frame, current_objects, current_time)
        
        # 转换为Qt图像
        h, w, ch = frame.shape
        bytes_per_line = ch * w
        
        if ch == 3:
            q_img = QImage(frame.data, w, h, bytes_per_line, QImage.Format_BGR888)
        else:
            q_img = QImage(frame.data, w, h, bytes_per_line, QImage.Format_RGBA8888)
        
        # 缩放显示
        pixmap = QPixmap.fromImage(q_img)
        scaled = pixmap.scaled(
            self.video_label.size(),
            Qt.KeepAspectRatio,
            Qt.SmoothTransformation
        )
        
        self.video_label.setPixmap(scaled)
    
    def _get_objects_at_video_time(self, position_ms: int) -> List[RadarObject]:
        """获取视频当前时间对应的雷达数据"""
        if not self.video_start_time:
            return []

        current_time = self.video_start_time + timedelta(milliseconds=position_ms)

        # 优先使用轨迹插值获取当前时间点的Object状态
        if hasattr(self, 'object_trajectories') and self.object_trajectories:
            interpolated_objects = self.overlay_renderer.get_objects_at_time(current_time)
            if interpolated_objects:
                return interpolated_objects

        # 如果没有轨迹插值结果，则使用最接近的原始时间戳
        if not self.all_timestamps:
            return []

        idx = self._binary_search_timestamp(current_time)
        if idx < 0 or idx >= len(self.all_timestamps):
            return []

        closest_time = self.all_timestamps[idx]
        return self.radar_objects_by_time.get(closest_time, [])
    
    def _binary_search_timestamp(self, target: datetime) -> int:
        """二分查找最近的时间戳索引"""
        if not self.all_timestamps:
            return -1
        
        left, right = 0, len(self.all_timestamps) - 1
        
        while left < right:
            mid = (left + right) // 2
            if self.all_timestamps[mid] < target:
                left = mid + 1
            else:
                right = mid
        
        # 检查是左边还是右边更近
        if left > 0:
            left_diff = abs((self.all_timestamps[left] - target).total_seconds())
            prev_diff = abs((self.all_timestamps[left - 1] - target).total_seconds())
            if prev_diff < left_diff:
                return left - 1
        
        return left
    
    def _on_playback_finished(self):
        """播放完成"""
        self.is_playing = False
        self.play_btn.setText("播放")
        self.status_bar.showMessage("播放完成", 3000)
    
    def _format_time(self, ms: int) -> str:
        """格式化时间显示"""
        s = ms // 1000
        h = s // 3600
        m = (s % 3600) // 60
        s = s % 60
        return f"{h:02d}:{m:02d}:{s:02d}"
    
    def closeEvent(self, event):
        """关闭事件"""
        if self.video_thread:
            self.video_thread.stop()
        
        if self.db_manager:
            self.db_manager.disconnect()
        
        event.accept()


def main():
    """主函数"""
    app = QApplication(sys.argv)
    
    # 设置样式
    app.setStyle('Fusion')
    
    # 深色主题
    palette = QPalette()
    palette.setColor(QPalette.Window, QColor(53, 53, 53))
    palette.setColor(QPalette.WindowText, Qt.white)
    palette.setColor(QPalette.Base, QColor(25, 25, 25))
    palette.setColor(QPalette.AlternateBase, QColor(53, 53, 53))
    palette.setColor(QPalette.ToolTipBase, Qt.white)
    palette.setColor(QPalette.ToolTipText, Qt.white)
    palette.setColor(QPalette.Text, Qt.white)
    palette.setColor(QPalette.Button, QColor(53, 53, 53))
    palette.setColor(QPalette.ButtonText, Qt.white)
    palette.setColor(QPalette.BrightText, Qt.red)
    palette.setColor(QPalette.Link, QColor(42, 130, 218))
    palette.setColor(QPalette.Highlight, QColor(42, 130, 218))
    palette.setColor(QPalette.HighlightedText, Qt.black)
    app.setPalette(palette)
    
    window = RadarVisualizationWindow()
    window.show()
    
    sys.exit(app.exec_())


if __name__ == "__main__":
    main()

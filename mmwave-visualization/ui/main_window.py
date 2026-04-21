# -*- coding: utf-8 -*-
"""
毫米波雷达可视化主窗口
"""
import sys
import os
from datetime import datetime, timedelta
from typing import Optional, List, Dict

from PyQt5.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QSlider, QComboBox, QSpinBox, QDoubleSpinBox,
    QGroupBox, QTableWidget, QTableWidgetItem, QHeaderView, QSplitter,
    QFileDialog, QMessageBox, QDialog, QDateTimeEdit, QFrame, QScrollArea,
    QGridLayout, QProgressBar, QStatusBar, QLineEdit
)
from PyQt5.QtCore import Qt, QTimer, pyqtSignal, QThread, QMutex
from PyQt5.QtGui import QImage, QPixmap, QFont, QColor, QPalette

import cv2
import numpy as np

# 添加服务模块路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from config.config import DatabaseConfig, LidarConfig
from service.data_access import DatabaseManager, LidarObject
from service.video_parser import VideoTimeParser
from service.lidar_overlay import LidarOverlayRenderer, LidarOverlayConfig
from ui.video_player_widget import VideoPlayerWidget
from ui.parameter_panel_widget import ObjectParameterPanel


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


class LidarVisualizationWindow(QMainWindow):
    """毫米波雷达可视化主窗口"""

    def __init__(self):
        super().__init__()

        # 配置
        self.db_config = DatabaseConfig()
        self.lidar_config = LidarConfig()
        self.overlay_config = LidarOverlayConfig()

        # 数据库管理器
        self.db_manager: Optional[DatabaseManager] = None

        # 视频相关
        self.video_path: Optional[str] = None
        self.video_start_time: Optional[datetime] = None
        self.video_time_parser = VideoTimeParser()

        # 雷达数据
        self.current_scan_id: Optional[int] = None
        self.lidar_objects_by_time: Dict[datetime, List[LidarObject]] = {}
        self.lidar_objects_by_meas: Dict[int, List[LidarObject]] = {}
        self.all_timestamps: List[datetime] = []
        self.all_meas_counters: List[int] = []

        # 渲染器
        self.overlay_renderer = LidarOverlayRenderer(self.overlay_config)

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

        # 视频播放器组件
        self.video_player = VideoPlayerWidget()
        self.video_player.set_overlay_renderer(self.overlay_renderer)
        self.video_player.video_loaded.connect(self._on_video_loaded)
        self.video_player.position_changed.connect(self._on_video_position_changed)
        splitter.addWidget(self.video_player)

        # Object参数面板
        self.object_panel = ObjectParameterPanel()
        self.object_panel.setMinimumHeight(300)
        self.object_panel.setMaximumHeight(400)
        splitter.addWidget(self.object_panel)

        # 设置分割比例
        splitter.setSizes([600, 300])

        main_layout.addWidget(splitter, 1)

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

    def _connect_signals(self):
        """连接信号"""
        pass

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
        self._load_lidar_data()
        
        # 显示当前选择的scan_id
        self.status_bar.showMessage(f"已选择扫描记录 ID: {self.current_scan_id}，请手动选择对应的视频文件", 3000)

    def _load_lidar_data(self):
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
        self.lidar_objects_by_time = self.db_manager.get_all_objects_grouped(
            self.current_scan_id
        )

        # 提取所有时间戳
        self.all_timestamps = sorted(self.lidar_objects_by_time.keys())

        # 按测量计数器分组
        self.all_meas_counters = self.db_manager.get_measurement_counters(
            self.current_scan_id
        )

        self.lidar_objects_by_meas = {}
        for mc in self.all_meas_counters:
            self.lidar_objects_by_meas[mc] = self.db_manager.get_objects_by_meas_counter(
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
        self.video_player.load_video(file_path)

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

    def _on_video_loaded(self, video_path: str, duration_ms: int):
        """视频加载完成"""
        self.video_path = video_path
        self.video_duration_ms = duration_ms

        # 如果还没有设置视频开始时间，尝试自动解析
        if not self.video_start_time:
            try:
                success, parsed_time = self.video_time_parser.set_video(video_path)
                if success and parsed_time:
                    self.video_start_time = parsed_time
                    self.video_info_label.setText(
                        f"{os.path.basename(video_path)}\n开始时间: {self.video_start_time}"
                    )
            except Exception as e:
                print(f"自动解析视频时间失败: {e}")

        # 如果有雷达数据，立即更新显示
        if self.current_scan_id and self.video_start_time:
            self._on_video_position_changed(0)

    def _on_video_position_changed(self, position_ms: int):
        """视频位置改变"""
        self.current_position_ms = position_ms

        # 计算当前视频时间
        current_time = None
        if self.video_start_time:
            current_time = self.video_start_time + timedelta(milliseconds=position_ms)

        # 获取当前时间的雷达数据（使用轨迹插值）
        current_objects = self._get_objects_at_video_time(position_ms)

        # 更新Object参数面板
        self.object_panel.update_objects(current_objects)

        # 设置当前对象到渲染器
        self.overlay_renderer.set_current_objects(current_objects, current_time)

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

    def _get_objects_at_video_time(self, position_ms: int) -> List[LidarObject]:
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
        return self.lidar_objects_by_time.get(closest_time, [])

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

    def closeEvent(self, event):
        """关闭事件"""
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

    window = LidarVisualizationWindow()
    window.show()

    sys.exit(app.exec_())
"""
毫米波雷达可视化主窗口
"""
import sys
import os
import bisect
from datetime import datetime, timedelta
from typing import Optional, List, Dict

from PyQt5.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QComboBox, QSpinBox, QLineEdit,
    QGroupBox, QFrame, QSplitter, QFileDialog, QMessageBox, QDialog,
    QDateTimeEdit, QStatusBar
)
from PyQt5.QtCore import Qt, QTimer
from PyQt5.QtGui import QPalette, QColor

# 添加服务模块路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from config.config import DatabaseConfig
from service.data_access import DatabaseManager, LidarObject
from service.video_parser import VideoTimeParser
from service.lidar_overlay import LidarOverlayRenderer, LidarOverlayConfig
from ui.video_player_widget import VideoPlayerWidget


class VideoTimeSettingDialog(QDialog):
    """视频开始时间设置对话框"""

    def __init__(self, filename: str, parent=None):
        super().__init__(parent)
        self.setWindowTitle("设置视频开始时间")
        self.setMinimumWidth(400)

        layout = QVBoxLayout(self)
        layout.addWidget(QLabel(f"视频文件: {os.path.basename(filename)}"))

        parser = VideoTimeParser()
        parsed_time = parser.parse_from_filename(filename)
        file_time = parser.parse_from_filesystem(filename)

        if parsed_time:
            layout.addWidget(QLabel(f"从文件名解析: {parsed_time.strftime('%Y-%m-%d %H:%M:%S')}"))
        if file_time:
            layout.addWidget(QLabel(f"从文件修改时间推算: {file_time.strftime('%Y-%m-%d %H:%M:%S')}"))

        layout.addWidget(QLabel("请设置视频实际开始录制时间:"))

        self.datetime_edit = QDateTimeEdit()
        self.datetime_edit.setCalendarPopup(True)
        self.datetime_edit.setDisplayFormat("yyyy-MM-dd HH:mm:ss.zzz")
        self.datetime_edit.setDateTime(
            parsed_time if parsed_time else (file_time if file_time else datetime.now())
        )
        layout.addWidget(self.datetime_edit)

        btn_layout = QHBoxLayout()
        ok_btn = QPushButton("确定")
        ok_btn.clicked.connect(self.accept)
        cancel_btn = QPushButton("取消")
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(ok_btn)
        btn_layout.addWidget(cancel_btn)
        layout.addLayout(btn_layout)

    def get_datetime(self) -> datetime:
        return self.datetime_edit.dateTime().toPyDateTime()


class LidarVisualizationWindow(QMainWindow):
    """毫米波雷达可视化主窗口"""

    def __init__(self):
        super().__init__()

        self.db_config = DatabaseConfig()
        self.overlay_config = LidarOverlayConfig()

        self.db_manager: Optional[DatabaseManager] = None

        self.video_path: Optional[str] = None
        self.video_start_time: Optional[datetime] = None
        self.video_time_parser = VideoTimeParser()

        self.current_scan_id: Optional[int] = None
        self.lidar_objects_by_time: Dict[datetime, List[LidarObject]] = {}
        self.all_timestamps: List[datetime] = []

        self.overlay_renderer = LidarOverlayRenderer(self.overlay_config)

        self.is_playing = False
        self.current_position_ms = 0

        self._radar_refresh_timer = QTimer()
        self._radar_refresh_timer.timeout.connect(self._refresh_radar_data)
        self._radar_refresh_timer.setInterval(50)

        self._pending_position_ms = 0
        self._last_processed_position_ms = -1

        self._current_db_timestamp: Optional[datetime] = None
        self._timestamp_switch_threshold_ms = 0  # 50ms滞后阈值，防止时间戳抖动

        self._init_ui()

    def _init_ui(self):
        self.setWindowTitle("毫米波雷达可视化系统")
        self.setMinimumSize(1400, 900)

        central = QWidget()
        self.setCentralWidget(central)
        main_layout = QVBoxLayout(central)

        top_panel = self._create_top_panel()
        main_layout.addWidget(top_panel)

        splitter = QSplitter(Qt.Vertical)

        self.video_player = VideoPlayerWidget()
        self.video_player.set_overlay_renderer(self.overlay_renderer)
        self.video_player.video_loaded.connect(self._on_video_loaded)
        self.video_player.position_changed.connect(self._on_video_position_changed)
        splitter.addWidget(self.video_player)

        splitter.setSizes([700, 200])
        main_layout.addWidget(splitter, 1)

        self.status_bar = QStatusBar()
        self.setStatusBar(self.status_bar)
        self.status_bar.showMessage("就绪")

    def _create_top_panel(self) -> QWidget:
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

    def _on_connect_db(self):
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
        if not self.db_manager:
            return

        scans = self.db_manager.get_scan_list()
        self.scan_combo.clear()

        for scan in scans:
            text = f"ID:{scan['id']} - {scan['file_name']} ({scan['objects_stored']} objects)"
            self.scan_combo.addItem(text, scan['id'])

    def _on_scan_selected(self, index: int):
        if index < 0:
            return

        self.current_scan_id = self.scan_combo.currentData()
        if not self.current_scan_id:
            return

        self._load_lidar_data()
        self.status_bar.showMessage(
            f"已选择扫描记录 ID: {self.current_scan_id}，请手动选择对应的视频文件", 3000
        )

    def _load_lidar_data(self):
        if not self.db_manager or not self.current_scan_id:
            return

        self.status_bar.showMessage("正在加载雷达数据...")
        QApplication.processEvents()

        time_range = self.db_manager.get_time_range(self.current_scan_id)
        if time_range:
            start_time, end_time = time_range
            self.status_bar.showMessage(f"数据时间范围: {start_time} ~ {end_time}")

        self.lidar_objects_by_time = self.db_manager.get_all_objects_grouped(
            self.current_scan_id
        )
        self.all_timestamps = sorted(self.lidar_objects_by_time.keys())
        self._current_db_timestamp = None  # 重置时间戳选择，避免旧扫描记录数据干扰

        # 计算数据采样间隔（中位数），用于Object级别的时间窗口合并
        if len(self.all_timestamps) >= 2:
            intervals = [
                (self.all_timestamps[i] - self.all_timestamps[i - 1]).total_seconds() * 1000
                for i in range(1, len(self.all_timestamps))
            ]
            intervals.sort()
            self._data_interval_ms = intervals[len(intervals) // 2]
        else:
            self._data_interval_ms = 100  # 默认100ms

        # 构建时间戳到索引的映射，加速后续查找
        self._timestamp_to_index = {t: i for i, t in enumerate(self.all_timestamps)}

        self.status_bar.showMessage(
            f"已加载 {len(self.all_timestamps)} 个时间点的雷达数据 "
            f"(采样间隔: {self._data_interval_ms:.0f}ms)"
        )

    def _on_select_video(self):
        file_path, _ = QFileDialog.getOpenFileName(
            self, "选择视频文件", "",
            "视频文件 (*.mp4 *.avi *.mkv *.mov *.wmv);;所有文件 (*)"
        )

        if not file_path:
            return

        self.video_path = file_path
        self.video_player.load_video(file_path)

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
        self.video_path = video_path
        self.video_duration_ms = duration_ms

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

        self.video_player.video_start_time = self.video_start_time

        if not self._radar_refresh_timer.isActive():
            self._radar_refresh_timer.start()

        if self.current_scan_id and self.video_start_time:
            self._on_video_position_changed(0)

    def _on_video_position_changed(self, position_ms: int):
        # 检测大幅位置跳跃（如拖动进度条），重置时间戳选择以允许立即跳转
        if abs(position_ms - self.current_position_ms) > 1000:
            self._current_db_timestamp = None
        self.current_position_ms = position_ms
        self._pending_position_ms = position_ms

    def _refresh_radar_data(self):
        position_ms = self._pending_position_ms

        if position_ms == self._last_processed_position_ms:
            return

        self._last_processed_position_ms = position_ms

        if not self.video_start_time:
            return

        current_time = self.video_start_time + timedelta(milliseconds=position_ms)
        current_objects = self._get_objects_at_video_time(position_ms)

        self.overlay_renderer.set_current_objects(current_objects, current_time)

        self.status_bar.showMessage(
            f"时间: {current_time.strftime('%H:%M:%S.%f')[:-3]} | "
            f"Objects: {len(current_objects)} | "
            f"位置: {position_ms}ms",
            1000
        )

    def _on_set_video_time(self):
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
        if not self.video_start_time or not self.all_timestamps:
            return []

        current_time = self.video_start_time + timedelta(milliseconds=position_ms)

        # 步骤1: 找到最接近的时间戳索引
        pos = bisect.bisect_right(self.all_timestamps, current_time) - 1
        if pos < 0:
            pos = 0

        # 步骤2: 滞后切换
        candidates = []
        if pos >= 0:
            candidates.append(self.all_timestamps[pos])
        if pos + 1 < len(self.all_timestamps):
            candidates.append(self.all_timestamps[pos + 1])

        if not candidates:
            return []

        diffs = {t: abs((t - current_time).total_seconds()) for t in candidates}
        best_time = min(candidates, key=lambda t: diffs[t])
        best_diff = diffs[best_time]

        if self._current_db_timestamp and self._current_db_timestamp in self.lidar_objects_by_time:
            current_diff = abs((self._current_db_timestamp - current_time).total_seconds())
            threshold_s = self._timestamp_switch_threshold_ms / 1000.0
            if current_diff - best_diff > threshold_s:
                self._current_db_timestamp = best_time
            else:
                best_time = self._current_db_timestamp
                best_diff = current_diff
        else:
            self._current_db_timestamp = best_time

        if best_diff > 5:
            return []

        # 步骤3: 合并当前及前后相邻时间戳的Objects（实现Object级别的平滑）
        # 即使某个Object在当前时间戳不存在，只要它在前后相邻帧中存在，就继续显示
        best_idx = self._timestamp_to_index.get(best_time, pos)

        merge_indices = {best_idx}
        if best_idx > 0:
            merge_indices.add(best_idx - 1)
        if best_idx + 1 < len(self.all_timestamps):
            merge_indices.add(best_idx + 1)

        interval_ms = getattr(self, '_data_interval_ms', 100)
        max_window_ms = interval_ms * 1.5

        object_map = {}
        for idx in merge_indices:
            t = self.all_timestamps[idx]
            t_diff_ms = abs((t - current_time).total_seconds() * 1000)
            if t_diff_ms > max_window_ms:
                continue
            for obj in self.lidar_objects_by_time.get(t, []):
                if obj.object_id not in object_map:
                    object_map[obj.object_id] = obj
                else:
                    # 同一个Object在多个时间戳中出现，保留时间戳更接近当前时间的
                    existing_diff = abs((object_map[obj.object_id].timestamp - current_time).total_seconds())
                    new_diff = abs((obj.timestamp - current_time).total_seconds())
                    if new_diff < existing_diff:
                        object_map[obj.object_id] = obj

        return list(object_map.values())

    def closeEvent(self, event):
        if self._radar_refresh_timer.isActive():
            self._radar_refresh_timer.stop()

        if self.db_manager:
            self.db_manager.disconnect()

        event.accept()


def main():
    app = QApplication(sys.argv)
    app.setStyle('Fusion')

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

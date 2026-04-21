# -*- coding: utf-8 -*-
"""
Object参数显示面板组件
"""
import sys
import os
from datetime import datetime
from typing import List, Dict

from PyQt5.QtWidgets import (
    QWidget, QVBoxLayout, QLabel, QFrame, QScrollArea, QHBoxLayout
)
from PyQt5.QtCore import Qt

# 添加服务模块路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from config.config import LidarConfig
from service.data_access import LidarObject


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
        self.lidar_config = LidarConfig()
        self.current_objects: List[LidarObject] = []
        self.all_object_ids: set = set()  # 记录所有出现过的Object ID
        self.object_widgets: Dict[int, QWidget] = {}  # Object ID -> 行Widget
        self.object_values: Dict[int, Dict[str, QLabel]] = {}  # Object ID -> {attr -> QLabel}

        # 保存每个Object上一次的数据（用于未检测时保留）
        self.last_object_data: Dict[int, LidarObject] = {}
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

    def update_objects(self, objects: List[LidarObject]):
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

    def _update_object_row(self, object_id: int, obj: LidarObject, is_detected: bool = True):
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

    def _detect_data_change(self, old_obj: LidarObject, new_obj: LidarObject) -> bool:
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

    def _format_value(self, value, format_type: str, attr: str) -> str:
        """格式化参数值"""
        if value is None:
            return "-"

        if format_type == "datetime":
            if isinstance(value, datetime):
                return value.strftime("%H:%M:%S.%f")[:-3]
            return str(value)

        if format_type == "dyn_prop":
            result = self.lidar_config.DYN_PROP_VALUES.get(int(value))
            return result[0] if isinstance(result, tuple) else str(result)

        if format_type == "object_class":
            return self.lidar_config.OBJECT_CLASS_VALUES.get(int(value), str(value))

        if format_type == "prob_of_exist":
            return self.lidar_config.PROB_OF_EXIST_VALUES.get(int(value), str(value))

        if format_type == "meas_state":
            return self.lidar_config.MEAS_STATE_VALUES.get(int(value), str(value))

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
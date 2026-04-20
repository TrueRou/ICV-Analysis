# -*- coding: utf-8 -*-
"""
数据库配置模块
"""
import os
from dataclasses import dataclass


@dataclass
class DatabaseConfig:
    """数据库配置"""
    host: str = "localhost"
    port: int = 3306
    user: str = "root"
    password: str = "328867298"
    database: str = "icvanalysis"
    charset: str = "utf8mb4"

    @classmethod
    def from_env(cls) -> "DatabaseConfig":
        """从环境变量加载配置"""
        return cls(
            host=os.getenv("DB_HOST", "localhost"),
            port=int(os.getenv("DB_PORT", "3306")),
            user=os.getenv("DB_USER", "root"),
            password=os.getenv("DB_PASSWORD", "328867298"),
            database=os.getenv("DB_NAME", "icvanalysis"),
            charset=os.getenv("DB_CHARSET", "utf8mb4"),
        )


@dataclass
class RadarConfig:
    """雷达可视化配置"""
    # 雷达检测范围 (米)
    max_range_long: float = 200.0  # 纵向最大距离
    max_range_lat: float = 50.0    # 横向最大距离
    
    # 像素到米的转换比例 (用于叠加显示)
    pixels_per_meter: float = 3.0
    
    # 颜色配置
    color_moving: tuple = (0, 255, 0)      # 移动物体 - 绿色
    color_stationary: tuple = (255, 255, 0)  # 静止物体 - 黄色
    color_oncoming: tuple = (0, 0, 255)    # 来向物体 - 红色
    color_unknown: tuple = (128, 128, 128)  # 未知 - 灰色
    
    # 动态属性枚举值
    DYN_PROP_VALUES = {
        0: ("移动", (0, 255, 0)),
        1: ("静止", (255, 255, 0)),
        2: ("来向", (0, 0, 255)),
        3: ("可能静止", (255, 200, 0)),
        4: ("未知", (128, 128, 128)),
        5: ("横穿静止", (255, 0, 255)),
        6: ("横穿移动", (0, 255, 255)),
        7: ("停止", (100, 100, 100)),
    }
    
    # 目标分类枚举值
    OBJECT_CLASS_VALUES = {
        0: "点",
        1: "小汽车",
        2: "卡车",
        3: "行人",
        4: "摩托车",
        5: "自行车",
        6: "宽大的",
        7: "保留",
    }
    
    # 测量状态枚举值
    MEAS_STATE_VALUES = {
        0: "删除",
        1: "新的",
        2: "测量",
        3: "预测",
        4: "合并删除",
        5: "合并出新",
    }
    
    # 存在概率枚举值
    PROB_OF_EXIST_VALUES = {
        0: "无效",
        1: "<25%",
        2: "<50%",
        3: "<75%",
        4: "<90%",
        5: "<99%",
        6: "<99.9%",
        7: "<=100%",
    }

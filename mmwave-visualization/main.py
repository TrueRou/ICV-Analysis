# -*- coding: utf-8 -*-
"""
毫米波雷达可视化系统 - 主入口

启动方法:
    python main.py

功能:
    1. 视频播放窗口 - 播放本地视频
    2. Object参数显示栏 - 动态显示各Object的30项参数
    3. 雷达检测效果叠加 - 在视频上呈现雷达检测效果
    4. 播放控制 - 进度调节、速度控制
"""
import sys
import os

# 添加项目根目录到路径
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from ui.radar_visualization import main

if __name__ == "__main__":
    main()
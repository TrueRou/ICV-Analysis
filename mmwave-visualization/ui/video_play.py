# -*- coding: utf-8 -*-
"""
视频播放模块

启动毫米波雷达可视化系统

使用方法:
    python -m ui.video_play
或直接运行:
    python ui/video_play.py
"""
import sys
import os

# 添加项目根目录到路径
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from ui.radar_visualization import main

if __name__ == "__main__":
    main()
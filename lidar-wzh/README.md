# LiDAR & Camera Sensor Fusion Pipeline

本项目包含完整的激光雷达（LiDAR）与摄像头视频（Camera）数据融合处理链路。实现了从原始 PCAP 网络报文解析、3D 点云本地流式渲染，到基于绝对时间戳的音视频自动对齐融合投影。

存放路径：`feat-lidar` 分支 -> `lidar-wzh` 目录

## 📁 目录结构

* `parser_v3.py`: 激光雷达原始 PCAP 报文解析工具（提取 XYZ、强度、高精度时间戳，并自动进行帧切割）。
* `stream_player_v2.py`: 独立的 3D 点云流式播放器（基于 Open3D，支持空间过滤、地面过滤和强度映射）。
* `fusion_auto_sync.py`: 终极音视频融合播放器（基于 FFmpeg 绝对时间自动对齐，支持 6-DOF 外参微调）。
* `requirements.txt`: 项目 Python 依赖库清单。
* `frame_id.md`: 关于雷达数据切帧逻辑 (`frame_id`) 的核心原理解析说明。

---

## ⚙️ 环境配置 (Environment Setup)

### 1. Python 版本要求
⚠️ **非常重要**：本项目依赖 `open3d` 库，请确保你的 Python 版本严格在 **3.8 到 3.12** 之间。

### 2. 安装 Python 依赖
在项目根目录下，执行以下命令安装依赖：
```bash
pip install -r requirements.txt
```

### 3. 配置系统环境变量 (FFmpeg)
融合脚本依赖 `ffprobe` 来提取视频的底层绝对时间戳 (`creation_time`)。
请确保系统已安装 **FFmpeg**，并将其 `bin` 目录（包含 `ffmpeg.exe` 和 `ffprobe.exe`）添加到了系统的全局环境变量 `PATH` 中。
测试安装是否成功，请在终端运行：
```bash
ffprobe -version
```

---

## 🚀 使用指南 (Workflow)

整个处理链路分为三大步骤，请严格按顺序执行：

### Step 1: 数据解析 (PCAP to CSV)
将网络抓包获取的激光雷达原始数据（`.pcap`）转换为结构化的点云表格。
1. 打开 `parser_v3.py`，修改代码顶部的 `INPUT_FILE` (原始 pcap 路径) 和 `OUTPUT_FILE` (输出 csv 路径)。
2. 选择合适的抽稀程度进行数据转化。
3. 运行脚本：
```bash
python parser_v3.py
```
> *注：当前配置 `DOWNSAMPLE_RATIO = 1` 为全量不抽稀，以保证后续视觉融合的精度。*

### Step 2: 点云独立预览 (Point Cloud Playback)
在进行视频融合前，建议先通过 3D 播放器验证 CSV 数据的完整性和坐标系方向。
1. 打开 `stream_player_v2.py`，修改代码顶部的 `CSV_FILE` 为上一步生成的 CSV 文件。
2. 运行脚本：
```bash
python stream_player_v2.py
```
> *代码内置了流式分块读取，即使是数 GB 的 CSV 也能实现“秒开”。*

### Step 3: 视觉融合投影 (Sensor Fusion)
将 3D 点云精准投射到 2D 视频画面上，仅保留高反光的障碍物（如车辆、树干、路牌、电线杆）。
1. 打开 `fusion_auto_sync.py`。
2. 配置顶部参数：
   * `VIDEO_FILE`: 摄像头录制的视频文件，这里我们使用主摄像头，也就是正前。
   * `CSV_FILE`: Step 1 生成的全量点云csv文件。
   * **外参标定**: 如有必要，微调 `LIDAR_HEADING_OFFSET_DEG` (偏航角修正)、`PITCH_DEG`、`ROLL_DEG` 以及平移向量 `TRANS_X/Y/Z`。
3. 运行脚本：
```bash
python fusion_auto_sync.py
```
> *机制说明：程序默认开启 `AUTO_TIME_SYNC`，会自动解析视频生成时间与点云时间轴进行物理对齐。如果仍有毫秒级延迟，可通过 `MANUAL_OFFSET_SEC` 进行微调。*

---

## 💡 核心概念：frame_id
在数据解析和融合中，`frame_id` 扮演着关键角色。它通过监测雷达水平方位角 (Azimuth) 的回环，将连续的数据流切分为独立的 360° 帧。这不仅消除了由于车辆运动产生的“点云拖影/虚线”现象，也是前端流式渲染和音视频时间同步的核心锚点。详细原理请参阅 `frame_id.md`。
```

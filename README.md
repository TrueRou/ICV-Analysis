# LiDAR 点云解析、回放与视频融合

本项目覆盖一条完整链路：

`PCAP -> CSV -> 点云回放 -> 与视频融合显示`

当前仓库核心脚本是 `lidar-parser/parse_lidar_folder.py`、`lidar-parser/parse_c32.py`、`player.py`、`fusion.py`。

---

## 1. 目录与脚本说明

| 路径 | 作用 |
|---|---|
| `lidar-parser/parse_lidar_folder.py` | 批量解析 `lidar/*.pcap`，输出到 `lidar/output/*.csv`，支持每文件最大行数限制 |
| `lidar-parser/parse_c32.py` | 解析单个 PCAP（默认 `lidar-parser/lidar.pcap`） |
| `player.py` | 大 CSV 流式点云回放（Open3D） |
| `fusion.py` | 将 LiDAR 点云投影到视频帧（OpenCV + 时间同步 + 调参面板） |
| `test/gen_test_data.py` | 生成模拟测试数据（单帧 / 多帧） |
| `lidar/` | 原始 PCAP 数据目录 |
| `lidar/output/` | 解析得到的 CSV 输出目录 |
| `video/` | 视频输入目录 |

---

## 2. 依赖安装

建议 Python 3.10+。

```bash
pip install numpy pandas matplotlib dpkt open3d opencv-python
```

Windows 下 `tkinter` 通常随 Python 自带，`fusion.py` 的调参面板依赖它。

---

## 3. 快速开始

### 3.1 批量解析 lidar 目录下所有 PCAP

```bash
python lidar-parser/parse_lidar_folder.py
```

默认参数：
- 输入目录：`lidar/`
- 输出目录：`lidar/output/`
- 每个 CSV 最大数据行数：`100000`

自定义参数示例：

```bash
python lidar-parser/parse_lidar_folder.py --input-dir lidar --output-dir lidar/output --max-rows 100000
```

### 3.2 解析单个 PCAP

```bash
python lidar-parser/parse_c32.py --input lidar-parser/lidar.pcap --output lidar-parser/output.csv
```

### 3.3 点云回放（流式）

```bash
python player.py lidar/output/lidar_162920.csv intensity 0.1 top y
```

参数顺序：
1. CSV 路径（必填）
2. 着色模式（可选，默认 `intensity`）
3. 帧间隔秒数（可选，默认 `0.1`）
4. 视角（可选：`top` 或 `iso`）
5. 是否过滤地面点（可选：`y` 或 `n`）

### 3.4 点云与视频融合播放

最小命令：

```bash
python fusion.py lidar/output/output_2.csv video/162906_正前_001.mp4
```

带常用参数示例：

```bash
python fusion.py lidar/output/output_2.csv video/162906_正前_001.mp4 --min-distance 0.5 --max-distance 120 --point-radius 2 --angle-x 0 --angle-y 0 --angle-z 0
```

### 3.5 常用命令（开发常用）

说明：第一条命令通常在 `lidar-parser/` 目录内执行，后面三条在项目根目录执行。

```bash
python parse_c32.py --input lidar.pcap --output output.csv
python player.py lidar-parser/output.csv intensity 0.1 iso y
python player.py lidar-parser/output.csv intensity 0.1 top n
python fusion.py lidar-parser/output.csv video/162906_正前_000.mp4
```

---

## 4. CSV 字段要求

字段名会统一转为小写。最少需要以下字段：

| 字段 | 必需 | 说明 |
|---|---|---|
| `x` | 是 | 空间坐标（米） |
| `y` | 是 | 空间坐标（米） |
| `z` | 是 | 空间坐标（米） |
| `distance` | 是 | 点到雷达距离（米） |

推荐字段：
- `intensity`：反射强度
- `ring`：线束编号
- `azimuth`：方位角（优先用于分帧）
- `timestamp`：时间戳（fusion 同步会使用）

---

## 5. player.py 说明

`player.py` 采用流式机制：
- 分块读取 CSV（`CHUNK_SIZE`）
- 后台线程切帧并写入队列（`FRAME_BUFFER`）
- 主线程仅渲染，首帧就绪后开始播放

默认分帧策略：
1. 优先按 `azimuth` 跳变（`diff < -180`）切帧。
2. 若 `azimuth` 不可用，退化为固定点数切帧（`POINTS_PER_FRAME`）。

常见调优项（在 `PlayerConfig` 中）：
- `CHUNK_SIZE`
- `FRAME_BUFFER`
- `FRAME_INTERVAL`
- `MIN_DISTANCE` / `MAX_DISTANCE`
- `FILTER_GROUND` / `GROUND_Z_THRESHOLD`
- `POINTS_PER_FRAME`

---

## 6. fusion.py 说明

`fusion.py` 主要能力：
- LiDAR 点投影到视频像素坐标
- 支持 `distance/intensity/height` 着色
- 支持时间同步与严格回压（避免视频超前导致漂移）
- 启动 Tkinter 外参调参面板（Pitch/Yaw/Roll + Tx/Ty/Tz 微调）

命令行可选参数：
- `--min-distance`
- `--max-distance`
- `--point-radius`
- `--angle-x`
- `--angle-y`
- `--angle-z`

---

## 7. 测试数据

```bash
python test/gen_test_data.py
```

执行后会在当前工作目录生成：
- `test_lidar_single.csv`
- `test_lidar_multi.csv`

可直接用来验证回放：

```bash
python player.py test_lidar_multi.csv intensity 0.1
```

---

## 8. 常见问题

### Q1: open3d 安装失败

```bash
pip install open3d -i https://pypi.tuna.tsinghua.edu.cn/simple
```

### Q2: 播放窗口闪退或黑屏

- 检查显卡驱动和 OpenGL 支持。
- 先用 `test/gen_test_data.py` 生成的测试文件排除数据问题。

### Q3: 融合时看不到点

- 先放宽 `--min-distance/--max-distance`。
- 检查 CSV 是否包含有效 `x,y,z,distance`。
- 检查外参（`CalibConfig.R/T`）与角度修正是否偏差过大。

### Q4: 时间同步感觉漂移

- 优先确保 CSV 中有稳定的 `timestamp`。
- 使用默认严格同步设置，避免播放加速时视频与 LiDAR 失步。

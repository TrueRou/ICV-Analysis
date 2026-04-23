"""
激光雷达点云 + 摄像头视频融合工具
功能：将点云投影到视频帧上，按距离着色显示

用法:
  python fusion.py <csv文件> <视频文件>
  python fusion.py lidar.csv camera.mp4
"""

import cv2
import numpy as np
import pandas as pd
import argparse
import sys
import os
import time
import threading
import queue
import json
import subprocess
from collections import deque
from datetime import datetime, timezone
import tkinter as tk
from tkinter import ttk


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  ★ 标定参数区（把手册里的数值填在这里）
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
class CalibConfig:
    # ── 相机内参 ──────────────────────────────
    # 焦距（单位：像素）
    FX = 2041.23366196
    FY = 2038.76906929
    # 主点（图像中心，通常约为 宽/2, 高/2）
    CX = 997.68672528
    CY = 544.68141109
    # 畸变系数 [k1, k2, p1, p2, k3]（手册没有就全填 0）
    DIST = np.array([-0.52939418, 0.37462897, 0.0, 0.0, 0.0], dtype=np.float64)

    # ── 激光雷达 → 相机 外参 ──────────────────

    # 坐标约定（按当前 parse_c32.py 导出的 x/y/z）：
    #   LiDAR: x右, y前, z上
    #   Camera: x右, y下, z前
    # 映射关系：
    #   x_cam =  x_lidar
    #   y_cam = -z_lidar
    #   z_cam =  y_lidar
    R = np.array([
    [-0.743145, -0.669130, +0.000000],
    [+0.000000, +0.000000, -1.000000],
    [+0.669130, -0.743145, +0.000000],
], dtype=np.float64)

    # ── 平移向量 T（单位：米，相机坐标系下雷达原点的位置）──
    # 根据位置图推导（雷达相对相机）：
    #   右 +0.03m（雷达在相机右边3cm）
    #   下 -0.18m（雷达在相机上方18cm → 相机Y向下 → 负号）
    #   前 -0.88m（雷达在相机后方88cm → 相机Z向前 → 负号）
    T = np.array([
    +0.0300,   # tx (右+)
    -0.1800,   # ty (下+)
    -0.8800,   # tz (前+)
], dtype=np.float64)


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  播放器配置
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
class FusionConfig:
    # 点的显示半径（像素，支持小数；<=1 时按单像素渲染）
    POINT_RADIUS    = 2

    # 时间同步：用 LiDAR timestamp 对齐视频时间轴
    USE_TIMESTAMP_SYNC   = True
    # 定义：LIDAR_VIDEO_OFFSET_S = lidar_start_ts - video_start_ts
    #   >0 表示 LiDAR 晚于视频开始（视频前段无点云）
    #   <0 表示 LiDAR 早于视频开始
    LIDAR_VIDEO_OFFSET_S = 15
    AUTO_ESTIMATE_OFFSET = True
    # 旋转角修正（度）：分别绕 LiDAR 坐标系 X/Y/Z 轴旋转
    ANGLE_X_DEG = 0.0
    ANGLE_Y_DEG = 0.0
    YAW_ANGLE_DEG = 0.0
    SYNC_TOLERANCE_S     = 0.005
    USE_NEAREST_TS_FRAME = True
    STRICT_SYNC          = True
    MAX_SYNC_DRIFT_S     = 0.03

    # timestamp 缺失时的回退同步频率
    FALLBACK_LIDAR_FPS = 10.0

    # 只投影这个距离范围内的点（过滤太近/太远的噪点）
    MIN_DISTANCE    = 0.5
    MAX_DISTANCE    = 120.0 
    MIN_INTENSITY   = 10.0

    # 着色依据: "distance"（按距离） | "intensity"（按强度） | "height"（按高度Z）
    COLOR_BY        = "distance"

    # CSV 分块读取大小
    CHUNK_SIZE      = 500_000

    # 帧缓冲数量
    FRAME_BUFFER    = 8

    # 每帧点数（32线≈57600，16线≈28800）
    POINTS_PER_FRAME = 57600

    # 显示窗口缩放比例（1.0=原始分辨率，0.5=缩小一半）
    DISPLAY_SCALE   = 1.0
    # 固定窗口位置（像素）
    WINDOW_POS_X    = 80
    WINDOW_POS_Y    = 60

    # 播放倍速控制
    PLAYBACK_SPEED = 1.0
    PLAYBACK_SPEED_LEVELS = (1.0, 2.0, 4.0)

    # 地面过滤
    FILTER_GROUND      = True
    GROUND_Z_THRESHOLD = -1.5

    # Z 轴上限过滤（仅保留雷达坐标系下 z <= MAX_Z 的点）
    MAX_Z = 100.0


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  标定矩阵构建
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def build_projection_matrix(calib: CalibConfig,
                            angle_x_deg: float = 0.0,
                            angle_y_deg: float = 0.0,
                            angle_z_deg: float = 0.0):
    """构建内参矩阵 K 和 4×4 外参变换矩阵"""
    K = np.array([
        [calib.FX,       0, calib.CX],
        [      0, calib.FY, calib.CY],
        [      0,       0,       1],
    ], dtype=np.float64)

    # 在原始外参前叠加旋转修正（按 X->Y->Z 顺序作用到 LiDAR 点）
    rx = np.deg2rad(float(angle_x_deg))
    ry = np.deg2rad(float(angle_y_deg))
    rz = np.deg2rad(float(angle_z_deg))

    cx, sx = np.cos(rx), np.sin(rx)
    cy, sy = np.cos(ry), np.sin(ry)
    cz, sz = np.cos(rz), np.sin(rz)

    R_x = np.array([
        [1.0, 0.0, 0.0],
        [0.0,  cx, -sx],
        [0.0,  sx,  cx],
    ], dtype=np.float64)
    R_y = np.array([
        [ cy, 0.0, sy],
        [0.0, 1.0, 0.0],
        [-sy, 0.0, cy],
    ], dtype=np.float64)
    R_z = np.array([
        [ cz, -sz, 0.0],
        [ sz,  cz, 0.0],
        [0.0, 0.0, 1.0],
    ], dtype=np.float64)
    R_adjust = R_z @ R_y @ R_x
    R_lidar2cam = calib.R @ R_adjust

    # 4×4 齐次变换矩阵
    T_lidar2cam = np.eye(4, dtype=np.float64)
    T_lidar2cam[:3, :3] = R_lidar2cam
    T_lidar2cam[:3,  3] = calib.T

    return K, T_lidar2cam


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  点云投影
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def project_lidar_to_image(points_xyz: np.ndarray,
                            K: np.ndarray,
                            dist_coeffs: np.ndarray,
                            T_lidar2cam: np.ndarray,
                            img_w: int, img_h: int):
    """
    将激光雷达坐标投影到图像像素坐标

    返回:
        uv      : (M, 2) 有效点的像素坐标（整数）
        valid_idx: (M,)  原始 points_xyz 中有效点的下标
    """
    if len(points_xyz) == 0:
        return np.empty((0, 2), dtype=int), np.array([], dtype=int)

    # 1. 转换到相机坐标系
    N    = len(points_xyz)
    pts_h = np.hstack([points_xyz, np.ones((N, 1), dtype=np.float64)])  # (N,4)
    pts_cam = (T_lidar2cam @ pts_h.T).T[:, :3]                          # (N,3)

    # 2. 只保留相机前方的点（Z > 0）
    front_mask = pts_cam[:, 2] > 0.1
    pts_cam    = pts_cam[front_mask]
    orig_idx   = np.where(front_mask)[0]

    if len(pts_cam) == 0:
        return np.empty((0, 2), dtype=int), np.array([], dtype=int)

    # 3. 用 OpenCV 投影（自动处理畸变）
    pts_2d, _ = cv2.projectPoints(
        pts_cam.astype(np.float32),
        np.zeros(3, dtype=np.float32),
        np.zeros(3, dtype=np.float32),
        K.astype(np.float32),
        dist_coeffs.astype(np.float32),
    )
    uv = pts_2d.reshape(-1, 2)

    # 4. 过滤图像范围外的点
    in_frame = (
        (uv[:, 0] >= 0) & (uv[:, 0] < img_w) &
        (uv[:, 1] >= 0) & (uv[:, 1] < img_h)
    )
    uv       = uv[in_frame].astype(int)
    orig_idx = orig_idx[in_frame]

    return uv, orig_idx


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  颜色映射
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
# 预生成 JET 颜色查找表（256级），避免每帧重复计算
_JET_LUT = None

def get_jet_lut():
    global _JET_LUT
    if _JET_LUT is None:
        from matplotlib import colormaps
        lut = (colormaps["jet"](np.linspace(0, 1, 256))[:, :3] * 255).astype(np.uint8)
        # OpenCV 是 BGR
        _JET_LUT = lut[:, ::-1].copy()
    return _JET_LUT


def values_to_bgr(values: np.ndarray) -> np.ndarray:
    """将归一化后的 values(0~1) 映射为 BGR 颜色数组"""
    lut   = get_jet_lut()
    idx   = (np.clip(values, 0, 1) * 255).astype(np.uint8)
    return lut[idx]    # (N, 3)  BGR


def get_color_values(df_frame: pd.DataFrame,
                     orig_idx: np.ndarray,
                     mode: str) -> np.ndarray:
    """根据着色模式返回归一化 0~1 的值数组"""
    col_map = {"distance": "distance", "intensity": "intensity", "height": "z"}
    col = col_map.get(mode, "distance")
    if col not in df_frame.columns:
        col = "distance"
    vals = df_frame[col].values[orig_idx].astype(float)
    mn, mx = vals.min(), vals.max()
    return (vals - mn) / (mx - mn + 1e-9)


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  将点叠加到视频帧
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def overlay_points(frame: np.ndarray,
                   uv: np.ndarray,
                   colors_bgr: np.ndarray,
                   radius: float) -> np.ndarray:
    """在 frame 上绘制投影点，返回叠加结果"""
    result = frame.copy()
    if len(uv) == 0:
        return result

    radius = float(radius)
    if radius <= 1.0:
        # 半径 ≤ 1：直接像素赋值，速度最快
        result[uv[:, 1], uv[:, 0]] = colors_bgr
    else:
        # 半径 > 1：按浮点半径批量画圆（结果仍落在像素网格上）
        r = int(np.ceil(radius))
        r2 = radius * radius
        h, w = result.shape[:2]
        y_coords = uv[:, 1]
        x_coords = uv[:, 0]
        for dy in range(-r, r + 1):
            for dx in range(-r, r + 1):
                if dx * dx + dy * dy <= r2:
                    ny = np.clip(y_coords + dy, 0, h - 1)
                    nx = np.clip(x_coords + dx, 0, w - 1)
                    result[ny, nx] = colors_bgr
    return result


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  CSV 点云分帧（流式，与 player.py 逻辑相同）
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def split_chunk(df, leftover, pts_per_frame):
    if len(leftover) > 0:
        df = pd.concat([leftover, df], ignore_index=True)
    frames = []
    if "azimuth" in df.columns:
        az    = df["azimuth"].values.astype(float)
        jumps = np.where(np.diff(az) < -180)[0] + 1
        if len(jumps) > 0:
            bounds = np.concatenate([[0], jumps, [len(df)]])
            for i in range(len(bounds) - 1):
                seg = df.iloc[bounds[i]:bounds[i+1]]
                if i < len(bounds) - 2:
                    if len(seg) > 100:
                        frames.append(seg.reset_index(drop=True))
                else:
                    leftover = seg.reset_index(drop=True)
            return frames, leftover
    total = len(df)
    i = 0
    while i + pts_per_frame <= total:
        frames.append(df.iloc[i:i + pts_per_frame].reset_index(drop=True))
        i += pts_per_frame
    return frames, df.iloc[i:].reset_index(drop=True)


def _run_ffprobe_json(extra_args):
    cmd = ["ffprobe", "-v", "quiet", "-print_format", "json"] + extra_args
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, check=True)
    return json.loads(result.stdout)


def _safe_float(v):
    try:
        return float(v)
    except (TypeError, ValueError):
        return None


def _parse_iso_to_unix(time_str):
    if not time_str:
        return np.nan
    clean = str(time_str).replace("Z", "+00:00")
    dt = datetime.fromisoformat(clean)
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return float(dt.timestamp())


def get_video_unix_start_ts(video_path: str):
    """获取视频首帧对应 Unix 时间戳（秒）。失败时返回 np.nan。"""
    try:
        fmt_data = _run_ffprobe_json(["-show_format", "-show_streams", video_path])
        creation_time = fmt_data.get("format", {}).get("tags", {}).get("creation_time")
        creation_unix = _parse_iso_to_unix(creation_time)

        frame_data = _run_ffprobe_json([
            "-select_streams", "v:0",
            "-read_intervals", "%+#1",
            "-show_entries", "frame=best_effort_timestamp_time,pkt_pts_time,pkt_dts_time",
            "-show_frames",
            video_path,
        ])

        first_pts = None
        frames = frame_data.get("frames", [])
        if frames:
            f0 = frames[0]
            for key in ("best_effort_timestamp_time", "pkt_pts_time", "pkt_dts_time"):
                ts = _safe_float(f0.get(key))
                if ts is not None:
                    first_pts = ts
                    break

        if np.isfinite(creation_unix) and first_pts is not None:
            return creation_unix + first_pts
        if np.isfinite(creation_unix):
            return creation_unix
        return np.nan
    except Exception:
        return np.nan


def get_frame_timestamp(df_frame: pd.DataFrame) -> float:
    """估算一帧点云时间戳（秒）。"""
    if "timestamp" not in df_frame.columns:
        return np.nan

    ts = pd.to_numeric(df_frame["timestamp"], errors="coerce").values.astype(np.float64)
    ts = ts[np.isfinite(ts)]
    if len(ts) == 0:
        return np.nan
    return float(np.median(ts))


def lidar_stream_loader(csv_path, lidar_queue, cfg: FusionConfig, stop_evt):
    """后台线程：流式读取 CSV，逐帧放入 lidar_queue"""
    sample = pd.read_csv(csv_path, nrows=5000)
    sample.columns = sample.columns.str.strip().str.lower()
    pts_per_frame  = cfg.POINTS_PER_FRAME
    if "ring" in sample.columns:
        n = sample["ring"].nunique()
        if n > 1:
            pts_per_frame = n * 1800

    leftover  = pd.DataFrame()

    for chunk in pd.read_csv(csv_path, chunksize=cfg.CHUNK_SIZE):
        if stop_evt.is_set():
            break
        chunk.columns = chunk.columns.str.strip().str.lower()
        if "timestamp" in chunk.columns:
            chunk["timestamp"] = pd.to_numeric(chunk["timestamp"], errors="coerce")
        if "distance" in chunk.columns:
            chunk["distance"] = pd.to_numeric(chunk["distance"], errors="coerce")
        if "intensity" in chunk.columns:
            chunk["intensity"] = pd.to_numeric(chunk["intensity"], errors="coerce")
        chunk = chunk.dropna(subset=["x", "y", "z", "distance"])

        chunk = chunk[(chunk["distance"] >= cfg.MIN_DISTANCE) &
                      (chunk["distance"] <= cfg.MAX_DISTANCE)]

        if "intensity" in chunk.columns:
            chunk = chunk[chunk["intensity"] >= cfg.MIN_INTENSITY]

        # 仅保留雷达 Z 轴 3 米以内（默认 MAX_Z=3.0）的点
        chunk = chunk[chunk["z"] <= cfg.MAX_Z]

        if cfg.FILTER_GROUND:
            chunk = chunk[chunk["z"] > cfg.GROUND_Z_THRESHOLD]
        if len(chunk) == 0:
            continue

        frames, leftover = split_chunk(chunk, leftover, pts_per_frame)
        for f in frames:
            if stop_evt.is_set():
                break
            while lidar_queue.qsize() >= cfg.FRAME_BUFFER and not stop_evt.is_set():
                time.sleep(0.02)
            lidar_queue.put((get_frame_timestamp(f), f))

    if len(leftover) > 100 and not stop_evt.is_set():
        lidar_queue.put((get_frame_timestamp(leftover), leftover))
    lidar_queue.put(None)



# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  Tkinter 现代调参面板
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def build_tkinter_panel(cfg, calib, rebuild_cb, running_flag):
    """
    调参顺序（从上到下）：
      Pitch → Yaw → Tz → Ty → Roll → Tx
    对应调参步骤：
      1. Pitch：地面点不漂到天空
      2. Yaw  ：车辆左右对中
      3. Tz   ：前后深度对齐
      4. Ty   ：整体上下位置
      5. Roll ：水平线是否倾斜
      6. Tx   ：左右微调
    """
    # ─── 配色方案（深色主题）───────────────────
    BG       = "#16161e"
    BG2      = "#1f1f2e"
    BORDER   = "#2a2a3d"
    FG       = "#c0caf5"
    FG_DIM   = "#565f89"
    GREEN    = "#9ece6a"
    BLUE     = "#7aa2f7"
    RED      = "#f7768e"
    YELLOW   = "#e0af68"
    PURPLE   = "#bb9af7"
    CYAN     = "#7dcfff"
    ORANGE   = "#ff9e64"

    # ─── 滑条定义（按调参顺序排列）──────────────
    # (cfg_key, label, hint, unit, lo, hi, step, color, getter, setter)
    DEFS = [
        ("pitch", "Pitch",
         "步骤1：地面点向下 → 负值",
         "°", -90, 90, 0.1, RED,
         lambda: cfg.ANGLE_Y_DEG,
         lambda v: setattr(cfg, "ANGLE_Y_DEG", v)),

        ("yaw", "Yaw",
         "步骤2：车辆左右对中（线弯曲=调过头了，找最直的位置）",
         "°", -180, 180, 0.5, BLUE,
         lambda: cfg.YAW_ANGLE_DEG,
         lambda v: setattr(cfg, "YAW_ANGLE_DEG", v)),

        ("tz", "Tz  前(+) 后(-)",
         "步骤3：前后深度微调（相对原始值的偏移量）",
         "cm", -200, 200, 1, GREEN,
         lambda: 0.0,
         lambda v: calib.__dict__.__setitem__("_dtz", v / 100.0)),

        ("ty", "Ty  下(+) 上(-)",
         "步骤4：整体上下位置微调（相对原始值的偏移量）",
         "cm", -100, 100, 1, YELLOW,
         lambda: 0.0,
         lambda v: calib.__dict__.__setitem__("_dty", v / 100.0)),

        ("roll", "Roll",
         "步骤5：水平线倾斜时调整",
         "°", -90, 90, 0.1, PURPLE,
         lambda: cfg.ANGLE_X_DEG,
         lambda v: setattr(cfg, "ANGLE_X_DEG", v)),

        ("tx", "Tx  右(+) 左(-)",
         "步骤6：左右微调（相对原始值的偏移量）",
         "cm", -100, 100, 1, CYAN,
         lambda: 0.0,
         lambda v: calib.__dict__.__setitem__("_dtx", v / 100.0)),
    ]

    INIT = {k: getter() for k, *_, getter, _ in DEFS}

    def run_gui():
        root = tk.Tk()
        root.title("外参调参")
        root.configure(bg=BG)
        root.resizable(False, False)

        # 支持手动键盘输入参数值（每个滑条对应一个输入框）
        slider_meta = {}
        status_var = tk.StringVar(value="可拖动滑条，或在输入框键入数值后按 Enter")

        # ─── 标题栏 ───────────────────────────
        title_bar = tk.Frame(root, bg=BG2, pady=10)
        title_bar.pack(fill="x")
        tk.Label(title_bar, text="LiDAR ↔ Camera  外参调参",
                 font=("Helvetica", 14, "bold"),
                 bg=BG2, fg=FG).pack()
        tk.Label(title_bar,
                 text="按顺序从上往下调，每步观察预览窗口",
                 font=("Helvetica", 9),
                 bg=BG2, fg=FG_DIM).pack(pady=(2, 0))

        # ─── 滑条区 ───────────────────────────
        sliders_wrap = tk.Frame(root, bg=BG, padx=18, pady=10)
        sliders_wrap.pack(fill="x")

        val_vars = {}

        for idx, (key, label, hint, unit, lo, hi, step, color, getter, setter) in enumerate(DEFS):
            # 卡片背景
            card = tk.Frame(sliders_wrap, bg=BG2,
                            highlightbackground=BORDER,
                            highlightthickness=1)
            card.pack(fill="x", pady=4)

            # 顶行：步骤序号 + 标签 + 当前值
            top = tk.Frame(card, bg=BG2, padx=10, pady=6)
            top.pack(fill="x")

            # 序号圆点
            tk.Label(top,
                     text=f" {idx+1} ",
                     font=("Helvetica", 9, "bold"),
                     bg=color, fg=BG,
                     padx=3, pady=1).pack(side="left")

            tk.Label(top,
                     text=f"  {label}",
                     font=("Helvetica", 11, "bold"),
                     bg=BG2, fg=color).pack(side="left")

            vv = tk.StringVar(value=f"{getter():+.2f} {unit}")
            val_vars[key] = (vv, unit)
            tk.Label(top, textvariable=vv,
                     font=("Courier", 11, "bold"),
                     bg=BG2, fg=FG,
                     width=12, anchor="e").pack(side="right")

            # 提示文字
            tk.Label(card, text=f"  {hint}",
                     font=("Helvetica", 8),
                     bg=BG2, fg=FG_DIM,
                     anchor="w").pack(fill="x", padx=10)

            # 滑条
            int_lo   = int(lo / step)
            int_hi   = int(hi / step)
            int_init = int(INIT[key] / step)
            sv = tk.IntVar(value=int_init)
            iv = tk.StringVar(value=f"{INIT[key]:.2f}")

            def on_slide(val, k=key, s=step, setter_=setter, vv_=vv, unit_=unit, iv_=iv):
                real = int(val) * s
                setter_(real)
                vv_.set(f"{real:+.2f} {unit_}")
                iv_.set(f"{real:.2f}")
                rebuild_cb()

            tk.Scale(card,
                     variable=sv,
                     from_=int_lo, to=int_hi,
                     orient="horizontal",
                     length=420,
                     showvalue=False,
                     command=on_slide,
                     bg=BG2,
                     troughcolor=BORDER,
                     activebackground=color,
                     highlightthickness=0,
                     bd=0,
                     sliderlength=16,
                     width=12).pack(padx=10, pady=(2, 8))

            # 手动输入区：键入后回车或点击应用
            input_row = tk.Frame(card, bg=BG2)
            input_row.pack(fill="x", padx=10, pady=(0, 8))
            tk.Label(input_row, text="手动输入:", font=("Helvetica", 8), bg=BG2, fg=FG_DIM).pack(side="left")
            entry = tk.Entry(input_row, textvariable=iv, width=10, font=("Courier", 10), justify="right")
            entry.pack(side="left", padx=(6, 6))
            tk.Label(input_row, text=unit, font=("Helvetica", 8), bg=BG2, fg=FG_DIM).pack(side="left")

            slider_meta[key] = {
                "label": label,
                "unit": unit,
                "lo": lo,
                "hi": hi,
                "step": step,
                "setter": setter,
                "value_var": vv,
                "input_var": iv,
                "scale_var": sv,
            }

            def apply_manual(k=key):
                meta = slider_meta[k]
                text = meta["input_var"].get().strip()
                try:
                    val = float(text)
                except ValueError:
                    status_var.set(f"{meta['label']} 输入无效: {text}")
                    return

                val = max(meta["lo"], min(meta["hi"], val))
                q = int(round(val / meta["step"]))
                real = q * meta["step"]
                meta["scale_var"].set(q)
                meta["setter"](real)
                meta["value_var"].set(f"{real:+.2f} {meta['unit']}")
                meta["input_var"].set(f"{real:.2f}")
                rebuild_cb()
                status_var.set(f"{meta['label']} 已设置为 {real:+.2f} {meta['unit']}")

            tk.Button(input_row, text="应用", bg=BORDER, fg=FG,
                      activebackground="#3a3a5c",
                      command=apply_manual, font=("Helvetica", 8, "bold"),
                      relief="flat", bd=0, padx=10, pady=2, cursor="hand2").pack(side="left", padx=(8, 0))
            entry.bind("<Return>", lambda _e, fn=apply_manual: fn())

        # ─── 分隔线 ───────────────────────────
        tk.Frame(root, bg=BORDER, height=1).pack(fill="x", padx=18, pady=6)

        # 输入状态提示
        tk.Label(root, textvariable=status_var,
                 font=("Helvetica", 8), bg=BG, fg=FG_DIM,
                 anchor="w").pack(fill="x", padx=18, pady=(0, 6))

        # ─── 参数输出框 ───────────────────────
        out_wrap = tk.Frame(root, bg=BG, padx=18)
        out_wrap.pack(fill="x")

        tk.Label(out_wrap,
                 text="最终参数 — 复制到 CalibConfig",
                 font=("Helvetica", 9, "bold"),
                 bg=BG, fg=FG_DIM).pack(anchor="w")

        out_text = tk.Text(out_wrap,
                           height=9, width=58,
                           font=("Courier New", 9),
                           bg="#0d0d14", fg=GREEN,
                           insertbackground=FG,
                           relief="flat",
                           padx=8, pady=6,
                           spacing1=2)
        out_text.pack(pady=(4, 0))

        def refresh_output():
            ext = build_projection_matrix(
                calib, cfg.ANGLE_X_DEG, cfg.ANGLE_Y_DEG, cfg.YAW_ANGLE_DEG
            )[1]
            R = ext[:3, :3]
            T = calib.T
            code = (
                f"# Roll={cfg.ANGLE_X_DEG:+.2f}°  "
                f"Pitch={cfg.ANGLE_Y_DEG:+.2f}°  "
                f"Yaw={cfg.YAW_ANGLE_DEG:+.2f}°\n"
                f"R = np.array([\n"
                f"    [{R[0,0]:+.6f}, {R[0,1]:+.6f}, {R[0,2]:+.6f}],\n"
                f"    [{R[1,0]:+.6f}, {R[1,1]:+.6f}, {R[1,2]:+.6f}],\n"
                f"    [{R[2,0]:+.6f}, {R[2,1]:+.6f}, {R[2,2]:+.6f}],\n"
                f"], dtype=np.float64)\n\n"
                f"# 微调量: dtx={getattr(calib,'_dtx',0)*100:+.1f}cm  "
                f"dty={getattr(calib,'_dty',0)*100:+.1f}cm  "
                f"dtz={getattr(calib,'_dtz',0)*100:+.1f}cm\n"
                f"T = np.array([\n"
                f"    {T[0]:+.4f},   # tx (右+)\n"
                f"    {T[1]:+.4f},   # ty (下+)\n"
                f"    {T[2]:+.4f},   # tz (前+)\n"
                f"], dtype=np.float64)"
            )
            out_text.delete("1.0", "end")
            out_text.insert("1.0", code)

        # ─── 按钮区 ───────────────────────────
        btn_row = tk.Frame(root, bg=BG, padx=18, pady=12)
        btn_row.pack(fill="x")

        BTN = dict(font=("Helvetica", 10, "bold"),
                   relief="flat", bd=0,
                   padx=16, pady=7,
                   cursor="hand2")

        def do_reset():
            for key, label, hint, unit, lo, hi, step, color, getter, setter in DEFS:
                setter(INIT[key])
                val_vars[key][0].set(f"{INIT[key]:+.2f} {unit}")
                if key in slider_meta:
                    slider_meta[key]["input_var"].set(f"{INIT[key]:.2f}")
                    slider_meta[key]["scale_var"].set(int(INIT[key] / step))
            cfg.ANGLE_X_DEG   = INIT["roll"]
            cfg.ANGLE_Y_DEG   = INIT["pitch"]
            cfg.YAW_ANGLE_DEG = INIT["yaw"]
            rebuild_cb()
            status_var.set("参数已重置")

        copy_ref = [None]
        def do_copy():
            refresh_output()
            root.clipboard_clear()
            root.clipboard_append(out_text.get("1.0", "end"))
            copy_ref[0].config(text="✓ 已复制")
            root.after(2000, lambda: copy_ref[0].config(text="复制参数"))

        tk.Button(btn_row, text="重置",
                  bg=BORDER, fg=FG,
                  activebackground="#3a3a5c",
                  command=do_reset, **BTN).pack(side="left", padx=(0, 8))

        cb = tk.Button(btn_row, text="复制参数",
                       bg=BLUE, fg=BG,
                       activebackground="#5a85e0",
                       command=do_copy, **BTN)
        cb.pack(side="left")
        copy_ref[0] = cb

        # 定时刷新输出
        def tick():
            refresh_output()
            root.after(500, tick)
        root.after(500, tick)

        def on_close():
            running_flag[0] = False
            root.destroy()
        root.protocol("WM_DELETE_WINDOW", on_close)

        # Windows 高 DPI 适配
        try:
            from ctypes import windll
            windll.shcore.SetProcessDpiAwareness(1)
        except Exception:
            pass

        root.mainloop()

    th = threading.Thread(target=run_gui, daemon=True)
    th.start()
    return th


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  主融合播放器
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def fuse_and_play(csv_path: str, video_path: str,
                  calib: CalibConfig = None,
                  cfg: FusionConfig = None):

    if calib is None: calib = CalibConfig()
    if cfg   is None: cfg   = FusionConfig()

    # 确保 T 可变
    calib.T = np.array(calib.T, dtype=np.float64)

    K, T_lidar2cam = build_projection_matrix(
        calib, cfg.ANGLE_X_DEG, cfg.ANGLE_Y_DEG, cfg.YAW_ANGLE_DEG)

    print(f"[✓] 内参 K:\n{K}")
    print(f"[✓] 外参 T_lidar2cam:\n{T_lidar2cam}\n")
    print(f"[✓] 初始角度: X={cfg.ANGLE_X_DEG:+.3f}°  Y={cfg.ANGLE_Y_DEG:+.3f}°  Z={cfg.YAW_ANGLE_DEG:+.3f}°")

    # ── 打开视频 ──────────────────────────────
    cap = cv2.VideoCapture(video_path)
    if not cap.isOpened():
        print(f"[✗] 无法打开视频: {video_path}"); return

    vid_w     = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    vid_h     = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    vid_fps   = cap.get(cv2.CAP_PROP_FPS) or 10.0
    vid_total = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    print(f"[✓] 视频: {vid_w}×{vid_h}  {vid_fps:.1f}fps  共 {vid_total} 帧")

    video_start_unix = np.nan
    if cfg.USE_TIMESTAMP_SYNC and cfg.AUTO_ESTIMATE_OFFSET:
        video_start_unix = get_video_unix_start_ts(video_path)
        if np.isfinite(video_start_unix):
            print(f"[✓] 视频起始时间: {video_start_unix:.6f}")
        else:
            print("[i] 无法解析视频时间，回退固定偏移")

    # ── 后台加载点云 ──────────────────────────
    def start_loader():
        q   = queue.Queue(maxsize=cfg.FRAME_BUFFER + 2)
        evt = threading.Event()
        th  = threading.Thread(target=lidar_stream_loader,
                               args=(csv_path, q, cfg, evt), daemon=True)
        th.start()
        return q, evt, th

    lidar_queue, stop_evt, loader_t = start_loader()

    print("[等待首帧点云...]")
    first_item = lidar_queue.get()
    if first_item is None:
        print("[!] 无有效点云数据"); stop_evt.set(); cap.release(); return

    lidar_frame_ts, lidar_frame = first_item
    lidar_start_ts = lidar_frame_ts if np.isfinite(lidar_frame_ts) else np.nan
    sync_offset_s  = cfg.LIDAR_VIDEO_OFFSET_S
    if (cfg.USE_TIMESTAMP_SYNC and cfg.AUTO_ESTIMATE_OFFSET
            and np.isfinite(video_start_unix) and np.isfinite(lidar_start_ts)):
        sync_offset_s = lidar_start_ts - video_start_unix

    lidar_history      = deque(maxlen=1)
    lidar_history.append((lidar_frame_ts, lidar_frame))
    lidar_pending_item = None

    print(f"[✓] 首帧 {len(lidar_frame)} 个点，开始播放\n")
    mode = ("auto"   if (cfg.AUTO_ESTIMATE_OFFSET and np.isfinite(video_start_unix))
            else "manual") if (cfg.USE_TIMESTAMP_SYNC and np.isfinite(lidar_start_ts)) else "fallback"
    print(f"[✓] 同步模式: {mode}  偏移(lidar_start-video_start)={sync_offset_s:+.3f}s")
    print("[i] 逐帧映射: target_lidar_elapsed = video_elapsed - offset")
    print("[操作]  I=1x/2x/4x循环  空格=暂停  S=截图  Q/ESC=退出\n")

    # ── 启动调参面板 ──────────────────────────
    running_flag = [True]

    # 原始 T 备份（永远不变）
    T_base = calib.T.copy()

    def rebuild_extrinsic():
        nonlocal T_lidar2cam
        # 在原始 T 基础上叠加滑条的微调量
        calib.T[0] = T_base[0] + getattr(calib, "_dtx", 0.0)
        calib.T[1] = T_base[1] + getattr(calib, "_dty", 0.0)
        calib.T[2] = T_base[2] + getattr(calib, "_dtz", 0.0)
        _, T_lidar2cam = build_projection_matrix(
            calib, cfg.ANGLE_X_DEG, cfg.ANGLE_Y_DEG, cfg.YAW_ANGLE_DEG)
        print(f"\r[更新] Pitch:{cfg.ANGLE_Y_DEG:+.2f}° Yaw:{cfg.YAW_ANGLE_DEG:+.2f}° "
              f"Roll:{cfg.ANGLE_X_DEG:+.2f}° "
              f"T:[{calib.T[0]:+.3f},{calib.T[1]:+.3f},{calib.T[2]:+.3f}]m", end="")

    build_tkinter_panel(cfg, calib, rebuild_extrinsic, running_flag)

    # ── 主循环 ────────────────────────────────
    win = "LiDAR + Camera Fusion"
    cv2.namedWindow(win, cv2.WINDOW_NORMAL)
    init_win_w = max(1, int(vid_w * cfg.DISPLAY_SCALE))
    init_win_h = max(1, int(vid_h * cfg.DISPLAY_SCALE))

    def apply_window_geometry(target_w: int, target_h: int):
        # 部分后端在创建后首帧前不会稳定应用窗口尺寸，这里显式设置并在前几帧重试。
        try:
            cv2.resizeWindow(win, int(target_w), int(target_h))
            cv2.moveWindow(win, int(cfg.WINDOW_POS_X), int(cfg.WINDOW_POS_Y))
        except cv2.error:
            pass

    apply_window_geometry(init_win_w, init_win_h)
    enforce_window_geometry_frames = 8

    vid_frame_idx    = 0
    lidar_frame_idx  = 1
    paused           = False
    frame_interval   = 1.0 / vid_fps
    speed_levels = sorted({float(v) for v in getattr(cfg, "PLAYBACK_SPEED_LEVELS", (1.0, 2.0, 4.0)) if float(v) > 0})
    if not speed_levels:
        speed_levels = [1.0, 2.0, 4.0]
    playback_speed = min(speed_levels, key=lambda s: abs(s - float(cfg.PLAYBACK_SPEED)))
    media_clock_anchor_s = 0.0
    wall_clock_anchor_s = time.perf_counter()

    def get_media_time_s() -> float:
        if paused:
            return media_clock_anchor_s
        return media_clock_anchor_s + (time.perf_counter() - wall_clock_anchor_s) * playback_speed

    def sync_media_clock(new_media_time_s: float):
        nonlocal media_clock_anchor_s, wall_clock_anchor_s
        media_clock_anchor_s = max(0.0, float(new_media_time_s))
        wall_clock_anchor_s = time.perf_counter()

    def _get_video_elapsed_s() -> float:
        pos_ms = cap.get(cv2.CAP_PROP_POS_MSEC)
        if pos_ms is None:
            return max(0.0, (vid_frame_idx - 1) / max(vid_fps, 1e-6))
        try:
            pos_ms = float(pos_ms)
        except (TypeError, ValueError):
            return max(0.0, (vid_frame_idx - 1) / max(vid_fps, 1e-6))
        if not np.isfinite(pos_ms) or pos_ms < 0:
            return max(0.0, (vid_frame_idx - 1) / max(vid_fps, 1e-6))
        return pos_ms / 1000.0

    def advance_video_to_media_time(target_media_time_s: float):
        nonlocal vid_frame_idx
        if vid_total <= 0:
            return False, None, None

        target_media_time_s = max(0.0, target_media_time_s)
        target_vid_idx = min(vid_total, int(target_media_time_s * vid_fps) + 1)
        if target_vid_idx <= 0:
            target_vid_idx = 1

        # 先跳过中间帧，只解码目标帧，保持显示帧与主时钟一致。
        while vid_frame_idx + 1 < target_vid_idx:
            if not cap.grab():
                return False, None, None
            vid_frame_idx += 1

        if vid_frame_idx < target_vid_idx:
            ret, frame = cap.read()
            if not ret:
                return False, None, None
            vid_frame_idx += 1
            return True, frame, _get_video_elapsed_s()

        return True, None, None

    sync_media_clock(0.0)
    projected_points = 0
    source_points    = len(lidar_frame)
    render_lidar_now = True
    sync_drift_s = 0.0
    current_vid_frame = None
    current_video_elapsed_s = 0.0
    display = np.zeros((max(1, int(vid_h * cfg.DISPLAY_SCALE)),
                        max(1, int(vid_w * cfg.DISPLAY_SCALE)), 3), dtype=np.uint8)

    def fetch_next():
        nonlocal lidar_pending_item
        if lidar_pending_item is not None:
            item = lidar_pending_item
            lidar_pending_item = None
            return item
        return lidar_queue.get_nowait()

    while running_flag[0]:
        t0 = time.time()
        try:
            if cv2.getWindowProperty(win, cv2.WND_PROP_VISIBLE) < 1:
                break
        except cv2.error:
            break

        if not paused:
            target_media_time_s = get_media_time_s()

            # 严格同步模式：当 LiDAR 数据供给跟不上时，钳制媒体时钟，避免视频继续前冲导致漂移。
            ts_sync_on = cfg.USE_TIMESTAMP_SYNC and np.isfinite(lidar_start_ts)
            if (ts_sync_on and cfg.STRICT_SYNC and np.isfinite(lidar_frame_ts)):
                current_lidar_elapsed_s = lidar_frame_ts - lidar_start_ts
                target_lidar_elapsed_s = target_media_time_s - sync_offset_s
                lidar_has_next = (lidar_pending_item is not None) or (lidar_queue.qsize() > 0)
                if (target_lidar_elapsed_s > current_lidar_elapsed_s + max(cfg.MAX_SYNC_DRIFT_S, cfg.SYNC_TOLERANCE_S)
                        and not lidar_has_next):
                    sync_media_clock(current_lidar_elapsed_s + sync_offset_s)
                    target_media_time_s = get_media_time_s()

            ret, vid_frame, video_elapsed_s_real = advance_video_to_media_time(target_media_time_s)
            if not ret:
                print("\n[i] 视频播放完毕")
                break
            if vid_frame is not None:
                current_vid_frame = vid_frame
            if video_elapsed_s_real is not None:
                current_video_elapsed_s = video_elapsed_s_real

            if ts_sync_on:
                video_elapsed_s        = current_video_elapsed_s
                # offset 定义为 (lidar_start - video_start)，因此要用减法映射到 LiDAR 时间轴
                target_lidar_elapsed_s = video_elapsed_s - sync_offset_s
                render_lidar_now = target_lidar_elapsed_s >= -cfg.SYNC_TOLERANCE_S
                if render_lidar_now:
                    while True:
                        try: nxt = fetch_next()
                        except queue.Empty: break
                        if nxt is None: break
                        nxt_ts, nxt_frame = nxt
                        if not np.isfinite(nxt_ts):
                            lidar_frame_ts, lidar_frame = nxt_ts, nxt_frame
                            lidar_frame_idx += 1
                            lidar_history.append((lidar_frame_ts, lidar_frame))
                            break
                        nxt_el = nxt_ts - lidar_start_ts
                        if nxt_el <= target_lidar_elapsed_s + cfg.SYNC_TOLERANCE_S:
                            lidar_frame_ts, lidar_frame = nxt_ts, nxt_frame
                            lidar_frame_idx += 1
                            lidar_history.append((lidar_frame_ts, lidar_frame))
                        else:
                            if cfg.USE_NEAREST_TS_FRAME and np.isfinite(lidar_frame_ts):
                                cur_err = abs((lidar_frame_ts - lidar_start_ts) - target_lidar_elapsed_s)
                                if abs(nxt_el - target_lidar_elapsed_s) < cur_err:
                                    lidar_frame_ts, lidar_frame = nxt_ts, nxt_frame
                                    lidar_frame_idx += 1
                                    lidar_history.append((lidar_frame_ts, lidar_frame))
                                else:
                                    lidar_pending_item = nxt
                            else:
                                lidar_pending_item = nxt
                            break
                else:
                    # 视频时间还没到 LiDAR 起点，保持队列不消费，当前帧不渲染点云
                    pass

                if np.isfinite(lidar_frame_ts):
                    sync_drift_s = target_lidar_elapsed_s - (lidar_frame_ts - lidar_start_ts)
                else:
                    sync_drift_s = 0.0
            else:
                render_lidar_now = True
                # fallback 同步也使用“视频时间 -> 目标 LiDAR 帧号”映射，确保倍速下仍等比例推进
                video_elapsed_s = current_video_elapsed_s
                target_lidar_idx = max(1, int(video_elapsed_s * max(cfg.FALLBACK_LIDAR_FPS, 1e-6)) + 1)
                while lidar_frame_idx < target_lidar_idx:
                    try:
                        nxt = fetch_next()
                    except queue.Empty:
                        break
                    if nxt is None:
                        break
                    lidar_frame_ts, lidar_frame = nxt
                    lidar_frame_idx += 1
                    lidar_history.append((lidar_frame_ts, lidar_frame))
                sync_drift_s = 0.0

        ts_sync_on = cfg.USE_TIMESTAMP_SYNC and np.isfinite(lidar_start_ts)

        if current_vid_frame is not None:
            result           = current_vid_frame.copy()
            projected_points = 0
            source_points    = 0

            if render_lidar_now:
                for _, frame_df in lidar_history:
                    pts_xyz = frame_df[["x","y","z"]].values.astype(np.float64)
                    source_points += len(pts_xyz)
                    uv, valid_idx  = project_lidar_to_image(
                        pts_xyz, K, calib.DIST, T_lidar2cam, vid_w, vid_h)
                    projected_points += len(uv)
                    if len(uv) == 0: continue
                    color_vals = get_color_values(frame_df, valid_idx, cfg.COLOR_BY)
                    colors_bgr = values_to_bgr(color_vals).astype(np.uint8)
                    result = overlay_points(result, uv, colors_bgr, cfg.POINT_RADIUS)

            # HUD
            sync_str = "ts" if ts_sync_on else "fallback"
            cv2.putText(result,
                f"Video:{vid_frame_idx}/{vid_total}  LiDAR:{lidar_frame_idx}  "
                f"Pts:{projected_points}/{source_points}  Sync:{sync_str}  Drift:{sync_drift_s:+.3f}s  Speed:{playback_speed:.1f}x",
                (10, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 1)
            cv2.putText(result,
                f"Pitch:{cfg.ANGLE_Y_DEG:+.1f}  Yaw:{cfg.YAW_ANGLE_DEG:+.1f}  "
                f"Roll:{cfg.ANGLE_X_DEG:+.1f}  "
                f"T:[{calib.T[0]:+.2f},{calib.T[1]:+.2f},{calib.T[2]:+.2f}]",
                (10, 55), cv2.FONT_HERSHEY_SIMPLEX, 0.5, (255, 220, 80), 1)
            cv2.putText(result,
                "Keys: I speed cycle(1x/2x/4x) | Space pause | Q/ESC quit",
                (10, 78), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (200, 200, 200), 1)

            sc = cfg.DISPLAY_SCALE
            display = cv2.resize(result, (int(vid_w*sc), int(vid_h*sc))) if sc != 1.0 else result

        cv2.imshow(win, display)
        if enforce_window_geometry_frames > 0:
            apply_window_geometry(display.shape[1], display.shape[0])
            enforce_window_geometry_frames -= 1
        print(f"\r  视频:{vid_frame_idx:>5}  点云:{lidar_frame_idx:>5}  "
              f"投影:{projected_points if not paused else '-':>6}  "
              f"buf:{lidar_queue.qsize()}", end="")

        media_now_s = get_media_time_s()
        if vid_total > 0:
            next_frame_media_s = min(vid_total / vid_fps, (vid_frame_idx + 1) / vid_fps)
        else:
            next_frame_media_s = media_now_s + frame_interval
        wait_s = max(0.0, (next_frame_media_s - media_now_s) / max(playback_speed, 1e-6))
        elapsed = time.time() - t0
        key = cv2.waitKey(max(1, int(max(0.0, wait_s - elapsed) * 1000))) & 0xFF
        if   key in (ord('q'), 27): break
        elif key == ord(' '):
            if paused:
                paused = False
                sync_media_clock(media_clock_anchor_s)
            else:
                sync_media_clock(get_media_time_s())
                paused = True
            print(f"\n[{'暂停' if paused else '继续'}]")
        elif key in (ord('i'), ord('I')):
            current_media_s = get_media_time_s()
            cur_idx = speed_levels.index(playback_speed)
            playback_speed = speed_levels[(cur_idx + 1) % len(speed_levels)]
            sync_media_clock(current_media_s)
            print(f"\n[速度] {playback_speed:.1f}x")
        elif key == ord('s'):
            fn = f"snapshot_{vid_frame_idx:05d}.jpg"
            cv2.imwrite(fn, display)
            print(f"\n[✓] 保存: {fn}")

    running_flag[0] = False
    stop_evt.set()
    cap.release()
    cv2.destroyAllWindows()
    print("\n[融合播放结束]")

# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  命令行入口
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="LiDAR + Camera Fusion")
    parser.add_argument("csv_path", help="点云 CSV 文件路径")
    parser.add_argument("video_path", help="视频文件路径")
    parser.add_argument("--min-distance", type=float, default=None, help="最小投影距离（米）")
    parser.add_argument("--max-distance", type=float, default=None, help="最大投影距离（米）")
    parser.add_argument("--point-radius", type=float, default=None, help="投影点半径（像素，支持小数）")
    parser.add_argument("--angle-x", type=float, default=None, help="X 轴角修正（度）")
    parser.add_argument("--angle-y", type=float, default=None, help="Y 轴角修正（度）")
    parser.add_argument("--angle-z", type=float, default=None, help="Z 轴角修正（度）")
    args = parser.parse_args()

    csv_path = args.csv_path
    video_path = args.video_path

    for p in [csv_path, video_path]:
        if not os.path.exists(p):
            print(f"[✗] 文件不存在: {p}")
            sys.exit(1)

    runtime_cfg = FusionConfig()
    if args.min_distance is not None:
        runtime_cfg.MIN_DISTANCE = float(args.min_distance)
    if args.max_distance is not None:
        runtime_cfg.MAX_DISTANCE = float(args.max_distance)
    if args.point_radius is not None:
        runtime_cfg.POINT_RADIUS = float(args.point_radius)
    if args.angle_x is not None:
        runtime_cfg.ANGLE_X_DEG = float(args.angle_x)
    if args.angle_y is not None:
        runtime_cfg.ANGLE_Y_DEG = float(args.angle_y)
    if args.angle_z is not None:
        runtime_cfg.YAW_ANGLE_DEG = float(args.angle_z)

    fuse_and_play(csv_path, video_path, calib=CalibConfig(), cfg=runtime_cfg)
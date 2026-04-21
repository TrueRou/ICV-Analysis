"""
多帧点云回放工具 —— 流式加载版
核心优化：分块读取 CSV，后台线程预加载帧，主线程只负责渲染
适合 10GB+ 的大文件，启动快、内存占用低

用法: python player.py <csv文件路径> [着色模式] [帧间隔秒] [视角] [是否过滤地面点]
示例: python player.py lidar.csv intensity 0.1 iso n
"""

import open3d as o3d
import numpy as np
import pandas as pd
import sys
import os
import time
import threading
import queue


# ─────────────────────────────────────────────
#  配置
# ─────────────────────────────────────────────
class PlayerConfig:
    COLOR_MODE         = "intensity"  # intensity | height | distance | ring
    POINT_SIZE         = 1.0
    FRAME_INTERVAL     = 0.1          # 每帧停留时间（秒）
    MIN_DISTANCE       = 0.5
    MAX_DISTANCE       = 100.0
    GROUND_Z_THRESHOLD = -1.5           # z 轴阈值，低于此值的点被视为地面点
    FILTER_GROUND      = True
    WINDOW_WIDTH       = 1280
    WINDOW_HEIGHT      = 720

    # 每次从磁盘读多少行（越大速度越快，内存占用越多）
    # 建议：内存 8G → 500_000，内存 16G+ → 1_000_000
    CHUNK_SIZE         = 500_000

    # 内存中最多预加载多少帧
    FRAME_BUFFER       = 5

    # 兜底固定分帧大小（azimuth 检测失败时使用）
    # 32线 ≈ 57600，16线 ≈ 28800，64线 ≈ 115200
    POINTS_PER_FRAME   = 57600

    # 默认视角: top(正上方俯视) | iso(斜45度)
    VIEW_PRESET        = "top"


# ─────────────────────────────────────────────
#  着色
# ─────────────────────────────────────────────
def normalize(arr):
    mn, mx = float(arr.min()), float(arr.max())
    return np.zeros_like(arr, dtype=float) if mx == mn else (arr - mn) / (mx - mn)


def colorize(df, mode):
    import matplotlib.cm as cm
    col, cmap_name = {
        "intensity": ("intensity", "jet"),
        "height":    ("z",         "RdYlGn"),
        "distance":  ("distance",  "plasma"),
        "ring":      ("ring",      "hsv"),
    }.get(mode, ("intensity", "jet"))
    if col not in df.columns:
        col = "intensity"
    norm = normalize(df[col].values.astype(float))
    return cm.get_cmap(cmap_name)(norm)[:, :3].astype(np.float64)


def df_to_pcd(df, mode):
    pcd = o3d.geometry.PointCloud()
    pcd.points = o3d.utility.Vector3dVector(df[["x", "y", "z"]].values.astype(np.float64))
    pcd.colors = o3d.utility.Vector3dVector(colorize(df, mode))
    return pcd


def apply_view_preset(ctr, preset):
    """设置相机默认视角。"""
    view = (preset or "top").strip().lower()

    if view == "iso":
        ctr.set_zoom(0.45)
        # 斜45度俯视（从上往下看）
        ctr.set_front([-0.5, -0.5, 0.7])
        ctr.set_up([0, 0, 1])
        return "iso"

    # 默认正上方俯视（从上往下看）
    ctr.set_zoom(0.45)
    ctr.set_front([0, 0, 1])
    ctr.set_up([0, 1, 0])
    return "top"


# ─────────────────────────────────────────────
#  单 chunk 内切帧
# ─────────────────────────────────────────────
def split_chunk(df, leftover, pts_per_frame):
    """
    将 leftover + df 合并后切帧。
    返回 (完整帧列表, 新 leftover)
    """
    if len(leftover) > 0:
        df = pd.concat([leftover, df], ignore_index=True)

    frames = []



    if "azimuth" in df.columns:
        az = df["azimuth"].values.astype(float)
        jumps = np.where(np.diff(az) < -180)[0] + 1
        if len(jumps) > 0:
            bounds = np.concatenate([[0], jumps, [len(df)]])
            for i in range(len(bounds) - 1):
                seg = df.iloc[bounds[i]:bounds[i+1]]
                if i < len(bounds) - 2:          # 非末段 → 完整帧
                    if len(seg) > 100:
                        frames.append(seg.reset_index(drop=True))
                else:                             # 末段 → 留给下一 chunk
                    leftover = seg.reset_index(drop=True)
            return frames, leftover

    # 方案2：固定点数切帧
    total = len(df)
    i = 0
    while i + pts_per_frame <= total:
        frames.append(df.iloc[i:i + pts_per_frame].reset_index(drop=True))
        i += pts_per_frame
    leftover = df.iloc[i:].reset_index(drop=True)
    return frames, leftover


# ─────────────────────────────────────────────
#  后台线程：流式读取，帧放入队列
# ─────────────────────────────────────────────
def stream_loader(filepath, frame_queue, cfg, stop_event):
    # 采样估算每帧点数
    sample = pd.read_csv(filepath, nrows=5000)
    sample.columns = sample.columns.str.strip().str.lower()
    pts_per_frame = cfg.POINTS_PER_FRAME
    if "ring" in sample.columns:
        n_rings = sample["ring"].nunique()
        if n_rings > 1:
            pts_per_frame = n_rings * 1800
            print(f"[✓] 检测到 {n_rings} 线束，每帧约 {pts_per_frame} 点")

    leftover  = pd.DataFrame()
    frame_idx = 0
    total_pts = 0

    for chunk in pd.read_csv(filepath, chunksize=cfg.CHUNK_SIZE):
        if stop_event.is_set():
            break

        chunk.columns = chunk.columns.str.strip().str.lower()
        chunk = chunk.dropna(subset=["x", "y", "z", "distance"])
        chunk = chunk[(chunk["distance"] >= cfg.MIN_DISTANCE) &
                      (chunk["distance"] <= cfg.MAX_DISTANCE)]
        if cfg.FILTER_GROUND:
            chunk = chunk[chunk["z"] > cfg.GROUND_Z_THRESHOLD]
        if len(chunk) == 0:
            continue

        total_pts += len(chunk)
        frames, leftover = split_chunk(chunk, leftover, pts_per_frame)

        for frame_df in frames:
            if stop_event.is_set():
                break
            # 缓冲区满时等待（防止内存爆炸）
            while frame_queue.qsize() >= cfg.FRAME_BUFFER and not stop_event.is_set():
                time.sleep(0.02)
            frame_queue.put(frame_df)
            frame_idx += 1

        print(f"\r[后台加载] 已读 {total_pts:,} 点 | 已切 {frame_idx} 帧 | "
              f"缓冲 {frame_queue.qsize()}/{cfg.FRAME_BUFFER}", end="")


# ─────────────────────────────────────────────
#  主播放器
# ─────────────────────────────────────────────
def play(filepath, cfg=None):
    if cfg is None:
        cfg = PlayerConfig()

    print(f"[→] 文件: {filepath}")
    print(f"[i] 分块: {cfg.CHUNK_SIZE:,} 行/块  |  缓冲: {cfg.FRAME_BUFFER} 帧")
    print(f"[i] 视角: {cfg.VIEW_PRESET}")
    print(f"[i] 过滤地面点: {cfg.FILTER_GROUND}")
    print(f"[i] 首帧就绪后立即开始播放，无需等待整个文件读完\n")

    def start_loader():
        fq = queue.Queue(maxsize=cfg.FRAME_BUFFER + 2)
        se = threading.Event()
        t  = threading.Thread(target=stream_loader,
                              args=(filepath, fq, cfg, se), daemon=True)
        t.start()
        return fq, se, t

    frame_queue, stop_event, loader_thread = start_loader()

    # 等待第一帧
    print("[等待首帧...]")
    first_frame = frame_queue.get()
    if first_frame is None:
        print("[!] 无有效数据，请检查过滤参数")
        stop_event.set()
        return
    print(f"[✓] 首帧 {len(first_frame)} 个点，开始播放\n")

    # ── Open3D 窗口 ───────────────────────────
    vis = o3d.visualization.Visualizer()
    vis.create_window(
        window_name=f"点云回放（流式）| {os.path.basename(filepath)}",
        width=cfg.WINDOW_WIDTH,
        height=cfg.WINDOW_HEIGHT,
    )
    opt = vis.get_render_option()
    opt.point_size       = cfg.POINT_SIZE
    opt.background_color = np.array([0.05, 0.05, 0.1])

    vis.add_geometry(o3d.geometry.TriangleMesh.create_coordinate_frame(size=3.0))
    pcd = df_to_pcd(first_frame, cfg.COLOR_MODE)
    vis.add_geometry(pcd)

    ctr = vis.get_view_control()
    cfg.VIEW_PRESET = apply_view_preset(ctr, cfg.VIEW_PRESET)

    print("[操作]  左键旋转 | 右键平移 | = 放大 | - 缩小 | Q/ESC 退出\n")

    # ── 主循环 ────────────────────────────────
    current_df = first_frame
    frame_idx  = 1

    while True:
        if not vis.poll_events():
            break

        # 非阻塞取下一帧
        try:
            nxt = frame_queue.get_nowait()
            if nxt is None:
                # 文件播完 → 重新启动 loader 实现循环播放
                stop_event.set()
                loader_thread.join(timeout=1)
                frame_queue, stop_event, loader_thread = start_loader()
                nxt = frame_queue.get()          # 等新的第一帧
                if nxt is None:
                    break
                frame_idx = 0
            current_df = nxt
            frame_idx += 1
        except queue.Empty:
            pass  # 缓冲暂空，继续渲染当前帧

        new_pcd = df_to_pcd(current_df, cfg.COLOR_MODE)
        pcd.points = new_pcd.points
        pcd.colors = new_pcd.colors
        vis.update_geometry(pcd)

        print(f"\r  帧 {frame_idx:>5}  点数 {len(current_df):>6}  "
              f"缓冲 {frame_queue.qsize()}/{cfg.FRAME_BUFFER}", end="")

        vis.update_renderer()
        time.sleep(cfg.FRAME_INTERVAL)

    stop_event.set()
    vis.destroy_window()
    print("\n[回放结束]")


# ─────────────────────────────────────────────
#  命令行入口
# ─────────────────────────────────────────────
if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("用法: python player.py <csv文件路径> [着色模式] [帧间隔秒] [视角] [是否过滤地面点]")
        print("示例: python player.py lidar.csv intensity 0.1 iso n")
        print("      视角可选: top | iso")
        print("      过滤地面点可选: y | n  (y=过滤, n=不过滤)")
        sys.exit(1)

    path = sys.argv[1]
    if not os.path.exists(path):
        print(f"[✗] 文件不存在: {path}")
        sys.exit(1)

    cfg = PlayerConfig()
    if len(sys.argv) >= 3:
        cfg.COLOR_MODE = sys.argv[2]
    if len(sys.argv) >= 4:
        cfg.FRAME_INTERVAL = float(sys.argv[3])
    if len(sys.argv) >= 5:
        cfg.VIEW_PRESET = sys.argv[4].lower()

    if len(sys.argv) >= 6:
        raw_filter_ground = sys.argv[5].strip().lower()
        if raw_filter_ground == "y":
            cfg.FILTER_GROUND = True
        elif raw_filter_ground == "n":
            cfg.FILTER_GROUND = False
        else:
            print(f"[!] 未知过滤参数: {sys.argv[5]}，仅支持 y/n，已沿用默认值 {cfg.FILTER_GROUND}")

    if cfg.VIEW_PRESET not in {"top", "iso"}:
        print(f"[!] 未知视角: {cfg.VIEW_PRESET}，已回退为 top")
        cfg.VIEW_PRESET = "top"

    play(path, cfg)
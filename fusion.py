"""
激光雷达点云 + 摄像头视频融合工具
功能：将点云投影到视频帧上，按距离着色显示，支持导出融合视频

用法:
  python fusion.py <csv文件> <视频文件>
  python fusion.py lidar.csv camera.mp4

依赖:
  pip install opencv-python numpy pandas
"""

import cv2
import numpy as np
import pandas as pd
import sys
import os
import time
import threading
import queue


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
    # 旋转矩阵 R（3×3），从手册的欧拉角换算，或直接填手册给的矩阵
    # 如果手册给的是欧拉角（roll/pitch/yaw，单位度），用下面的辅助函数换算
    #
    # 示例：雷达在相机正前上方，两者基本平行，几乎无旋转
    R = np.eye(3, dtype=np.float64)

    # 平移向量 T（单位：米）：雷达原点相对于相机原点的位移
    # [右, 下, 前]（相机坐标系）
    T = np.array([0.0, -0.2, 0.0], dtype=np.float64)   # 雷达在相机上方 20cm


def euler_to_rotation(roll_deg, pitch_deg, yaw_deg) -> np.ndarray:
    """
    欧拉角（度）→ 旋转矩阵
    如果手册给的是角度，用这个函数转换后填入 CalibConfig.R
    用法示例：
        CalibConfig.R = euler_to_rotation(roll=0, pitch=-2.5, yaw=0)
    """
    r = np.radians(roll_deg)
    p = np.radians(pitch_deg)
    y = np.radians(yaw_deg)

    Rx = np.array([[1, 0, 0],
                   [0, np.cos(r), -np.sin(r)],
                   [0, np.sin(r),  np.cos(r)]])
    Ry = np.array([[ np.cos(p), 0, np.sin(p)],
                   [0, 1, 0],
                   [-np.sin(p), 0, np.cos(p)]])
    Rz = np.array([[np.cos(y), -np.sin(y), 0],
                   [np.sin(y),  np.cos(y), 0],
                   [0, 0, 1]])
    return Rz @ Ry @ Rx


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  播放器配置
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
class FusionConfig:
    # 点的显示半径（像素），越大越容易看到
    POINT_RADIUS    = 3

    # 只投影这个距离范围内的点（过滤太近/太远的噪点）
    MIN_DISTANCE    = 0.5
    MAX_DISTANCE    = 50.0

    # 着色依据: "distance"（按距离） | "intensity"（按强度） | "height"（按高度Z）
    COLOR_BY        = "distance"

    # CSV 分块读取大小
    CHUNK_SIZE      = 500_000

    # 帧缓冲数量
    FRAME_BUFFER    = 8

    # 每帧点数（32线≈57600，16线≈28800）
    POINTS_PER_FRAME = 57600

    # 是否把融合结果保存为视频
    SAVE_OUTPUT     = False
    OUTPUT_PATH     = "fusion_output.mp4"

    # 显示窗口缩放比例（1.0=原始分辨率，0.5=缩小一半）
    DISPLAY_SCALE   = 0.5

    # 地面过滤
    FILTER_GROUND      = True
    GROUND_Z_THRESHOLD = -1.5


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  标定矩阵构建
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def build_projection_matrix(calib: CalibConfig):
    """构建内参矩阵 K 和 4×4 外参变换矩阵"""
    K = np.array([
        [calib.FX,       0, calib.CX],
        [      0, calib.FY, calib.CY],
        [      0,       0,       1],
    ], dtype=np.float64)

    # 4×4 齐次变换矩阵
    T_lidar2cam = np.eye(4, dtype=np.float64)
    T_lidar2cam[:3, :3] = calib.R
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
        import matplotlib.cm as cm
        lut = (cm.get_cmap("jet")(np.linspace(0, 1, 256))[:, :3] * 255).astype(np.uint8)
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
                   radius: int) -> np.ndarray:
    """在 frame 上绘制投影点，返回叠加结果"""
    result = frame.copy()
    if len(uv) == 0:
        return result

    if radius <= 1:
        # 半径 ≤ 1：直接像素赋值，速度最快
        result[uv[:, 1], uv[:, 0]] = colors_bgr
    else:
        # 半径 > 1：批量画圆（用 NumPy 广播，比 for 循环快 10 倍）
        h, w = result.shape[:2]
        y_coords = uv[:, 1]
        x_coords = uv[:, 0]
        for dy in range(-radius, radius + 1):
            for dx in range(-radius, radius + 1):
                if dx*dx + dy*dy <= radius*radius:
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
    frame_cnt = 0

    for chunk in pd.read_csv(csv_path, chunksize=cfg.CHUNK_SIZE):
        if stop_evt.is_set():
            break
        chunk.columns = chunk.columns.str.strip().str.lower()
        chunk = chunk.dropna(subset=["x", "y", "z", "distance"])
        chunk = chunk[(chunk["distance"] >= cfg.MIN_DISTANCE) &
                      (chunk["distance"] <= cfg.MAX_DISTANCE)]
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
            lidar_queue.put(f)
            frame_cnt += 1

    if len(leftover) > 100 and not stop_evt.is_set():
        lidar_queue.put(leftover)
    lidar_queue.put(None)


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  主融合播放器
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
def fuse_and_play(csv_path: str, video_path: str,
                  calib: CalibConfig = None,
                  cfg: FusionConfig = None):

    if calib is None:
        calib = CalibConfig()
    if cfg is None:
        cfg = FusionConfig()

    # ── 标定矩阵 ─────────────────────────────
    K, T_lidar2cam = build_projection_matrix(calib)
    print(f"[✓] 内参矩阵 K:\n{K}")
    print(f"[✓] 外参矩阵 T_lidar2cam:\n{T_lidar2cam}\n")

    # ── 打开视频 ──────────────────────────────
    cap = cv2.VideoCapture(video_path)
    if not cap.isOpened():
        print(f"[✗] 无法打开视频: {video_path}")
        return

    vid_w   = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    vid_h   = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    vid_fps = cap.get(cv2.CAP_PROP_FPS) or 10.0
    vid_total = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    print(f"[✓] 视频: {vid_w}×{vid_h}  {vid_fps:.1f}fps  共 {vid_total} 帧")

    # ── 输出视频（可选）──────────────────────
    writer = None
    if cfg.SAVE_OUTPUT:
        fourcc = cv2.VideoWriter_fourcc(*"mp4v")
        out_w  = int(vid_w * cfg.DISPLAY_SCALE)
        out_h  = int(vid_h * cfg.DISPLAY_SCALE)
        writer = cv2.VideoWriter(cfg.OUTPUT_PATH, fourcc, vid_fps, (out_w, out_h))
        print(f"[✓] 输出视频: {cfg.OUTPUT_PATH}  {out_w}×{out_h}")

    # ── 启动点云后台加载 ──────────────────────
    lidar_queue = queue.Queue(maxsize=cfg.FRAME_BUFFER + 2)
    stop_evt    = threading.Event()
    t = threading.Thread(target=lidar_stream_loader,
                         args=(csv_path, lidar_queue, cfg, stop_evt),
                         daemon=True)
    t.start()

    print("[等待首帧点云...]")
    lidar_frame = lidar_queue.get()
    if lidar_frame is None:
        print("[!] 点云无有效数据")
        stop_evt.set()
        cap.release()
        return
    print(f"[✓] 首帧点云 {len(lidar_frame)} 个点，开始融合播放\n")

    print("[操作]  空格=暂停/继续 | S=保存当前帧 | Q/ESC=退出\n")

    # ── 主循环 ────────────────────────────────
    vid_frame_idx  = 0
    lidar_frame_idx = 0
    paused          = False
    frame_interval  = 1.0 / vid_fps

    while True:
        t0 = time.time()

        # 读视频帧
        if not paused:
            ret, vid_frame = cap.read()
            if not ret:
                print("\n[i] 视频播放完毕，循环重播")
                cap.set(cv2.CAP_PROP_POS_FRAMES, 0)
                ret, vid_frame = cap.read()
                vid_frame_idx = 0
                if not ret:
                    break
            vid_frame_idx += 1

            # 每隔若干视频帧取一帧点云（简单对齐策略）
            if vid_frame_idx % max(1, int(vid_fps / 10)) == 0:
                try:
                    nxt = lidar_queue.get_nowait()
                    if nxt is None:
                        # 点云播完，重启 loader
                        stop_evt.set()
                        t.join(timeout=1)
                        stop_evt.clear()
                        lidar_queue = queue.Queue(maxsize=cfg.FRAME_BUFFER + 2)
                        t = threading.Thread(target=lidar_stream_loader,
                                             args=(csv_path, lidar_queue, cfg, stop_evt),
                                             daemon=True)
                        t.start()
                        nxt = lidar_queue.get()
                        lidar_frame_idx = 0
                    lidar_frame = nxt
                    lidar_frame_idx += 1
                except queue.Empty:
                    pass  # 点云暂无新帧，复用上一帧

            # ── 投影 ─────────────────────────
            pts_xyz = lidar_frame[["x", "y", "z"]].values.astype(np.float64)
            uv, valid_idx = project_lidar_to_image(
                pts_xyz, K, calib.DIST, T_lidar2cam, vid_w, vid_h
            )

            # ── 着色 ─────────────────────────
            if len(uv) > 0:
                color_vals = get_color_values(lidar_frame, valid_idx, cfg.COLOR_BY)
                colors_bgr = values_to_bgr(color_vals)
                result = overlay_points(vid_frame, uv, colors_bgr, cfg.POINT_RADIUS)
            else:
                result = vid_frame.copy()

            # ── HUD 信息 ──────────────────────
            cv2.putText(result,
                f"Video:{vid_frame_idx}/{vid_total}  LiDAR:{lidar_frame_idx}  "
                f"Points:{len(uv)}/{len(pts_xyz)}",
                (10, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 1)
            cv2.putText(result,
                f"Color:{cfg.COLOR_BY}  Dist:{cfg.MIN_DISTANCE}~{cfg.MAX_DISTANCE}m",
                (10, 55), cv2.FONT_HERSHEY_SIMPLEX, 0.5, (0, 200, 255), 1)

            # 缩放显示
            if cfg.DISPLAY_SCALE != 1.0:
                dw = int(vid_w * cfg.DISPLAY_SCALE)
                dh = int(vid_h * cfg.DISPLAY_SCALE)
                display = cv2.resize(result, (dw, dh))
            else:
                display = result

            if writer:
                writer.write(display)

        # ── 显示 ─────────────────────────────
        cv2.imshow("LiDAR + Camera Fusion", display)

        print(f"\r  视频帧 {vid_frame_idx:>5}  点云帧 {lidar_frame_idx:>5}  "
              f"投影点 {len(uv) if not paused else '-':>6}  "
              f"缓冲 {lidar_queue.qsize()}", end="")

        # ── 按键处理 ─────────────────────────
        elapsed = time.time() - t0
        wait_ms = max(1, int((frame_interval - elapsed) * 1000))
        key = cv2.waitKey(wait_ms) & 0xFF
        if key in (ord('q'), 27):           # Q / ESC
            break
        elif key == ord(' '):               # 空格：暂停/继续
            paused = not paused
            print(f"\n[{'暂停' if paused else '继续'}]")
        elif key == ord('s'):               # S：保存当前帧
            fname = f"snapshot_{vid_frame_idx:05d}.jpg"
            cv2.imwrite(fname, display)
            print(f"\n[✓] 保存: {fname}")

    # ── 清理 ─────────────────────────────────
    stop_evt.set()
    cap.release()
    if writer:
        writer.release()
        print(f"\n[✓] 已保存融合视频: {cfg.OUTPUT_PATH}")
    cv2.destroyAllWindows()
    print("\n[融合播放结束]")


# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
#  命令行入口
# ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("用法: python fusion.py <csv文件> <视频文件>")
        print("示例: python fusion.py lidar.csv camera.mp4")
        sys.exit(1)

    csv_path   = sys.argv[1]
    video_path = sys.argv[2]

    for p in [csv_path, video_path]:
        if not os.path.exists(p):
            print(f"[✗] 文件不存在: {p}")
            sys.exit(1)

    fuse_and_play(csv_path, video_path)
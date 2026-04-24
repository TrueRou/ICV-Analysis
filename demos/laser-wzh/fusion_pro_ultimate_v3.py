""""融合播放(14)"""
import cv2
import numpy as np
import pandas as pd
import math
import subprocess
import json
from datetime import datetime, timezone, timedelta

# ==========================================
#         --- 核心控制台 (配置区) ---
# ==========================================
VIDEO_FILE = '../VIDEO/VIDEO_162906_01.mp4'
CSV_FILE = '../CSV/CSV_163420_max.csv'

# 1. 播放与时间控制
PLAY_SPEED = 1.0
AUTO_TIME_SYNC = True
MANUAL_OFFSET_SEC = 0.0

# 2. ⭐ 姿态校准 (雷达自身的倾角修正)
# 雷达上仰了，Pitch填负值
YAW_DEG = -222.0
PITCH_DEG = -3.0
ROLL_DEG = 0.0

# 3. ⭐ 平移校准 (相机坐标系下的绝对位置)
# X正=偏右，Y正=偏下，Z正=偏前
TRANS_X = 0.03
TRANS_Y = -0.30
TRANS_Z = -0.88

# 4. ⭐ 双图层高度与材质过滤
GROUND_Z_THRESHOLD = -1.5
LINE_INTENSITY = 10  # 强度过滤
MIN_INTENSITY_ABOVE = 0

# 5. ⭐ 图层渲染配置
POINT_SIZE_OBSTACLE = 3  # 汽车点阵大
POINT_SIZE_GROUND = 2  # 车道线细

# 6. 相机内参及畸变
K = np.array([[2041.2336, 0, 997.6867], [0, 2038.7690, 544.6814], [0, 0, 1]], dtype=np.float64)
D = np.array([-0.5293, 0.3746, 0, 0, 0], dtype=np.float64)
# ==========================================

# 独立色卡
_JET_LUT = cv2.applyColorMap(np.arange(256, dtype=np.uint8), cv2.COLORMAP_JET).squeeze(1)
_AUTUMN_LUT = cv2.applyColorMap(np.arange(256, dtype=np.uint8), cv2.COLORMAP_AUTUMN).squeeze(1)


def get_colors(values, max_val, lut, invert=False):
    norm = np.clip(values / max_val, 0, 1.0)
    if invert: norm = 1.0 - norm
    return lut[(norm * 255).astype(np.uint8)]


def get_video_unix_start_ts(video_path):
    try:
        cmd = ["ffprobe", "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", video_path]
        fmt_data = json.loads(subprocess.run(cmd, stdout=subprocess.PIPE, text=True).stdout)
        c_time = fmt_data.get("format", {}).get("tags", {}).get("creation_time")
        dt = datetime.fromisoformat(c_time.replace("Z", "+00:00"))
        if dt.tzinfo is None: dt = dt.replace(tzinfo=timezone.utc)
        return float(dt.timestamp())
    except:
        return np.nan


def build_matrices():
    """严格构建从 雷达 到 相机 的 4x4 外参矩阵"""
    # 1. 雷达自身的角度校正
    rx, ry, rz = math.radians(ROLL_DEG), math.radians(PITCH_DEG), math.radians(YAW_DEG)
    R_x = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
    R_y = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    R_z = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
    R_adjust = R_z @ R_y @ R_x

    # 2. 雷达 -> 相机坐标系的基准映射 (X_cam=X, Y_cam=-Z, Z_cam=Y)
    R_lidar2cam = np.array([
        [1.0, 0.0, 0.0],
        [0.0, 0.0, -1.0],
        [0.0, 1.0, 0.0]
    ], dtype=np.float64)

    # 最终旋转矩阵
    R_final = R_lidar2cam @ R_adjust

    # 最终相机平移量, T向量在相机坐标系下
    T_final = np.array([TRANS_X, TRANS_Y, TRANS_Z], dtype=np.float64)

    return R_final, T_final, R_adjust


def frame_stream_generator(csv_file):
    curr_df, curr_id = [], None
    for chunk in pd.read_csv(csv_file, chunksize=100000, usecols=['frame_id', 'timestamp', 'x', 'y', 'z', 'intensity']):
        for f_id, group in chunk.groupby('frame_id'):
            if curr_id is None: curr_id = f_id
            if f_id == curr_id:
                curr_df.append(group)
            else:
                yield curr_id, pd.concat(curr_df)
                curr_id, curr_df = f_id, [group]
    if curr_df: yield curr_id, pd.concat(curr_df)


def play_fusion():
    print("启动视觉融合引擎...")

    cap = cv2.VideoCapture(VIDEO_FILE)
    fps, w, h = cap.get(cv2.CAP_PROP_FPS) or 30.0, int(cap.get(cv2.CAP_PROP_FRAME_WIDTH)), int(
        cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))

    df_ts = pd.read_csv(CSV_FILE, usecols=['timestamp'])
    ts_min, ts_duration = df_ts['timestamp'].min(), df_ts['timestamp'].max() - df_ts['timestamp'].min()
    del df_ts

    video_start_ts = get_video_unix_start_ts(VIDEO_FILE) if AUTO_TIME_SYNC else np.nan
    lidar_gen = frame_stream_generator(CSV_FILE)
    try:
        curr_lidar_id, curr_lidar_df = next(lidar_gen)
    except:
        return

    # 获取数学矩阵
    R_final, T_final, R_adjust = build_matrices()

    frame_idx = 0
    while cap.isOpened():
        ret, frame = cap.read()
        if not ret: break
        if PLAY_SPEED > 1.0:
            for _ in range(int(PLAY_SPEED) - 1): cap.read(); frame_idx += 1
        frame_idx += 1

        target_ts = video_start_ts + (frame_idx / fps) + MANUAL_OFFSET_SEC if AUTO_TIME_SYNC and np.isfinite(
            video_start_ts) else ts_min + ((frame_idx / total_frames) * ts_duration) + MANUAL_OFFSET_SEC
        while curr_lidar_df['timestamp'].iloc[-1] < target_ts:
            try:
                curr_lidar_id, curr_lidar_df = next(lidar_gen)
            except:
                break

        raw_xyz = curr_lidar_df[['x', 'y', 'z']].values.astype(np.float64)
        ints = curr_lidar_df['intensity'].values

        # ⭐ 核心改进 1：计算雷达“水平化”后的高度，切割地面和汽车
        leveled_xyz = (R_adjust @ raw_xyz.T).T
        z_leveled = leveled_xyz[:, 2]

        # 转换为最终相机坐标系 (N, 3)
        pts_cam = (R_final @ raw_xyz.T).T + T_final

        # 只保留正前方的点
        front_mask = (pts_cam[:, 2] > 0.5) & (pts_cam[:, 2] < 200.0)

        if not any(front_mask):
            cv2.imshow('ICV Z-Buffer Fusion', cv2.resize(frame, (1280, 720)))
            if cv2.waitKey(1) & 0xFF == ord('q'): break
            continue

        pts_valid = pts_cam[front_mask]
        z_lev_valid = z_leveled[front_mask]
        ints_valid = ints[front_mask]
        dist_valid = pts_valid[:, 2]  # 相机坐标系下，Z是深度

        # 投影计算
        img_pts, _ = cv2.projectPoints(pts_valid, np.zeros(3), np.zeros(3), K, D)
        img_pts = img_pts.reshape(-1, 2)

        # 筛选有效像素范围
        in_frame_mask = (img_pts[:, 0] >= 0) & (img_pts[:, 0] < w) & (img_pts[:, 1] >= 0) & (img_pts[:, 1] < h)

        # 准备数据集合
        pts_to_draw = img_pts[in_frame_mask]
        z_lev_to_draw = z_lev_valid[in_frame_mask]
        ints_to_draw = ints_valid[in_frame_mask]
        dist_to_draw = dist_valid[in_frame_mask]

        # 划分图层
        mask_ground = (z_lev_to_draw <= GROUND_Z_THRESHOLD) & (ints_to_draw > LINE_INTENSITY)
        mask_obstacle = (z_lev_to_draw > GROUND_Z_THRESHOLD) & (ints_to_draw >= MIN_INTENSITY_ABOVE)

        # 渲染闭包：自带深度排序的绘画函数
        def draw_layer(mask, size, color_mode, max_val, lut):
            if not any(mask): return
            uv_layer = pts_to_draw[mask].astype(int)
            dist_layer = dist_to_draw[mask]

            # 颜色计算
            basis = dist_layer if color_mode == 'distance' else ints_to_draw[mask]
            colors = get_colors(basis, max_val, lut, invert=(color_mode == 'distance'))[:, ::-1]  # RGB转BGR

            # ⭐ 核心改进 3：深度降序排序
            sort_idx = np.argsort(-dist_layer)
            uv_sorted = uv_layer[sort_idx]
            colors_sorted = colors[sort_idx]

            for i in range(len(uv_sorted)):
                u, v = uv_sorted[i]
                cv2.circle(frame, (u, v), size, tuple(int(c) for c in colors_sorted[i]), -1)

        # 渲染顺序：
        # 第一层：先画地面
        draw_layer(mask_ground, POINT_SIZE_GROUND, 'intensity', 255.0, _AUTUMN_LUT)
        # 第二层：后画汽车障碍物，完美覆盖地面！
        draw_layer(mask_obstacle, POINT_SIZE_OBSTACLE, 'distance', 70.0, _JET_LUT)

        # UI 叠加
        dt_bjs = datetime.fromtimestamp(target_ts, tz=timezone.utc) + timedelta(hours=8)
        cv2.putText(frame, f"BJS: {dt_bjs.strftime('%H:%M:%S.%f')[:-3]}", (20, 30), 1, 1.2, (0, 255, 0), 2)
        cv2.putText(frame, f"Pitch: {PITCH_DEG} | Ty: {TRANS_Y}", (20, 60), 1, 1.2, (0, 255, 255), 2)

        cv2.imshow('ICV Z-Buffer Fusion', cv2.resize(frame, (1280, 720)))

        key = cv2.waitKey(int(33 / PLAY_SPEED)) & 0xFF
        if key == ord('q'): break

    cap.release();
    cv2.destroyAllWindows()


if __name__ == "__main__":
    play_fusion()
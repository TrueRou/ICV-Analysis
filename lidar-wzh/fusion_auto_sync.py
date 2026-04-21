""""融合播放(9)"""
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
VIDEO_FILE = '../VIDEO/VIDEO_162906_01.mp4'  # 视频文件名
CSV_FILE = '../CSV/CSV_163420_max.csv'  # CSV文件名

# 1. ⭐ 播放与时间控制
PLAY_SPEED = 1.0  # 播放倍速
AUTO_TIME_SYNC = True  # 开启自动时间对齐 (基于 ffprobe 提取绝对时间)
MANUAL_OFFSET_SEC = 0.0  # 手动微调时间(秒)。自动对齐后若还有微小偏差，可调此值(如 0.5 或 -0.5)

# 2. 空间外参微调：旋转 (单位：度)
LIDAR_HEADING_OFFSET_DEG = -222.0  # 已验证为正确的偏航角
PITCH_DEG = 0.0
ROLL_DEG = 0.0

# 3. 空间外参微调：平移 (单位：米)
TRANS_X = -0.03
TRANS_Y = 0.88
TRANS_Z = -0.18

# 4. ⭐ 视觉与过滤配置
POINT_SIZE = 2  # 像素点大小
MIN_INTENSITY = 10  # 强度过滤
MIN_DISTANCE = 0.2  # 最近点
MAX_DISTANCE = 500.0  # 最远点
FILTER_GROUND = False  # 地面波过滤
GROUND_Z_THRESHOLD = -2.5  # 过滤高度，以雷达为原点

# 5. 相机内参及畸变
K = np.array([[2041.23, 0, 997.69],
              [0, 2038.77, 544.68],
              [0, 0, 1]], dtype=np.float32)
DIST_COEFFS = np.array([-0.529, 0.375, 0, 0, 0], dtype=np.float32)


# ==========================================

# --- 底层时间解析工具 ---
def _run_ffprobe_json(extra_args):
    cmd = ["ffprobe", "-v", "quiet", "-print_format", "json"] + extra_args
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, check=True)
    return json.loads(result.stdout)


def _safe_float(v):
    try:
        return float(v)
    except:
        return None


def _parse_iso_to_unix(time_str):
    if not time_str: return np.nan
    clean = str(time_str).replace("Z", "+00:00")
    dt = datetime.fromisoformat(clean)
    if dt.tzinfo is None: dt = dt.replace(tzinfo=timezone.utc)
    return float(dt.timestamp())


def get_video_unix_start_ts(video_path):
    """自动获取视频绝对 Unix 时间"""
    try:
        fmt_data = _run_ffprobe_json(["-show_format", "-show_streams", video_path])
        creation_time = fmt_data.get("format", {}).get("tags", {}).get("creation_time")
        creation_unix = _parse_iso_to_unix(creation_time)

        frame_data = _run_ffprobe_json([
            "-select_streams", "v:0", "-read_intervals", "%+#1",
            "-show_entries", "frame=best_effort_timestamp_time,pkt_pts_time,pkt_dts_time",
            "-show_frames", video_path,
        ])
        first_pts = None
        frames = frame_data.get("frames", [])
        if frames:
            for key in ("best_effort_timestamp_time", "pkt_pts_time", "pkt_dts_time"):
                ts = _safe_float(frames[0].get(key))
                if ts is not None:
                    first_pts = ts
                    break

        if np.isfinite(creation_unix) and first_pts is not None:
            return creation_unix + first_pts
        if np.isfinite(creation_unix):
            return creation_unix
        return np.nan
    except Exception as e:
        print(f"⚠️ ffprobe 获取时间失败: {e}")
        return np.nan


# ------------------------------

def get_rotation_matrix(roll, pitch, yaw):
    r, p, y = math.radians(roll), math.radians(pitch), math.radians(yaw)
    R_x = np.array([[1, 0, 0], [0, math.cos(r), -math.sin(r)], [0, math.sin(r), math.cos(r)]])
    R_y = np.array([[math.cos(p), 0, math.sin(p)], [0, 1, 0], [-math.sin(p), 0, math.cos(p)]])
    R_z = np.array([[math.cos(y), -math.sin(y), 0], [math.sin(y), math.cos(y), 0], [0, 0, 1]])
    return R_z @ R_y @ R_x


def frame_stream_generator(csv_file, chunk_size=100000):
    current_frame_data = []
    current_frame_id = None
    for chunk in pd.read_csv(csv_file, chunksize=chunk_size,
                             usecols=['frame_id', 'timestamp', 'x', 'y', 'z', 'intensity']):
        for f_id, group in chunk.groupby('frame_id'):
            if current_frame_id is None: current_frame_id = f_id
            if f_id == current_frame_id:
                current_frame_data.append(group)
            else:
                yield current_frame_id, pd.concat(current_frame_data)
                current_frame_id = f_id
                current_frame_data = [group]
    if current_frame_data:
        yield current_frame_id, pd.concat(current_frame_data)


def play_fusion():
    print("启动自动化视觉融合引擎...")
    cap = cv2.VideoCapture(VIDEO_FILE)
    total_video_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0

    print("正在扫描雷达时间轴...")
    df_ts = pd.read_csv(CSV_FILE, usecols=['timestamp'])
    ts_min, ts_max = df_ts['timestamp'].min(), df_ts['timestamp'].max()
    ts_duration = ts_max - ts_min
    del df_ts

    # 尝试进行视频时间自动对齐
    video_start_ts = np.nan
    global AUTO_TIME_SYNC
    if AUTO_TIME_SYNC:
        print("正在解析视频绝对时间 (基于 ffprobe)...")
        video_start_ts = get_video_unix_start_ts(VIDEO_FILE)
        if np.isnan(video_start_ts):
            print("获取视频时间失败，回退到进度条比例对齐！")
            AUTO_TIME_SYNC = False
        else:
            print(f"视频基准 Unix 时间: {video_start_ts:.4f}")
            print(f"系统计算的时间差大约为: {ts_min - video_start_ts:.2f} 秒")

    R_fix = get_rotation_matrix(ROLL_DEG, PITCH_DEG, LIDAR_HEADING_OFFSET_DEG)
    lidar_gen = frame_stream_generator(CSV_FILE)

    try:
        curr_lidar_id, curr_lidar_df = next(lidar_gen)
    except StopIteration:
        return

    frame_idx = 0
    while cap.isOpened():
        ret, frame = cap.read()
        frame_idx += 1
        if not ret: break

        if PLAY_SPEED > 1.0:
            skip_count = int(PLAY_SPEED) - 1
            for _ in range(skip_count):
                cap.read()
                frame_idx += 1

        # ✅ 核心对齐：判断使用绝对时间还是相对比例
        if AUTO_TIME_SYNC:
            # 绝对物理时间 = 视频起始物理时间 + 视频播放经过的时间 + 手动微调量
            target_ts = video_start_ts + (frame_idx / fps) + MANUAL_OFFSET_SEC
        else:
            # 相对比例对齐
            progress_ratio = frame_idx / total_video_frames
            target_ts = ts_min + (progress_ratio * ts_duration) + MANUAL_OFFSET_SEC

        # 雷达数据流前向追赶
        while curr_lidar_df['timestamp'].iloc[-1] < target_ts:
            try:
                curr_lidar_id, curr_lidar_df = next(lidar_gen)
            except StopIteration:
                break

        raw_xyz = curr_lidar_df[['x', 'y', 'z']].values.astype(np.float32)
        ints = curr_lidar_df['intensity'].values

        # 空间校准与过滤
        raw_xyz = (R_fix @ raw_xyz.T).T
        dist = np.linalg.norm(raw_xyz, axis=1)
        mask = (dist > MIN_DISTANCE) & (dist < MAX_DISTANCE) & (ints > MIN_INTENSITY)
        if FILTER_GROUND: mask &= (raw_xyz[:, 2] > GROUND_Z_THRESHOLD)

        xyz_f = raw_xyz[mask]
        int_f = ints[mask]

        if len(xyz_f) > 0:
            xyz_f[:, 0] -= TRANS_X
            xyz_f[:, 1] -= TRANS_Y
            xyz_f[:, 2] -= TRANS_Z

            pts_cam = np.zeros_like(xyz_f)
            pts_cam[:, 0] = xyz_f[:, 0]
            pts_cam[:, 1] = -xyz_f[:, 2]
            pts_cam[:, 2] = xyz_f[:, 1]

            f_mask = pts_cam[:, 2] > 1.0
            if any(f_mask):
                img_pts, _ = cv2.projectPoints(pts_cam[f_mask], np.zeros(3), np.zeros(3), K, DIST_COEFFS)
                for pt in img_pts:
                    u, v = pt.ravel()
                    if 0 <= u < frame.shape[1] and 0 <= v < frame.shape[0]:
                        cv2.circle(frame, (int(u), int(v)), POINT_SIZE, (0, 0, 255), -1)

        # UI 信息面板
        dt_bjs = datetime.fromtimestamp(target_ts, tz=timezone.utc) + timedelta(hours=8)
        bjs_str = dt_bjs.strftime('%H:%M:%S.%f')[:-3]

        sync_mode = "AUTO (ffprobe)" if AUTO_TIME_SYNC else "RATIO (Fallback)"
        cv2.putText(frame, f"BJS Time: {bjs_str} | Speed: {PLAY_SPEED}x",
                    (20, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)
        cv2.putText(frame, f"Sync Mode: {sync_mode} | Manual Offset: {MANUAL_OFFSET_SEC}s",
                    (20, 60), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 0), 2)
        cv2.putText(frame,
                    f"R:[Y:{LIDAR_HEADING_OFFSET_DEG} P:{PITCH_DEG} R:{ROLL_DEG}] | T:[X:{TRANS_X} Y:{TRANS_Y} Z:{TRANS_Z}]",
                    (20, 90), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 255), 2)

        cv2.imshow('ICV Auto Sync Fusion', cv2.resize(frame, (1280, 720)))

        delay = int(33 / PLAY_SPEED) if PLAY_SPEED <= 1.0 else 1
        key = cv2.waitKey(delay) & 0xFF
        if key == ord(' '): cv2.waitKey(0)
        if key == ord('q'): break

    cap.release()
    cv2.destroyAllWindows()


if __name__ == "__main__":
    play_fusion()
"""LiDAR point cloud overlay on video — LeiShen C32 + front camera fusion"""
import argparse
import math
import subprocess
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

import cv2
import numpy as np
import pandas as pd

# ============================================================
#                    Configuration
# ============================================================
VIDEO_FILE = '/Users/turou/Documents/GitHub/pr/laser-test/162906_正前_001.mp4'
CSV_FILE = '/Users/turou/Documents/GitHub/pr/laser-test/CSV_163420_max.csv'
OUTPUT_VIDEO = '/Users/turou/Documents/GitHub/pr/laser-test/162906_正前_001_overlay.mp4'

# Sensor positions in vehicle coordinate system (cm)
LIDAR_POS = np.array([1.5, -291.8, 187.8])    # x=lateral, y=longitudinal, z=height
CAMERA_POS = np.array([-1.5, -203.8, 169.8])  # front camera

# Extrinsic: tuned translation
TRANS_VEC = np.array([0.030, -0.880, 0.620])
TRANS_X, TRANS_Y, TRANS_Z = TRANS_VEC[0], TRANS_VEC[1], TRANS_VEC[2]

# Extrinsic rotation (degrees) — no rotation provided, default to identity
YAW_DEG = -217.0
PITCH_DEG = -2.1
ROLL_DEG = -1.1

# Filtering
MIN_DISTANCE = 0.0
MAX_DISTANCE = 500.0
MIN_INTENSITY = 10
FILTER_GROUND = False
GROUND_Z_THRESH = -2.5

# Visualization
POINT_RADIUS = 2
COLOR_MODE = "intensity"  # "intensity" or "distance"
COLORMAP = cv2.COLORMAP_TURBO

# Camera intrinsics
K = np.array([[2041.23, 0, 997.69],
              [0, 2038.77, 544.68],
              [0, 0, 1]], dtype=np.float32)
DIST_COEFFS = np.array([-0.529, 0.375, 0, 0, 0], dtype=np.float32)

# Time sync
MANUAL_OFFSET_SEC = -2.2

# ============================================================


def get_rotation_matrix(roll_deg, pitch_deg, yaw_deg):
    r, p, y = math.radians(roll_deg), math.radians(pitch_deg), math.radians(yaw_deg)
    Rx = np.array([[1, 0, 0], [0, math.cos(r), -math.sin(r)], [0, math.sin(r), math.cos(r)]])
    Ry = np.array([[math.cos(p), 0, math.sin(p)], [0, 1, 0], [-math.sin(p), 0, math.cos(p)]])
    Rz = np.array([[math.cos(y), -math.sin(y), 0], [math.sin(y), math.cos(y), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def build_color_lut(colormap_id):
    gray = np.arange(256, dtype=np.uint8).reshape(1, 256)
    colored = cv2.applyColorMap(gray, colormap_id)
    return colored.reshape(256, 3)


def frame_stream_generator(csv_file, chunk_size=500000):  # -> Generator[(int, DataFrame)]
    current_frame_data = []
    current_frame_id = None
    for chunk in pd.read_csv(csv_file, chunksize=chunk_size,
                             usecols=['frame_id', 'timestamp', 'x', 'y', 'z', 'intensity']):
        for f_id, group in chunk.groupby('frame_id'):
            if current_frame_id is None:
                current_frame_id = f_id
            if f_id == current_frame_id:
                current_frame_data.append(group)
            else:
                merged = pd.concat(current_frame_data)
                yield current_frame_id, merged
                current_frame_id = f_id
                current_frame_data = [group]
    if current_frame_data:
        yield current_frame_id, pd.concat(current_frame_data)


def get_lidar_time_range(csv_file):
    first = pd.read_csv(csv_file, nrows=1, usecols=['timestamp'])
    ts_min = float(first['timestamp'].iloc[0])
    result = subprocess.run(['tail', '-1', csv_file], capture_output=True, text=True)
    last_line = result.stdout.strip()
    ts_max = float(last_line.split(',')[1])
    return ts_min, ts_max


def project_and_draw(frame, xyz, intensity, R, trans, K, dist_coeffs, color_lut,
                     img_w, img_h):
    xyz_rot = (R @ xyz.T).T

    dist = np.linalg.norm(xyz_rot, axis=1)
    mask = (dist > MIN_DISTANCE) & (dist < MAX_DISTANCE) & (intensity > MIN_INTENSITY)
    if FILTER_GROUND:
        mask &= (xyz_rot[:, 2] > GROUND_Z_THRESH)

    xyz_f = xyz_rot[mask].copy()
    int_f = intensity[mask]
    dist_f = dist[mask]

    if len(xyz_f) == 0:
        return 0

    xyz_f[:, 0] -= trans[0]
    xyz_f[:, 1] -= trans[1]
    xyz_f[:, 2] -= trans[2]

    # Axis remap: LiDAR (rotated) -> camera (OpenCV)
    pts_cam = np.empty_like(xyz_f)
    pts_cam[:, 0] = xyz_f[:, 0]
    pts_cam[:, 1] = -xyz_f[:, 2]
    pts_cam[:, 2] = xyz_f[:, 1]

    depth_mask = pts_cam[:, 2] > 1.0
    pts_cam = pts_cam[depth_mask]
    int_f = int_f[depth_mask]
    dist_f = dist_f[depth_mask]

    if len(pts_cam) == 0:
        return 0

    img_pts, _ = cv2.projectPoints(
        pts_cam.astype(np.float64), np.zeros(3), np.zeros(3), K, dist_coeffs)
    img_pts = img_pts.reshape(-1, 2)

    us = img_pts[:, 0].astype(np.int32)
    vs = img_pts[:, 1].astype(np.int32)
    bounds = (us >= 0) & (us < img_w) & (vs >= 0) & (vs < img_h)

    us = us[bounds]
    vs = vs[bounds]
    int_vis = int_f[bounds]
    dist_vis = dist_f[bounds]

    if len(us) == 0:
        return 0

    if COLOR_MODE == "intensity":
        cidx = np.clip(int_vis, 0, 255).astype(np.uint8)
    else:
        d_norm = np.clip((dist_vis - MIN_DISTANCE) / (MAX_DISTANCE - MIN_DISTANCE), 0, 1)
        cidx = (255 * (1.0 - d_norm)).astype(np.uint8)

    colors = color_lut[cidx]

    r = POINT_RADIUS
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dx * dx + dy * dy > r * r + 1:
                continue
            yy = np.clip(vs + dy, 0, img_h - 1)
            xx = np.clip(us + dx, 0, img_w - 1)
            frame[yy, xx] = colors

    return len(us)


BEV_SIZE = 320
BEV_RANGE = 200.0  # meters, half-extent of the BEV view


def render_bev(xyz, intensity, R, color_lut):
    """Render a bird's-eye-view point cloud image (top-down, turbo colormap)."""
    bev = np.zeros((BEV_SIZE, BEV_SIZE, 3), dtype=np.uint8)
    xyz_rot = (R @ xyz.T).T

    scale = BEV_SIZE / (2.0 * BEV_RANGE)
    # LiDAR coords after rotation: use X (forward) as vertical, Y (left) as horizontal
    px = (BEV_SIZE // 2 - xyz_rot[:, 1] * scale).astype(np.int32)  # Y -> horizontal
    py = (BEV_SIZE - 1 - (xyz_rot[:, 0] * scale + BEV_SIZE // 2)).astype(np.int32)  # X -> vertical (forward = up)

    mask = (px >= 0) & (px < BEV_SIZE) & (py >= 0) & (py < BEV_SIZE)
    px, py = px[mask], py[mask]
    cidx = np.clip(intensity[mask], 0, 255).astype(np.uint8)
    colors = color_lut[cidx]

    bev[py, px] = colors

    # Draw ego vehicle marker at center-bottom
    cx, cy = BEV_SIZE // 2, BEV_SIZE - 1 - int(0 * scale + BEV_SIZE // 2)
    cy = np.clip(cy, 4, BEV_SIZE - 5)
    cv2.circle(bev, (cx, cy), 4, (0, 255, 255), -1)

    # Border
    cv2.rectangle(bev, (0, 0), (BEV_SIZE - 1, BEV_SIZE - 1), (80, 80, 80), 1)
    cv2.putText(bev, "BEV", (5, 15), cv2.FONT_HERSHEY_SIMPLEX, 0.4, (200, 200, 200), 1, cv2.LINE_AA)

    return bev


def draw_hud(frame, frame_idx, total_frames, lidar_fid, target_ts, n_pts, fps):
    h, w = frame.shape[:2]
    dt_bjs = datetime.fromtimestamp(target_ts, tz=timezone.utc) + timedelta(hours=8)
    time_str = dt_bjs.strftime('%H:%M:%S.%f')[:-3]
    progress = frame_idx / max(total_frames - 1, 1)

    lines = [
        f"Frame: {frame_idx}/{total_frames}  |  LiDAR: {lidar_fid}  |  Pts: {n_pts}",
        f"Time(BJT): {time_str}  |  Progress: {progress*100:.1f}%",
    ]

    overlay = frame.copy()
    cv2.rectangle(overlay, (0, 0), (w, 70), (0, 0, 0), -1)
    cv2.addWeighted(overlay, 0.5, frame, 0.5, 0, frame)

    for i, line in enumerate(lines):
        cv2.putText(frame, line, (15, 25 + i * 25),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 1, cv2.LINE_AA)

    bar_y = h - 8
    bar_w = int(w * progress)
    cv2.rectangle(frame, (0, bar_y), (bar_w, h), (0, 200, 0), -1)


def parse_args():
    p = argparse.ArgumentParser(description="LiDAR point cloud overlay on video")
    p.add_argument("--start", type=int, default=0, help="Start frame index (default: 0)")
    p.add_argument("--end", type=int, default=-1, help="End frame index, exclusive (default: all)")
    p.add_argument("-o", "--output", type=str, default=OUTPUT_VIDEO, help="Output video path")
    return p.parse_args()


def main():
    args = parse_args()
    print("=== LiDAR Overlay Engine ===")
    print(f"Video: {VIDEO_FILE}")
    print(f"CSV:   {CSV_FILE}")
    print(f"Yaw={YAW_DEG}  Trans=({TRANS_VEC[0]:.3f}, {TRANS_VEC[1]:.3f}, {TRANS_VEC[2]:.3f})")

    cap = cv2.VideoCapture(VIDEO_FILE)
    if not cap.isOpened():
        print("ERROR: cannot open video")
        return

    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    img_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    img_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))

    start_frame = max(0, args.start)
    end_frame = args.end if args.end > 0 else total_frames
    end_frame = min(end_frame, total_frames)
    out_path = args.output
    export_count = end_frame - start_frame

    print(f"Video: {img_w}x{img_h} @ {fps}fps, {total_frames} frames")
    print(f"Export range: frame {start_frame} -> {end_frame} ({export_count} frames)")

    fourcc = cv2.VideoWriter_fourcc(*"mp4v") # type: ignore
    writer = cv2.VideoWriter(out_path, fourcc, fps, (img_w, img_h))
    if not writer.isOpened():
        print("ERROR: cannot create output video")
        cap.release()
        return

    # Time alignment: edit_reverse
    video_edit_ts = float(Path(VIDEO_FILE).stat().st_mtime)
    print(f"Video mtime: {datetime.fromtimestamp(video_edit_ts).strftime('%Y-%m-%d %H:%M:%S.%f')[:-3]}")

    R = get_rotation_matrix(ROLL_DEG, PITCH_DEG, YAW_DEG)
    trans = TRANS_VEC.astype(np.float32)
    color_lut = build_color_lut(COLORMAP)

    print("Starting LiDAR stream...")
    lidar_gen = frame_stream_generator(CSV_FILE)

    try:
        curr_lid, curr_df = next(lidar_gen) # type: ignore
    except StopIteration:
        print("ERROR: no LiDAR data")
        cap.release()
        writer.release()
        return

    # Skip to start_frame
    if start_frame > 0:
        cap.set(cv2.CAP_PROP_POS_FRAMES, start_frame)
        print(f"Seeking to frame {start_frame}...")

    t0 = time.time()
    frame_idx = start_frame
    lidar_exhausted = False
    written = 0

    while frame_idx < end_frame:
        ret, frame = cap.read()
        if not ret:
            break

        frames_to_end = max((total_frames - 1) - frame_idx, 0)
        target_ts = video_edit_ts - (frames_to_end / fps) + MANUAL_OFFSET_SEC

        # Advance LiDAR stream to match target timestamp
        prev_df = None
        prev_lid = None
        if not lidar_exhausted:
            while float(curr_df['timestamp'].iloc[-1]) < target_ts:
                prev_df = curr_df
                prev_lid = curr_lid
                try:
                    curr_lid, curr_df = next(lidar_gen) # type: ignore
                except StopIteration:
                    lidar_exhausted = True
                    break

        # Nearest-neighbor frame selection
        active_df = curr_df
        active_lid = curr_lid
        if prev_df is not None:
            prev_ts = float(prev_df['timestamp'].iloc[-1])
            curr_ts = float(curr_df['timestamp'].iloc[-1])
            if abs(target_ts - prev_ts) <= abs(curr_ts - target_ts):
                active_df = prev_df
                active_lid = prev_lid

        xyz = active_df[['x', 'y', 'z']].values.astype(np.float32)
        ints = active_df['intensity'].values.astype(np.int32)

        n_pts = project_and_draw(frame, xyz, ints, R, trans, K, DIST_COEFFS,
                                 color_lut, img_w, img_h)

        # BEV inset top-left (below HUD)
        bev = render_bev(xyz, ints, R, color_lut)
        bev_y = 75
        frame[bev_y:bev_y + BEV_SIZE, 0:BEV_SIZE] = bev

        draw_hud(frame, frame_idx, total_frames, active_lid, target_ts, n_pts, fps)
        writer.write(frame)
        written += 1

        if written % 300 == 0 or written == 1:
            elapsed = time.time() - t0
            pct = written / export_count * 100
            eta = elapsed / max(written, 1) * (export_count - written)
            print(f"  [{pct:5.1f}%] frame {frame_idx}/{total_frames}  "
                  f"lidar={active_lid}  pts={n_pts}  "
                  f"elapsed={elapsed:.0f}s  ETA={eta:.0f}s")

        frame_idx += 1

    cap.release()
    writer.release()
    elapsed = time.time() - t0
    print(f"\nDone! {written} frames in {elapsed:.1f}s")
    print(f"Output: {out_path}")


if __name__ == "__main__":
    main()

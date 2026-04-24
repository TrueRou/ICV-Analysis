"""Debug script: export parameter sweep grid images for calibration tuning.

Usage:
  # Sweep TRANS_X on frame 1500
  python debug_params.py --frame 1500 --param tx --range -1.0 1.0 --steps 5

  # Sweep YAW on frames 1500,3000,6000
  python debug_params.py --frame 1500 3000 6000 --param yaw --range -232 -212 --steps 5

  # Sweep TRANS_Y
  python debug_params.py --frame 2000 --param ty --range -1.5 0.5 --steps 7

  # Export a short clip with specific params
  python debug_params.py --frame 1500 --end 1530 --yaw -220 --tx 0.05 --ty -0.9 --tz 0.2
"""
import argparse
import math
import subprocess
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

import cv2
import numpy as np
import pandas as pd

# --- Import config from overlay_lidar ---
from overlay_lidar import (
    VIDEO_FILE, CSV_FILE, K, DIST_COEFFS, COLORMAP,
    MANUAL_OFFSET_SEC, MIN_DISTANCE, MAX_DISTANCE, MIN_INTENSITY,
    FILTER_GROUND, GROUND_Z_THRESH, POINT_RADIUS, COLOR_MODE,
    YAW_DEG, PITCH_DEG, ROLL_DEG, TRANS_X, TRANS_Y, TRANS_Z,
    get_rotation_matrix, build_color_lut, frame_stream_generator,
)

OUTPUT_DIR = Path('/Users/turou/Documents/GitHub/pr/laser-test/debug_output')


def project_points(frame, xyz, intensity, R, trans, color_lut, img_w, img_h):
    """Same projection as overlay_lidar but returns the frame."""
    xyz_rot = (R @ xyz.T).T
    dist = np.linalg.norm(xyz_rot, axis=1)
    mask = (dist > MIN_DISTANCE) & (dist < MAX_DISTANCE) & (intensity > MIN_INTENSITY)
    if FILTER_GROUND:
        mask &= (xyz_rot[:, 2] > GROUND_Z_THRESH)
    xyz_f = xyz_rot[mask].copy()
    int_f = intensity[mask]
    dist_f = dist[mask]
    if len(xyz_f) == 0:
        return frame, 0

    xyz_f[:, 0] -= trans[0]
    xyz_f[:, 1] -= trans[1]
    xyz_f[:, 2] -= trans[2]

    pts_cam = np.empty_like(xyz_f)
    pts_cam[:, 0] = xyz_f[:, 0]
    pts_cam[:, 1] = -xyz_f[:, 2]
    pts_cam[:, 2] = xyz_f[:, 1]

    depth_mask = pts_cam[:, 2] > 1.0
    pts_cam = pts_cam[depth_mask]
    int_f = int_f[depth_mask]
    dist_f = dist_f[depth_mask]
    if len(pts_cam) == 0:
        return frame, 0

    img_pts, _ = cv2.projectPoints(
        pts_cam.astype(np.float64), np.zeros(3), np.zeros(3), K, DIST_COEFFS)
    img_pts = img_pts.reshape(-1, 2)

    us = img_pts[:, 0].astype(np.int32)
    vs = img_pts[:, 1].astype(np.int32)
    bounds = (us >= 0) & (us < img_w) & (vs >= 0) & (vs < img_h)
    us, vs = us[bounds], vs[bounds]
    int_vis = int_f[bounds]
    if len(us) == 0:
        return frame, 0

    if COLOR_MODE == "intensity":
        cidx = np.clip(int_vis, 0, 255).astype(np.uint8)
    else:
        d_norm = np.clip((dist_f[bounds] - MIN_DISTANCE) / (MAX_DISTANCE - MIN_DISTANCE), 0, 1)
        cidx = (255 * (1.0 - d_norm)).astype(np.uint8)
    colors = color_lut[cidx]

    r = POINT_RADIUS
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dx * dx + dy * dy > r * r + 1:
                continue
            frame[np.clip(vs + dy, 0, img_h - 1), np.clip(us + dx, 0, img_w - 1)] = colors

    return frame, len(us)


def get_video_frame(cap, frame_idx):
    cap.set(cv2.CAP_PROP_POS_FRAMES, frame_idx)
    ret, frame = cap.read()
    return frame if ret else None


def get_lidar_for_video_frame(frame_idx, total_frames, fps, video_edit_ts):
    """Compute target LiDAR timestamp for a video frame."""
    frames_to_end = max((total_frames - 1) - frame_idx, 0)
    return video_edit_ts - (frames_to_end / fps) + MANUAL_OFFSET_SEC


def load_lidar_frame_by_ts(csv_file, target_ts):
    """Stream CSV until we find the nearest frame to target_ts."""
    best_df = None
    best_id = None
    best_diff = float('inf')
    for fid, df in frame_stream_generator(csv_file):
        ts = float(df['timestamp'].iloc[-1])
        diff = abs(ts - target_ts)
        if diff < best_diff:
            best_diff = diff
            best_df = df
            best_id = fid
        if ts > target_ts and best_df is not None:
            break
    return best_id, best_df


def sweep_param(args):
    """Generate a grid of images with one parameter swept across a range."""
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    color_lut = build_color_lut(COLORMAP)

    cap = cv2.VideoCapture(VIDEO_FILE)
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    img_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    img_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    video_edit_ts = float(Path(VIDEO_FILE).stat().st_mtime)

    param_values = np.linspace(args.range[0], args.range[1], args.steps)
    param_name = args.param

    base_yaw, base_pitch, base_roll = args.yaw, args.pitch, args.roll
    base_tx, base_ty, base_tz = args.tx, args.ty, args.tz

    for fi in args.frame:
        print(f"\n--- Frame {fi} ---")
        video_frame = get_video_frame(cap, fi)
        if video_frame is None:
            print(f"  Cannot read frame {fi}")
            continue

        target_ts = get_lidar_for_video_frame(fi, total_frames, fps, video_edit_ts)
        print(f"  Loading LiDAR for ts={target_ts:.3f} ...")
        lid, ldf = load_lidar_frame_by_ts(CSV_FILE, target_ts)
        if ldf is None:
            print(f"  No LiDAR data found")
            continue
        xyz = ldf[['x', 'y', 'z']].values.astype(np.float32)
        ints = ldf['intensity'].values.astype(np.int32)
        print(f"  LiDAR frame {lid}, {len(xyz)} points")

        panels = []
        for val in param_values:
            yaw, pitch, roll = base_yaw, base_pitch, base_roll
            tx, ty, tz = base_tx, base_ty, base_tz

            if param_name == 'yaw':
                yaw = val
            elif param_name == 'pitch':
                pitch = val
            elif param_name == 'roll':
                roll = val
            elif param_name == 'tx':
                tx = val
            elif param_name == 'ty':
                ty = val
            elif param_name == 'tz':
                tz = val

            R = get_rotation_matrix(roll, pitch, yaw)
            trans = np.array([tx, ty, tz], dtype=np.float32)
            img = video_frame.copy()
            img, n_pts = project_points(img, xyz, ints, R, trans, color_lut, img_w, img_h)

            label = f"{param_name}={val:.3f}  pts={n_pts}"
            cv2.putText(img, label, (20, 40),
                        cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 0), 2, cv2.LINE_AA)
            panels.append(img)

        # Build grid
        cols = min(args.steps, args.cols)
        rows = math.ceil(len(panels) / cols)
        thumb_w, thumb_h = img_w // 2, img_h // 2
        grid = np.zeros((rows * thumb_h, cols * thumb_w, 3), dtype=np.uint8)
        for i, panel in enumerate(panels):
            r, c = divmod(i, cols)
            thumb = cv2.resize(panel, (thumb_w, thumb_h))
            grid[r * thumb_h:(r + 1) * thumb_h, c * thumb_w:(c + 1) * thumb_w] = thumb

        out_name = f"sweep_{param_name}_frame{fi}.jpg"
        out_path = OUTPUT_DIR / out_name
        cv2.imwrite(str(out_path), grid, [cv2.IMWRITE_JPEG_QUALITY, 90])
        print(f"  Saved: {out_path}")

    cap.release()


def export_clip(args):
    """Export a short video clip with specific params."""
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    color_lut = build_color_lut(COLORMAP)

    cap = cv2.VideoCapture(VIDEO_FILE)
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    img_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    img_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    video_edit_ts = float(Path(VIDEO_FILE).stat().st_mtime)

    start = args.frame[0]
    end = args.end if args.end > 0 else start + 30
    end = min(end, total_frames)

    R = get_rotation_matrix(args.roll, args.pitch, args.yaw)
    trans = np.array([args.tx, args.ty, args.tz], dtype=np.float32)

    out_path = OUTPUT_DIR / f"clip_{start}-{end}_yaw{args.yaw:.0f}_tx{args.tx}_ty{args.ty}_tz{args.tz}.mp4"
    fourcc = cv2.VideoWriter_fourcc(*"mp4v")
    writer = cv2.VideoWriter(str(out_path), fourcc, fps, (img_w, img_h))

    cap.set(cv2.CAP_PROP_POS_FRAMES, start)
    lidar_gen = frame_stream_generator(CSV_FILE)
    curr_lid, curr_df = next(lidar_gen)
    lidar_exhausted = False

    print(f"Exporting clip frames {start}-{end}, yaw={args.yaw} tx={args.tx} ty={args.ty} tz={args.tz}")
    for fi in range(start, end):
        ret, frame = cap.read()
        if not ret:
            break

        target_ts = get_lidar_for_video_frame(fi, total_frames, fps, video_edit_ts)
        if not lidar_exhausted:
            while float(curr_df['timestamp'].iloc[-1]) < target_ts:
                try:
                    curr_lid, curr_df = next(lidar_gen)
                except StopIteration:
                    lidar_exhausted = True
                    break

        xyz = curr_df[['x', 'y', 'z']].values.astype(np.float32)
        ints = curr_df['intensity'].values.astype(np.int32)
        frame, n_pts = project_points(frame, xyz, ints, R, trans, color_lut, img_w, img_h)

        label = f"F:{fi} L:{curr_lid} P:{n_pts} Y:{args.yaw:.1f} T:({args.tx},{args.ty},{args.tz})"
        cv2.putText(frame, label, (20, 40),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2, cv2.LINE_AA)
        writer.write(frame)

    writer.release()
    cap.release()
    print(f"Saved: {out_path}")


def main():
    p = argparse.ArgumentParser(description="Debug extrinsic parameter tuning")
    p.add_argument("--frame", type=int, nargs='+', required=True,
                   help="Video frame index(es) to test")
    p.add_argument("--end", type=int, default=-1,
                   help="End frame for clip export (only with --clip)")
    p.add_argument("--clip", action="store_true",
                   help="Export a video clip instead of sweep grid")

    p.add_argument("--param", type=str, default="yaw",
                   choices=["yaw", "pitch", "roll", "tx", "ty", "tz"],
                   help="Parameter to sweep (grid mode)")
    p.add_argument("--range", type=float, nargs=2, default=[-232, -212],
                   help="Sweep range [min, max]")
    p.add_argument("--steps", type=int, default=5, help="Number of sweep steps")
    p.add_argument("--cols", type=int, default=3, help="Grid columns")

    p.add_argument("--yaw", type=float, default=YAW_DEG)
    p.add_argument("--pitch", type=float, default=PITCH_DEG)
    p.add_argument("--roll", type=float, default=ROLL_DEG)
    p.add_argument("--tx", type=float, default=TRANS_X)
    p.add_argument("--ty", type=float, default=TRANS_Y)
    p.add_argument("--tz", type=float, default=TRANS_Z)

    args = p.parse_args()

    if args.clip:
        export_clip(args)
    else:
        sweep_param(args)


if __name__ == "__main__":
    main()

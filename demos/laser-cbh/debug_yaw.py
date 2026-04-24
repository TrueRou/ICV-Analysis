"""Interactive calibration tool — full parameter tuning with trackbars.

Supports: YAW/PITCH/ROLL, TX/TY/TZ, time offset, video frame scrubbing,
multi-angle point cloud views (BEV/side/front), playback, reset.

Usage:
  # Interactive mode (all trackbars)
  python debug_yaw.py --frame 1500

  # Grid mode: coarse yaw sweep
  python debug_yaw.py --frame 1500 --grid --steps 36

  # Fine grid around a candidate
  python debug_yaw.py --frame 1500 --grid --range -230 -210 --steps 20

Keys (interactive):
  q       quit
  s       save screenshot
  r       reset all params to initial values
  SPACE   play / pause
"""
import argparse
import math
from pathlib import Path

import cv2
import numpy as np

from overlay_lidar import (
    VIDEO_FILE, CSV_FILE, K, DIST_COEFFS, COLORMAP,
    MANUAL_OFFSET_SEC, MIN_DISTANCE, MAX_DISTANCE, MIN_INTENSITY,
    FILTER_GROUND, GROUND_Z_THRESH, POINT_RADIUS, COLOR_MODE,
    YAW_DEG, PITCH_DEG, ROLL_DEG, TRANS_X, TRANS_Y, TRANS_Z,
    get_rotation_matrix, build_color_lut, frame_stream_generator,
    render_bev, BEV_SIZE,
)

OUTPUT_DIR = Path(__file__).parent / 'debug_output'
INSET_SIZE = 240
SIDE_RANGE_FWD = 200.0
SIDE_RANGE_Z = 20.0
FRONT_RANGE_LAT = 200.0
FRONT_RANGE_Z = 20.0

# Trackbar config: (min_val, max_val, resolution)
TB = {
    'yaw':    (-360.0, 360.0, 10),
    'pitch':  (-45.0,  45.0,  10),
    'roll':   (-45.0,  45.0,  10),
    'tx':     (-5.0,   5.0,   100),
    'ty':     (-5.0,   5.0,   100),
    'tz':     (-5.0,   5.0,   100),
    'toff':   (-30.0,  30.0,  10),
}


def tb_max(name):
    mn, mx, res = TB[name]
    return int((mx - mn) * res)

def val_to_pos(name, val):
    mn, mx, res = TB[name]
    return int((val - mn) * res)

def pos_to_val(name, pos):
    mn, mx, res = TB[name]
    return mn + pos / res


def project_overlay(frame, xyz, intensity, R, trans, color_lut, img_w, img_h):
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
    dist_vis = dist_f[bounds]
    if len(us) == 0:
        return frame, 0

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
            frame[np.clip(vs + dy, 0, img_h - 1), np.clip(us + dx, 0, img_w - 1)] = colors

    return frame, len(us)


# --- Multi-angle views ---

def render_side_view(xyz, intensity, R, color_lut, size=INSET_SIZE):
    img = np.zeros((size, size, 3), dtype=np.uint8)
    xyz_rot = (R @ xyz.T).T
    sx = size / (2.0 * SIDE_RANGE_FWD)
    sz = size / (2.0 * SIDE_RANGE_Z)
    px = (size // 2 + xyz_rot[:, 0] * sx).astype(np.int32)
    py = (size // 2 - xyz_rot[:, 2] * sz).astype(np.int32)
    mask = (px >= 0) & (px < size) & (py >= 0) & (py < size)
    cidx = np.clip(intensity[mask], 0, 255).astype(np.uint8)
    img[py[mask], px[mask]] = color_lut[cidx]
    cv2.circle(img, (size // 2, size // 2), 3, (0, 255, 255), -1)
    cv2.rectangle(img, (0, 0), (size - 1, size - 1), (80, 80, 80), 1)
    cv2.putText(img, "SIDE (XZ)", (4, 14), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (200, 200, 200), 1, cv2.LINE_AA)
    return img


def render_front_view(xyz, intensity, R, color_lut, size=INSET_SIZE):
    img = np.zeros((size, size, 3), dtype=np.uint8)
    xyz_rot = (R @ xyz.T).T
    sy = size / (2.0 * FRONT_RANGE_LAT)
    sz = size / (2.0 * FRONT_RANGE_Z)
    px = (size // 2 - xyz_rot[:, 1] * sy).astype(np.int32)
    py = (size // 2 - xyz_rot[:, 2] * sz).astype(np.int32)
    mask = (px >= 0) & (px < size) & (py >= 0) & (py < size)
    cidx = np.clip(intensity[mask], 0, 255).astype(np.uint8)
    img[py[mask], px[mask]] = color_lut[cidx]
    cv2.circle(img, (size // 2, size // 2), 3, (0, 255, 255), -1)
    cv2.rectangle(img, (0, 0), (size - 1, size - 1), (80, 80, 80), 1)
    cv2.putText(img, "FRONT (YZ)", (4, 14), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (200, 200, 200), 1, cv2.LINE_AA)
    return img


def composite_insets(display, bev, side, front, img_w):
    margin, gap, y0 = 10, 5, 70
    x0 = img_w - INSET_SIZE - margin
    bev_resized = cv2.resize(bev, (INSET_SIZE, INSET_SIZE))
    for i, panel in enumerate([bev_resized, side, front]):
        y = y0 + i * (INSET_SIZE + gap)
        if y + INSET_SIZE <= display.shape[0] and x0 + INSET_SIZE <= display.shape[1]:
            display[y:y + INSET_SIZE, x0:x0 + INSET_SIZE] = panel



# --- LiDAR pre-loading ---

def preload_lidar(csv_file):
    print("Pre-loading LiDAR frames...")
    frames = []
    for fid, df in frame_stream_generator(csv_file):
        ts = float(df['timestamp'].iloc[-1])
        xyz = df[['x', 'y', 'z']].values.astype(np.float32)
        ints = df['intensity'].values.astype(np.int32)
        frames.append((fid, ts, xyz, ints))
    print(f"  Loaded {len(frames)} LiDAR frames")
    return frames


def find_nearest_lidar(lidar_frames, target_ts):
    if not lidar_frames:
        return 0
    lo, hi = 0, len(lidar_frames) - 1
    while lo < hi:
        mid = (lo + hi) // 2
        if lidar_frames[mid][1] < target_ts:
            lo = mid + 1
        else:
            hi = mid
    best = lo
    if best > 0 and abs(lidar_frames[best - 1][1] - target_ts) < abs(lidar_frames[best][1] - target_ts):
        best = best - 1
    return best


def compute_target_ts(frame_idx, total_frames, fps, video_edit_ts, time_offset):
    frames_to_end = max((total_frames - 1) - frame_idx, 0)
    return video_edit_ts - (frames_to_end / fps) + time_offset


# --- Interactive mode ---

def interactive_mode(args):
    cap = cv2.VideoCapture(VIDEO_FILE)
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    img_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    img_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    video_edit_ts = float(Path(VIDEO_FILE).stat().st_mtime)
    color_lut = build_color_lut(COLORMAP)

    lidar_frames = preload_lidar(CSV_FILE)
    if not lidar_frames:
        print("No LiDAR data"); cap.release(); return

    win = "Calibration | q=quit s=save r=reset SPACE=play"
    cv2.namedWindow(win, cv2.WINDOW_NORMAL)
    cv2.resizeWindow(win, min(img_w, 1600), min(img_h, 900))

    # Trackbars
    tb_defs = {
        "FRAME":    (args.frame[0], total_frames - 1),
        "YAW*10":   (val_to_pos('yaw', args.yaw), tb_max('yaw')),
        "PITCH*10": (val_to_pos('pitch', args.pitch), tb_max('pitch')),
        "ROLL*10":  (val_to_pos('roll', args.roll), tb_max('roll')),
        "TX*100":   (val_to_pos('tx', args.tx), tb_max('tx')),
        "TY*100":   (val_to_pos('ty', args.ty), tb_max('ty')),
        "TZ*100":   (val_to_pos('tz', args.tz), tb_max('tz')),
        "TOFF*10":  (val_to_pos('toff', args.toff), tb_max('toff')),
    }
    defaults = {}
    for name, (init_val, max_val) in tb_defs.items():
        cv2.createTrackbar(name, win, init_val, max_val, lambda x: None)
        defaults[name] = init_val

    playing = False
    play_delay = max(1, int(1000.0 / fps))

    print(f"\nReady. {total_frames} video frames, {len(lidar_frames)} LiDAR frames")
    print("  q=quit  s=save  r=reset  SPACE=play/pause\n")

    last_state = None
    display = None
    cached_video_frame = None
    cached_fi = -1

    while True:
        fi    = cv2.getTrackbarPos("FRAME", win)
        yaw   = pos_to_val('yaw',   cv2.getTrackbarPos("YAW*10", win))
        pitch = pos_to_val('pitch', cv2.getTrackbarPos("PITCH*10", win))
        roll  = pos_to_val('roll',  cv2.getTrackbarPos("ROLL*10", win))
        tx    = pos_to_val('tx',    cv2.getTrackbarPos("TX*100", win))
        ty    = pos_to_val('ty',    cv2.getTrackbarPos("TY*100", win))
        tz    = pos_to_val('tz',    cv2.getTrackbarPos("TZ*100", win))
        toff  = pos_to_val('toff',  cv2.getTrackbarPos("TOFF*10", win))

        state = (fi, yaw, pitch, roll, tx, ty, tz, toff)
        need_render = (state != last_state) or playing

        if need_render:
            last_state = state

            if fi != cached_fi:
                cap.set(cv2.CAP_PROP_POS_FRAMES, fi)
                ret, cached_video_frame = cap.read()
                if not ret:
                    key = cv2.waitKey(30) & 0xFF
                    if key == ord('q'):
                        break
                    continue
                cached_fi = fi

            target_ts = compute_target_ts(fi, total_frames, fps, video_edit_ts, toff)
            lid_idx = find_nearest_lidar(lidar_frames, target_ts)
            lid_id, lid_ts, xyz, ints = lidar_frames[lid_idx]

            R = get_rotation_matrix(roll, pitch, yaw)
            trans = np.array([tx, ty, tz], dtype=np.float32)
            display = cached_video_frame.copy()
            display, n_pts = project_overlay(display, xyz, ints, R, trans, color_lut, img_w, img_h)

            bev = render_bev(xyz, ints, R, color_lut)
            side = render_side_view(xyz, ints, R, color_lut)
            front = render_front_view(xyz, ints, R, color_lut)
            composite_insets(display, bev, side, front, img_w)

            play_tag = " [PLAY]" if playing else ""
            l1 = f"F:{fi}/{total_frames}  LiD:{lid_id}  pts:{n_pts}  dt:{target_ts-lid_ts:+.2f}s{play_tag}"
            l2 = f"Y:{yaw:.1f} P:{pitch:.1f} R:{roll:.1f} | TX:{tx:.2f} TY:{ty:.2f} TZ:{tz:.2f} | Toff:{toff:.1f}s"
            ov = display.copy()
            cv2.rectangle(ov, (0, 0), (img_w, 60), (0, 0, 0), -1)
            cv2.addWeighted(ov, 0.6, display, 0.4, 0, display)
            cv2.putText(display, l1, (10, 22), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 1, cv2.LINE_AA)
            cv2.putText(display, l2, (10, 48), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 1, cv2.LINE_AA)
            cv2.imshow(win, display)

        wait_ms = play_delay if playing else 30
        key = cv2.waitKey(wait_ms) & 0xFF
        if key == ord('q'):
            break
        elif key == ord('s') and display is not None:
            OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
            fname = OUTPUT_DIR / f"calib_f{fi}_y{yaw:.1f}_p{pitch:.1f}_r{roll:.1f}.jpg"
            cv2.imwrite(str(fname), display, [cv2.IMWRITE_JPEG_QUALITY, 95])
            print(f"  Saved: {fname}")
        elif key == ord('r'):
            for tb_name, tb_val in defaults.items():
                cv2.setTrackbarPos(tb_name, win, tb_val)
            playing = False
        elif key == ord(' '):
            playing = not playing

        if playing:
            nxt = fi + 1
            if nxt >= total_frames:
                playing = False
            else:
                cv2.setTrackbarPos("FRAME", win, nxt)

    cap.release()
    cv2.destroyAllWindows()
    print(f"\nFinal: YAW={yaw:.1f} PITCH={pitch:.1f} ROLL={roll:.1f}")
    print(f"       TX={tx:.3f} TY={ty:.3f} TZ={tz:.3f}  TIME_OFFSET={toff:.1f}s")


# --- Grid mode ---

def grid_mode(args):
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    color_lut = build_color_lut(COLORMAP)
    trans = np.array([args.tx, args.ty, args.tz], dtype=np.float32)

    cap = cv2.VideoCapture(VIDEO_FILE)
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    img_w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    img_h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    video_edit_ts = float(Path(VIDEO_FILE).stat().st_mtime)

    lidar_frames = preload_lidar(CSV_FILE)
    if not lidar_frames:
        print("No LiDAR data"); cap.release(); return

    yaw_values = np.linspace(args.range[0], args.range[1], args.steps)
    print(f"Grid sweep: {len(yaw_values)} yaw values [{args.range[0]}, {args.range[1]}]")

    for fi in args.frame:
        print(f"\n--- Frame {fi} ---")
        cap.set(cv2.CAP_PROP_POS_FRAMES, fi)
        ret, base_frame = cap.read()
        if not ret:
            print(f"  Cannot read frame {fi}"); continue

        target_ts = compute_target_ts(fi, total_frames, fps, video_edit_ts, args.toff)
        lid_idx = find_nearest_lidar(lidar_frames, target_ts)
        lid_id, _, xyz, ints = lidar_frames[lid_idx]
        print(f"  LiDAR frame {lid_id}, {len(xyz)} pts")

        panels = []
        for yaw in yaw_values:
            R = get_rotation_matrix(args.roll, args.pitch, yaw)
            img = base_frame.copy()
            img, n_pts = project_overlay(img, xyz, ints, R, trans, color_lut, img_w, img_h)
            cv2.putText(img, f"YAW={yaw:.1f} pts={n_pts}", (20, 50),
                        cv2.FONT_HERSHEY_SIMPLEX, 1.5, (0, 255, 0), 3, cv2.LINE_AA)
            panels.append(img)

        cols = min(len(panels), args.cols)
        rows = math.ceil(len(panels) / cols)
        tw, th = img_w // 2, img_h // 2
        grid = np.zeros((rows * th, cols * tw, 3), dtype=np.uint8)
        for i, panel in enumerate(panels):
            r, c = divmod(i, cols)
            grid[r * th:(r + 1) * th, c * tw:(c + 1) * tw] = cv2.resize(panel, (tw, th))

        out_path = OUTPUT_DIR / f"yaw_sweep_{args.range[0]:.0f}to{args.range[1]:.0f}_f{fi}.jpg"
        cv2.imwrite(str(out_path), grid, [cv2.IMWRITE_JPEG_QUALITY, 90])
        print(f"  Saved: {out_path}")

    cap.release()
    print("\nDone.")


# --- Entry point ---

def parse_args():
    p = argparse.ArgumentParser(description="Calibration tool: interactive trackbar or grid sweep")
    p.add_argument("--frame", type=int, nargs='+', required=True, help="Video frame(s)")
    p.add_argument("--grid", action="store_true", help="Grid mode instead of interactive")
    p.add_argument("--range", type=float, nargs=2, default=[-360, 360], help="YAW sweep range")
    p.add_argument("--steps", type=int, default=36, help="Grid steps")
    p.add_argument("--cols", type=int, default=6, help="Grid columns")
    p.add_argument("--yaw", type=float, default=YAW_DEG)
    p.add_argument("--pitch", type=float, default=PITCH_DEG)
    p.add_argument("--roll", type=float, default=ROLL_DEG)
    p.add_argument("--tx", type=float, default=TRANS_X)
    p.add_argument("--ty", type=float, default=TRANS_Y)
    p.add_argument("--tz", type=float, default=TRANS_Z)
    p.add_argument("--toff", type=float, default=MANUAL_OFFSET_SEC, help="Time offset (sec)")
    return p.parse_args()


def main():
    args = parse_args()
    if args.grid:
        grid_mode(args)
    else:
        interactive_mode(args)


if __name__ == "__main__":
    main()

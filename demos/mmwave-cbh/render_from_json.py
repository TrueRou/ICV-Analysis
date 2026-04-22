#!/usr/bin/env python3
"""两阶段离线流程 - 阶段2
从解析 JSON 读取毫米波目标，按“从后向前”时间推算叠加到视频。
"""

from __future__ import annotations

import argparse
import bisect
import datetime as dt
import json
from pathlib import Path
from typing import List

import cv2
import numpy as np


def parse_time(t: str) -> float:
    return dt.datetime.strptime(t, "%Y-%m-%d %H:%M:%S.%f").timestamp()


def parse_distance(v: str) -> float:
    # 例如: "34.20m"
    return float(v.replace("m", "").strip())


def parse_speed(v: str) -> float:
    # 例如: "-0.04m/s"
    return float(v.replace("m/s", "").strip())


def fmt_ts(ts: float) -> str:
    return dt.datetime.fromtimestamp(ts).strftime("%Y-%m-%d %H:%M:%S.%f")


def fmt_ts_ms(ts: float) -> str:
    return dt.datetime.fromtimestamp(ts).strftime("%Y-%m-%d %H:%M:%S.%f")[:-3]


def build_radar_frames(data: dict) -> List[dict]:
    frames = []
    for fr in data.get("data", []):
        t = fr.get("time")
        if not t:
            continue
        try:
            ts = parse_time(t)
        except Exception:
            continue
        frames.append({"ts": ts, "frame": fr})
    frames.sort(key=lambda x: x["ts"])
    return frames


def nearest_radar_frame(radar_frames: List[dict], ts_list: List[float], radar_ts: float, max_gap_sec: float) -> dict | None:
    i = bisect.bisect_left(ts_list, radar_ts)

    cand = []
    if i < len(radar_frames):
        cand.append(radar_frames[i])
    if i - 1 >= 0:
        cand.append(radar_frames[i - 1])
    if not cand:
        return None

    best = min(cand, key=lambda x: abs(x["ts"] - radar_ts))
    if abs(best["ts"] - radar_ts) > max_gap_sec:
        return None
    return best


def filter_objects(
    objects: List[dict],
    min_speed_mps: float,
    exclude_dyn_prop: set[str],
    min_x_m: float,
    max_x_m: float,
) -> List[dict]:
    filtered: List[dict] = []
    for obj in objects:
        try:
            x_m = parse_distance(obj.get("xDistance", "0m"))
            vx = parse_speed(obj.get("xSpeed", "0m/s"))
            vy = parse_speed(obj.get("ySpeed", "0m/s"))
        except Exception:
            continue

        if x_m < min_x_m or x_m > max_x_m:
            continue

        dyn = str(obj.get("dyn_prop", "")).strip()
        if dyn and dyn in exclude_dyn_prop:
            continue

        speed = float(np.hypot(vx, vy))
        if speed < min_speed_mps:
            continue

        filtered.append(obj)

    return filtered


def draw_bev(canvas: np.ndarray, objects: List[dict]) -> None:
    h, w = canvas.shape[:2]
    pad = 10
    panel_w, panel_h = 360, 260
    x0, y0 = pad, pad
    x1, y1 = x0 + panel_w, y0 + panel_h

    cv2.rectangle(canvas, (x0, y0), (x1, y1), (20, 20, 20), -1)
    cv2.rectangle(canvas, (x0, y0), (x1, y1), (90, 90, 90), 1)

    cx = x0 + panel_w // 2
    cy = y1 - 20
    scale = 2.0  # px/m

    # 车体位置
    cv2.circle(canvas, (cx, cy), 6, (255, 255, 255), -1)
    cv2.putText(canvas, "ego", (cx + 8, cy - 8), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (220, 220, 220), 1)

    # 参考网格
    for d in [20, 40, 60, 80, 100]:
        y = int(cy - d * scale)
        if y > y0:
            cv2.line(canvas, (x0 + 5, y), (x1 - 5, y), (50, 50, 50), 1)
            cv2.putText(canvas, f"{d}m", (x1 - 45, y - 2), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (120, 120, 120), 1)

    for obj in objects:
        try:
            x_m = parse_distance(obj.get("xDistance", "0m"))
            y_m = parse_distance(obj.get("yDistance", "0m"))
        except Exception:
            continue

        if x_m < 0:
            continue

        px = int(cx - y_m * scale)
        py = int(cy - x_m * scale)
        if px < x0 or px > x1 or py < y0 or py > y1:
            continue

        cv2.circle(canvas, (px, py), 3, (0, 255, 255), -1)
        cv2.putText(canvas, str(obj.get("id", "?")), (px + 4, py - 4), cv2.FONT_HERSHEY_SIMPLEX, 0.35, (0, 255, 255), 1)


def draw_camera_projection(
    frame: np.ndarray,
    objects: List[dict],
    fx: float,
    fy: float,
    cx: float,
    cy: float,
    camera_height_m: float,
    x_sign: float,
    y_sign: float,
    yaw_deg: float,
    pitch_deg: float,
    tx_m: float,
    ty_m: float,
    u_bias_px: float,
    v_bias_px: float,
) -> None:
    h, w = frame.shape[:2]
    yaw = np.deg2rad(yaw_deg)
    c = float(np.cos(yaw))
    s = float(np.sin(yaw))
    pitch = np.deg2rad(pitch_deg)
    cp = float(np.cos(pitch))
    sp = float(np.sin(pitch))

    for obj in objects:
        try:
            x_m = parse_distance(obj.get("xDistance", "0m"))
            y_m = parse_distance(obj.get("yDistance", "0m"))
        except Exception:
            continue

        xr = x_m + tx_m
        yr = y_m + ty_m
        x_rot = c * xr - s * yr
        y_rot = s * xr + c * yr
        x_use = x_sign * x_rot
        y_use = y_sign * y_rot

        if x_use <= 0.5:
            continue

        # 含俯仰角的地平面投影
        denom = camera_height_m * sp + x_use * cp
        if denom <= 0.1:
            continue
        u = int(cx - (y_use * fx / denom) + u_bias_px)
        v = int(cy + ((camera_height_m * cp - x_use * sp) * fy / denom) + v_bias_px)

        if u < 0 or u >= w or v < 0 or v >= h:
            continue

        cv2.circle(frame, (u, v), 5, (0, 0, 255), -1)
        label = f"id={obj.get('id','?')} x={x_m:.1f} y={y_m:.1f}"
        cv2.putText(frame, label, (u + 8, max(20, v - 8)), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (0, 0, 255), 1)


def main() -> None:
    parser = argparse.ArgumentParser(description="将毫米波 JSON 叠加到视频")
    parser.add_argument("--json", required=True, help="阶段1输出 JSON")
    parser.add_argument("--video", required=True, help="输入视频路径")
    parser.add_argument("--output", required=True, help="输出视频路径")

    parser.add_argument("--max-gap-sec", type=float, default=0.12, help="最近邻匹配允许的最大时间差")
    parser.add_argument("--sync-offset-sec", type=float, default=0.0,
                        help="时间偏移(秒)：负值=雷达比视频快，正值=雷达比视频慢")

    parser.add_argument("--fx", type=float, default=2041.23366196)
    parser.add_argument("--fy", type=float, default=2038.76906929)
    parser.add_argument("--cx", type=float, default=997.68672528)
    parser.add_argument("--cy", type=float, default=544.68141109)
    parser.add_argument("--camera-height-m", type=float, default=1.45)
    parser.add_argument("--x-sign", type=float, default=1.0, help="前向轴符号，通常为 1 或 -1")
    parser.add_argument("--y-sign", type=float, default=1.0, help="横向轴符号，通常为 1 或 -1")
    parser.add_argument("--yaw-deg", type=float, default=0.0, help="雷达到相机平面偏航角(度)")
    parser.add_argument("--pitch-deg", type=float, default=0.0, help="相机俯仰角(度)，正值=下倾")
    parser.add_argument("--tx-m", type=float, default=0.0, help="雷达到相机前向平移(m)")
    parser.add_argument("--ty-m", type=float, default=0.0, help="雷达到相机横向平移(m)")
    parser.add_argument("--u-bias-px", type=float, default=0.0, help="投影u方向像素偏置")
    parser.add_argument("--v-bias-px", type=float, default=0.0, help="投影v方向像素偏置")

    parser.add_argument("--min-speed-mps", type=float, default=0.0, help="最小目标速度阈值，小于该值的点会被过滤")
    parser.add_argument(
        "--exclude-dyn-prop",
        type=str,
        default="",
        help="要排除的动态属性，逗号分隔",
    )
    parser.add_argument("--min-x-m", type=float, default=1.0, help="最小前向距离过滤")
    parser.add_argument("--max-x-m", type=float, default=180.0, help="最大前向距离过滤")

    parser.add_argument("--start-frame", type=int, default=0, help="起始帧(从0开始)")
    parser.add_argument("--num-frames", type=int, default=0, help="处理帧数，0表示到视频末尾")

    args = parser.parse_args()

    json_path = Path(args.json)
    video_path = Path(args.video)
    out_path = Path(args.output)

    with json_path.open("r", encoding="utf-8") as f:
        data = json.load(f)

    radar_frames = build_radar_frames(data)
    if not radar_frames:
        raise RuntimeError("JSON 中无可用雷达帧")

    radar_ts_list = [x["ts"] for x in radar_frames]

    cap = cv2.VideoCapture(str(video_path))
    if not cap.isOpened():
        raise RuntimeError(f"无法打开视频: {video_path}")

    fps = cap.get(cv2.CAP_PROP_FPS)
    if fps <= 0:
        fps = 30.0
    width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
    # 严格按视频文件修改时间作为“视频最后一刻时间”
    # 与用户提供逻辑一致：
    # mod_time = file_path.stat().st_mtime
    # mod_time_dt = datetime.datetime.fromtimestamp(mod_time)
    # formatted_time = mod_time_dt.strftime("%Y-%m-%d %H:%M:%S.%f")[:-3]
    video_end_ts = Path(video_path).stat().st_mtime
    video_duration = total_frames / fps
    video_start_ts = video_end_ts - video_duration

    print(f"[diag] video: {total_frames} frames, {fps:.2f} fps, duration={video_duration:.2f}s")
    print(f"[diag] video_end(mtime)  = {fmt_ts_ms(video_end_ts)}")
    print(f"[diag] video_start(calc) = {fmt_ts_ms(video_start_ts)}")
    print(f"[diag] radar range       = {fmt_ts_ms(radar_ts_list[0])} ~ {fmt_ts_ms(radar_ts_list[-1])}")
    print(f"[diag] radar frames      = {len(radar_ts_list)}")
    gap_start = video_start_ts - radar_ts_list[0]
    gap_end = video_end_ts - radar_ts_list[-1]
    print(f"[diag] video_start - radar_start = {gap_start:+.3f}s")
    print(f"[diag] video_end   - radar_end   = {gap_end:+.3f}s")
    if args.sync_offset_sec != 0.0:
        print(f"[diag] sync_offset_sec   = {args.sync_offset_sec:+.3f}s")

    exclude_dyn_prop = {x.strip() for x in args.exclude_dyn_prop.split(",") if x.strip()}

    out_path.parent.mkdir(parents=True, exist_ok=True)
    writer = cv2.VideoWriter(
        str(out_path),
        cv2.VideoWriter_fourcc(*"mp4v"),
        fps,
        (width, height),
    )

    start_frame = max(0, int(args.start_frame))
    if start_frame >= total_frames:
        raise RuntimeError(f"start-frame 超过视频总帧数: {start_frame} >= {total_frames}")
    if args.num_frames <= 0:
        end_frame_exclusive = total_frames
    else:
        end_frame_exclusive = min(total_frames, start_frame + int(args.num_frames))
    n = end_frame_exclusive - start_frame

    cap.set(cv2.CAP_PROP_POS_FRAMES, start_frame)

    match_count = 0
    for local_i in range(n):
        i = start_frame + local_i
        ok, frame = cap.read()
        if not ok:
            break

        # 严格从视频最后一刻时间向前推算当前视频帧时间
        video_assumed_ts = video_end_ts - (total_frames - 1 - i) / fps
        radar_ts = video_assumed_ts + args.sync_offset_sec

        match = nearest_radar_frame(radar_frames, radar_ts_list, radar_ts, args.max_gap_sec)
        if match is not None:
            match_count += 1
            fr = match["frame"]
            matched_ts = match["ts"]
            dt_ms = (matched_ts - radar_ts) * 1000.0
            objects_raw = fr.get("objects", [])
            objects = filter_objects(
                objects=objects_raw,
                min_speed_mps=args.min_speed_mps,
                exclude_dyn_prop=exclude_dyn_prop,
                min_x_m=args.min_x_m,
                max_x_m=args.max_x_m,
            )
            draw_camera_projection(
                frame=frame,
                objects=objects,
                fx=args.fx,
                fy=args.fy,
                cx=args.cx,
                cy=args.cy,
                camera_height_m=args.camera_height_m,
                x_sign=args.x_sign,
                y_sign=args.y_sign,
                yaw_deg=args.yaw_deg,
                pitch_deg=args.pitch_deg,
                tx_m=args.tx_m,
                ty_m=args.ty_m,
                u_bias_px=args.u_bias_px,
                v_bias_px=args.v_bias_px,
            )
            draw_bev(frame, objects)

            cv2.putText(
                frame,
                f"radar_frame_time: {fr.get('time','')}",
                (20, height - 30),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.6,
                (0, 255, 0),
                2,
            )
            cv2.putText(
                frame,
                f"video_assumed_time: {fmt_ts(radar_ts)}",
                (20, height - 96),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.52,
                (0, 255, 255),
                2,
            )
            cv2.putText(
                frame,
                (
                    f"dt={dt_ms:+.1f}ms objs={len(objects)}/{len(objects_raw)} "
                    f"video_end(mtime)={fmt_ts_ms(video_end_ts)}"
                ),
                (20, height - 52),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.55,
                (0, 255, 0),
                2,
            )
            cv2.putText(
                frame,
                "time_model=video_end_mtime_backtrack",
                (20, height - 74),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.55,
                (0, 255, 0),
                2,
            )

        cv2.putText(
            frame,
            f"frame {i+1}/{total_frames}",
            (20, height - 8),
            cv2.FONT_HERSHEY_SIMPLEX,
            0.6,
            (255, 255, 255),
            2,
        )

        cv2.putText(
            frame,
            (
                f"xsgn={args.x_sign:+.0f} ysgn={args.y_sign:+.0f} yaw={args.yaw_deg:+.1f} "
                f"tx={args.tx_m:+.2f} ty={args.ty_m:+.2f} ub={args.u_bias_px:+.1f} vb={args.v_bias_px:+.1f}"
            ),
            (20, 24),
            cv2.FONT_HERSHEY_SIMPLEX,
            0.52,
            (255, 255, 255),
            1,
        )

        writer.write(frame)

        if (local_i + 1) % 200 == 0:
            print(f"processed {local_i+1}/{n}")

    writer.release()
    cap.release()
    print(f"[diag] matched {match_count}/{n} frames (max_gap={args.max_gap_sec}s)")
    print(f"Done. output={out_path}")


if __name__ == "__main__":
    main()

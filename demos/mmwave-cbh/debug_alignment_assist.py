#!/usr/bin/env python3
"""对齐调试辅助脚本

用途：批量生成“时间偏移候选”和“空间参数候选”短视频，供人工快速挑选。
"""

from __future__ import annotations

import argparse
import itertools
import subprocess
import sys
from pathlib import Path


def parse_float_list(text: str) -> list[float]:
    out = []
    for x in text.split(","):
        x = x.strip()
        if not x:
            continue
        out.append(float(x))
    return out


def parse_int_list(text: str) -> list[int]:
    out = []
    for x in text.split(","):
        x = x.strip()
        if not x:
            continue
        out.append(int(x))
    return out


def run_cmd(cmd: list[str]) -> None:
    print("RUN:", " ".join(cmd))
    subprocess.run(cmd, check=True)


def main() -> None:
    parser = argparse.ArgumentParser(description="批量生成对齐调试候选视频")
    parser.add_argument("--json", required=True)
    parser.add_argument("--video", required=True)
    parser.add_argument("--out-dir", required=True)

    parser.add_argument("--mode", choices=["time", "space"], default="time")

    parser.add_argument("--start-frame", type=int, default=0)
    parser.add_argument("--num-frames", type=int, default=300)
    parser.add_argument("--max-gap-sec", type=float, default=0.12)
    parser.add_argument("--sync-offset-sec", type=float, default=0.0,
                        help="时间偏移(秒)，传递给 render_from_json")

    # 时间扫描
    parser.add_argument("--offsets", default="-0.60,-0.40,-0.20,0.00,0.20,0.40,0.60")

    # 空间扫描
    parser.add_argument("--y-signs", default="-1,1")
    parser.add_argument("--yaw-list", default="-6,-3,0,3,6")
    parser.add_argument("--u-bias-list", default="-120,-60,0,60,120")

    # 目标过滤
    parser.add_argument("--min-speed-mps", type=float, default=0.0)
    parser.add_argument("--exclude-dyn-prop", default="")
    parser.add_argument("--min-x-m", type=float, default=1.0)
    parser.add_argument("--max-x-m", type=float, default=180.0)

    # 固定渲染参数
    parser.add_argument("--fx", type=float, default=2041.23366196)
    parser.add_argument("--fy", type=float, default=2038.76906929)
    parser.add_argument("--cx", type=float, default=997.68672528)
    parser.add_argument("--cy", type=float, default=544.68141109)
    parser.add_argument("--camera-height-m", type=float, default=1.45)
    parser.add_argument("--x-sign", type=float, default=1.0)
    parser.add_argument("--pitch-deg", type=float, default=0.0)
    parser.add_argument("--tx-m", type=float, default=0.0)
    parser.add_argument("--ty-m", type=float, default=0.0)
    parser.add_argument("--v-bias-px", type=float, default=0.0)

    args = parser.parse_args()

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    render_py = Path(__file__).with_name("render_from_json.py")
    py = sys.executable

    manifest_lines = [
        "mode,file,max_gap_or_offset,y_sign,yaw_deg,u_bias_px,start_frame,num_frames"
    ]

    if args.mode == "time":
        offsets = parse_float_list(args.offsets)
        for off in offsets:
            out_file = out_dir / f"time_maxgap_{off:+.2f}.mp4"
            cmd = [
                py,
                str(render_py),
                "--json",
                args.json,
                "--video",
                args.video,
                "--output",
                str(out_file),
                "--max-gap-sec",
                str(off if off > 0 else args.max_gap_sec),
                "--sync-offset-sec",
                str(args.sync_offset_sec),
                "--start-frame",
                str(args.start_frame),
                "--num-frames",
                str(args.num_frames),
                "--fx",
                str(args.fx),
                "--fy",
                str(args.fy),
                "--cx",
                str(args.cx),
                "--cy",
                str(args.cy),
                "--camera-height-m",
                str(args.camera_height_m),
                "--x-sign",
                str(args.x_sign),
                "--y-sign",
                "1",
                "--yaw-deg",
                "0",
                "--pitch-deg",
                str(args.pitch_deg),
                "--tx-m",
                str(args.tx_m),
                "--ty-m",
                str(args.ty_m),
                "--u-bias-px",
                "0",
                "--v-bias-px",
                str(args.v_bias_px),
                "--min-speed-mps",
                str(args.min_speed_mps),
                "--exclude-dyn-prop",
                str(args.exclude_dyn_prop),
                "--min-x-m",
                str(args.min_x_m),
                "--max-x-m",
                str(args.max_x_m),
            ]
            run_cmd(cmd)
            manifest_lines.append(
                f"time,{out_file.name},{off},1,0,0,{args.start_frame},{args.num_frames}"
            )

    else:
        y_signs = parse_int_list(args.y_signs)
        yaws = parse_float_list(args.yaw_list)
        ubias = parse_float_list(args.u_bias_list)

        for ysgn, yaw, ub in itertools.product(y_signs, yaws, ubias):
            out_file = out_dir / f"space_ys{ysgn:+d}_yaw{yaw:+.1f}_ub{ub:+.0f}.mp4"
            cmd = [
                py,
                str(render_py),
                "--json",
                args.json,
                "--video",
                args.video,
                "--output",
                str(out_file),
                "--max-gap-sec",
                str(args.max_gap_sec),
                "--sync-offset-sec",
                str(args.sync_offset_sec),
                "--start-frame",
                str(args.start_frame),
                "--num-frames",
                str(args.num_frames),
                "--fx",
                str(args.fx),
                "--fy",
                str(args.fy),
                "--cx",
                str(args.cx),
                "--cy",
                str(args.cy),
                "--camera-height-m",
                str(args.camera_height_m),
                "--x-sign",
                str(args.x_sign),
                "--y-sign",
                str(ysgn),
                "--yaw-deg",
                str(yaw),
                "--pitch-deg",
                str(args.pitch_deg),
                "--tx-m",
                str(args.tx_m),
                "--ty-m",
                str(args.ty_m),
                "--u-bias-px",
                str(ub),
                "--v-bias-px",
                str(args.v_bias_px),
                "--min-speed-mps",
                str(args.min_speed_mps),
                "--exclude-dyn-prop",
                str(args.exclude_dyn_prop),
                "--min-x-m",
                str(args.min_x_m),
                "--max-x-m",
                str(args.max_x_m),
            ]
            run_cmd(cmd)
            manifest_lines.append(
                f"space,{out_file.name},0,{ysgn},{yaw},{ub},{args.start_frame},{args.num_frames}"
            )

    manifest = out_dir / "manifest.csv"
    manifest.write_text("\n".join(manifest_lines) + "\n", encoding="utf-8")
    print(f"Done. manifest={manifest}")


if __name__ == "__main__":
    main()

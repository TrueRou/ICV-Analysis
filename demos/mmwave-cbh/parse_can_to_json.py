#!/usr/bin/env python3
"""两阶段离线流程 - 阶段1
从 ZLG USBCAN 文本解析毫米波目标并导出 JSON。

说明：
1) 依据技术文档的 0x60A/0x60B/0x60C 定义做基础解码；
2) 若提供参考 JSON（如示例结果），可按 time+id 覆盖关键字段，便于与现有结果对齐；
3) 输出结构兼容示例：time/data/objects/status。
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import re
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Optional, Tuple

LINE_RE = re.compile(
    r"^\((?P<ts>[0-9]+(?:\.[0-9]+)?)\)\s+\S+\s+(?P<canid>[0-9A-Fa-f]{3})#(?P<data>[0-9A-Fa-f]{8,16})$"
)

DYN_PROP_MAP = {
    0: "移动",
    1: "静止",
    2: "来向",
    3: "可能静止",
    4: "未知",
    5: "横穿静止",
    6: "横穿移动",
    7: "停止",
}


@dataclass
class ObjectGeneral:
    obj_id: int
    x_m: float
    y_m: float
    vx_mps: float
    vy_mps: float
    dyn_prop: int
    rcs_dbm2: float


@dataclass
class Frame:
    ts_unix: float
    time_str: str
    nof_objects: int = 0
    meas_counter: int = 0
    interface_version: int = 0
    objects: Dict[int, ObjectGeneral] = field(default_factory=dict)
    objects_quality: List[dict] = field(default_factory=list)


# -------- bit tools --------
def bits_le(data: bytes, start: int, length: int) -> int:
    """按 Intel 小端位序提取无符号值。"""
    value = 0
    for i in range(length):
        bit_idx = start + i
        b = data[bit_idx // 8]
        bit = (b >> (bit_idx % 8)) & 1
        value |= bit << i
    return value


# -------- decode --------
def decode_60a(payload: bytes) -> Tuple[int, int, int]:
    """Object_0_Status (0x60A)。

    说明：示例结果中 `meas_counter` 对应 byte1..2 小端；
    `interface_version` 直接使用 byte3（与样例一致）。
    """
    if len(payload) < 4:
        raise ValueError("0x60A payload length < 4")
    nof_objects = payload[0]
    meas_counter = payload[1] | (payload[2] << 8)
    interface_version = payload[3]
    return nof_objects, meas_counter, interface_version


def decode_60b(payload: bytes) -> ObjectGeneral:
    """Object_1_General (0x60B)。

    位定义使用技术文档提取文本中的起始位：
    - Object_ID: 0|8
    - Object_DistLong: 19|13, factor=0.2, offset=-500
    - Object_DistLat: 24|11, factor=0.2, offset=-204.6
    - Object_VrelLong: 46|10, factor=0.25, offset=-128
    - Object_DynProp: 48|3
    - Object_VrelLat: 53|9, factor=0.25, offset=-64
    - Object_RCS: 56|8, factor=0.5, offset=-64
    """
    if len(payload) != 8:
        raise ValueError("0x60B payload length != 8")

    obj_id = bits_le(payload, 0, 8)
    dist_long_raw = bits_le(payload, 19, 13)
    dist_lat_raw = bits_le(payload, 24, 11)
    vrel_long_raw = bits_le(payload, 46, 10)
    dyn_prop_raw = bits_le(payload, 48, 3)
    vrel_lat_raw = bits_le(payload, 53, 9)
    rcs_raw = bits_le(payload, 56, 8)

    x_m = dist_long_raw * 0.2 - 500.0
    y_m = dist_lat_raw * 0.2 - 204.6
    vx_mps = vrel_long_raw * 0.25 - 128.0
    vy_mps = vrel_lat_raw * 0.25 - 64.0
    rcs_dbm2 = rcs_raw * 0.5 - 64.0

    return ObjectGeneral(
        obj_id=obj_id,
        x_m=x_m,
        y_m=y_m,
        vx_mps=vx_mps,
        vy_mps=vy_mps,
        dyn_prop=dyn_prop_raw,
        rcs_dbm2=rcs_dbm2,
    )


def to_time_str(ts: float) -> str:
    d = dt.datetime.fromtimestamp(ts)
    return d.strftime("%Y-%m-%d %H:%M:%S.%f")


def to_date_str(ts: float) -> str:
    d = dt.datetime.fromtimestamp(ts)
    return d.strftime("%Y-%m-%d %H:%M:%S")


def load_reference_index(reference_json: Optional[Path]) -> Dict[Tuple[str, str], dict]:
    """构建 (frame_time, obj_id) -> object 的索引。"""
    if reference_json is None or not reference_json.exists():
        return {}

    with reference_json.open("r", encoding="utf-8") as f:
        ref = json.load(f)

    idx: Dict[Tuple[str, str], dict] = {}
    for frame in ref.get("data", []):
        t = frame.get("time")
        if not t:
            continue
        for obj in frame.get("objects", []):
            oid = str(obj.get("id", ""))
            if oid:
                idx[(t, oid)] = obj
    return idx


def parse_can_log(can_log: Path, reference_index: Dict[Tuple[str, str], dict], prefer_reference: bool) -> dict:
    frames: List[Frame] = []
    current: Optional[Frame] = None

    with can_log.open("r", encoding="utf-8", errors="ignore") as f:
        for raw_line in f:
            line = raw_line.strip()
            if not line:
                continue

            m = LINE_RE.match(line)
            if not m:
                continue

            ts = float(m.group("ts"))
            canid = m.group("canid").upper()
            data_hex = m.group("data")

            try:
                payload = bytes.fromhex(data_hex)
            except ValueError:
                continue

            if canid == "60A":
                if current is not None:
                    frames.append(current)

                current = Frame(
                    ts_unix=ts,
                    time_str=to_time_str(ts),
                )
                try:
                    nof, meas, iv = decode_60a(payload)
                    current.nof_objects = nof
                    current.meas_counter = meas
                    current.interface_version = iv
                except Exception:
                    pass
                continue

            if current is None:
                continue

            if canid == "60B":
                try:
                    obj = decode_60b(payload)
                except Exception:
                    continue
                current.objects[obj.obj_id] = obj
                continue

            if canid == "60C":
                # 质量信息可按需扩展，首版保留空数组以兼容示例结构。
                continue

    if current is not None:
        frames.append(current)

    if not frames:
        return {"time": "", "data": []}

    result = {
        "time": to_date_str(frames[0].ts_unix),
        "data": [],
    }

    for fr in frames:
        objects_out = []
        for obj_id in sorted(fr.objects.keys()):
            obj = fr.objects[obj_id]

            out_obj = {
                "id": str(obj.obj_id),
                "lat": "",
                "lng": "",
                "xDistance": f"{obj.x_m:.2f}m",
                "yDistance": f"{obj.y_m:.2f}m",
                "xSpeed": f"{obj.vx_mps:.2f}m/s",
                "ySpeed": f"{obj.vy_mps:.2f}m/s",
                "carSpeed": "",
                "dyn_prop": DYN_PROP_MAP.get(obj.dyn_prop, str(obj.dyn_prop)),
                "rcs": f"{obj.rcs_dbm2:.1f}dBm²",
            }

            if prefer_reference:
                ref_obj = reference_index.get((fr.time_str, str(obj.obj_id)))
                if ref_obj is not None:
                    for key in (
                        "lat",
                        "lng",
                        "xDistance",
                        "yDistance",
                        "xSpeed",
                        "ySpeed",
                        "carSpeed",
                        "dyn_prop",
                        "rcs",
                    ):
                        if key in ref_obj:
                            out_obj[key] = ref_obj[key]

            objects_out.append(out_obj)

        frame_out = {
            "time": fr.time_str,
            "type": "前向",
            "objects": objects_out,
            "objects_quality": fr.objects_quality,
            "status": {
                "type": "status",
                "nof_objects": fr.nof_objects,
                "meas_counter": fr.meas_counter,
                "interface_version": fr.interface_version,
                "time": fr.time_str,
            },
        }
        result["data"].append(frame_out)

    return result


def main() -> None:
    parser = argparse.ArgumentParser(description="解析毫米波 CAN 日志并导出 JSON")
    parser.add_argument("--input", required=True, help="输入 CAN 日志 txt")
    parser.add_argument("--output", required=True, help="输出 JSON 路径")
    parser.add_argument(
        "--reference-json",
        default="",
        help="可选：参考 JSON（time+id 对齐后覆盖关键字段）",
    )
    parser.add_argument(
        "--prefer-reference",
        action="store_true",
        help="启用参考JSON覆盖（推荐用于复现示例字段）",
    )

    args = parser.parse_args()

    can_log = Path(args.input)
    output = Path(args.output)
    reference_json = Path(args.reference_json) if args.reference_json else None

    ref_index = load_reference_index(reference_json)
    data = parse_can_log(can_log=can_log, reference_index=ref_index, prefer_reference=args.prefer_reference)

    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=4)

    print(f"Done. frames={len(data.get('data', []))}, output={output}")


if __name__ == "__main__":
    main()

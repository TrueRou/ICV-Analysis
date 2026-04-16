#!/usr/bin/env python3
"""Batch parse C32 LiDAR PCAP files into CSV with per-file row limits."""

from __future__ import annotations

import argparse
import csv
import math
import struct
import time
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from pathlib import Path

import dpkt

VERTICAL_ANGLES = [
    -16,
    0,
    -15,
    1,
    -14,
    2,
    -13,
    3,
    -12,
    4,
    -11,
    5,
    -10,
    6,
    -9,
    7,
    -8,
    8,
    -7,
    9,
    -6,
    10,
    -5,
    11,
    -4,
    12,
    -3,
    13,
    -2,
    14,
    -1,
    15,
]

CSV_FIELDS = [
    "timestamp",
    "local_time",
    "x",
    "y",
    "z",
    "distance",
    "azimuth",
    "intensity",
    "ring",
]


@dataclass
class ParseResult:
    pcap_path: Path
    output_csv: Path
    rows_written: int
    packets_seen: int
    skipped_packets: int
    reached_limit: bool
    elapsed_seconds: float


BEIJING_TZ = timezone(timedelta(hours=8))


def ts_to_local_time(ts: float) -> str:
    return datetime.fromtimestamp(ts, tz=BEIJING_TZ).strftime("%Y-%m-%d %H:%M:%S.%f")


def parse_one_pcap_with_limit(pcap_path: Path, output_csv: Path, max_rows: int) -> ParseResult:
    start_time = time.time()
    rows_written = 0
    packets_seen = 0
    skipped_packets = 0
    reached_limit = False

    with output_csv.open("w", newline="", encoding="utf-8") as csv_file:
        writer = csv.DictWriter(csv_file, fieldnames=CSV_FIELDS)
        writer.writeheader()

        with pcap_path.open("rb") as f:
            pcap = dpkt.pcap.Reader(f)

            for ts, buf in pcap:
                packets_seen += 1
                if rows_written >= max_rows:
                    reached_limit = True
                    break

                try:
                    eth = dpkt.ethernet.Ethernet(buf)
                    if not isinstance(eth.data, dpkt.ip.IP):
                        skipped_packets += 1
                        continue

                    ip = eth.data
                    if not isinstance(ip.data, dpkt.udp.UDP):
                        skipped_packets += 1
                        continue

                    udp = ip.data
                    if udp.dport != 2368:
                        skipped_packets += 1
                        continue

                    payload = (
                        udp.data
                        if isinstance(udp.data, (bytes, bytearray))
                        else udp.data.encode("latin1")
                    )
                    if len(payload) != 1206:
                        skipped_packets += 1
                        continue

                    local_time_str = ts_to_local_time(ts)

                    for block_idx in range(12):
                        if rows_written >= max_rows:
                            reached_limit = True
                            break

                        offset = block_idx * 100
                        if offset + 100 > len(payload):
                            break

                        flag = struct.unpack_from("<H", payload, offset)[0]
                        if flag != 0xEEFF:
                            continue

                        az_raw = struct.unpack_from("<H", payload, offset + 2)[0]
                        azimuth_deg = az_raw / 100.0
                        azimuth_rad = math.radians(azimuth_deg)

                        for ch in range(32):
                            if rows_written >= max_rows:
                                reached_limit = True
                                break

                            ch_offset = offset + 4 + ch * 3
                            dist_raw, intensity = struct.unpack_from("<HB", payload, ch_offset)

                            distance = dist_raw * 0.01
                            if distance == 0:
                                continue

                            v_rad = math.radians(VERTICAL_ANGLES[ch])
                            x = distance * math.cos(v_rad) * math.sin(azimuth_rad)
                            y = distance * math.cos(v_rad) * math.cos(azimuth_rad)
                            z = distance * math.sin(v_rad)

                            writer.writerow(
                                {
                                    "timestamp": f"{ts:.6f}",
                                    "local_time": local_time_str,
                                    "x": round(x, 4),
                                    "y": round(y, 4),
                                    "z": round(z, 4),
                                    "distance": round(distance, 4),
                                    "azimuth": round(azimuth_deg, 2),
                                    "intensity": intensity,
                                    "ring": ch,
                                }
                            )
                            rows_written += 1

                except Exception:
                    skipped_packets += 1
                    continue

    elapsed_seconds = time.time() - start_time
    return ParseResult(
        pcap_path=pcap_path,
        output_csv=output_csv,
        rows_written=rows_written,
        packets_seen=packets_seen,
        skipped_packets=skipped_packets,
        reached_limit=reached_limit,
        elapsed_seconds=elapsed_seconds,
    )


def find_pcap_files(input_dir: Path) -> list[Path]:
    return sorted(input_dir.glob("*.pcap"), key=lambda p: p.name)


def main() -> None:
    script_dir = Path(__file__).resolve().parent
    project_root = script_dir.parent

    parser = argparse.ArgumentParser(
        description="Parse all PCAP files from lidar folder into lidar/output with row limits."
    )
    parser.add_argument(
        "--input-dir",
        type=Path,
        default=project_root / "lidar",
        help="Folder containing .pcap files (default: <project>/lidar)",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=project_root / "lidar" / "output",
        help="Folder for generated CSV files (default: <project>/lidar/output)",
    )
    parser.add_argument(
        "--max-rows",
        type=int,
        default=100_000,
        help="Maximum data rows per CSV (default: 100000)",
    )
    args = parser.parse_args()

    if args.max_rows <= 0:
        raise ValueError("--max-rows must be a positive integer")

    input_dir: Path = args.input_dir
    output_dir: Path = args.output_dir

    if not input_dir.exists():
        raise FileNotFoundError(f"Input directory not found: {input_dir}")

    pcap_files = find_pcap_files(input_dir)
    if not pcap_files:
        print(f"No .pcap files found in {input_dir}")
        return

    output_dir.mkdir(parents=True, exist_ok=True)

    print(f"Found {len(pcap_files)} pcap files in {input_dir}")
    print(f"Output directory: {output_dir}")
    print(f"Row limit per CSV: {args.max_rows}\n")

    results: list[ParseResult] = []

    for index, pcap_path in enumerate(pcap_files, start=1):
        output_csv = output_dir / f"{pcap_path.stem}.csv"
        print(f"[{index}/{len(pcap_files)}] Parsing {pcap_path.name} -> {output_csv.name}")

        result = parse_one_pcap_with_limit(pcap_path, output_csv, args.max_rows)
        results.append(result)

        limit_tag = " (limit reached)" if result.reached_limit else ""
        print(
            f"  rows={result.rows_written:,}, packets={result.packets_seen:,}, "
            f"skipped={result.skipped_packets:,}, time={result.elapsed_seconds:.2f}s{limit_tag}"
        )

    total_rows = sum(r.rows_written for r in results)
    print("\nDone.")
    print(f"Files processed: {len(results)}")
    print(f"Total rows written: {total_rows:,}")


if __name__ == "__main__":
    main()



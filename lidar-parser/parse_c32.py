import dpkt
import struct
import math
import csv
import os
import time
import argparse
from datetime import datetime, timedelta, timezone

VERTICAL_ANGLES = [
    -16,  0, -15,  1, -14,  2, -13,  3,
    -12,  4, -11,  5, -10,  6,  -9,  7,
     -8,  8,  -7,  9,  -6, 10,  -5, 11,
     -4, 12,  -3, 13,  -2, 14,  -1, 15
]

BEIJING_TZ = timezone(timedelta(hours=8))


def ts_to_local_time(ts):
    return datetime.fromtimestamp(ts, tz=BEIJING_TZ)\
                   .strftime('%Y-%m-%d %H:%M:%S.%f')

def print_progress(current, total, start_time, point_count):
    percent = current / total * 100
    filled = int(percent / 2)
    bar = '█' * filled + '░' * (50 - filled)
    elapsed = time.time() - start_time
    speed = current / elapsed if elapsed > 0 else 0
    eta = (total - current) / speed if speed > 0 else 0
    print(f'\r进度: [{bar}] {percent:5.1f}% '
          f'| 包:{current}/{total} '
          f'| 点数:{point_count:,} '
          f'| 耗时:{elapsed:.1f}s '
          f'| 剩余:{eta:.1f}s  ', end='', flush=True)

def get_pcap_packet_count(pcap_file):
    print("📊 预扫描文件包数...", end='', flush=True)
    count = 0
    with open(pcap_file, 'rb') as f:
        pcap = dpkt.pcap.Reader(f)
        for _ in pcap:
            count += 1
    print(f'\r📊 共 {count} 个数据包，开始解析...\n')
    return count

def parse_c32_pcap(pcap_file, output_csv):
    if not os.path.exists(pcap_file):
        print(f"❌ 文件不存在: {pcap_file}")
        return

    file_size_mb = os.path.getsize(pcap_file) / 1024 / 1024
    print(f"📂 文件: {pcap_file}  大小: {file_size_mb:.2f} MB")

    total_packets = get_pcap_packet_count(pcap_file)
    start_time = time.time()
    packet_idx = 0
    skip_count = 0
    point_count = 0

    # ✅ 边解析边写入：打开CSV文件后立即开始写，不积累list
    with open(output_csv, 'w', newline='', encoding='utf-8') as csv_file:

        fieldnames = [
            'timestamp',    # Unix时间戳（秒，微秒精度）
            'local_time',   # 本地时间字符串（北京时间 UTC+8）
            'x', 'y', 'z',  # 笛卡尔坐标（米）
            'distance',     # 球坐标距离（米）
            'azimuth',      # 水平角（度）
            'intensity',    # 反射强度 0~255
            'ring'          # 激光线编号 0~31
        ]
        writer = csv.DictWriter(csv_file, fieldnames=fieldnames)
        writer.writeheader()

        with open(pcap_file, 'rb') as f:
            pcap = dpkt.pcap.Reader(f)

            for ts, buf in pcap:
                packet_idx += 1

                if packet_idx % 100 == 0 or packet_idx == total_packets:
                    print_progress(packet_idx, total_packets,
                                   start_time, point_count)
                try:
                    eth = dpkt.ethernet.Ethernet(buf)
                    if not isinstance(eth.data, dpkt.ip.IP):
                        skip_count += 1
                        continue
                    ip = eth.data
                    if not isinstance(ip.data, dpkt.udp.UDP):
                        skip_count += 1
                        continue
                    udp = ip.data

                    if udp.dport != 2368:
                        skip_count += 1
                        continue

                    payload = bytes(udp.data)
                    if len(payload) != 1206:
                        skip_count += 1
                        continue

                    # ✅ 本地时间只算一次，同包内所有点共用
                    local_time_str = ts_to_local_time(ts)

                    for block_idx in range(12):
                        offset = block_idx * 100
                        if offset + 100 > len(payload):
                            break

                        flag = struct.unpack_from('<H', payload, offset)[0]
                        if flag != 0xEEFF:
                            continue

                        az_raw = struct.unpack_from('<H', payload, offset + 2)[0]
                        azimuth_deg = az_raw / 100.0          # ✅ 保留度数
                        azimuth_rad = math.radians(azimuth_deg)

                        for ch in range(32):
                            ch_offset = offset + 4 + ch * 3
                            dist_raw, intensity = struct.unpack_from(
                                '<HB', payload, ch_offset)

                            distance = dist_raw * 0.01        # ✅ 1cm分辨率
                            if distance == 0:
                                continue

                            v_rad = math.radians(VERTICAL_ANGLES[ch])
                            x = distance * math.cos(v_rad) * math.sin(azimuth_rad)
                            y = distance * math.cos(v_rad) * math.cos(azimuth_rad)
                            z = distance * math.sin(v_rad)

                            # ✅ 边解析边写入，每个点立即落盘
                            writer.writerow({
                                'timestamp': f'{ts:.6f}',
                                'local_time': local_time_str,
                                'x':         round(x, 4),
                                'y':         round(y, 4),
                                'z':         round(z, 4),
                                'distance':  round(distance, 4),
                                'azimuth':   round(azimuth_deg, 2),
                                'intensity': intensity,
                                'ring':      ch
                            })
                            point_count += 1

                except Exception:
                    skip_count += 1
                    continue

    elapsed = time.time() - start_time
    print(f'\n\n✅ 解析完成！')
    print(f'   总包数:    {total_packets:,}')
    print(f'   有效点数:  {point_count:,}')
    print(f'   跳过包数:  {skip_count:,}')
    print(f'   总耗时:    {elapsed:.2f} 秒')
    print(f'   输出文件:  {output_csv}')

if __name__ == '__main__':
    script_dir = os.path.dirname(os.path.abspath(__file__))
    default_pcap = os.path.join(script_dir, 'lidar.pcap')
    default_csv = os.path.join(script_dir, 'output.csv')

    parser = argparse.ArgumentParser(description='解析 C32 pcap 并导出 CSV')
    parser.add_argument(
        '--input',
        default=default_pcap,
        help='输入 pcap 文件路径（默认: lidar.pcap）'
    )
    parser.add_argument(
        '--output',
        default=default_csv,
        help='输出 csv 文件路径（默认: output.csv）'
    )
    args = parser.parse_args()

    parse_c32_pcap(args.input, args.output)
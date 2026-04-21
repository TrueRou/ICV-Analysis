"""数据转化(3)抽稀版最终优化格式pcap数据转化csv"""
import dpkt
import struct
import math
import csv
import os

# ==========================================
#         --- 核心控制台 (配置区) ---
# ==========================================
INPUT_FILE = '../Lidar/lidar_164421.pcap'  # 输入PCAP文件名
OUTPUT_FILE = '../CSV/CSV_164421_max.csv'  # 输出CSV文件名
DOWNSAMPLE_RATIO = 1  # 抽稀比例 100%，抽稀是按照时间来的，所以为了点云和后续的融合精度，我们不使用抽稀

VERTICAL_ANGLES = [-16, 0, -15, 1, -14, 2, -13, 3, -12, 4, -11, 5, -10, 6, -9, 7,
                   -8, 8, -7, 9, -6, 10, -5, 11, -4, 12, -3, 13, -2, 14, -1, 15]


def parse_robust_pcap(pcap_file, output_csv):
    if not os.path.exists(pcap_file):
        print(f"❌ 找不到文件: {pcap_file}")
        return

    V_SIN = [math.sin(math.radians(a)) for a in VERTICAL_ANGLES]
    V_COS = [math.cos(math.radians(a)) for a in VERTICAL_ANGLES]

    frame_id = 0
    last_azimuth = -1.0
    point_count = 0

    print("开始流式解析并抽取有效特征...")

    with open(output_csv, 'w', newline='') as f_out:
        writer = csv.writer(f_out)
        # 极简表头，拒绝冗余
        writer.writerow(['frame_id', 'timestamp', 'x', 'y', 'z', 'intensity'])

        with open(pcap_file, 'rb') as f_in:
            pcap = dpkt.pcap.Reader(f_in)
            for ts, buf in pcap:
                try:
                    eth = dpkt.ethernet.Ethernet(buf)
                    data = eth.data.data.data
                    if len(data) != 1206: continue

                    for i in range(12):
                        off = i * 100
                        if struct.unpack_from('<H', data, off)[0] != 0xEEFF: continue

                        az_deg = struct.unpack_from('<H', data, off + 2)[0] / 100.0

                        # 帧切割逻辑：防止数据断层导致“黑屏/空转”
                        if last_azimuth > 300.0 and az_deg < 60.0:
                            frame_id += 1
                            print(f"\r处理进度: 已生成 {frame_id} 帧...", end="")
                        last_azimuth = az_deg

                        az_rad = math.radians(az_deg)
                        cos_az, sin_az = math.cos(az_rad), math.sin(az_rad)

                        for ch in range(32):
                            point_count += 1
                            # 均匀抽稀
                            if (point_count % int(1 / DOWNSAMPLE_RATIO)) != 0: continue

                            c_off = off + 4 + ch * 3
                            dist = struct.unpack_from('<HB', data, c_off)[0] * 0.01
                            intensity = struct.unpack_from('<B', data, c_off + 2)[0]

                            if 1.0 < dist < 80.0:  # 剔除近处车身和超远噪点
                                x = round(dist * V_COS[ch] * sin_az, 3)
                                y = round(dist * V_COS[ch] * cos_az, 3)
                                z = round(dist * V_SIN[ch], 3)
                                # 使用抓包的绝对时间 ts (支持直接转为 UTC+8)
                                writer.writerow([frame_id, f"{ts:.6f}", x, y, z, intensity])
                except:
                    continue

    print(f"\n解析完毕！共抽取 {frame_id + 1} 帧高质量数据，已输出至 {output_csv}")


if __name__ == "__main__":
    parse_robust_pcap(INPUT_FILE, OUTPUT_FILE)
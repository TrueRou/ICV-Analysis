"""
生成模拟激光雷达 CSV 测试数据（用于在没有真实数据时验证可视化效果）
运行: python gen_test_data.py
会生成 test_lidar_single.csv（单帧）和 test_lidar_multi.csv（多帧）
"""

import numpy as np
import pandas as pd


def gen_single_frame(n_rings=32, points_per_ring=1800, noise=0.05):
    """模拟 32 线激光雷达扫描一圈的点云"""
    rows = []
    ts = 1700000000000  # 模拟 ms 时间戳

    for ring in range(n_rings):
        # 每条线的仰角（从 -15° 到 +15°）
        elevation = np.radians(-15 + ring * (30 / (n_rings - 1)))

        azimuths = np.linspace(0, 2 * np.pi, points_per_ring, endpoint=False)
        for az in azimuths:
            dist = np.random.uniform(2, 50)
            x = dist * np.cos(elevation) * np.cos(az)
            y = dist * np.cos(elevation) * np.sin(az)
            z = dist * np.sin(elevation) + np.random.uniform(-noise, noise)

            intensity = np.clip(100 - dist + np.random.normal(0, 5), 0, 255)
            rows.append({
                "timestamp": ts,
                "x": round(x, 4),
                "y": round(y, 4),
                "z": round(z, 4),
                "ring": ring,
                "distance": round(dist, 4),
                "azimuth": round(np.degrees(az), 2),
                "intensity": round(intensity, 2),
                "utc": ts // 1000,
            })

    return pd.DataFrame(rows)


def gen_multi_frame(n_frames=10):
    """模拟车辆行驶多帧点云（车辆沿 X 轴前进）"""
    frames = []
    base_ts = 1700000000000

    for i in range(n_frames):
        df = gen_single_frame(n_rings=16, points_per_ring=900)  # 轻量化方便测试
        df["timestamp"] = base_ts + i * 100  # 每帧间隔 100ms
        df["utc"] = df["timestamp"] // 1000
        frames.append(df)

    return pd.concat(frames, ignore_index=True)


if __name__ == "__main__":
    print("正在生成单帧测试数据...")
    df_single = gen_single_frame(n_rings=32, points_per_ring=1800)
    df_single.to_csv("test_lidar_single.csv", index=False)
    print(f"[✓] test_lidar_single.csv  ({len(df_single)} 个点)")

    print("正在生成多帧测试数据（10帧）...")
    df_multi = gen_multi_frame(n_frames=10)
    df_multi.to_csv("test_lidar_multi.csv", index=False)
    print(f"[✓] test_lidar_multi.csv  ({len(df_multi)} 个点，10帧)")

    print("\n验证可视化:")
    print("  python visualizer.py test_lidar_single.csv intensity")
    print("  python player.py test_lidar_multi.csv intensity 0.1")

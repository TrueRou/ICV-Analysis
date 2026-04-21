"""点云播放(3)"""
import pandas as pd
import open3d as o3d
import numpy as np
import time
import matplotlib.pyplot as plt
from datetime import datetime, timezone, timedelta

# ==========================================
#         --- 核心控制台 (配置区) ---
# ==========================================
# 1. 基础配置
CSV_FILE = '../CSV/CSV_162920_max.csv'  # 读取的CSV文件名
PLAY_SPEED = 1.0  # 播放倍速
POINT_SIZE = 1.0  # 点的大小

# 2. 空间过滤配置 (显示范围)
MIN_DISTANCE = 1.0  # 剔除距离雷达 < ...m 的点
MAX_DISTANCE = 200.0  # 剔除距离雷达 > ...m 的点

# 3. 地面过滤配置
FILTER_GROUND = True  # 是否过滤地面波
GROUND_Z_THRESHOLD = -3  # 地面波高度阈值 (米)，低于此值的点将被删去。

# 4. 降噪算法配置，不要启用！！！
# 'L0': 纯净输出，不过滤 (速度最快)
# 'L1': 统计学离群点过滤，剔除绝对离谱的“飞点/噪点” (会轻微增加 CPU 负担)
DENOISE_LEVEL = 'L0'


# ==========================================


def frame_stream_generator(csv_file, chunk_size=50000):
    """流式生成器：按帧输出 DataFrame"""
    current_frame = []
    current_frame_id = None

    for chunk in pd.read_csv(csv_file, chunksize=chunk_size):
        for f_id, group in chunk.groupby('frame_id'):
            if current_frame_id is None:
                current_frame_id = f_id

            if f_id == current_frame_id:
                current_frame.append(group)
            else:
                yield current_frame_id, pd.concat(current_frame)
                current_frame_id = f_id
                current_frame = [group]

    if current_frame:
        yield current_frame_id, pd.concat(current_frame)


def apply_filters(xyz, intensities):
    """应用用户配置的空间和降噪过滤"""
    # 1. 距离计算 (欧氏距离: sqrt(x^2 + y^2 + z^2))
    distances = np.sqrt(np.sum(xyz ** 2, axis=1))

    # 构建基础有效点掩码 (Mask)
    valid_mask = (distances >= MIN_DISTANCE) & (distances <= MAX_DISTANCE)

    # 2. 地面过滤 (剔除 Z 坐标过低的点)
    if FILTER_GROUND:
        valid_mask &= (xyz[:, 2] > GROUND_Z_THRESHOLD)

    # 应用掩码
    xyz_filtered = xyz[valid_mask]
    intensities_filtered = intensities[valid_mask]

    return xyz_filtered, intensities_filtered


def play_streaming_pointcloud():
    print(f"🔄 启动流式播放器，正在加载: {CSV_FILE} ...")

    cmap = plt.get_cmap('turbo')  # 材质强度伪彩色映射

    vis = o3d.visualization.Visualizer()
    vis.create_window(window_name=f"ICV Player | {CSV_FILE} | Speed: {PLAY_SPEED}x", width=1280, height=720)

    opt = vis.get_render_option()
    opt.background_color = np.asarray([0.05, 0.05, 0.05])
    opt.point_size = POINT_SIZE

    pcd = o3d.geometry.PointCloud()
    is_first_frame = True
    last_real_time = 0
    last_data_time = 0

    for frame_id, frame_df in frame_stream_generator(CSV_FILE):
        # 提取原始数据
        raw_xyz = frame_df[['x', 'y', 'z']].values
        raw_intensities = frame_df['intensity'].values

        # --- 阶段一：应用 NumPy 矩阵空间过滤 (距离 + 地面) ---
        xyz, intensities = apply_filters(raw_xyz, raw_intensities)

        # 赋值给 Open3D 对象
        pcd.points = o3d.utility.Vector3dVector(xyz)

        # --- 阶段二：应用 Open3D L1 降噪 (过滤离谱噪点) ---
        if DENOISE_LEVEL == 'L1' and len(pcd.points) > 0:
            # nb_neighbors: 考察周围20个点；std_ratio: 允许2.0倍标准差。
            # 这会删去那些周围孤立无援的绝对错误点 (比如雨滴反射、空气杂质)
            pcd, ind = pcd.remove_statistical_outlier(nb_neighbors=20, std_ratio=2.0)
            # 同步裁切强度数组
            intensities = intensities[ind]

        # --- 阶段三：材质强度上色 ---
        # 如果过滤后这帧全空了，直接跳过
        if len(pcd.points) == 0:
            continue

        normalized_intensities = intensities / 255.0
        colors = cmap(normalized_intensities)[:, :3]
        pcd.colors = o3d.utility.Vector3dVector(colors)

        # --- 时间同步与渲染 ---
        frame_ts = frame_df['timestamp'].iloc[0]
        beijing_time = datetime.fromtimestamp(frame_ts, tz=timezone(timedelta(hours=8))).strftime('%H:%M:%S.%f')[:-3]

        print(f"\r▶️ 帧: {frame_id} | 原始点: {len(raw_xyz)} -> 过滤后: {len(pcd.points)} | 北时: {beijing_time}",
              end="")

        if is_first_frame:
            vis.add_geometry(pcd)
            is_first_frame = False
            last_data_time = frame_ts
            last_real_time = time.time()
        else:
            vis.update_geometry(pcd)

            time_delta_data = (frame_ts - last_data_time) / PLAY_SPEED
            time_delta_real = time.time() - last_real_time

            if time_delta_real < time_delta_data:
                time.sleep(time_delta_data - time_delta_real)

            last_data_time = frame_ts
            last_real_time = time.time()

        vis.poll_events()
        vis.update_renderer()

    print("\n🏁 播放完毕。")
    vis.run()
    vis.destroy_window()


if __name__ == "__main__":
    play_streaming_pointcloud()
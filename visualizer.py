"""
激光雷达点云 3D 可视化工具
字段: timestamp, x, y, z, ring, distance, azimuth, intensity, utc
依赖: open3d, numpy, pandas
安装: pip install open3d numpy pandas
"""

import open3d as o3d
import numpy as np
import pandas as pd
import sys
import os


# ─────────────────────────────────────────────
#  配置项（按需修改）
# ─────────────────────────────────────────────
class Config:
    # 着色模式: "intensity" | "height" | "distance" | "ring"
    COLOR_MODE = "intensity"

    # 点的显示大小
    POINT_SIZE = 2.0

    # 是否过滤地面点（Z 轴低于此值的点会被移除）
    FILTER_GROUND = True
    GROUND_Z_THRESHOLD = -1.5      # 单位：米，按实际情况调整

    # 距离过滤（只保留有效范围内的点）
    MIN_DISTANCE = 0.5             # 最近有效距离（过滤激光雷达盲区）
    MAX_DISTANCE = 100.0           # 最远有效距离

    # 单帧模式：True=只显示第一帧（推荐），False=显示所有点（多帧叠加会变成球）
    SINGLE_FRAME = True

    # 大数据降采样上限（超过此点数自动随机抽样，0=不限制）
    MAX_POINTS = 500_000

    # 窗口大小
    WINDOW_WIDTH = 1280
    WINDOW_HEIGHT = 720


# ─────────────────────────────────────────────
#  1. 读取 CSV 数据
# ─────────────────────────────────────────────
def load_csv(filepath: str, cfg: "Config") -> pd.DataFrame:
    """读取 CSV 文件，自动检测多帧并提取第一帧"""
    required = {"x", "y", "z", "intensity", "distance"}
    df = pd.read_csv(filepath)
    df.columns = df.columns.str.strip().str.lower()

    missing = required - set(df.columns)
    if missing:
        raise ValueError(f"CSV 缺少必要字段: {missing}\n当前字段: {list(df.columns)}")

    print(f"[✓] 文件读取完成：{len(df)} 个点  |  字段: {list(df.columns)}")

    # ── 多帧检测 & 单帧提取 ───────────────────
    if "timestamp" in df.columns and cfg.SINGLE_FRAME:
        n_frames = df["timestamp"].nunique()
        if n_frames > 1:
            first_ts = df["timestamp"].iloc[0]
            df_frame = df[df["timestamp"] == first_ts].reset_index(drop=True)
            print(f"[!] 检测到多帧数据（共 {n_frames} 帧）")
            print(f"[✓] 已自动提取第 1 帧（timestamp={first_ts}，{len(df_frame)} 个点）")
            print(f"    → 如需回放所有帧，请改用: python player.py")
            return df_frame

    return df


# ─────────────────────────────────────────────
#  2. 数据清洗 & 过滤
# ─────────────────────────────────────────────
def filter_points(df: pd.DataFrame, cfg: Config) -> pd.DataFrame:
    before = len(df)

    # 去除 NaN
    df = df.dropna(subset=["x", "y", "z", "intensity", "distance"])

    # 距离过滤（去除盲区和超远噪点）
    df = df[(df["distance"] >= cfg.MIN_DISTANCE) &
            (df["distance"] <= cfg.MAX_DISTANCE)]

    # 地面点过滤
    if cfg.FILTER_GROUND:
        df = df[df["z"] > cfg.GROUND_Z_THRESHOLD]

    after_filter = len(df)
    print(f"[✓] 过滤完成：{before} → {after_filter} 个点  "
          f"（移除 {before - after_filter} 个噪点/地面点）")

    # 大数据降采样
    if cfg.MAX_POINTS > 0 and len(df) > cfg.MAX_POINTS:
        df = df.sample(n=cfg.MAX_POINTS, random_state=42).reset_index(drop=True)
        print(f"[✓] 降采样：{after_filter} → {cfg.MAX_POINTS} 个点（保持流畅渲染）")

    return df.reset_index(drop=True)


# ─────────────────────────────────────────────
#  3. 按模式生成颜色（RGB，值域 0~1）
# ─────────────────────────────────────────────
def colorize(df: pd.DataFrame, mode: str) -> np.ndarray:
    """将点云数据映射为 RGB 颜色数组，shape=(N,3)"""

    def normalize(arr):
        mn, mx = arr.min(), arr.max()
        if mx == mn:
            return np.zeros_like(arr, dtype=float)
        return (arr - mn) / (mx - mn)

    def apply_colormap(values, cmap_name="jet"):
        """使用 matplotlib colormap 生成颜色"""
        import matplotlib.cm as cm
        cmap = cm.get_cmap(cmap_name)
        return cmap(values)[:, :3].astype(np.float64)

    if mode == "intensity":
        norm = normalize(df["intensity"].values.astype(float))
        colors = apply_colormap(norm, "jet")
        label = "强度(intensity)"

    elif mode == "height":
        norm = normalize(df["z"].values.astype(float))
        colors = apply_colormap(norm, "RdYlGn")
        label = "高度(Z)"

    elif mode == "distance":
        norm = normalize(df["distance"].values.astype(float))
        colors = apply_colormap(norm, "plasma")
        label = "距离(distance)"

    elif mode == "ring":
        if "ring" in df.columns:
            norm = normalize(df["ring"].values.astype(float))
        else:
            norm = np.zeros(len(df))
        colors = apply_colormap(norm, "hsv")
        label = "线束(ring)"

    else:
        colors = np.ones((len(df), 3)) * 0.7   # 默认灰色
        label = "默认"

    print(f"[✓] 着色模式: {label}")
    return colors


# ─────────────────────────────────────────────
#  4. 构建 Open3D 点云对象
# ─────────────────────────────────────────────
def build_pointcloud(df: pd.DataFrame, cfg: Config) -> o3d.geometry.PointCloud:
    xyz = df[["x", "y", "z"]].values.astype(np.float64)
    colors = colorize(df, cfg.COLOR_MODE)

    pcd = o3d.geometry.PointCloud()
    pcd.points = o3d.utility.Vector3dVector(xyz)
    pcd.colors = o3d.utility.Vector3dVector(colors)
    return pcd


# ─────────────────────────────────────────────
#  5. 构建坐标轴 & 原点标记（帮助判断方向）
# ─────────────────────────────────────────────
def build_axes(size=5.0) -> o3d.geometry.TriangleMesh:
    """在原点显示 XYZ 坐标轴，红=X，绿=Y，蓝=Z"""
    axes = o3d.geometry.TriangleMesh.create_coordinate_frame(
        size=size, origin=[0, 0, 0]
    )
    return axes


# ─────────────────────────────────────────────
#  6. 主可视化入口
# ─────────────────────────────────────────────
def visualize(filepath: str, cfg: Config = None):
    if cfg is None:
        cfg = Config()

    # 加载 & 处理数据
    df = load_csv(filepath, cfg)
    df = filter_points(df, cfg)

    if len(df) == 0:
        print("[!] 过滤后没有有效点，请调整 Config 中的过滤参数")
        return

    # 构建点云
    pcd = build_pointcloud(df, cfg)
    axes = build_axes(size=3.0)

    # ── 打印统计信息 ──────────────────────────
    print("\n── 点云统计 ──────────────────────────")
    print(f"  总点数    : {len(df)}")
    print(f"  X 范围    : [{df['x'].min():.2f}, {df['x'].max():.2f}] m")
    print(f"  Y 范围    : [{df['y'].min():.2f}, {df['y'].max():.2f}] m")
    print(f"  Z 范围    : [{df['z'].min():.2f}, {df['z'].max():.2f}] m")
    print(f"  距离范围  : [{df['distance'].min():.2f}, {df['distance'].max():.2f}] m")
    print(f"  强度范围  : [{df['intensity'].min():.2f}, {df['intensity'].max():.2f}]")
    if "ring" in df.columns:
        print(f"  线束数    : {df['ring'].nunique()} 线")
    print("──────────────────────────────────────")

    # ── 可视化窗口 ────────────────────────────
    print("\n[操作说明]")
    print("  鼠标左键拖动  : 旋转视角")
    print("  鼠标右键拖动  : 平移")
    print("  滚轮          : 缩放")
    print("  按 H          : 显示所有快捷键")
    print("  按 Q / ESC    : 退出\n")

    vis = o3d.visualization.VisualizerWithKeyCallback()
    vis.create_window(
        window_name=f"激光雷达点云  |  {os.path.basename(filepath)}  |  着色: {cfg.COLOR_MODE}",
        width=cfg.WINDOW_WIDTH,
        height=cfg.WINDOW_HEIGHT,
    )

    vis.add_geometry(pcd)
    vis.add_geometry(axes)

    # 渲染选项
    opt = vis.get_render_option()
    opt.point_size = cfg.POINT_SIZE
    opt.background_color = np.array([0.05, 0.05, 0.1])   # 深色背景

    # 初始视角：斜 45° 等轴测，能看到 3D 立体结构
    ctr = vis.get_view_control()
    ctr.set_zoom(0.45)
    ctr.set_front([-0.5, -0.5, -0.7])   # 从斜前上方看
    ctr.set_up([0, 0, 1])                # Z 轴朝上

    vis.run()
    vis.destroy_window()


# ─────────────────────────────────────────────
#  命令行入口
# ─────────────────────────────────────────────
if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("用法: python visualizer.py <csv文件路径> [着色模式]")
        print("      着色模式可选: intensity | height | distance | ring")
        print("示例: python visualizer.py lidar_data.csv intensity")
        sys.exit(1)

    csv_path = sys.argv[1]
    if not os.path.exists(csv_path):
        print(f"[✗] 文件不存在: {csv_path}")
        sys.exit(1)

    cfg = Config()
    if len(sys.argv) >= 3:
        cfg.COLOR_MODE = sys.argv[2]

    visualize(csv_path, cfg)
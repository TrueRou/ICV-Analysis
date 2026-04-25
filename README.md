# ICV Analysis — 智能网联汽车多传感器数据分析平台

ICV Analysis 是一个面向智能网联汽车 (Intelligent Connected Vehicle) 的多传感器数据分析平台，支持对车载 GNSS 定位、毫米波雷达、激光雷达和多路摄像头数据进行采集、解析、存储、可视化与融合分析。

## 功能概览

- **GNSS 定位数据管理** — $GPCHC 协议解析、文件导入、分页查询、Kalman 滤波轨迹平滑
- **GNSS 实时推送** — MQTT 订阅 → Redis 缓存 → WebSocket 广播，实时车辆定位追踪
- **毫米波雷达数据管理** — ARS408 CAN 总线解析（Motorola 大端序位提取）、目标检测数据查询
- **激光雷达数据管理** — Velodyne VLP-16 PCAP 解析、帧/点云浏览
- **视频处理** — 6 路摄像头帧提取、多变体生成、PBK2 二进制协议高效传输
- **传感器融合渲染** — LiDAR 3D 投影 + mmWave 针孔模型投影 + BEV 鸟瞰图叠加
- **地图可视化** — CesiumJS 3D 地球 + 高德 2D 地图、3D 车辆模型、轨迹回放
- **权限管理** — RBAC 三级角色体系 (admin/teacher/student)
- **数据导出** — 异步 CSV 生成、多数据集支持
- **审计日志** — 操作日志 + 登录日志记录
- **容器化部署** — Docker Compose 一键编排

## 系统架构

系统采用前后端分离的 B/S 架构，由三个应用节点组成，共享 MySQL 数据库与 Redis 缓存，通过 MQTT Broker 接入车载实时数据。

![系统总体架构](screenshots/diagrams/architecture.png)

| 层级 | 技术栈 |
|------|--------|
| Java 后端 | Spring Boot 3.5 + MyBatis-Flex + Sa-Token JWT + MySQL 8 + Redis 7 |
| Python 后端 | FastAPI + OpenCV + NumPy（视频处理与传感器融合渲染） |
| 前端 | Nuxt 4 + Vue 3 + Element Plus + Tailwind CSS + DaisyUI + ECharts + CesiumJS |
| 部署 | Docker Compose（MariaDB + Redis + Java Backend + Python Backend + Frontend） |

### 技术选型

<details>
<summary>Java 后端</summary>

| 技术 | 版本 | 用途 |
|------|------|------|
| Java | 21 | 运行时 |
| Spring Boot | 3.5.5 | 应用框架 |
| MyBatis-Flex | 1.11.1 | ORM / Active Record 持久层 |
| Sa-Token | 1.45.0 | 认证鉴权（JWT + Redis） |
| MapStruct | 1.6.3 | DTO ↔ Entity 映射 |
| Argon2 | 2.12 | 密码哈希 |
| Spring Integration MQTT | — | MQTT 消息接入 |
| Spring WebSocket | — | 实时双向通信 |

</details>

<details>
<summary>Python 后端</summary>

| 技术 | 版本 | 用途 |
|------|------|------|
| Python | ≥ 3.13 | 运行时 |
| FastAPI | ≥ 0.115 | Web 框架 |
| SQLModel | ≥ 0.0.27 | ORM（共享 MySQL） |
| OpenCV | ≥ 4.13 | 图像处理与传感器融合渲染 |
| NumPy | ≥ 2.4 | 数值计算（坐标变换、矩阵运算） |

</details>

<details>
<summary>前端</summary>

| 技术 | 版本 | 用途 |
|------|------|------|
| Nuxt | 4.4.2 | SPA 框架 |
| Vue | 3.5 | 响应式 UI |
| CesiumJS | ≥ 1.140 | 三维地球可视化 |
| AMap (高德地图) | 2.0 | 二维地图 |
| ECharts | 6.0 | 数据图表 |
| Element Plus | — | UI 组件库 |
| Tailwind CSS | v4.1 | 原子化 CSS |
| DaisyUI | 5.5 | Tailwind 组件主题 |

</details>

## 系统截图

### 监控工作台

实时车辆定位追踪，支持 CesiumJS 3D 地球与高德 2D 地图双视图。

![监控工作台](screenshots/monitor-workspace.png)

### 视频回放与传感器融合

6 路摄像头同步回放，支持激光雷达和毫米波雷达融合叠加显示。

![视频回放](screenshots/video-playback.png)

![激光雷达融合叠加](screenshots/laser-overlay.png)

![毫米波雷达融合叠加](screenshots/mmwave-overlay.png)

### 数据管理

![GNSS 数据管理](screenshots/gnss-management.png)

![数据导出](screenshots/data-export.png)

### 系统管理

![管理仪表盘](screenshots/admin-dashboard.png)

![系统管理](screenshots/system-management.png)

## 快速开始

### 环境要求

- Docker & Docker Compose（推荐方式）
- 或本地开发：Java 21、Python ≥ 3.13、Node.js ≥ 20、pnpm

### Docker 一键部署

```bash
git clone https://github.com/TuRou/Group4-ICV-Analysis.git
cd Group4-ICV-Analysis
cp .env.example .env    # 按需修改配置
docker compose up -d
```

默认端口：前端 `3000`、Java 后端 `8100`、Python 后端 `8000`

### 本地开发

#### Java 后端

```bash
cd backend
cp .env.example .env    # 配置数据库连接等
./gradlew bootRun
```

#### Python 后端

```bash
cd backend-py
cp .env.example .env
uv run uvicorn icvanalysis.main:asgi_app
```

#### 前端

```bash
cd frontend
pnpm install
pnpm dev
```

前端通过 Nuxt Nitro 反向代理转发 API 请求：

| 前端路径 | 代理目标 |
|----------|----------|
| `/api/*` | Java 后端 (`localhost:8100`) |
| `/py-api/*` | Python 后端 (`localhost:8000`) |

### Docker 镜像发布

```bash
docker login
DOCKERHUB_NAMESPACE=turou IMAGE_TAG=latest ./scripts/docker-publish.sh
```

本机构建镜像：

```bash
docker compose -f docker-compose.yml -f docker-compose.build.yml build
```

## 项目结构

```
Group4-ICV-Analysis/
├── backend/          # Java 后端 (Spring Boot + Gradle)
├── backend-py/       # Python 后端 (FastAPI + uv)
├── frontend/         # 前端 (Nuxt 4 + Vue 3)
├── demos/            # 传感器融合 demo 脚本
├── scripts/          # 部署脚本
├── docker-compose.yml
└── docker-compose.build.yml
```

## 技术亮点

- **PBK2 二进制协议** — 自定义 WebSocket 协议高效传输 6 路摄像头视频帧，替代低效的 JSON 编码
- **4 状态 Kalman 滤波** — 前端实现经纬度 + 速度状态向量平滑，消除 GNSS 轨迹漂移
- **Motorola 大端序位提取** — 正确处理 ARS408 CAN 总线跨字节边界的信号值解码
- **多坐标系投影** — LiDAR ZYX 欧拉角 3D 旋转 + cv2.projectPoints、mmWave 针孔相机模型投影
- **WGS84 → GCJ02 坐标转换** — 基于 Krasovsky 椭球参数的实时坐标偏移，适配高德地图
- **MQTT 实时管线** — MQTT → Redis (1s TTL) → WebSocket 广播，低延迟 GNSS 数据推送

## 贡献指南

请参阅 [CONTRIBUTING.md](CONTRIBUTING.md) 了解代码规范、分支策略和提交约定。

## License

MIT

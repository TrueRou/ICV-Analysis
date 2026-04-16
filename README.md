# Group4 ICV Analysis

## 项目简介

ICV Analysis 是一个前后端分离项目，当前仓库包含：

- `backend/`：基于 Spring Boot 3 + MyBatis-Flex 的 Java 后端服务
- `frontend/`：基于 Nuxt 4 + Vue 3 的前端应用
- `documents/`：项目相关文档

## 技术栈

### 后端

- Spring Boot 3.5
- Java 21
- Gradle
- [MyBatis-Flex](https://mybatis-flex.com/zh/intro/getting-started.html)
- MySQL
- MapStruct
- Lombok
- Hutool JWT
- Argon2
- spring-dotenv

### 前端

- [Nuxt 4](https://nuxt.com.cn/docs/4.x/getting-started/installation)
- Vue 3
- TypeScript
- [Element Plus Nuxt](https://element-plus.org/zh-CN/component/overview)
- Tailwind CSS v4
- DaisyUI
- pnpm

## 仓库结构

```text
.
├── backend/     # Spring Boot 后端
├── frontend/    # Nuxt 前端
├── documents/   # 项目文档
└── README.md
```

## 快速开始

### 1. 克隆仓库

```bash
git clone <your-repo-url>
cd Group4-ICV-Analysis
```

### 2. 准备后端

```bash
cd backend
cp .env.example .env
```

请修改 .env 中的关键环境变量，主要是数据库连接相关的：

```env
PORT=8100
DATABASE_URL=jdbc:mysql://localhost:3306/icvanalysis?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DATABASE_USERNAME=root
DATABASE_PASSWORD=password
JWT_SECRET=your_jwt_secret_key
JWT_ACCESS_EXPIRATION_MINUTES=15
JWT_REFRESH_EXPIRATION_DAYS=30
```

### 3. 准备前端

```bash
cd frontend
pnpm install
pnpm dev
```

默认前端开发地址：

- `http://localhost:3000`

## 开发指南

### 后端开发常用命令

```bash
cd backend
./gradlew build        # 编译 + 测试 + 打包
./gradlew bootRun      # 本地启动服务
./gradlew test         # 运行全部测试
./gradlew bootJar      # 生成可执行 jar
```

运行单个测试：

```bash
cd backend
./gradlew test --tests 'com.example.YourTest'
./gradlew test --tests 'com.example.YourTest.testMethod'
```

### 前端开发常用命令

```bash
cd frontend
pnpm install   # 安装依赖
pnpm dev       # 启动开发服务
pnpm build     # 构建生产版本
pnpm preview   # 本地预览生产构建
pnpm generate  # 生成静态资源
```

## 代码架构说明

## 后端架构

后端当前采用较清晰的分层结构：

- `controller/`：处理 HTTP 请求与响应
- `service/`：承载业务逻辑
- `mapper/`：数据库访问层
- `entity/`：数据库实体对象
- `payload/`：请求/响应 DTO
- `internal/exception/`：统一业务异常与全局异常处理
- `internal/strategy/`：底层策略扩展，例如 UUID 主键生成、类型转换
- `internal/util/`：当前放置 MapStruct 映射工具

核心链路通常为：

```text
HTTP Request
  -> Controller
  -> Service
  -> Mapper
  -> Database
  -> DTO / CommonResponse
```

### 认证与用户模块

当前后端已落地的业务重点是用户认证：

- `POST /auth/register`：注册用户
- `POST /auth/token`：基于密码或 refresh token 获取令牌
- `GET /users/me`：获取当前用户信息
- `PATCH /users/me`：更新当前用户信息

实现特点：

- 密码使用 Argon2 哈希
- JWT 由 Hutool JWT 生成与校验
- access token / refresh token 通过 `aud` 字段区分
- 返回结构多数统一使用 `CommonResponse<T>`
- 业务异常统一交由 `ICVAnalysisExceptionHandler` 转为 HTTP 响应

### 数据访问约定

当前项目使用 MyBatis-Flex：

- `ICVAnalysisApplication` 中注册了自定义 UUID 主键生成器 `pkUuid`
- `User` 实体通过 `UuidTypeHandler` 处理 UUID 字段持久化
- `mapper` 层接口继承 `BaseMapper<T>`
- 实体继承 `Model<T>`，因此项目同时保留了 MyBatis-Flex Active Record 风格能力

如果扩展新的业务模块，优先沿用现有模式：

1. 新增 `entity`
2. 新增对应 `mapper`
3. 在 `service` 中封装业务逻辑
4. 在 `controller` 中暴露接口
5. 在 `payload` 中定义请求/响应对象

## 代码开发规范

以下规范基于当前仓库已有实现整理，后续开发请尽量保持一致。

### 一、后端规范

#### 1. 分层职责清晰

- `Controller` 只负责参数接收、调用服务、组织响应，不直接写复杂业务逻辑。
- `Service` 负责核心业务规则、权限判断、令牌处理、数据更新流程。
- `Mapper` 只负责数据库访问，不承载业务判断。

#### 2. 请求与响应对象分离

- 请求参数放在 `payload/` 下，例如 `UserCreateRequest`、`UserUpdateRequest`。
- 返回给前端的对象优先使用独立响应 DTO，不直接暴露数据库实体。
- 实体到响应对象的转换优先延续当前 MapStruct 方式。

#### 3. 统一响应结构

除确有必要的特殊接口外，接口返回应优先使用 `CommonResponse<T>`，保持：

- `code`
- `message`
- `data`

#### 4. 统一异常处理

- 业务异常优先抛出 `ICVAnalysisException`。
- 不要在每个 Controller 中重复 try/catch 组装错误响应。
- 公共错误出口统一放在全局异常处理器中维护。

#### 5. 参数校验前置

- DTO 层优先使用 Jakarta Validation 注解进行校验。
- 常见校验如：`@NotBlank`、`@Email`、`@Pattern`。
- 能通过声明式校验解决的问题，不要下沉到 Controller 中手写重复判断。

### 二、前端规范

#### 1. 优先沿用 Nuxt 默认能力

- 页面、布局、组件组织优先遵循 Nuxt 约定式结构。
- 新增模块前，先判断是否真的需要引入新的目录层级或额外抽象。

#### 2. UI 组件风格保持统一

当前已接入 Element Plus、Tailwind CSS、DaisyUI。新增页面或组件时：

- 优先保持一套清晰统一的视觉体系
- 避免在同一交互区域混用多套冲突的组件风格
- 样式入口优先收敛在 Nuxt 既有全局样式体系中

#### 3. 接口调用与类型定义分离

当后续开始接入真实 API 时，建议保持：

- 接口请求逻辑集中管理
- 页面组件只处理展示与交互
- 类型定义与接口调用逻辑不要散落在多个页面文件中

#### 4. 不基于猜测实现前端基础设施

当前仓库尚未形成 Pinia、请求层、鉴权中间件等完整前端基础设施。新增相关能力时：

- 先确认已有实现是否存在
- 再决定是否新增目录、插件、状态管理层
- 避免为了一个页面过早抽象出过多公共工具

### 三、通用规范

#### 1. 尽量沿用现有命名方式

- Java 类名使用 PascalCase
- 方法名、变量名使用 camelCase
- DTO 命名使用 `XXXRequest` / `XXXResponse`
- Service 实现类沿用 `impl/` + `XxxService` 风格

## Git 提交与分支规范

### 分支规范

一个功能开一个分支，分支命名建议使用以下格式：

```text
feature/功能描述
fix/修复描述
refactor/重构描述
docs/文档描述
```

功能完成后，提交到主分支前请先合并最新的主分支代码，解决可能的冲突，并确保本地构建和测试通过。

### 提交规范

提交信息应简洁明确，能够直接说明本次改动的主要目的，推荐使用以下格式：

```text
类型: 变更说明
```

常用类型：

- `feat`：新增功能
- `fix`：修复问题
- `refactor`：重构代码
- `docs`：文档更新
- `test`：测试相关
- `chore`：构建、依赖或杂项维护

示例：

```text
feat: 新增用户注册接口
fix: 修复刷新令牌校验问题
docs: 完善开发指南
refactor: 调整用户服务层结构
```

### 提交要求

- 一次提交只聚焦一类改动，避免把功能开发、重构、格式化混在同一次提交中。
- 提交前先确认代码可以正常构建，至少完成与本次改动相关的基本验证。
- 不要提交无关文件、临时文件、本地环境文件或未清理的调试代码。
- 如果同时修改前后端，提交说明中应明确影响范围。

### 合并前检查

在发起合并或提交评审前，建议至少确认以下内容：

- 后端改动已完成编译或测试验证。
- 前端改动已完成构建验证。
- 配置变更已同步更新示例配置或文档。
# 激光雷达点云解析与可视化工具

本项目提供一条完整流程：

`PCAP -> CSV -> 单帧可视化 / 多帧回放`

适用于 C32 激光雷达数据，支持批量解析、每文件限行、流式回放大 CSV。

---

## 1. 项目结构与脚本职责

| 路径 | 用途 |
|---|---|
| `lidar-parser/parse_lidar_folder.py` | 批量解析 `lidar/*.pcap`，输出到 `lidar/output/*.csv`，支持每文件最大行数限制 |
| `lidar-parser/parse_c32.py` | 单个 PCAP 解析脚本（历史入口，适合快速实验） |
| `lidar-parser/extract_head.py` | 提取 CSV 前 N 行（例如前 10 万行） |
| `visualizer.py` | 单帧 3D 交互可视化 |
| `player.py` | 多帧流式回放（分块读取 + 后台预加载，适合大文件） |
| `test/gen_test_data.py` | 生成测试 CSV（单帧 / 多帧） |

---

## 2. 安装依赖

```bash
pip install open3d numpy pandas matplotlib dpkt
```

如果你只做可视化，不解析 PCAP，也建议保留 `dpkt`，便于后续一键跑通全流程。

---

## 3. CSV 字段要求

字段名不区分大小写，最少需要：

| 字段 | 是否必须 | 说明 |
|---|---|---|
| `x` | 必须 | 空间坐标（米） |
| `y` | 必须 | 空间坐标（米） |
| `z` | 必须 | 空间坐标（米） |
| `distance` | 必须 | 目标距离（米） |
| `intensity` | 推荐 | 反射强度 |
| `ring` | 推荐 | 线束编号，影响分帧估算 |
| `azimuth` | 推荐 | 方位角，优先用于高质量分帧 |
| `timestamp` | 可选 | 仅用于显示，不作为流式播放器主分帧依据 |
| `utc` | 可选 | UTC 时间文本 |

---

## 4. 快速开始

### 4.1 批量解析 `lidar` 目录下 PCAP

```bash
python lidar-parser/parse_lidar_folder.py
```

默认行为：
- 输入目录：`lidar/`
- 输出目录：`lidar/output/`
- 每个 CSV 最多 `100000` 行，达到后立即切换下一个 PCAP

可选参数：

```bash
python lidar-parser/parse_lidar_folder.py --input-dir lidar --output-dir lidar/output --max-rows 100000
```

### 4.2 提取某个 CSV 的前十万行


### 4.3 单帧可视化

```bash
python visualizer.py lidar/output/lidar_162920.csv intensity
```

### 4.4 多帧回放（流式，适合大文件）

```bash
python player.py lidar/output/lidar_162920.csv intensity 0.1
```

---

## 5. `player.py` 流式回放说明

`player.py` 已升级为流式加载模式：
- 分块读取 CSV（`CHUNK_SIZE`）
- 后台线程切帧并写入缓冲队列（`FRAME_BUFFER`）
- 主线程只负责渲染，首帧到达即可开播

核心配置在 `player.py` 的 `PlayerConfig`：

| 参数 | 作用 | 建议 |
|---|---|---|
| `CHUNK_SIZE` | 每次读取行数 | 内存 8G: `500000`；16G+: `1000000` |
| `FRAME_BUFFER` | 预加载帧数 | `3~8` 常见 |
| `FRAME_INTERVAL` | 帧间隔（秒） | `0.03~0.15` |
| `MIN_DISTANCE` / `MAX_DISTANCE` | 距离过滤 | 先放宽到 `0.1~120.0` 观察 |
| `GROUND_Z_THRESHOLD` | 地面过滤阈值 | 先放宽到 `-3.0` 或暂时关闭地面过滤 |
| `POINTS_PER_FRAME` | azimuth 失败时兜底分帧点数 | C32 常见 `57600` |

---

## 6. 可视化配置（`visualizer.py`）

在 `Config` 中常调参数：

```python
COLOR_MODE = "intensity"      # intensity | height | distance | ring
POINT_SIZE = 2.0
FILTER_GROUND = True
GROUND_Z_THRESHOLD = -1.5
MIN_DISTANCE = 0.5
MAX_DISTANCE = 100.0
SINGLE_FRAME = True
MAX_POINTS = 500_000
```

着色模式含义：
- `intensity`: 看反射强弱
- `height`: 看高度结构
- `distance`: 看远近层次
- `ring`: 看线束分布

---

## 7. 每帧点数太少的排查（重点）

如果你看到“每帧平均点数很少”，优先按下面顺序排查：

1. **先看过滤是否过严**
   - 临时放宽：`MIN_DISTANCE=0.1`、`MAX_DISTANCE=120.0`
   - 临时关闭地面过滤：`FILTER_GROUND=False`
2. **确认分帧依据不是 `timestamp`**
   - 流式播放器优先按 `azimuth` 跳变分帧（更可靠）
   - `timestamp` 很接近（如 `1768208361.961406` 与 `1768208361.962048`）不代表必须是两帧
3. **检查 `azimuth` 是否连续有效**
   - 若 `azimuth` 缺失或异常，会退化到 `POINTS_PER_FRAME` 固定切帧
4. **根据雷达型号校准 `POINTS_PER_FRAME`**
   - C32 常见值可先用 `57600`，再按实测微调
5. **检查源数据是否被截断**
   - 若上游 CSV 已限行（例如 10 万行），回放总帧数会明显减少

提示：你看到某个 `timestamp` 下约 320 点，通常对应“同时间戳采样片段”，而非完整一圈点云。完整帧应优先以 `azimuth` 或设备一圈采样逻辑定义。

---

## 8. 测试数据与验证

```bash
python test/gen_test_data.py
python player.py test_lidar_multi.csv intensity 0.1
```

---

## 9. 常见问题

**Q1: `open3d` 安装失败？**

```bash
pip install open3d -i https://pypi.tuna.tsinghua.edu.cn/simple
```

**Q2: 窗口黑屏或一闪而过？**
- 检查显卡驱动和 OpenGL 支持
- 先用测试数据排除数据问题

**Q3: 点云位置异常（离原点很远）？**
- 检查坐标单位是否米
- 调整 `MIN_DISTANCE` / `MAX_DISTANCE`

**Q4: 想只看前 10 万行做快速调试？**
- 使用 `lidar-parser/extract_head.py`，避免直接加载超大文件

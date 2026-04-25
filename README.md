# Group4 ICV Analysis

## 项目简介

ICV Analysis 是一个前后端分离项目，当前仓库包含：

- `backend/`：基于 Spring Boot 3 + MyBatis-Flex 的 Java 后端服务
- `backend-py/`: 基于 FastAPI 的 Python 后端服务，主要负责视频分析相关功能
- `frontend/`：基于 Nuxt 4 + Vue 3 的前端应用
- `demos/`：激光雷达组和毫米波雷达组视频融合 demo 代码
- `documents/`：项目相关文档

## 技术栈

### Java 后端

- Spring Boot 3.5
- Java 21
- Gradle
- [MyBatis-Flex](https://mybatis-flex.com/zh/intro/getting-started.html)
- MariaDB
- MapStruct
- Lombok
- Hutool JWT
- Argon2
- spring-dotenv

### Python 后端

- FastAPI
- SQLAlchemy
- OpenCV
- NumPy

### 前端

- [Nuxt 4](https://nuxt.com.cn/docs/4.x/getting-started/installation)
- Vue 3
- TypeScript
- [Element Plus Nuxt](https://element-plus.org/zh-CN/component/overview)
- Tailwind CSS v4
- DaisyUI
- pnpm

## 快速开始

### 1. 克隆仓库

```bash
git clone <your-repo-url>
cd Group4-ICV-Analysis
```

### 2. 准备 Java 后端

```bash
cd backend
cp .env.example .env
```

请修改 .env 中的关键环境变量，主要是数据库连接相关的：

```env
PORT=8100
DATABASE_URL=jdbc:mariadb://localhost:3306/icvanalysis?useSSL=false&serverTimezone=UTC
DATABASE_USERNAME=root
DATABASE_PASSWORD=nekomeow

REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=
REDIS_DATABASE=0
```

### 2. 准备 Python 后端

```bash
cd backend-py
cp .env.example .env
```

请修改 .env 中的关键环境变量，主要是数据库连接相关的：

```env
# Environment Variables
UVICORN_HOST=127.0.0.1
UVICORN_PORT=8000
ICV_DEBUG=true
ICV_LOG_LEVEL=INFO
ICV_STORAGE_PATH=./.data

# Database
ICV_DATABASE_URL=mysql+aiomysql://root:password@localhost:3306/icvanalysis

# Video Processing Defaults
ICV_VIDEO_QUALITY=70
ICV_VIDEO_FRAME_INTERVAL=1
```

### 4. 准备前端

如果你没有安装 pnpm，可以通过以下命令安装: `npm install -g pnpm`

```bash
cd frontend
pnpm install
pnpm dev
```

默认前端开发地址：

- `http://localhost:3000`

### Docker 部署

默认的 `docker-compose.yml` 使用 Docker Hub 上已发布的业务镜像，不需要在部署机保留源码构建上下文。

```bash
cp .env.example .env
docker compose up -d
```

发布三张业务镜像到 Docker Hub：

```bash
docker login
DOCKERHUB_NAMESPACE=turou IMAGE_TAG=latest ./scripts/docker-publish.sh
```

如果需要在本机用 Compose 构建镜像：

```bash
docker compose -f docker-compose.yml -f docker-compose.build.yml build
```

## 开发指南

### 后端开发常用命令

Java 后端使用 Gradle 进行构建和管理，以下是一些常用命令，建议使用 IDEA 进行开发：

```bash
cd backend
./gradlew build        # 编译 + 测试 + 打包
./gradlew bootRun      # 本地启动服务
./gradlew test         # 运行全部测试
./gradlew bootJar      # 生成可执行 jar
```

Python 后端使用 uv 进行开发，以下是一些常用命令，建议使用 VSCode 进行开发：

```bash
cd backend-py
uv run uvicorn icvanalysis.main:asgi_app
```

### 前端开发常用命令

```bash
cd frontend
pnpm install   # 安装依赖
pnpm dev       # 启动开发服务
pnpm build     # 构建生产版本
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

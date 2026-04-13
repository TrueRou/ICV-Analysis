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

每个同学使用自己的个人分支进行开发，应该至少拥有一个自己的主分支，还可以开设自己的功能分枝。

分支命名应简洁明了，能够直接反映本次开发的主要内容或目的，如果部分功能开发完毕，需要与其他人联调，请从自己的 `xxx/master` 向项目主分支 `main` 发起合并请求，并简要描述本次合并的主要内容。

推荐命名方式：

```text
`<name>/<description>`
```

示例：

- `cbh/master`
- `cbh/feature-auth`
- `cbh/feature-lazer-radar`

开发过程中的几种规范的操作：

- 在 `cbh/master` 上一直开发，保持与 `main` 的同步，完成部分功能后直接向 `master` 发起合并请求（Pull Requests）。
- 在 `cbh/feature-auth` 上开发认证相关功能，完成后向 `cbh/master` 直接合并，不用发PR。在当前阶段完成后再由 `cbh/master` 向 `master` 发起合并请求。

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
# 贡献指南

## 开发环境

| 工具 | 版本要求 |
|------|----------|
| Java | 21 |
| Python | ≥ 3.13 |
| Node.js | ≥ 20 |
| pnpm | ≥ 9 |
| IDE | Java 后端推荐 IntelliJ IDEA，前端和 Python 推荐 VS Code |

## 代码规范

### 后端规范

#### 分层职责

- `Controller` 只负责参数接收、调用服务、组织响应，不直接写复杂业务逻辑。
- `Service` 负责核心业务规则、权限判断、令牌处理、数据更新流程。
- `Mapper` 只负责数据库访问，不承载业务判断。

#### 请求与响应对象分离

- 请求参数放在 `payload/` 下，例如 `UserCreateRequest`、`UserUpdateRequest`。
- 返回给前端的对象使用独立响应 DTO，不直接暴露数据库实体。
- 实体到响应对象的转换使用 MapStruct。

#### 统一响应结构

接口返回使用 `CommonResponse<T>`，包含 `code`、`message`、`data` 三个字段。

#### 统一异常处理

- 业务异常抛出 `ICVAnalysisException`。
- 不要在 Controller 中 try/catch 组装错误响应，统一由全局异常处理器处理。

#### 参数校验

- DTO 层使用 Jakarta Validation 注解进行校验（`@NotBlank`、`@Email`、`@Pattern` 等）。
- 能通过声明式校验解决的问题，不要在 Controller 中手写判断。

### 前端规范

#### 项目结构

遵循 Nuxt 约定式结构，新增模块前先判断是否需要引入新的目录层级。

#### UI 组件风格

当前使用 Element Plus + Tailwind CSS + DaisyUI：

- 保持统一的视觉体系
- 避免在同一交互区域混用冲突的组件风格
- 样式入口收敛在 Nuxt 全局样式体系中

#### 接口调用

- 接口请求逻辑集中在 `composables/` 中管理（如 `useICVApi`）
- 页面组件只处理展示与交互
- 类型定义与接口调用逻辑不要散落在页面文件中

### 命名规范

| 场景 | 规范 | 示例 |
|------|------|------|
| Java 类名 | PascalCase | `UserService` |
| Java 方法/变量 | camelCase | `getUserById` |
| DTO 命名 | `XXXRequest` / `XXXResponse` | `UserCreateRequest` |
| Service 实现类 | `impl/` + `XxxService` | `impl/UserService` |
| Vue 组件 | PascalCase | `MonitorWorkspace.vue` |
| Composable | `useXxx` | `useAuth.ts` |

## Git 规范

### 分支策略

一个功能开一个分支，命名格式：

```
feature/功能描述
fix/修复描述
refactor/重构描述
docs/文档描述
```

功能完成后，合并前先拉取最新主分支代码，解决冲突，确保构建和测试通过。

### 提交规范

使用 Conventional Commits 格式：

```
类型: 变更说明
```

常用类型：

| 类型 | 说明 |
|------|------|
| `feat` | 新增功能 |
| `fix` | 修复问题 |
| `refactor` | 重构代码 |
| `docs` | 文档更新 |
| `test` | 测试相关 |
| `chore` | 构建、依赖或杂项维护 |

示例：

```
feat: 新增用户注册接口
fix: 修复刷新令牌校验问题
docs: 完善开发指南
refactor: 调整用户服务层结构
```

### 提交要求

- 一次提交只聚焦一类改动，不要混合功能开发、重构和格式化。
- 提交前确认代码可以正常构建。
- 不要提交无关文件、临时文件、本地环境文件或调试代码。
- 同时修改前后端时，提交说明中应明确影响范围。

### 合并前检查

- 后端改动已完成编译或测试验证
- 前端改动已完成构建验证
- 配置变更已同步更新示例配置或文档

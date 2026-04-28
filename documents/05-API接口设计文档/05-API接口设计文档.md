# API 接口设计文档

> 项目名称：ICV Analysis 智能网联汽车数据分析平台
>
> 版本：v2.0 | 更新日期：2026-04-24

---

## 1. 接口规范

### 1.1 统一响应格式

所有 Java 后端接口（端口 8100）和 Python 后端接口（端口 8000）均采用统一的 JSON 响应结构：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

分页响应结构（`PageResponse<T>`）：

```json
{
  "page": 1,
  "size": 20,
  "total": 100,
  "items": []
}
```

### 1.2 认证方式

- 认证框架：Sa-Token
- 令牌类型：Bearer Token
- 传输方式：HTTP Header `Authorization: Bearer <token>`
- 令牌机制：通过 `/auth/token` 接口获取 `access_token` 和 `refresh_token`，access_token 过期后使用 refresh_token 刷新
- 权限控制：基于 RBAC 模型，使用 `@SaCheckPermission` 注解进行接口级权限校验

### 1.3 错误码定义

| 错误码 | 含义       | 说明                    |
|--------|------------|-------------------------|
| 200    | 成功       | 请求处理成功            |
| 400    | 请求错误   | 参数校验失败、格式错误等 |
| 401    | 未认证     | 未提供令牌或令牌已过期  |
| 403    | 无权限     | 当前用户无权执行该操作  |
| 404    | 未找到     | 请求的资源不存在        |
| 500    | 服务器错误 | 服务端内部异常          |

---

## 2. Java 后端接口（端口 8100）

### 2.1 认证接口

| 方法 | 路径             | 说明         | 权限要求 |
|------|------------------|--------------|----------|
| POST | `/auth/token`    | 获取访问令牌 | 无       |
| POST | `/auth/register` | 用户注册     | 无       |

**POST /auth/token — 获取访问令牌**

请求格式：`application/x-www-form-urlencoded`

密码模式请求参数：

| 参数       | 类型   | 必填 | 说明              |
|------------|--------|------|-------------------|
| grant_type | string | 是   | 固定值 `password` |
| username   | string | 是   | 用户名            |
| password   | string | 是   | 密码              |

刷新令牌模式请求参数：

| 参数          | 类型   | 必填 | 说明                   |
|---------------|--------|------|------------------------|
| grant_type    | string | 是   | 固定值 `refresh_token` |
| refresh_token | string | 是   | 刷新令牌               |

响应示例：

```json
{
  "access_token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9...",
  "refresh_token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_in": 86400
}
```

> 注意：`/auth/token` 接口直接返回令牌对象，不包裹在 `CommonResponse` 中。

**POST /auth/register — 用户注册**

请求示例：

```json
{
  "username": "zhangsan",
  "password": "P@ssw0rd123",
  "email": "zhangsan@example.com"
}
```

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "username": "zhangsan",
    "email": "zhangsan@example.com"
  }
}
```

### 2.2 用户接口

| 方法  | 路径               | 说明                   | 权限要求                      |
|-------|--------------------|------------------------|-------------------------------|
| GET   | `/users/me`        | 获取当前用户信息       | 登录                          |
| PATCH | `/users/me`        | 更新当前用户信息       | 登录                          |
| GET   | `/users/me/access` | 获取当前用户角色与权限 | `user:access` 或 `admin` 角色 |

**GET /users/me — 获取当前用户信息**

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "username": "zhangsan",
    "email": "zhangsan@example.com"
  }
}
```

**GET /users/me/access — 获取当前用户角色与权限**

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "userId": 1,
    "username": "zhangsan",
    "roles": [
      { "id": 1, "code": "admin", "name": "管理员", "description": "系统管理员" }
    ],
    "permissions": ["user:manage", "role:manage", "gnss:import", "gnss:delete"]
  }
}
```

### 2.3 GNSS 数据接口

| 方法   | 路径                    | 说明                         | 权限要求      |
|--------|-------------------------|------------------------------|---------------|
| POST   | `/gnss/upload`          | 上传并解析 GNSS 数据文件     | `gnss:import` |
| GET    | `/gnss/data`            | 获取所有 GNSS 数据           | 登录          |
| GET    | `/gnss/data/paged`      | 分页查询 GNSS 数据           | 登录          |
| GET    | `/gnss/data/range`      | 按时间范围查询 GNSS 数据     | 登录          |
| GET    | `/gnss/data/count`      | 获取 GNSS 数据总数           | 登录          |
| GET    | `/gnss/data/{id}`       | 根据 ID 获取 GNSS 数据       | 登录          |
| GET    | `/gnss/data/timestamps` | 获取按分钟降采样的时间戳列表 | 登录          |
| DELETE | `/gnss/data`            | 删除所有 GNSS 数据           | `gnss:delete` |

**POST /gnss/upload — 上传并解析 GNSS 数据文件**

请求格式：`multipart/form-data`

| 参数 | 类型 | 必填 | 说明          |
|------|------|------|---------------|
| file | File | 是   | GNSS 数据文件 |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "filename": "gnss_data_20260415.txt",
    "totalLines": 5000,
    "successCount": 4980,
    "failedCount": 10,
    "duplicateCount": 10,
    "savedCount": 4980,
    "errors": [
      {
        "lineNumber": 42,
        "lineContent": "$GPFPD,...",
        "errorMessage": "校验和不匹配"
      }
    ]
  }
}
```

**GET /gnss/data/paged — 分页查询 GNSS 数据**

| 参数      | 类型   | 必填 | 默认值 | 说明                |
|-----------|--------|------|--------|---------------------|
| page      | int    | 否   | 1      | 页码（从 1 开始）     |
| size      | int    | 否   | 20     | 每页条数（最大 1000） |
| startTime | string | 否   | -      | 开始时间（ISO 8601）  |
| endTime   | string | 否   | -      | 结束时间（ISO 8601）  |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "page": 1,
    "size": 20,
    "total": 4980,
    "items": [
      {
        "id": 1,
        "timestamp": "2026-04-15T10:30:00",
        "header": "$GPFPD",
        "gpsWeek": 2312,
        "gpsTime": 123456.789,
        "heading": 45.2,
        "pitch": 1.3,
        "roll": -0.5,
        "latitude": 31.2304,
        "longitude": 121.4737,
        "altitude": 4.5,
        "ve": 10.2,
        "vn": 5.3,
        "vu": 0.1,
        "v": 11.5,
        "status": 4
      }
    ]
  }
}
```

### 2.4 激光雷达接口

| 方法 | 路径                          | 说明                   | 权限要求       |
|------|-------------------------------|------------------------|----------------|
| POST | `/lidar/laser/import`         | 导入激光雷达 PCAP 文件 | `laser:import` |
| GET  | `/lidar/laser/scans`          | 分页查询扫描记录       | 登录           |
| GET  | `/lidar/laser/scans/{scanId}` | 查询单条扫描记录       | 登录           |
| GET  | `/lidar/laser/frames`         | 分页查询帧数据         | 登录           |
| GET  | `/lidar/laser/points`         | 分页查询点云数据       | 登录           |

**POST /lidar/laser/import — 导入激光雷达 PCAP 文件**

请求格式：`multipart/form-data`

| 参数            | 类型 | 必填 | 默认值 | 说明             |
|-----------------|------|------|--------|------------------|
| pcapFile        | File | 是   | -      | PCAP 抓包文件    |
| downsampleRatio | int  | 否   | 1      | 下采样比例（>= 1） |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "scanId": 1,
    "captureFile": "lidar_20260415.pcap",
    "importedFrames": 360,
    "importedPoints": 1080000,
    "downsampleRatio": 1
  }
}
```

**GET /lidar/laser/scans — 分页查询扫描记录**

| 参数        | 类型   | 必填 | 默认值 | 说明                |
|-------------|--------|------|--------|---------------------|
| captureFile | string | 否   | -      | 抓包文件名过滤      |
| startTime   | double | 否   | -      | 开始时间            |
| endTime     | double | 否   | -      | 结束时间            |
| page        | int    | 否   | 1      | 页码                |
| size        | int    | 否   | 20     | 每页条数（最大 1000） |

**GET /lidar/laser/frames — 分页查询帧数据**

| 参数            | 类型 | 必填 | 默认值 | 说明                |
|-----------------|------|------|--------|---------------------|
| scanId          | int  | 是   | -      | 扫描记录 ID         |
| frameIndexStart | int  | 否   | -      | 起始帧序号          |
| frameIndexEnd   | int  | 否   | -      | 结束帧序号          |
| page            | int  | 否   | 1      | 页码                |
| size            | int  | 否   | 20     | 每页条数（最大 1000） |

**GET /lidar/laser/points — 分页查询点云数据**

| 参数      | 类型   | 必填 | 默认值 | 说明                |
|-----------|--------|------|--------|---------------------|
| scanId    | int    | 否   | -      | 扫描记录 ID         |
| frameId   | int    | 否   | -      | 帧 ID               |
| startTime | double | 否   | -      | 开始时间            |
| endTime   | double | 否   | -      | 结束时间            |
| page      | int    | 否   | 1      | 页码                |
| size      | int    | 否   | 100    | 每页条数（最大 5000） |

响应示例（点云数据）：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "page": 1,
    "size": 100,
    "total": 3000,
    "items": [
      {
        "id": 1,
        "scanId": 1,
        "frameId": 1,
        "timestamp": 1713168600.123,
        "x": 5.23,
        "y": -1.45,
        "z": 0.82,
        "intensity": 45
      }
    ]
  }
}
```

### 2.5 毫米波雷达接口

| 方法 | 路径               | 说明                     | 权限要求        |
|------|--------------------|--------------------------|-----------------|
| POST | `/lidar/mw/import` | 导入毫米波雷达数据文件   | `mmwave:import` |
| GET  | `/lidar/mw/scans`  | 分页查询扫描记录         | 登录            |
| GET  | `/lidar/mw/frames` | 分页查询帧（目标对象）数据 | 登录            |

**POST /lidar/mw/import — 导入毫米波雷达数据文件**

请求格式：`multipart/form-data`

| 参数          | 类型 | 必填 | 默认值 | 说明                    |
|---------------|------|------|--------|-------------------------|
| file          | File | 是   | -      | .bin/.log/.txt 数据文件 |
| sensorId      | int  | 否   | 0      | 传感器 ID               |
| samplingRatio | int  | 否   | 1      | 采样比例                |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "scanId": 1,
    "fileName": "radar_20260415.bin",
    "sensorId": 0,
    "totalFrames": 1200,
    "objectsStored": 8500,
    "status": "COMPLETED",
    "totalObjectsInFile": 8500,
    "samplingRatio": 1,
    "recommendedSamplingRatio": 1
  }
}
```

**GET /lidar/mw/scans — 分页查询扫描记录**

| 参数      | 类型     | 必填 | 默认值 | 说明               |
|-----------|----------|------|--------|--------------------|
| fileName  | string   | 否   | -      | 文件名过滤         |
| startTime | datetime | 否   | -      | 开始时间（ISO 8601） |
| endTime   | datetime | 否   | -      | 结束时间（ISO 8601） |
| page      | int      | 否   | 1      | 页码               |
| size      | int      | 否   | 20     | 每页条数           |

**GET /lidar/mw/frames — 分页查询帧数据**

| 参数             | 类型 | 必填 | 默认值 | 说明           |
|------------------|------|------|--------|----------------|
| scanId           | int  | 是   | -      | 扫描记录 ID    |
| measCounterStart | int  | 否   | -      | 起始测量计数器 |
| measCounterEnd   | int  | 否   | -      | 结束测量计数器 |
| page             | int  | 否   | 1      | 页码           |
| size             | int  | 否   | 20     | 每页条数       |

响应示例（帧数据）：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "page": 1,
    "size": 20,
    "total": 8500,
    "items": [
      {
        "id": 1,
        "scanId": 1,
        "timestamp": "2026-04-15T10:30:00",
        "measCounter": 100,
        "nofObjects": 5,
        "objectId": 0,
        "distLong": 25.5,
        "distLat": -1.2,
        "vrelLong": -5.3,
        "vrelLat": 0.1,
        "rcs": 12.5,
        "dynProp": 1,
        "probOfExist": 7,
        "objectClass": 1
      }
    ]
  }
}
```

### 2.6 导出任务接口

| 方法 | 路径                               | 说明                 | 权限要求        |
|------|------------------------------------|----------------------|-----------------|
| POST | `/exports/tasks`                   | 创建数据导出任务     | `export:create` |
| GET  | `/exports/tasks`                   | 分页查询导出任务列表 | 登录            |
| GET  | `/exports/tasks/{taskId}`          | 查询导出任务详情     | 登录            |
| GET  | `/exports/tasks/{taskId}/download` | 下载导出文件         | 登录            |

**POST /exports/tasks — 创建数据导出任务**

请求示例：

```json
{
  "taskName": "GNSS数据导出_20260415",
  "dataType": "gnss",
  "dataset": "gnss.data",
  "mode": "detail",
  "fields": ["timestamp", "latitude", "longitude", "altitude", "heading", "v"],
  "startTime": "2026-04-15T10:00:00",
  "endTime": "2026-04-15T12:00:00",
  "filters": {
    "status": 4
  }
}
```

请求参数说明：

| 参数      | 类型     | 必填 | 说明                                                                                      |
|-----------|----------|------|-------------------------------------------------------------------------------------------|
| taskName  | string   | 是   | 任务名称                                                                                  |
| dataType  | string   | 是   | 数据类型：`gnss`、`lidar`、`mmwave`                                                          |
| dataset   | string   | 否   | 数据集：`gnss.data`、`lidar.scan`、`lidar.frame`、`lidar.point`、`mmwave.scan`、`mmwave.object` |
| mode      | string   | 否   | 导出模式：`summary`（摘要）、`detail`（详细）                                                   |
| fields    | string[] | 是   | 导出字段列表                                                                              |
| startTime | string   | 否   | 开始时间（ISO 8601）                                                                        |
| endTime   | string   | 否   | 结束时间（ISO 8601）                                                                        |
| filters   | object   | 否   | 过滤条件                                                                                  |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "userId": 1,
    "taskName": "GNSS数据导出_20260415",
    "dataType": "gnss",
    "dataset": "gnss.data",
    "mode": "detail",
    "status": "PENDING",
    "fields": ["timestamp", "latitude", "longitude", "altitude", "heading", "v"],
    "startTime": "2026-04-15T10:00:00",
    "endTime": "2026-04-15T12:00:00",
    "createdAt": "2026-04-15T14:30:00",
    "updatedAt": "2026-04-15T14:30:00"
  }
}
```

**GET /exports/tasks — 分页查询导出任务列表**

| 参数     | 类型   | 必填 | 默认值 | 说明                                              |
|----------|--------|------|--------|---------------------------------------------------|
| page     | int    | 否   | 1      | 页码                                              |
| size     | int    | 否   | 20     | 每页条数                                          |
| status   | string | 否   | -      | 任务状态：`PENDING`、`RUNNING`、`COMPLETED`、`FAILED` |
| taskName | string | 否   | -      | 任务名称过滤                                      |

**GET /exports/tasks/{taskId} — 查询导出任务详情**

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "userId": 1,
    "taskName": "GNSS数据导出_20260415",
    "dataType": "gnss",
    "status": "COMPLETED",
    "fields": ["timestamp", "latitude", "longitude", "altitude", "heading", "v"],
    "fileName": "gnss_export_1713168600.csv",
    "downloadUrl": "/exports/tasks/1/download",
    "createdAt": "2026-04-15T14:30:00",
    "updatedAt": "2026-04-15T14:30:45",
    "finishedAt": "2026-04-15T14:30:45"
  }
}
```

**GET /exports/tasks/{taskId}/download — 下载导出文件**

返回 CSV 文件流，Content-Type 为 `text/csv`。

### 2.7 管理员接口

#### 2.7.1 用户管理

| 方法   | 路径                      | 说明               | 权限要求      |
|--------|---------------------------|--------------------|---------------|
| GET    | `/admin/users`            | 分页查询用户列表   | `user:manage` |
| GET    | `/admin/users/{id}`       | 获取指定用户信息   | `user:manage` |
| PUT    | `/admin/users/{id}`       | 更新用户信息       | `user:manage` |
| DELETE | `/admin/users/{id}`       | 删除用户           | `user:manage` |
| GET    | `/admin/users/{id}/roles` | 获取用户的角色列表 | `user:manage` |
| PUT    | `/admin/users/{id}/roles` | 为用户分配角色     | `user:manage` |

**GET /admin/users — 分页查询用户列表**

| 参数     | 类型   | 必填 | 默认值 | 说明           |
|----------|--------|------|--------|----------------|
| page     | int    | 否   | 1      | 页码           |
| pageSize | int    | 否   | 20     | 每页条数       |
| username | string | 否   | -      | 用户名模糊搜索 |

**PUT /admin/users/{id} — 更新用户信息**

请求示例：

```json
{
  "email": "newemail@example.com",
  "password": "NewP@ssw0rd"
}
```

**PUT /admin/users/{id}/roles — 为用户分配角色**

请求示例：

```json
{
  "roleIds": [1, 2, 3]
}
```

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "roles": [
      { "id": 1, "code": "admin", "name": "管理员", "description": "系统管理员" },
      { "id": 2, "code": "operator", "name": "操作员", "description": "数据操作员" }
    ]
  }
}
```

#### 2.7.2 角色管理

| 方法   | 路径                            | 说明               | 权限要求      |
|--------|---------------------------------|--------------------|---------------|
| GET    | `/admin/roles`                  | 获取所有角色列表   | `role:manage` |
| GET    | `/admin/roles/{id}`             | 获取指定角色信息   | `role:manage` |
| POST   | `/admin/roles`                  | 创建新角色         | `role:manage` |
| PUT    | `/admin/roles/{id}`             | 更新角色信息       | `role:manage` |
| DELETE | `/admin/roles/{id}`             | 删除角色           | `role:manage` |
| GET    | `/admin/roles/{id}/permissions` | 获取角色的权限列表 | `role:manage` |
| PUT    | `/admin/roles/{id}/permissions` | 为角色分配权限     | `role:manage` |

**POST /admin/roles — 创建新角色**

请求示例：

```json
{
  "code": "data_analyst",
  "name": "数据分析师",
  "description": "负责数据分析和可视化"
}
```

**PUT /admin/roles/{id}/permissions — 为角色分配权限**

请求示例：

```json
{
  "permissionIds": [1, 2, 3, 4]
}
```

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": [
    { "id": 1, "code": "gnss:import", "name": "导入GNSS数据", "description": null },
    { "id": 2, "code": "laser:import", "name": "导入激光雷达数据", "description": null }
  ]
}
```

#### 2.7.3 权限管理

| 方法   | 路径                      | 说明             | 权限要求      |
|--------|---------------------------|------------------|---------------|
| GET    | `/admin/permissions`      | 获取所有权限列表 | `role:manage` |
| GET    | `/admin/permissions/{id}` | 获取指定权限信息 | `role:manage` |
| POST   | `/admin/permissions`      | 创建新权限       | `role:manage` |
| PUT    | `/admin/permissions/{id}` | 更新权限信息     | `role:manage` |
| DELETE | `/admin/permissions/{id}` | 删除权限         | `role:manage` |

**POST /admin/permissions — 创建新权限**

请求示例：

```json
{
  "code": "video:process",
  "name": "处理视频文件",
  "description": "允许上传和处理视频文件"
}
```

### 2.8 审计接口

| 方法 | 路径                | 说明                 | 权限要求      |
|------|---------------------|----------------------|---------------|
| GET  | `/admin/audit-logs` | 获取操作审计日志列表 | `role:manage` |
| GET  | `/admin/login-logs` | 获取登录日志列表     | `role:manage` |

**GET /admin/audit-logs — 获取操作审计日志列表**

| 参数     | 类型   | 必填 | 默认值 | 说明         |
|----------|--------|------|--------|--------------|
| page     | int    | 否   | 1      | 页码         |
| pageSize | int    | 否   | 20     | 每页条数     |
| action   | string | 否   | -      | 操作类型过滤 |
| userId   | int    | 否   | -      | 用户 ID 过滤 |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "page": 1,
    "size": 20,
    "total": 150,
    "items": [
      {
        "id": 1,
        "userId": 1,
        "username": "admin",
        "action": "CREATE",
        "targetType": "ROLE",
        "targetId": 5,
        "targetDesc": "data_analyst:数据分析师",
        "details": null,
        "ipAddress": "192.168.1.100",
        "createdAt": "2026-04-15T14:30:00"
      }
    ]
  }
}
```

**GET /admin/login-logs — 获取登录日志列表**

| 参数     | 类型   | 必填 | 默认值 | 说明         |
|----------|--------|------|--------|--------------|
| page     | int    | 否   | 1      | 页码         |
| pageSize | int    | 否   | 20     | 每页条数     |
| username | string | 否   | -      | 用户名过滤   |
| status   | string | 否   | -      | 登录状态过滤 |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "page": 1,
    "size": 20,
    "total": 500,
    "items": [
      {
        "id": 1,
        "userId": 1,
        "username": "admin",
        "loginStatus": "SUCCESS",
        "failureReason": null,
        "ipAddress": "192.168.1.100",
        "createdAt": "2026-04-15T14:30:00"
      }
    ]
  }
}
```

### 2.9 视频文件接口

| 方法 | 路径           | 说明                     | 权限要求 |
|------|----------------|--------------------------|----------|
| GET  | `/video/files` | 获取已上传的视频文件列表 | 登录     |

**GET /video/files — 获取已上传的视频文件列表**

响应示例：

```json
{
  "success": true,
  "data": [
    {
      "id": 1,
      "fileName": "demo_正前_001.mp4",
      "storedName": "20260415_143000_abc123.mp4",
      "fileSize": 104857600,
      "fileType": "video/mp4",
      "description": "演示视频",
      "uploadTime": "2026-04-15T14:30:00",
      "duration": 120.5,
      "resolution": "1920x1080"
    }
  ],
  "total": 1
}
```

> 注意：此接口返回格式与其他接口略有不同，使用 `success` 字段而非 `code`。

---

## 3. Python 后端接口（端口 8000）

### 3.1 视频处理接口

| 方法 | 路径                                   | 说明                       | 权限要求 |
|------|----------------------------------------|----------------------------|----------|
| POST | `/video/process`                       | 上传视频并启动处理任务     | 无       |
| POST | `/video/process/batch`                 | 批量上传视频并启动处理任务 | 无       |
| GET  | `/video/processes`                     | 获取处理任务列表           | 无       |
| GET  | `/video/processes/{process_id}`        | 获取处理任务状态           | 无       |
| POST | `/video/processes/{process_id}/cancel` | 取消处理任务               | 无       |

**POST /video/process — 上传视频并启动处理任务**

请求格式：`multipart/form-data`

| 参数           | 类型 | 必填 | 默认值 | 说明                       |
|----------------|------|------|--------|----------------------------|
| file           | File | 是   | -      | 视频文件                   |
| file_mtime     | int  | 是   | -      | 文件原始修改时间（秒时间戳） |
| quality        | int  | 否   | 70     | JPEG 压缩质量（1-100）       |
| frame_interval | int  | 否   | 1      | 抽帧间隔                   |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "video_file_id": 1,
    "original_name": "demo_正前_001.mp4",
    "status": "PENDING",
    "frame_count": null,
    "extracted_count": null,
    "fps": null,
    "duration_seconds": null,
    "compression_quality": 70,
    "error_message": null,
    "created_at": "2026-04-15T14:30:00",
    "updated_at": null,
    "completed_at": null
  }
}
```

**POST /video/process/batch — 批量上传视频并启动处理任务**

请求格式：`multipart/form-data`

| 参数           | 类型   | 必填 | 默认值 | 说明                                   |
|----------------|--------|------|--------|----------------------------------------|
| files          | File[] | 是   | -      | 视频文件列表                           |
| file_mtimes    | string | 是   | -      | JSON 数组，每个文件的修改时间（秒时间戳） |
| quality        | int    | 否   | 70     | JPEG 压缩质量（1-100）                   |
| frame_interval | int    | 否   | 1      | 抽帧间隔                               |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "id": 1,
      "video_file_id": 1,
      "original_name": "demo_正前_001.mp4",
      "status": "PENDING",
      "compression_quality": 70,
      "created_at": "2026-04-15T14:30:00"
    },
    {
      "id": 2,
      "video_file_id": 2,
      "original_name": "demo_左前_001.mp4",
      "status": "PENDING",
      "compression_quality": 70,
      "created_at": "2026-04-15T14:30:01"
    }
  ]
}
```

**GET /video/processes — 获取处理任务列表**

| 参数   | 类型   | 必填 | 默认值 | 说明         |
|--------|--------|------|--------|--------------|
| status | string | 否   | -      | 任务状态过滤 |

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "id": 1,
      "video_file_id": 1,
      "original_name": "demo_正前_001.mp4",
      "status": "COMPLETED",
      "frame_count": 3600,
      "extracted_count": 3600,
      "fps": 30.0,
      "duration_seconds": 120.0,
      "compression_quality": 70,
      "error_message": null,
      "created_at": "2026-04-15T14:30:00",
      "updated_at": "2026-04-15T14:32:00",
      "completed_at": "2026-04-15T14:32:00"
    }
  ]
}
```

**POST /video/processes/{process_id}/cancel — 取消处理任务**

响应示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "status": "CANCELLED",
    "updated_at": "2026-04-15T14:31:00"
  }
}
```

---

## 4. WebSocket 接口

### 4.1 GNSS 实时推送

**连接地址**：`ws://host:8100/ws/gnss/realtime`

**协议**：WebSocket（文本消息）

**消息格式**：JSON

服务端推送消息示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "timestamp": "2026-04-15T10:30:00",
    "latitude": 31.2304,
    "longitude": 121.4737,
    "altitude": 4.5,
    "heading": 45.2,
    "pitch": 1.3,
    "roll": -0.5,
    "v": 11.5,
    "status": 4
  }
}
```

**说明**：客户端连接后，服务端会实时推送 GNSS 数据更新。无需客户端发送命令。

### 4.2 视频回放

**连接地址**：`ws://host:8100/ws/video/playback`

**协议**：WebSocket（文本命令 + 二进制数据流）

**消息类型**：
- 客户端 → 服务端：JSON 文本命令
- 服务端 → 客户端：JSON 文本消息（ready、error）或二进制数据包（帧数据）

#### 4.2.1 客户端命令

**start — 开始回放**

```json
{
  "action": "start",
  "videoId": 1,
  "fps": 10,
  "gnssStartTime": "2026-04-15T10:30:00"
}
```

| 参数          | 类型   | 必填 | 说明                                     |
|---------------|--------|------|------------------------------------------|
| action        | string | 是   | 固定值 `start`                           |
| videoId       | int    | 是   | 视频文件 ID                              |
| fps           | int    | 否   | 回放帧率（默认 10）                        |
| gnssStartTime | string | 否   | GNSS 起始时间（ISO 8601），不提供则自动对齐 |

**pause — 暂停回放**

```json
{
  "action": "pause"
}
```

**resume — 恢复回放**

```json
{
  "action": "resume"
}
```

**stop — 停止回放**

```json
{
  "action": "stop"
}
```

**seek — 跳转到指定帧**

```json
{
  "action": "seek",
  "seekFrame": 100
}
```

**switchCamera — 切换主摄像头位置**

```json
{
  "action": "switchCamera",
  "position": "左前"
}
```

| position 可选值 | 说明         |
|-----------------|--------------|
| 正前            | 正前方摄像头 |
| 左前            | 左前方摄像头 |
| 右前            | 右前方摄像头 |
| 左后            | 左后方摄像头 |
| 右后            | 右后方摄像头 |
| 正后            | 正后方摄像头 |

**switchVariant — 切换图像变体**

```json
{
  "action": "switchVariant",
  "variant": "thumbnail"
}
```

| variant 可选值 | 说明             |
|----------------|------------------|
| main           | 主画面（原始质量） |
| thumbnail      | 缩略图           |

#### 4.2.2 服务端响应

**ready 消息 — 回放准备就绪**

```json
{
  "code": 200,
  "message": "ready",
  "data": {
    "totalFrames": 3600,
    "gnssCount": 7200,
    "hasGnss": true,
    "durationMs": 120000,
    "cameraId": "demo_正前_001",
    "mainPosition": "正前"
  }
}
```

**error 消息 — 错误提示**

```json
{
  "code": 400,
  "message": "视频文件不存在: 999",
  "data": null
}
```

**二进制帧数据包（PBK2 协议）**

数据包结构：

```
+----------------+----------------+----------------+----------------+
| Magic (4 bytes)| JSON Len (4)   | Image Count (4)| Frame Seq (4)  |
+----------------+----------------+----------------+----------------+
| Image 0 Len (4)| Image 1 Len (4)| ... Image 6 Len (4)             |
+----------------+----------------+----------------+----------------+
| JSON Metadata (variable length)                                   |
+-------------------------------------------------------------------+
| Image 0 Data (JPEG, variable length)                              |
+-------------------------------------------------------------------+
| Image 1 Data (JPEG, variable length)                              |
+-------------------------------------------------------------------+
| ... (Images 2-6)                                                  |
+-------------------------------------------------------------------+
```

- **Magic**：固定值 `0x50424B32`（ASCII "PBK2"）
- **JSON Len**：元数据 JSON 字节长度
- **Image Count**：图像数量（固定 7）
- **Frame Seq**：帧序号
- **Image 0**：主摄像头画面（根据 `switchCamera` 和 `switchVariant` 决定）
- **Images 1-6**：六个固定位置的缩略图（正前、左前、右前、左后、右后、正后）

JSON 元数据示例：

```json
{
  "frameSeq": 0,
  "frameIndex": 0,
  "totalFrames": 3600,
  "timestamp": 1713168600123,
  "gnss": {
    "latitude": 31.2304,
    "longitude": 121.4737,
    "altitude": 4.5,
    "heading": 45.2,
    "speed": 11.5
  },
  "state": "playing"
}
```

| state 可选值 | 说明     |
|--------------|----------|
| playing      | 正在播放 |
| paused       | 已暂停   |
| finished     | 播放完成 |
| error        | 发生错误 |

---

## 5. 接口交互流程

### 5.1 登录认证流程

![Diagram 1](./diagrams/diagram_1.png)

### 5.2 GNSS 文件上传解析流程

![Diagram 2](./diagrams/diagram_2.png)

### 5.3 视频处理流程

![Diagram 3](./diagrams/diagram_3.png)

### 5.4 数据导出流程

![Diagram 4](./diagrams/diagram_4.png)

### 5.5 视频回放 WebSocket 交互

![Diagram 5](./diagrams/diagram_5.png)

---

## 6. 附录

### 6.1 常用权限编码

| 权限编码        | 权限名称           | 说明                           |
|-----------------|--------------------|--------------------------------|
| `user:manage`   | 用户管理           | 管理用户账号、分配角色          |
| `role:manage`   | 角色管理           | 管理角色、分配权限、查看审计日志 |
| `user:access`   | 访问权限查询       | 查询自己的角色和权限           |
| `gnss:import`   | 导入GNSS数据       | 上传并解析 GNSS 数据文件       |
| `gnss:delete`   | 删除GNSS数据       | 删除所有 GNSS 数据             |
| `laser:import`  | 导入激光雷达数据   | 上传并解析激光雷达 PCAP 文件   |
| `mmwave:import` | 导入毫米波雷达数据 | 上传并解析毫米波雷达数据文件   |
| `export:create` | 创建导出任务       | 创建数据导出任务               |

### 6.2 数据类型说明

**GNSS 数据字段**：

| 字段      | 类型     | 说明                  |
|-----------|----------|-----------------------|
| timestamp | datetime | 时间戳                |
| latitude  | double   | 纬度                  |
| longitude | double   | 经度                  |
| altitude  | double   | 海拔高度（米）          |
| heading   | double   | 航向角（度）            |
| pitch     | double   | 俯仰角（度）            |
| roll      | double   | 横滚角（度）            |
| v         | double   | 速度（m/s）             |
| ve        | double   | 东向速度（m/s）         |
| vn        | double   | 北向速度（m/s）         |
| vu        | double   | 天向速度（m/s）         |
| status    | int      | 定位状态（4=RTK固定解） |

**激光雷达点云字段**：

| 字段      | 类型   | 说明       |
|-----------|--------|------------|
| x         | double | X 坐标（米） |
| y         | double | Y 坐标（米） |
| z         | double | Z 坐标（米） |
| intensity | int    | 反射强度   |
| timestamp | double | 时间戳     |

**毫米波雷达目标字段**：

| 字段        | 类型   | 说明                                                                       |
|-------------|--------|----------------------------------------------------------------------------|
| distLong    | double | 纵向距离（米）                                                               |
| distLat     | double | 横向距离（米）                                                               |
| vrelLong    | double | 纵向相对速度（m/s）                                                          |
| vrelLat     | double | 横向相对速度（m/s）                                                          |
| rcs         | double | 雷达散射截面（dBm²）                                                         |
| probOfExist | int    | 存在概率（0-7）                                                              |
| objectClass | int    | 目标类别（0=点, 1=车, 2=卡车, 3=行人, 4=摩托车, 5=自行车, 6=宽物体, 7=未知） |

### 6.3 时间格式说明

系统统一使用 **ISO 8601** 格式表示时间：

- 日期时间：`2026-04-15T10:30:00`（本地时间）
- 日期时间（带时区）：`2026-04-15T10:30:00+08:00`
- 仅日期：`2026-04-15`

GNSS 数据的 `timestamp` 字段存储为 `DATETIME` 类型，查询时使用 ISO 8601 格式字符串。

### 6.4 分页参数约定

所有分页接口遵循以下约定：

- `page`：页码，从 1 开始（默认 1）
- `size` 或 `pageSize`：每页条数（默认 20）
- 响应包含 `total` 字段，表示总记录数

### 6.5 文件上传限制

- GNSS 数据文件：最大 50 MB
- 激光雷达 PCAP 文件：最大 500 MB
- 毫米波雷达数据文件：最大 100 MB
- 视频文件：最大 2 GB

---

**文档结束**

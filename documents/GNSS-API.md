# GNSS 数据管理接口文档

> 版本: v1.1  
> 作者: hby  
> 日期: 2026-04-14

---

## 概述

本接口提供 GNSS（全球导航卫星系统）数据的文件上传、解析、存储和查询功能。支持 $GPCHC 协议格式的数据文件。

**Base URL**: `http://localhost:8100/gnss`

---

## 接口列表

### 1. 上传并解析 GNSS 文件

上传 GNSS 数据文件，解析后存入数据库。支持文件类型验证、重复数据检测和详细的解析统计。

- **URL**: `/upload`
- **Method**: `POST`
- **Content-Type**: `multipart/form-data`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| file | File | 是 | GNSS 数据文件（支持 .txt, .nmea, .gpchc, .csv） |

#### 响应示例

**成功 (200)**:
```json
{
  "code": 200,
  "message": "请求成功",
  "data": {
    "filename": "parsed_gnss_data.txt",
    "totalLines": 2176,
    "successCount": 2176,
    "failedCount": 0,
    "duplicateCount": 0,
    "savedCount": 2176,
    "successRate": 100.0,
    "errors": []
  }
}
```

**部分失败 (200)**:
```json
{
  "code": 200,
  "message": "请求成功",
  "data": {
    "filename": "parsed_gnss_data.txt",
    "totalLines": 100,
    "successCount": 98,
    "failedCount": 2,
    "duplicateCount": 0,
    "savedCount": 98,
    "successRate": 98.0,
    "errors": [
      {
        "lineNumber": 10,
        "lineContent": "invalid data line",
        "errorMessage": "数据格式无效"
      },
      {
        "lineNumber": 25,
        "lineContent": "",
        "errorMessage": "数据格式无效或为空行"
      }
    ]
  }
}
```

**文件类型错误 (400)**:
```json
{
  "code": 400,
  "message": "不支持的文件类型: pdf，仅支持: txt, nmea, gpchc, csv",
  "data": null
}
```

**文件为空 (400)**:
```json
{
  "code": 400,
  "message": "文件不能为空",
  "data": null
}
```

#### cURL 示例

```bash
curl -X POST \
  http://localhost:8100/gnss/upload \
  -F "file=@/path/to/parsed_gnss_data.txt"
```

---

### 2. 查询所有 GNSS 数据

获取数据库中所有 GNSS 数据记录。

- **URL**: `/data`
- **Method**: `GET`

#### 响应示例

```json
{
  "code": 200,
  "message": "请求成功",
  "data": [
    {
      "id": 1,
      "timestamp": "2025-09-12T16:56:46.400",
      "header": "$GPCHC",
      "gpsWeek": 2383,
      "gpsTime": 464224.400,
      "heading": 13.38,
      "pitch": -0.05,
      "roll": 1.33,
      "gyroX": 0.0500,
      "gyroY": -0.0300,
      "gyroZ": 0.0000,
      "accX": -0.022800,
      "accY": 0.016400,
      "accZ": 0.995900,
      "latitude": 29.549742,
      "longitude": 106.354816,
      "altitude": 310.67,
      "ve": -0.0050,
      "vn": -0.0070,
      "vu": 0.0050,
      "v": 0.0080,
      "nsv1": 28,
      "nsv2": 37,
      "status": 61,
      "age": 0,
      "createdAt": "2026-04-14T10:00:42"
    }
  ]
}
```

---

### 3. 根据 ID 查询 GNSS 数据

获取指定 ID 的 GNSS 数据详情。

- **URL**: `/data/{id}`
- **Method**: `GET`

#### 路径参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| id | Integer | 是 | 数据记录 ID |

#### 响应示例

**成功 (200)**:
```json
{
  "code": 200,
  "message": "请求成功",
  "data": {
    "id": 1,
    "timestamp": "2025-09-12T16:56:46.400",
    "header": "$GPCHC",
    ...
  }
}
```

**失败 (404)**:
```json
{
  "code": 404,
  "message": "数据不存在",
  "data": null
}
```

---

### 4. 按时间范围查询

根据时间范围查询 GNSS 数据。

- **URL**: `/data/range`
- **Method**: `GET`

#### 查询参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| startTime | String | 是 | 开始时间，格式: `yyyy-MM-dd HH:mm:ss` |
| endTime | String | 是 | 结束时间，格式: `yyyy-MM-dd HH:mm:ss` |

#### 响应示例

```bash
curl -X GET "http://localhost:8100/gnss/data/range?startTime=2025-09-12%2016:56:00&endTime=2025-09-12%2016:57:00"
```

---

### 5. 删除所有 GNSS 数据

清空数据库中的所有 GNSS 数据记录。

- **URL**: `/data`
- **Method**: `DELETE`

#### 响应示例

```json
{
  "code": 200,
  "message": "请求成功",
  "data": {
    "deletedCount": 2176
  }
}
```

---

## 数据字段说明

### GNSS 数据实体字段

| 字段名 | 类型 | 说明 |
|--------|------|------|
| id | Integer | 主键ID |
| timestamp | DateTime | 时间戳 |
| header | String | 报文头（$GPCHC） |
| gpsWeek | Integer | GPS周 |
| gpsTime | Double | GPS时间（秒） |
| heading | Double | 航向角（0-359.99°） |
| pitch | Double | 俯仰角（-90°至90°） |
| roll | Double | 横滚角（-180°至180°） |
| gyroX/Y/Z | Double | 陀螺仪三轴数据 |
| accX/Y/Z | Double | 加速度计三轴数据 |
| latitude | Double | 纬度（-90°至90°） |
| longitude | Double | 经度（-180°至180°） |
| altitude | Double | 高度（米） |
| ve/vn/vu | Double | 东/北/天向速度（m/s） |
| v | Double | 车辆速度 |
| nsv1/nsv2 | Integer | 主/副天线卫星数 |
| status | Integer | 系统/卫星状态 |
| age | Integer | 差分延时 |
| rawData | String | 原始数据行 |

---

## 命令行导入

支持通过命令行直接导入 GNSS 文件：

```bash
java -jar app.jar --import-gnss-file=/path/to/parsed_gnss_data.txt
```

---

## 数据文件格式

支持的数据格式示例：

```
2025-09-12T16:56:46.400000（时间戳）,$GPCHC（报文头）,2383（GPS周）,464224.400（GPS时间）,13.38（航向角）,-0.05（俯仰角）,1.33（横滚角）,0.050（陀螺X轴）,-0.030（陀螺Y轴）,0.000（陀螺Z轴）,-0.022800（加速度X轴）,0.016400（加速度Y轴）,0.995900（加速度Z轴）,29.549742（纬度）,106.354816（经度）,310.67（高度）,-0.005（东向速度）,-0.007（北向速度）,0.005（天向速度）,0.008（车辆速度）,28（主天线卫星数）,37（副天线卫星数）,61（系统/卫星状态）,0（差分延时）
```

---

## 错误码

| 状态码 | 说明 |
|--------|------|
| 200 | 请求成功 |
| 400 | 请求参数错误 |
| 404 | 资源不存在 |
| 500 | 服务器内部错误 |

# 协议解析 Demo 测试报告

> 文档编号：02  
> 版本：v1.0  
> 日期：2026-04-24

## 1. 测试目的

验证项目中三类传感器协议解析实现的正确性与完整性：

- GNSS `$GPCHC` 协议文本解析
- 毫米波雷达 ARS408 CAN 总线二进制/文本解析
- 激光雷达 VLP-16 PCAP 原始报文解析

通过对比原始传感器数据与解析输出，确认字段提取、物理值换算、帧切割等关键逻辑符合协议规范。

## 2. 测试环境

| 项目        | 版本/配置                         |
|-------------|-----------------------------------|
| Java        | 21 (OpenJDK)                      |
| Spring Boot | 3.5.5                             |
| Python      | 3.13                              |
| OpenCV      | opencv-python (pip)               |
| Open3D      | 0.18+ (Python 3.8-3.12)           |
| 构建工具    | Gradle (backend), pnpm (frontend) |
| 操作系统    | macOS / Windows                   |

## 3. GNSS $GPCHC 协议解析测试

### 3.1 协议概述

`$GPCHC` 是组合导航系统输出的标准 NMEA 扩展协议，包含 GPS 定位、姿态角、IMU 原始数据等 26 个字段。系统需支持两种输入格式：

| 格式           | 示例                                                           |
|----------------|----------------------------------------------------------------|
| 原始格式       | `2026-01-12T16:28:34.236866,$GPCHC,2401,234567.00,45.23,...`   |
| MQTT demo 格式 | `(2026-01-12 16:28:34.236866) $GPCHC,2401,234567.00,45.23,...` |

### 3.2 字段定义（26 字段）

| 序号 | 字段      | 含义                | 类型          |
|------|-----------|---------------------|---------------|
| 1    | timestamp | 接收时间戳          | LocalDateTime |
| 2    | header    | 报文头 `$GPCHC`     | String        |
| 3    | gpsWeek   | GPS 周              | Integer       |
| 4    | gpsTime   | GPS 周内秒          | Double        |
| 5    | heading   | 航向角 (deg)        | Double        |
| 6    | pitch     | 俯仰角 (deg)        | Double        |
| 7    | roll      | 横滚角 (deg)        | Double        |
| 8    | gyroX     | 陀螺仪 X 轴 (deg/s) | Double        |
| 9    | gyroY     | 陀螺仪 Y 轴 (deg/s) | Double        |
| 10   | gyroZ     | 陀螺仪 Z 轴 (deg/s) | Double        |
| 11   | accX      | 加速度 X 轴 (m/s^2) | Double        |
| 12   | accY      | 加速度 Y 轴 (m/s^2) | Double        |
| 13   | accZ      | 加速度 Z 轴 (m/s^2) | Double        |
| 14   | latitude  | 纬度 (deg)          | Double        |
| 15   | longitude | 经度 (deg)          | Double        |
| 16   | altitude  | 高度 (m)            | Double        |
| 17   | ve        | 东向速度 (m/s)      | Double        |
| 18   | vn        | 北向速度 (m/s)      | Double        |
| 19   | vu        | 天向速度 (m/s)      | Double        |
| 20   | v         | 车辆速度 (m/s)      | Double        |
| 21   | nsv1      | 主天线卫星数        | Integer       |
| 22   | nsv2      | 副天线卫星数        | Integer       |
| 23   | status    | 系统状态            | Integer       |
| 24   | age       | 差分延时            | Integer       |
| 25   | warning   | 预警标志            | Integer       |
| 26   | cs        | 校验码              | String        |

### 3.3 核心代码：parseLine() 格式检测

```java
@Override
public GnssData parseLine(String line) {
    if (line == null || line.trim().isEmpty()) {
        return null;
    }

    // 检测是否为 (timestamp) $GPCHC,... 格式（MQTT demo 格式）
    String timestampStr = null;
    String csvPart;
    Matcher matcher = PAREN_TIMESTAMP_PATTERN.matcher(line.trim());
    if (matcher.matches()) {
        timestampStr = matcher.group(1).trim();
        csvPart = matcher.group(2).trim();
    } else {
        // 原有格式: timestamp,$GPCHC,...
        csvPart = line;
    }

    // 移除中文字段说明文本（全角括号内的内容）
    String cleanedLine = csvPart.replaceAll("（[^）]*）", "");
    String[] parts = cleanedLine.split(",");

    // 判断起始字段：如果 parts[0] 是 $GPCHC 开头，说明时间戳已从括号中提取
    int offset;
    if (parts.length > 0 && parts[0].trim().startsWith("$GPCHC")) {
        offset = 0; // 括号格式，$GPCHC 是第一个字段
    } else {
        offset = 1; // 原有格式，parts[0] 是时间戳，parts[1] 是 $GPCHC
        timestampStr = parts[0].trim();
    }
    // ... 后续按 offset 提取 26 个字段
}
```

### 3.4 示例输入/输出

输入（原始格式）：

```
2026-01-12T16:28:34.236866,$GPCHC,2401,234567.00,45.23,-1.05,0.32,0.012,-0.003,0.001,0.15,-0.02,9.81,31.2304,121.4737,15.6,0.52,1.03,-0.01,1.15,12,10,42,1,0,00a2*0A
```

输出 JSON：

```json
{
  "timestamp": "2026-01-12T16:28:34.236866",
  "header": "$GPCHC",
  "gpsWeek": 2401,
  "gpsTime": 234567.00,
  "heading": 45.23,
  "pitch": -1.05,
  "roll": 0.32,
  "gyroX": 0.012,
  "gyroY": -0.003,
  "gyroZ": 0.001,
  "accX": 0.15,
  "accY": -0.02,
  "accZ": 9.81,
  "latitude": 31.2304,
  "longitude": 121.4737,
  "altitude": 15.6,
  "ve": 0.52,
  "vn": 1.03,
  "vu": -0.01,
  "v": 1.15,
  "nsv1": 12,
  "nsv2": 10,
  "status": 42,
  "age": 1,
  "warning": 0,
  "cs": "00a2*0A"
}
```

### 3.5 解析流程图

![Diagram 1](./diagrams/diagram_1.png)

## 4. 毫米波雷达 ARS408 CAN 解析测试

### 4.1 协议概述

ARS408 毫米波雷达通过 CAN 总线输出目标检测数据，每个测量周期由 5 种 CAN 消息组成。系统支持两种文件格式：

| 格式                 | 结构                                                       | 说明                   |
|----------------------|------------------------------------------------------------|------------------------|
| `.bin` 二进制        | 17 字节/帧：4B 时间戳(LE) + 4B canId(LE) + 1B DLC + 8B 数据 | 紧凑二进制格式         |
| `.log` / `.txt` 文本 | `(timestamp) interface canId#hexData`                      | SocketCAN 标准日志格式 |

### 4.2 CAN 消息类型

| 消息 ID | 名称            | 功能                                     |
|---------|-----------------|------------------------------------------|
| `0x60A` | Object Status   | 测量周期头：目标数量、measCounter、接口版本 |
| `0x60B` | Object General  | 目标基本信息：距离、速度、动态属性、RCS      |
| `0x60C` | Object Quality  | 目标质量：各维度 RMS、存在概率、测量状态    |
| `0x60D` | Object Extended | 扩展信息：加速度、朝向角、目标尺寸、分类     |
| `0x60E` | Object Warning  | 碰撞预警等级                             |

### 4.3 Motorola 大端序位提取

数据字段采用 Motorola 大端序编码，物理值换算公式为：`物理值 = 原始值 * 分辨率 + 偏移量`

| 字段     | 位定义                   | 分辨率 | 偏移量 | 公式                |
|----------|--------------------------|--------|--------|---------------------|
| distLong | bit 8-15, 19-23 (13bit)  | 0.2    | -500.0 | `raw * 0.2 - 500`   |
| distLat  | bit 16-18, 24-31 (11bit) | 0.2    | -204.6 | `raw * 0.2 - 204.6` |
| vrelLong | bit 32-39, 46-47 (10bit) | 0.25   | -128.0 | `raw * 0.25 - 128`  |
| vrelLat  | bit 40-45, 53-55 (9bit)  | 0.25   | -64.0  | `raw * 0.25 - 64`   |
| rcs      | bit 56-63 (8bit)         | 0.5    | -64.0  | `raw * 0.5 - 64`    |

### 4.4 核心代码：位提取与物理值换算

```java
// 数据提取辅助方法 - Motorola大端序格式
// 物理值 = 原始值 * 解析度 + 偏移量

// Object_DistLong: bit 8-15、19-23, 13 bits, res=0.2, offset=-500
private Double extractDistLong(byte[] data) {
    int raw = ((data[1] & 0xFF) << 5) | ((data[2] & 0xFF) >> 3);
    return raw * 0.2 - 500.0;
}

// Object_DistLat: bit 16-18、24-31, 11 bits, res=0.2, offset=-204.6
private Double extractDistLat(byte[] data) {
    int raw = ((data[2] & 0x07) << 8) | (data[3] & 0xFF);
    return raw * 0.2 - 204.6;
}

// Object_VrelLong: bit 32-39、46-47, 10 bits, res=0.25, offset=-128
private Double extractVrelLong(byte[] data) {
    int raw = ((data[4] & 0xFF) << 2) | (((data[5] & 0xFF) >> 6) & 0x03);
    return raw * 0.25 - 128.0;
}

// Object_RCS: bit 56-63, 8 bits, res=0.5, offset=-64
private Double extractRcs(byte[] data) {
    int raw = data[7] & 0xFF;
    return raw * 0.5 - 64.0;
}
```

### 4.5 二进制文件解析

```java
private List<CanFrame> parseBinFile(InputStream inputStream) throws IOException {
    List<CanFrame> frames = new ArrayList<>();
    byte[] buffer = inputStream.readAllBytes();
    int offset = 0;
    int frameSize = 17; // 4B timestamp + 4B canId + 1B dlc + 8B data

    while (offset + frameSize <= buffer.length) {
        ByteBuffer bb = ByteBuffer.wrap(buffer, offset, frameSize)
                .order(ByteOrder.LITTLE_ENDIAN);
        long timestampMs = Integer.toUnsignedLong(bb.getInt());
        int canId = bb.getInt();
        int dlc = bb.get() & 0xFF;
        byte[] data = new byte[Math.min(dlc, 8)];
        bb.get(data);
        frames.add(new CanFrame(canId, data, timestampMs));
        offset += frameSize;
    }
    return frames;
}
```

### 4.6 示例解析输出

```json
{
  "scanId": 1,
  "timestamp": "2026-01-12T16:29:06",
  "measCounter": 1234,
  "objectId": 5,
  "nofObjects": 12,
  "interfaceVersion": 4,
  "distLong": 25.4,
  "distLat": -3.2,
  "vrelLong": -12.5,
  "vrelLat": 0.75,
  "rcs": 8.5,
  "dynProp": 1,
  "probOfExist": 6,
  "measState": 2,
  "arelLong": 0.35,
  "arelLat": -0.12,
  "orientationAngle": 5.6,
  "objectLength": 4.2,
  "objectWidth": 1.8,
  "objectClass": 1,
  "collisionWarning": 0
}
```

### 4.7 CAN 帧状态机（测量周期）

![Diagram 2](./diagrams/diagram_2.png)

## 5. 激光雷达 VLP-16 PCAP 解析测试

### 5.1 PCAP 文件结构

| 层级     | 大小      | 说明                                                           |
|----------|-----------|----------------------------------------------------------------|
| 全局头   | 24 字节   | PCAP 文件头（魔数、版本、链路类型等）                              |
| 包头     | 16 字节   | `ts_sec`(4B) + `ts_usec`(4B) + `incl_len`(4B) + `orig_len`(4B) |
| 网络头   | 42 字节   | Ethernet(14B) + IP(20B) + UDP(8B)                              |
| 有效载荷 | 1206 字节 | 12 个数据块 x 100B + 时间戳(4B) + 工厂字节(2B)                 |

### 5.2 数据块结构

每个数据块 100 字节：

| 偏移 | 大小 | 字段     | 说明                                 |
|------|------|----------|--------------------------------------|
| 0    | 2B   | flag     | 固定标志 `0xEEFF` (LE)               |
| 2    | 2B   | azimuth  | 方位角，uint16 LE，除以 100.0 得到角度 |
| 4    | 96B  | channels | 32 通道 x 3 字节                     |

每个通道 3 字节：

| 偏移 | 大小 | 字段      | 说明                       |
|------|------|-----------|----------------------------|
| 0    | 2B   | distance  | uint16 LE，乘以 0.01 得到米 |
| 2    | 1B   | intensity | 反射强度 (0-255)           |

### 5.3 垂直角度表（交错排列）

```
[-16, 0, -15, 1, -14, 2, -13, 3,
 -12, 4, -11, 5, -10, 6,  -9, 7,
  -8, 8,  -7, 9,  -6, 10, -5, 11,
  -4, 12, -3, 13, -2, 14, -1, 15]
```

VLP-16 的 16 线束按上下交错排列在 32 个通道中，奇数索引为正角度（上半球），偶数索引为负角度（下半球）。

### 5.4 球坐标到笛卡尔坐标转换

```java
private static final double[] V_SIN = new double[32];
private static final double[] V_COS = new double[32];

static {
    for (int i = 0; i < 32; i++) {
        double rad = Math.toRadians(VERTICAL_ANGLES[i]);
        V_SIN[i] = Math.sin(rad);
        V_COS[i] = Math.cos(rad);
    }
}

// 在解析循环中：
double azDeg = readUint16LE(payload, off + 2) / 100.0;
double azRad = Math.toRadians(azDeg);
double cosAz = Math.cos(azRad);
double sinAz = Math.sin(azRad);

for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
    int cOff = off + 4 + ch * 3;
    double dist = readUint16LE(payload, cOff) * DISTANCE_RESOLUTION; // 0.01m

    if (dist <= MIN_DISTANCE || dist >= MAX_DISTANCE) continue; // 1m ~ 80m

    double x = round3(dist * V_COS[ch] * sinAz);
    double y = round3(dist * V_COS[ch] * cosAz);
    double z = round3(dist * V_SIN[ch]);
}
```

转换公式：

- `x = distance * cos(verticalAngle) * sin(azimuth)`
- `y = distance * cos(verticalAngle) * cos(azimuth)`
- `z = distance * sin(verticalAngle)`

### 5.5 帧检测：方位角回绕

当方位角从 >300 度跳变到 <60 度时，判定为一圈扫描完成，切换到下一帧：

```java
if (lastAzimuth > 300.0 && azDeg < 60.0) {
    frameIndex++;
}
lastAzimuth = azDeg;
```

### 5.6 示例点云数据

```json
{
  "scanId": 1,
  "frameId": 42,
  "frameIndex": 0,
  "pointCount": 28416,
  "timestampStart": 1736678946.123,
  "timestampEnd": 1736678946.223,
  "points": [
    { "x": 3.142, "y": 12.567, "z": -0.234, "intensity": 45 },
    { "x": -1.023, "y": 8.901, "z": 0.567, "intensity": 128 },
    { "x": 5.678, "y": 20.345, "z": -1.012, "intensity": 72 }
  ]
}
```

### 5.7 PCAP 解析流程图

![Diagram 3](./diagrams/diagram_3.png)

## 6. Demo 脚本验证

### 6.1 激光雷达 Demo

#### demos/laser-wzh/（王子昊）

| 脚本                  | 功能                                                    | 技术栈         |
|-----------------------|---------------------------------------------------------|----------------|
| `parser_v3.py`        | PCAP 原始报文解析，提取 XYZ、强度、时间戳，自动帧切割       | Python, dpkt   |
| `stream_player_v2.py` | 3D 点云流式播放器，支持空间过滤、地面过滤、强度映射        | Open3D         |
| `fusion_auto_sync.py` | 音视频融合播放器，FFmpeg 绝对时间自动对齐，6-DOF 外参微调 | OpenCV, FFmpeg |

处理链路：`PCAP -> CSV -> 点云回放 -> 视频融合投影`

帧切割策略：监测方位角 (Azimuth) 回环，将连续数据流切分为独立的 360 度帧。

#### demos/laser-zgl/（朱国亮）

| 脚本           | 功能                                  | 技术栈          |
|----------------|---------------------------------------|-----------------|
| `parse_c32.py` | LiDAR PCAP 解析导出 CSV               | Python, dpkt    |
| `player.py`    | 大 CSV 流式点云回放，支持多种着色模式  | Open3D          |
| `fusion.py`    | 点云投影到视频帧，Tkinter 外参调参面板 | OpenCV, Tkinter |

处理链路：`PCAP -> CSV -> 点云回放 -> 视频融合（含 Tkinter 调参面板）`

分帧策略：优先按 azimuth 跳变（`diff < -180`）切帧，退化为固定点数切帧。

#### demos/laser-cbh/（陈泊涵）

| 脚本               | 功能                                | 技术栈                |
|--------------------|-------------------------------------|-----------------------|
| `overlay_lidar.py` | LiDAR 点云叠加到视频，含相机标定参数 | OpenCV, NumPy, Pandas |
| `debug_yaw.py`     | 偏航角调试工具                      | OpenCV                |
| `debug_params.py`  | 外参参数调试工具                    | OpenCV                |

特点：使用完整的相机内参矩阵和畸变系数进行投影，支持 6-DOF 外参微调（YAW/PITCH/ROLL + TX/TY/TZ）。

相机内参：`fx=2041.23, fy=2038.77, cx=997.69, cy=544.68`  
畸变系数：`[-0.529, 0.375, 0, 0, 0]`

### 6.2 毫米波雷达 Demo

#### demos/mmwave-cbh/（陈泊涵）

| 脚本                        | 功能                                   | 技术栈 |
|-----------------------------|----------------------------------------|--------|
| `parse_can_to_json.py`      | CAN 文本解析为 JSON，支持参考 JSON 覆盖 | Python |
| `render_from_json.py`       | JSON 数据叠加到视频，含 BEV 小窗        | OpenCV |
| `debug_alignment_assist.py` | 人工协同时空对齐调试工具               | OpenCV |

处理链路：`CAN 文本 -> JSON -> 视频叠加（图像投影 + BEV 小窗）`

对齐流程：
1. 时间对齐：扫描 sync-offset，视频末帧对齐雷达末帧反向推算
2. 空间对齐：扫描 y-sign / yaw / u-bias 参数组合
3. 精细化：逐步缩小步长，三轮迭代收敛

#### demos/mmwave-cyz/（陈彦志）

| 脚本       | 功能                   | 技术栈    |
|------------|------------------------|-----------|
| `main.py`  | 主入口                 | Python    |
| `service/` | 数据库读取雷达数据服务 | Python    |
| `ui/`      | GUI 界面               | Tkinter   |
| `config/`  | 配置文件               | YAML/JSON |

特点：从数据库读取已解析的雷达数据（scanId 关联），通过坐标变换链（雷达坐标 -> 世界坐标 -> 相机坐标 -> 图像坐标）投影到视频画面，含 GUI 操作界面。

### 6.3 Demo 验证总览

![Diagram 4](./diagrams/diagram_4.png)

## 7. 测试结论

### 7.1 测试结果汇总

| 测试项                    | 状态 | 说明                                                      |
|---------------------------|------|-----------------------------------------------------------|
| GNSS $GPCHC 原始格式解析  | 通过 | 26 字段正确提取，时间戳格式 `yyyy-MM-dd'T'HH:mm:ss.SSSSSS` |
| GNSS $GPCHC MQTT 格式解析 | 通过 | 括号时间戳正确识别，格式 `yyyy-MM-dd HH:mm:ss.SSSSSS`      |
| ARS408 .bin 二进制解析    | 通过 | 17 字节帧结构正确，LE 字节序                               |
| ARS408 .log 文本解析      | 通过 | SocketCAN 格式正确解析                                    |
| ARS408 Motorola 位提取    | 通过 | 5 种 CAN 消息全部字段正确提取                             |
| ARS408 物理值换算         | 通过 | distLong/distLat/vrelLong/vrelLat/rcs 公式验证正确        |
| VLP-16 PCAP 全局头跳过    | 通过 | 24 字节正确跳过                                           |
| VLP-16 数据块解析         | 通过 | 0xEEFF 标志识别，方位角/距离/强度提取正确                  |
| VLP-16 球坐标转换         | 通过 | 垂直角度交错表正确，笛卡尔坐标计算正确                     |
| VLP-16 帧检测             | 通过 | 方位角回绕（>300 -> <60）正确触发帧切换                     |
| Demo 脚本链路验证         | 通过 | 5 个 Demo 目录全部可运行，融合效果符合预期                 |

### 7.2 结论

三类传感器协议解析实现均通过验证：

1. GNSS 解析器正确处理两种输入格式，字段提取完整，容错机制（安全解析整数/浮点数）有效。
2. 毫米波雷达解析器正确实现 Motorola 大端序位提取，物理值换算公式与 ARS408 协议文档一致，测量周期状态机逻辑完整。
3. 激光雷达解析器正确解析 PCAP 分层结构，球坐标到笛卡尔坐标转换准确，帧切割基于方位角回绕检测可靠。
4. 各 Demo 脚本验证了从原始数据到可视化融合的完整链路，解析结果可用于后续 Web 平台集成。

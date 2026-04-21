package fun.turou.icvanalysis.service.impl;

import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import fun.turou.icvanalysis.entity.MillimeterWaveLidarScan;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.MillimeterWaveLidarObjectMapper;
import fun.turou.icvanalysis.mapper.MillimeterWaveLidarScanMapper;
import fun.turou.icvanalysis.payload.MillimeterWaveLidarImportResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.IMillimeterWaveLidarService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static fun.turou.icvanalysis.entity.table.MillimeterWaveLidarObjectTableDef.LIDAR_OBJECT;
import static fun.turou.icvanalysis.entity.table.MillimeterWaveLidarScanTableDef.MM_WAVE_SCAN;

@Slf4j
@Service
@RequiredArgsConstructor
public class MillimeterWaveLidarService implements IMillimeterWaveLidarService {

    private final MillimeterWaveLidarObjectMapper lidarObjectMapper;
    private final MillimeterWaveLidarScanMapper lidarScanMapper;

    // CAN消息ID，用于标识不同类型的LIDAR对象数据
    private static final int MSG_OBJ_STATUS = 0x60A;
    private static final int MSG_OBJ_GENERAL = 0x60B;
    private static final int MSG_OBJ_QUALITY = 0x60C;
    private static final int MSG_OBJ_EXTENDED = 0x60D;
    private static final int MSG_OBJ_WARNING = 0x60E;

    // 分页查询扫描记录
    @Override
    public PageResponse<MillimeterWaveLidarScanResponse> listScans(String fileName, LocalDateTime startTime,
            LocalDateTime endTime, Integer page, Integer size) {
        QueryCondition condition = QueryCondition.createEmpty();
        if (fileName != null && !fileName.isBlank()) {
            condition = condition.and(MM_WAVE_SCAN.FILE_NAME.like(fileName));
        }
        if (startTime != null) {
            condition = condition.and(MM_WAVE_SCAN.CREATED_AT.ge(startTime));
        }
        if (endTime != null) {
            condition = condition.and(MM_WAVE_SCAN.CREATED_AT.le(endTime));
        }
        List<MillimeterWaveLidarScan> scans = lidarScanMapper.selectListByQuery(
                QueryWrapper.create().where(condition));
        scans.sort(Comparator.comparing(MillimeterWaveLidarScan::getCreatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return toPageResponse(scans, page, size, this::toScanResponse);
    }

    // 分页查询帧（目标对象）数据
    @Override
    public PageResponse<MillimeterWaveLidarFrameResponse> listFrames(Integer scanId, Integer measCounterStart,
            Integer measCounterEnd, Integer page, Integer size) {
        QueryCondition condition = LIDAR_OBJECT.SCAN_ID.eq(scanId);
        if (measCounterStart != null) {
            condition = condition.and(LIDAR_OBJECT.MEAS_COUNTER.ge(measCounterStart));
        }
        if (measCounterEnd != null) {
            condition = condition.and(LIDAR_OBJECT.MEAS_COUNTER.le(measCounterEnd));
        }
        List<MillimeterWaveLidarObject> objects = lidarObjectMapper.selectListByQuery(
                QueryWrapper.create().where(condition).orderBy(LIDAR_OBJECT.TIMESTAMP.asc()));
        return toPageResponse(objects, page, size, this::toFrameResponse);
    }

    // 导入LIDAR文件，解析数据并保存到数据库
    @Override
    @Transactional
    public MillimeterWaveLidarImportResponse importData(MultipartFile file, int sensorId, int samplingRatio) {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new ICVAnalysisException(HttpStatus.BAD_REQUEST, "File name is required");
        }

        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();

        List<CanFrame> frames;
        try {
            frames = switch (extension) {
                case "bin" -> parseBinFile(file.getInputStream());
                case "log", "txt" -> parseLogFile(file.getInputStream());
                default -> throw new ICVAnalysisException(HttpStatus.BAD_REQUEST, "Unsupported file format: " + extension
                        + ". Supported: .bin, .log, .txt");
            };
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read file: " + e.getMessage());
        }

        // 持久化扫描记录
        MillimeterWaveLidarScan scan = MillimeterWaveLidarScan.builder()
                .fileName(filename)
                .sensorId(sensorId)
                .totalFrames(frames.size())
                .status("processing")
                .createdAt(LocalDateTime.now())
                .build();
        lidarScanMapper.insert(scan);

        // 处理CAN帧数据并保存到数据库
        int[] result = processFrames(frames, scan.getId(), sensorId, samplingRatio);
        int objectCount = result[0];
        int totalObjectsInFile = result[1];

        // 更新扫描记录
        scan.setObjectsStored(objectCount);
        scan.setStatus("processed");
        lidarScanMapper.update(scan);

        log.info("File processed: {} frames, {} objects stored (total in file: {}, samplingRatio: {})",
                frames.size(), objectCount, totalObjectsInFile, samplingRatio);

        int recommendedRatio = Math.max(1, totalObjectsInFile / 5_000);

        MillimeterWaveLidarImportResponse response = new MillimeterWaveLidarImportResponse();
        response.setScanId(scan.getId());
        response.setFileName(filename);
        response.setSensorId(sensorId);
        response.setTotalFrames(frames.size());
        response.setObjectsStored(objectCount);
        response.setStatus("processed");
        response.setTotalObjectsInFile(totalObjectsInFile);
        response.setSamplingRatio(samplingRatio);
        response.setRecommendedSamplingRatio(recommendedRatio);
        return response;
    }

    // 处理CAN帧数据并保存到数据库，返回 [storedCount, totalObjectsInFile]
    private int[] processFrames(List<CanFrame> frames, Integer scanId, int sensorId, int samplingRatio) {
        Map<String, LidarObjectBuilder> objectBuilders = new HashMap<>();
        int[] measCounter = new int[1];
        int[] nofObjects = new int[1];
        int[] interfaceVersion = new int[1];
        boolean[] hasStatus = new boolean[1];
        int storedCount = 0;

        // 测量周期级别采样
        Set<Integer> seenMeasCounters = new LinkedHashSet<>();
        Set<Integer> skipMeasCounters = new HashSet<>();
        int measCounterSeenCount = 0;

        log.info("Processing {} frames for session {}, sensorId={}, samplingRatio={}",
                frames.size(), scanId, sensorId, samplingRatio);

        for (CanFrame frame : frames) {
            int baseId = getBaseId(frame.canId, sensorId);
            LocalDateTime timestamp = Instant.ofEpochMilli(frame.timestampMs)
                    .atZone(ZoneId.systemDefault()).toLocalDateTime();

            log.debug("Frame: canId=0x{}, baseId=0x{}, dataLen={}",
                Integer.toHexString(frame.canId), Integer.toHexString(baseId), frame.data.length);

            switch (baseId) {
                case MSG_OBJ_STATUS -> {
                    nofObjects[0] = extractUInt8(frame.data, 0);
                    // measCounter: bit 8-23, 16bits → byte 1 + byte 2
                    measCounter[0] = ((frame.data[1] & 0xFF) << 8) | (frame.data[2] & 0xFF);
                    // interfaceVersion: bit 28-31, 4bits → byte 3 高4位
                    interfaceVersion[0] = (frame.data[3] >> 4) & 0x0F;
                    hasStatus[0] = true;

                    // 采样：判断该测量周期是否保留
                    if (!seenMeasCounters.contains(measCounter[0])) {
                        seenMeasCounters.add(measCounter[0]);
                        measCounterSeenCount++;
                        if (samplingRatio > 1 && measCounterSeenCount % samplingRatio != 1) {
                            skipMeasCounters.add(measCounter[0]);
                        }
                    }

                    log.debug("Status: measCounter={}, nofObjects={}", measCounter[0], nofObjects[0]);
                }
                case MSG_OBJ_GENERAL -> {
                    if (skipMeasCounters.contains(measCounter[0])) continue;
                    int objectId = extractUInt8(frame.data, 0);
                    String key = scanId + "_" + measCounter[0] + "_" + objectId;

                    LidarObjectBuilder builder = objectBuilders.computeIfAbsent(key, k ->
                        new LidarObjectBuilder(scanId, timestamp, hasStatus[0] ? measCounter[0] : null,
                            hasStatus[0] ? nofObjects[0] : null, hasStatus[0] ? interfaceVersion[0] : null, objectId));

                    builder.distLong = extractDistLong(frame.data);
                    builder.distLat = extractDistLat(frame.data);
                    builder.vrelLong = extractVrelLong(frame.data);
                    builder.vrelLat = extractVrelLat(frame.data);
                    // DynProp: bit 48-50, 3 bits
                    builder.dynProp = extractUInt8(frame.data, 6) & 0x07;
                    builder.rcs = extractRcs(frame.data);
                }
                case MSG_OBJ_QUALITY -> {
                    if (skipMeasCounters.contains(measCounter[0])) continue;
                    int objectId = extractUInt8(frame.data, 0);
                    String key = scanId + "_" + measCounter[0] + "_" + objectId;

                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        // distLongRms: bit 11-15, 5 bits → byte 1 高5位
                        builder.distLongRms = (extractUInt8(frame.data, 1) >> 3) & 0x1F;

                        // distLatRms: bit 8-10、22-23, 5 bits
                        builder.distLatRms = (extractUInt8(frame.data, 1) & 0x07) |
                                ((extractUInt8(frame.data, 2) >> 6) & 0x03) << 3;

                        // vrelLongRms: bit 17-21, 5 bits
                        builder.vrelLongRms = (extractUInt8(frame.data, 2) >> 2) & 0x1F;

                        // vrelLatRms: bit 16、28-31, 5 bits
                        builder.vrelLatRms = (extractUInt8(frame.data, 2) & 0x01) |
                                ((extractUInt8(frame.data, 3) >> 4) & 0x0F) << 1;

                        // arelLongRms: bit 24-27、39, 5 bits
                        builder.arelLongRms = (extractUInt8(frame.data, 3) & 0x0F) |
                                ((extractUInt8(frame.data, 4) >> 7) & 0x01) << 4;

                        // arelLatRms: bit 34-38, 5 bits
                        builder.arelLatRms = (extractUInt8(frame.data, 4) >> 1) & 0x1F;

                        // orientationRms: bit 45-47, 3 bits
                        builder.orientationRms = (extractUInt8(frame.data, 5) >> 5) & 0x07;

                        // probOfExist: bit 53-55, 3 bits
                        builder.probOfExist = (extractUInt8(frame.data, 6) >> 5) & 0x07;

                        // measState: bit 50-52, 3 bits
                        builder.measState = (extractUInt8(frame.data, 6) >> 2) & 0x07;
                    }
                }
                case MSG_OBJ_EXTENDED -> {
                    if (skipMeasCounters.contains(measCounter[0])) continue;
                    int objectId = extractUInt8(frame.data, 0);
                    String key = scanId + "_" + measCounter[0] + "_" + objectId;

                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        builder.arelLong = extractArelLong(frame.data);
                        builder.arelLat = extractArelLat(frame.data);
                        builder.orientationAngle = extractOrientationAngle(frame.data);
                        builder.objectLength = extractObjectLength(frame.data);
                        builder.objectWidth = extractObjectWidth(frame.data);
                        // objectClass: bit 24-26, 3 bits -> byte[3] bit 0-2
                        builder.objectClass = extractUInt8(frame.data, 3) & 0x07;
                    }
                }
                case MSG_OBJ_WARNING -> {
                    if (skipMeasCounters.contains(measCounter[0])) continue;
                    int objectId = extractUInt8(frame.data, 0);
                    String key = scanId + "_" + measCounter[0] + "_" + objectId;

                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        // collisionWarning: bit 8-15, 8 bits -> byte[1]全部
                        builder.collisionWarning = extractUInt8(frame.data, 1);
                    }
                }
            }
        }

        // 遍历所有对象构建器，检查是否包含完整数据并保存到数据库
        log.info("Found {} object builders, checking for complete data", objectBuilders.size());
        int totalObjectsInFile = 0;
        for (LidarObjectBuilder builder : objectBuilders.values()) {
            if (builder.hasGeneralData()) {
                MillimeterWaveLidarObject obj = builder.build();
                lidarObjectMapper.insert(obj);
                storedCount++;
                log.debug("Stored object: id={}, objectId={}", obj.getId(), obj.getObjectId());
            } else {
                log.warn("Object builder missing general data: objectId={}", builder.objectId);
            }
        }

        // 估算文件中总目标数：已存储的 + 被跳过的周期中的（按比例推算）
        totalObjectsInFile = samplingRatio > 1
                ? storedCount * samplingRatio
                : storedCount;

        log.info("Stored {} objects to database (estimated total in file: {})", storedCount, totalObjectsInFile);
        return new int[] { storedCount, totalObjectsInFile };
    }

    private int getBaseId(int canId, int sensorId) {
        // 计算基础ID
        // 基础ID计算公式：actual_can_id = base_can_id + sensor_id * 0x10
        return canId - (sensorId * 0x10);
    }

    // 数据提取辅助方法 - Motorola大端序格式
    // 物理值 = 原始值 * 解析度 + 偏移量
    
    // Object_1_General (0x60B)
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

    // Object_VrelLat: bit 40-45、53-55, 9 bits, res=0.25, offset=-64
    private Double extractVrelLat(byte[] data) {
        int raw = ((data[5] & 0x3F) << 3) | (((data[6] & 0xFF) >> 5) & 0x07);
        return raw * 0.25 - 64.0;
    }

    // Object_RCS: bit 56-63, 8 bits, res=0.5, offset=-64
    private Double extractRcs(byte[] data) {
        int raw = data[7] & 0xFF;
        return raw * 0.5 - 64.0;
    }

    // Object_3_Extended (0x60D)
    // Object_ArelLong: bit 8-15、21-23, 11 bits, res=0.01, offset=-10
    private Double extractArelLong(byte[] data) {
        int raw = ((data[1] & 0xFF) << 3) | (((data[2] & 0xFF) >> 5) & 0x07);
        return raw * 0.01 - 10.0;
    }

    // Object_ArelLat: bit 16-20、28-31, 9 bits, res=0.01, offset=-2.5
    private Double extractArelLat(byte[] data) {
        int raw = ((data[2] & 0x1F) << 4) | (((data[3] & 0xFF) >> 4) & 0x0F);
        return raw * 0.01 - 2.5;
    }

    // Object_OrientationAngle: bit 32-39、46-47, 10 bits, res=0.4, offset=-180
    private Double extractOrientationAngle(byte[] data) {
        int raw = ((data[4] & 0xFF) << 2) | (((data[5] & 0xFF) >> 6) & 0x03);
        return raw * 0.4 - 180.0;
    }

    // Object_Length: bit 48-55, 8 bits, res=0.2, offset=0
    private Double extractObjectLength(byte[] data) {
        int raw = data[6] & 0xFF;
        return raw * 0.2;
    }

    // Object_Width: bit 56-63, 8 bits, res=0.2, offset=0
    private Double extractObjectWidth(byte[] data) {
        int raw = data[7] & 0xFF;
        return raw * 0.2;
    }

    // 提取无符号8位整数
    private int extractUInt8(byte[] data, int offset) {
        return data[offset] & 0xFF;
    }
    // 提取无符号16位整数
    private int extractUInt16(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }
    // 解析二进制文件
    private List<CanFrame> parseBinFile(InputStream inputStream) throws IOException {
        List<CanFrame> frames = new ArrayList<>();
        byte[] buffer = inputStream.readAllBytes();

        int offset = 0;
        int frameSize = 17; // 4 bytes timestamp, 4 bytes canId, 1 byte dlc, 8 bytes data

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

        log.info("Parsed {} frames from binary file", frames.size());
        return frames;
    }

    // 解析日志文件
    private List<CanFrame> parseLogFile(InputStream inputStream) throws IOException {
        List<CanFrame> frames = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                try {
                    // 解析SocketCAN格式：(时间戳)接口can_id#数据
                    int parenOpen = line.indexOf('(');
                    int parenClose = line.indexOf(')');
                    if (parenOpen == -1 || parenClose == -1 || parenClose <= parenOpen) {
                        log.warn("Line {}: Missing parentheses in {}", lineNum, line);
                        continue;
                    }

                    String timestampStr = line.substring(parenOpen + 1, parenClose);
                    long timestampMs = (long) (Double.parseDouble(timestampStr) * 1000);

                    // 解析时间戳之后的剩余部分
                    String afterTimestamp = line.substring(parenClose + 1).trim();
                    String[] parts = afterTimestamp.split("\\s+");
                    if (parts.length < 2) {
                        log.warn("Line {}: Missing interface or CAN data in {}", lineNum, line);
                        continue;
                    }

                    // parts[0] = interface (e.g., "can0")
                    // parts[1] = can_id#data (e.g., "60A#2F4A5510")
                    String canIdData = parts[1];
                    int hashIndex = canIdData.indexOf('#');
                    if (hashIndex == -1) {
                        log.warn("Line {}: Missing # separator in {}", lineNum, canIdData);
                        continue;
                    }

                    String canIdStr = canIdData.substring(0, hashIndex);
                    String dataHex = canIdData.substring(hashIndex + 1);

                    int canId = Integer.parseInt(canIdStr, 16);
                    byte[] data = hexToBytes(dataHex);

                    frames.add(new CanFrame(canId, data, timestampMs));
                    log.debug("Line {}: Parsed canId=0x{}, data={}", lineNum, canIdStr, dataHex);

                } catch (Exception e) {
                    log.warn("Failed to parse line {}: {} - {}", lineNum, line, e.getMessage());
                }
            }
        }

        log.info("Parsed {} frames from log file", frames.size());
        return frames;
    }
    // 解析时间戳
    private long parseTimestamp(String s) {
        try {
            if (s.contains(".")) {
                return (long) (Double.parseDouble(s) * 1000);
            }
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return System.currentTimeMillis();
        }
    }
    // 解析十六进制或十进制字符串
    private int parseHexOrDec(String s) {
        s = s.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return Integer.parseInt(s.substring(2), 16);
        }
        return Integer.parseInt(s);
    }
    // 十六进制字符串转字节数组
    private byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    // 分页辅助
    private <T, R> PageResponse<R> toPageResponse(List<T> source, Integer page, Integer size,
            java.util.function.Function<T, R> mapper) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : size;
        int fromIndex = Math.min((safePage - 1) * safeSize, source.size());
        int toIndex = Math.min(fromIndex + safeSize, source.size());
        List<R> items = source.subList(fromIndex, toIndex).stream().map(mapper).toList();
        PageResponse<R> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal((long) source.size());
        response.setItems(items);
        return response;
    }

    private MillimeterWaveLidarScanResponse toScanResponse(MillimeterWaveLidarScan scan) {
        MillimeterWaveLidarScanResponse r = new MillimeterWaveLidarScanResponse();
        r.setId(scan.getId());
        r.setFileName(scan.getFileName());
        r.setSensorId(scan.getSensorId());
        r.setTotalFrames(scan.getTotalFrames());
        r.setObjectsStored(scan.getObjectsStored());
        r.setStatus(scan.getStatus());
        r.setCreatedAt(scan.getCreatedAt());
        return r;
    }

    private MillimeterWaveLidarFrameResponse toFrameResponse(MillimeterWaveLidarObject obj) {
        MillimeterWaveLidarFrameResponse r = new MillimeterWaveLidarFrameResponse();
        r.setId(obj.getId());
        r.setScanId(obj.getScanId());
        r.setTimestamp(obj.getTimestamp());
        r.setMeasCounter(obj.getMeasCounter());
        r.setNofObjects(obj.getNofObjects());
        r.setInterfaceVersion(obj.getInterfaceVersion());
        r.setObjectId(obj.getObjectId());
        r.setDistLong(obj.getDistLong());
        r.setDistLat(obj.getDistLat());
        r.setVrelLong(obj.getVrelLong());
        r.setVrelLat(obj.getVrelLat());
        r.setRcs(obj.getRcs());
        r.setDynProp(obj.getDynProp());
        r.setDistLongRms(obj.getDistLongRms());
        r.setDistLatRms(obj.getDistLatRms());
        r.setVrelLongRms(obj.getVrelLongRms());
        r.setVrelLatRms(obj.getVrelLatRms());
        r.setArelLongRms(obj.getArelLongRms());
        r.setArelLatRms(obj.getArelLatRms());
        r.setOrientationRms(obj.getOrientationRms());
        r.setProbOfExist(obj.getProbOfExist());
        r.setMeasState(obj.getMeasState());
        r.setArelLong(obj.getArelLong());
        r.setArelLat(obj.getArelLat());
        r.setOrientationAngle(obj.getOrientationAngle());
        r.setObjectLength(obj.getObjectLength());
        r.setObjectWidth(obj.getObjectWidth());
        r.setObjectClass(obj.getObjectClass());
        r.setCollisionWarning(obj.getCollisionWarning());
        r.setCreatedAt(obj.getCreatedAt());
        return r;
    }

    // CAN 帧
    private record CanFrame(int canId, byte[] data, long timestampMs) {}

    // LidarObject 构建器
    private static class LidarObjectBuilder {
        final Integer scanId;
        final LocalDateTime timestamp;
        final Integer measCounter;
        final Integer nofObjects;
        final Integer interfaceVersion;
        final Integer objectId;
        
        Double distLong, distLat, vrelLong, vrelLat, rcs;
        Integer dynProp;
        Integer distLongRms, distLatRms, vrelLongRms, vrelLatRms;
        Integer arelLongRms, arelLatRms, orientationRms, probOfExist, measState;
        Double arelLong, arelLat, orientationAngle, objectLength, objectWidth;
        Integer objectClass, collisionWarning;

        LidarObjectBuilder(Integer scanId, LocalDateTime timestamp, Integer measCounter,
                          Integer nofObjects, Integer interfaceVersion, Integer objectId) {
            this.scanId = scanId;
            this.timestamp = timestamp;
            this.measCounter = measCounter;
            this.nofObjects = nofObjects;
            this.interfaceVersion = interfaceVersion;
            this.objectId = objectId;
        }

        boolean hasGeneralData() {
            return distLong != null;
        }

        MillimeterWaveLidarObject build() {
            return MillimeterWaveLidarObject.builder()
                    .scanId(scanId)
                    .timestamp(timestamp)
                    .measCounter(measCounter)
                    .objectId(objectId)
                    .nofObjects(nofObjects)
                    .interfaceVersion(interfaceVersion)
                    .distLong(distLong)
                    .distLat(distLat)
                    .vrelLong(vrelLong)
                    .vrelLat(vrelLat)
                    .rcs(rcs)
                    .dynProp(dynProp)
                    .distLongRms(distLongRms)
                    .distLatRms(distLatRms)
                    .vrelLongRms(vrelLongRms)
                    .vrelLatRms(vrelLatRms)
                    .arelLongRms(arelLongRms)
                    .arelLatRms(arelLatRms)
                    .orientationRms(orientationRms)
                    .probOfExist(probOfExist)
                    .measState(measState)
                    .arelLong(arelLong)
                    .arelLat(arelLat)
                    .orientationAngle(orientationAngle)
                    .objectLength(objectLength)
                    .objectWidth(objectWidth)
                    .objectClass(objectClass)
                    .collisionWarning(collisionWarning)
                    .createdAt(LocalDateTime.now())
                    .build();
        }
    }
}

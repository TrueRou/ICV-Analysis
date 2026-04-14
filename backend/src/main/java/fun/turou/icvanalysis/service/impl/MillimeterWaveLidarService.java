package fun.turou.icvanalysis.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.MillimeterWaveLidarObjectMapper;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class MillimeterWaveLidarService implements IMillimeterWaveLidarService {

    private final MillimeterWaveLidarObjectMapper lidarObjectMapper;

    // ARS408 CAN Message IDs (base IDs without sensor offset)
    private static final int MSG_OBJ_STATUS = 0x60A;
    private static final int MSG_OBJ_GENERAL = 0x60B;
    private static final int MSG_OBJ_QUALITY = 0x60C;
    private static final int MSG_OBJ_EXTENDED = 0x60D;
    private static final int MSG_OBJ_WARNING = 0x60E;

    @Override
    public List<MillimeterWaveLidarObject> exportObjectsToJson(String sessionId) {
        return queryObjects(sessionId);
    }

    private List<MillimeterWaveLidarObject> queryObjects(String sessionId) {
        return lidarObjectMapper.selectListByQuery(QueryWrapper.create()
                .where(LIDAR_OBJECT.SESSION_ID.eq(sessionId))
                .orderBy(LIDAR_OBJECT.TIMESTAMP.asc()));
    }
    
    @Override
    @Transactional
    public Map<String, Object> importLidarFile(MultipartFile file, String sessionName,
                                               String sensorType, int sensorId) {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new ICVAnalysisException(HttpStatus.BAD_REQUEST, "File name is required");
        }

        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();

        // Generate session ID
        String sessionId = UUID.randomUUID().toString();

        List<CanFrame> frames;
        try {
            frames = switch (extension) {
                case "bin" -> parseBinFile(file.getInputStream());
                case "log" -> parseLogFile(file.getInputStream());
                default -> throw new ICVAnalysisException(HttpStatus.BAD_REQUEST, "Unsupported file format: " + extension
                        + ". Supported: .bin, .log");
            };
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read file: " + e.getMessage());
        }

        // Process frames and store to database
        int objectCount = processFrames(frames, sessionId, sensorId);

        log.info("File processed: {} frames, {} objects stored", frames.size(), objectCount);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("sessionId", sessionId);
        stats.put("sessionName", sessionName);
        stats.put("totalFrames", frames.size());
        stats.put("objectsStored", objectCount);
        stats.put("sensorType", sensorType);
        stats.put("sensorId", sensorId);
        stats.put("fileName", filename);
        stats.put("status", "processed");

        return stats;
    }


    private int processFrames(List<CanFrame> frames, String sessionId, int sensorId) {
        Map<String, LidarObjectBuilder> objectBuilders = new HashMap<>();
        int[] measCounter = new int[1];
        int[] nofObjects = new int[1];
        boolean[] hasStatus = new boolean[1];
        int storedCount = 0;

        log.info("Processing {} frames for session {}, sensorId={}", frames.size(), sessionId, sensorId);

        for (CanFrame frame : frames) {
            int baseId = getBaseId(frame.canId, sensorId);
            LocalDateTime timestamp = Instant.ofEpochMilli(frame.timestampMs)
                    .atZone(ZoneId.systemDefault()).toLocalDateTime();

            log.debug("Frame: canId=0x{}, baseId=0x{}, dataLen={}", 
                Integer.toHexString(frame.canId), Integer.toHexString(baseId), frame.data.length);

            switch (baseId) {
                case MSG_OBJ_STATUS -> {
                    // Object_0_Status (0x60A):
                    // - Object_NofObjects: bit 0-7, byte 0
                    // - Object_MeasCounter: bit 16-31, bytes 2-3 (big-endian)
                    // - Object_InterfaceVersion: bit 28-31, byte 3
                    nofObjects[0] = extractUInt8(frame.data, 0);
                    measCounter[0] = ((frame.data[2] & 0xFF) << 8) | (frame.data[3] & 0xFF);
                    hasStatus[0] = true;
                    log.debug("Status: measCounter={}, nofObjects={}", measCounter[0], nofObjects[0]);
                }
                case MSG_OBJ_GENERAL -> {
                    int objectId = extractUInt8(frame.data, 0);
                    String key = sessionId + "_" + measCounter[0] + "_" + objectId;
                    
                    Integer interfaceVersion = hasStatus[0] ? ((frame.data[3] & 0xF0) >> 4) : null;
                    LidarObjectBuilder builder = objectBuilders.computeIfAbsent(key, k ->
                        new LidarObjectBuilder(sessionId, timestamp, hasStatus[0] ? measCounter[0] : null,
                            hasStatus[0] ? nofObjects[0] : null, interfaceVersion, objectId));
                    
                    builder.distLong = extractDistLong(frame.data);
                    builder.distLat = extractDistLat(frame.data);
                    builder.vrelLong = extractVrelLong(frame.data);
                    builder.vrelLat = extractVrelLat(frame.data);
                    builder.dynProp = extractUInt8(frame.data, 6);
                    builder.rcs = extractRcs(frame.data);
                }
                case MSG_OBJ_QUALITY -> {
                    int objectId = extractUInt8(frame.data, 0);
                    String key = sessionId + "_" + measCounter[0] + "_" + objectId;
                    
                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        builder.distLongRms = extractUInt8(frame.data, 1) & 0x1F;
                        builder.distLatRms = (extractUInt8(frame.data, 1) >> 5) & 0x07;
                        builder.vrelLongRms = extractUInt8(frame.data, 2) & 0x1F;
                        builder.vrelLatRms = (extractUInt8(frame.data, 2) >> 5) & 0x07;
                        builder.arelLongRms = extractUInt8(frame.data, 4) & 0x1F;
                        builder.arelLatRms = (extractUInt8(frame.data, 4) >> 5) & 0x07;
                        builder.orientationRms = extractUInt8(frame.data, 5) & 0x1F;
                        builder.probOfExist = (extractUInt8(frame.data, 6) >> 2) & 0x07;
                        builder.measState = extractUInt8(frame.data, 6) & 0x03;
                    }
                }
                case MSG_OBJ_EXTENDED -> {
                    int objectId = extractUInt8(frame.data, 0);
                    String key = sessionId + "_" + measCounter[0] + "_" + objectId;
                    
                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        builder.arelLong = extractArelLong(frame.data);
                        builder.arelLat = extractArelLat(frame.data);
                        builder.orientationAngle = extractOrientationAngle(frame.data);
                        builder.objectLength = extractObjectLength(frame.data);
                        builder.objectWidth = extractObjectWidth(frame.data);
                        builder.objectClass = extractUInt8(frame.data, 7) & 0x07;
                    }
                }
                case MSG_OBJ_WARNING -> {
                    int objectId = extractUInt8(frame.data, 0);
                    String key = sessionId + "_" + measCounter[0] + "_" + objectId;
                    
                    LidarObjectBuilder builder = objectBuilders.get(key);
                    if (builder != null) {
                        builder.collisionWarning = extractUInt8(frame.data, 2) & 0x03;
                    }
                }
            }
        }

        // Store all complete objects
        log.info("Found {} object builders, checking for complete data", objectBuilders.size());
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

        log.info("Stored {} objects to database", storedCount);
        return storedCount;
    }

    private int getBaseId(int canId, int sensorId) {
        // ARS408 sensor ID offset is 0x10 (16) per sensor
        // Formula: actual_can_id = base_can_id + sensor_id * 0x10
        // For sensorId=0, base IDs are 0x60A-0x60E
        // For sensorId=1, IDs would be 0x61A-0x61E, etc.
        return canId - (sensorId * 0x10);
    }

    // Data extraction helpers - Motorola (Big-Endian) format
    // Physical = raw * resolution + offset
    
    // Object_1_General (0x60B)
    // Object_DistLong: bit 19-31, 13 bits, res=0.2, offset=-500
    private Double extractDistLong(byte[] data) {
        // bit 19-31: byte1[4:0] + byte2[7:3]
        int raw = ((data[1] & 0x1F) << 8 | (data[2] & 0xFF)) >> 3;
        return raw * 0.2 - 500.0;
    }

    // Object_DistLat: bit 24-34, 11 bits, res=0.2, offset=-204.6
    private Double extractDistLat(byte[] data) {
        // bit 24-34: byte2[7:0] + byte3[7:5]
        int raw = ((data[2] & 0x07) << 8 | (data[3] & 0xFF)) >> 5;
        return raw * 0.2 - 204.6;
    }

    // Object_VrelLong: bit 46-55, 10 bits, res=0.25, offset=-128
    private Double extractVrelLong(byte[] data) {
        // bit 46-55: byte5[7:6] + byte6[7:0]
        int raw = ((data[5] & 0x03) << 8 | (data[6] & 0xFF)) >> 6;
        return raw * 0.25 - 128.0;
    }

    // Object_VrelLat: bit 53-61, 9 bits, res=0.25, offset=-64
    private Double extractVrelLat(byte[] data) {
        // bit 53-61: byte6[5:0] + byte7[7:5]
        int raw = ((data[6] & 0x3F) << 8 | (data[7] & 0xFF)) >> 5;
        return raw * 0.25 - 64.0;
    }

    // Object_RCS: bit 56-63, 8 bits, res=0.5, offset=-64
    private Double extractRcs(byte[] data) {
        int raw = data[7] & 0xFF;
        return raw * 0.5 - 64.0;
    }

    // Object_3_Extended (0x60D)
    // Object_ArelLong: bit 21-31, 11 bits, res=0.01, offset=-10
    private Double extractArelLong(byte[] data) {
        // bit 21-31: byte2[7:6] + byte3[7:0]
        int raw = ((data[2] & 0x03) << 8 | (data[3] & 0xFF)) >> 6;
        return raw * 0.01 - 10.0;
    }

    // Object_ArelLat: bit 28-36, 9 bits, res=0.01, offset=-2.5
    private Double extractArelLat(byte[] data) {
        // bit 28-36: byte3[5:0] + byte4[7:4]
        int raw = ((data[3] & 0x3F) << 8 | (data[4] & 0xFF)) >> 4;
        return raw * 0.01 - 2.5;
    }

    // Object_OrientationAngle: bit 46-55, 10 bits, res=0.4, offset=-180
    private Double extractOrientationAngle(byte[] data) {
        // bit 46-55: byte5[7:6] + byte6[7:0]
        int raw = ((data[5] & 0x03) << 8 | (data[6] & 0xFF)) >> 6;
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

    private int extractUInt8(byte[] data, int offset) {
        return data[offset] & 0xFF;
    }

    private int extractUInt16(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    /**
     * Parse binary CAN log file.
     * Expected format per frame: [4 bytes timestamp_ms][4 bytes can_id][1 byte dlc][8 bytes data]
     * Total: 17 bytes per frame.
     */
    private List<CanFrame> parseBinFile(InputStream inputStream) throws IOException {
        List<CanFrame> frames = new ArrayList<>();
        byte[] buffer = inputStream.readAllBytes();

        int offset = 0;
        int frameSize = 17; // 4 + 4 + 1 + 8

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

    /**
     * Parse SocketCAN log file.
     * Expected format: "(timestamp) interface can_id#data_hex"
     * e.g., "(1768206513.958146) can0 60A#2F4A5510"
     */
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
                    // Parse SocketCAN format: (timestamp) interface can_id#data
                    int parenOpen = line.indexOf('(');
                    int parenClose = line.indexOf(')');
                    if (parenOpen == -1 || parenClose == -1 || parenClose <= parenOpen) {
                        log.warn("Line {}: Missing parentheses in {}", lineNum, line);
                        continue;
                    }

                    String timestampStr = line.substring(parenOpen + 1, parenClose);
                    long timestampMs = (long) (Double.parseDouble(timestampStr) * 1000);

                    // Get remaining part after timestamp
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

    private int parseHexOrDec(String s) {
        s = s.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return Integer.parseInt(s.substring(2), 16);
        }
        return Integer.parseInt(s);
    }

    private byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    // CAN Frame record
    private record CanFrame(int canId, byte[] data, long timestampMs) {}

    // Builder for LidarObject
    private static class LidarObjectBuilder {
        final String sessionId;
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

        LidarObjectBuilder(String sessionId, LocalDateTime timestamp, Integer measCounter,
                          Integer nofObjects, Integer interfaceVersion, Integer objectId) {
            this.sessionId = sessionId;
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
                    .sessionId(sessionId)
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

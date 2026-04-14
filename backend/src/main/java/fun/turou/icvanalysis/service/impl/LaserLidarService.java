package fun.turou.icvanalysis.service.impl;

import com.mybatisflex.core.query.QueryCondition;
import fun.turou.icvanalysis.entity.LaserLidarFrame;
import fun.turou.icvanalysis.entity.LaserLidarPoint;
import fun.turou.icvanalysis.entity.LaserLidarScan;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.LaserLidarFrameMapper;
import fun.turou.icvanalysis.mapper.LaserLidarPointMapper;
import fun.turou.icvanalysis.mapper.LaserLidarScanMapper;
import fun.turou.icvanalysis.payload.LaserLidarImportResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarPointResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.ILaserLidarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static fun.turou.icvanalysis.entity.table.LaserLidarFrameTableDef.LASER_LIDAR_FRAME;
import static fun.turou.icvanalysis.entity.table.LaserLidarPointTableDef.LASER_LIDAR_POINT;
import static fun.turou.icvanalysis.entity.table.LaserLidarScanTableDef.LASER_LIDAR_SCAN;

@Service
@RequiredArgsConstructor
public class LaserLidarService implements ILaserLidarService {
    private static final int PCAP_GLOBAL_HEADER_SIZE = 24;
    private static final int PCAP_PACKET_HEADER_SIZE = 16;
    private static final int ETHERNET_IP_UDP_HEADER_SIZE = 42;
    private static final int UDP_PAYLOAD_SIZE = 1206;
    private static final int DATA_BLOCK_COUNT = 12;
    private static final int BLOCK_SIZE = 100;
    private static final int CHANNEL_COUNT = 32;
    private static final int CHANNEL_SIZE = 3;
    private static final int DEFAULT_BATCH_SIZE = 1024;
    private static final int MSOP_SOURCE_PORT = 2369;
    private static final int MSOP_DESTINATION_PORT = 2368;
    private static final int DIFOP_SOURCE_PORT = 2368;
    private static final int DIFOP_DESTINATION_PORT = 2369;
    private static final double DISTANCE_RESOLUTION_METERS = 0.004d;
    private static final int[] VERTICAL_ANGLES = {
            -16, 0, -15, 1, -14, 2, -13, 3,
            -12, 4, -11, 5, -10, 6, -9, 7,
            -8, 8, -7, 9, -6, 10, -5, 11,
            -4, 12, -3, 13, -2, 14, -1, 15
    };
    private static final Integer DEFAULT_MAX_PACKETS = 50;

    private final LaserLidarScanMapper lidarScanMapper;
    private final LaserLidarFrameMapper lidarFrameMapper;
    private final LaserLidarPointMapper lidarPointMapper;

    @Override
    @Transactional
    public LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets) {
        validateUpload(pcapFile);
        int actualMaxPackets = maxPackets == null ? DEFAULT_MAX_PACKETS : maxPackets;
        if (actualMaxPackets <= 0) {
            throw ICVAnalysisException.BAD_REQUEST.with("maxPackets 必须大于 0");
        }

        String originalFilename = pcapFile.getOriginalFilename();
        String captureFile = (originalFilename == null || originalFilename.isBlank())
                ? "upload-" + UUID.randomUUID() + ".pcap"
                : originalFilename;

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("laser-lidar-upload-", ".pcap");
            pcapFile.transferTo(tempFile);

            DifopMetadata metadata = readFirstDifopMetadata(tempFile);
                LaserLidarScan scan = createScan(captureFile, metadata);
                ImportStats stats = importMsopPackets(tempFile, metadata, actualMaxPackets, scan, captureFile);
                scan.setEchoMode(stats.echoMode())
                    .setImportedPackets(stats.importedPackets())
                    .setImportedPoints(stats.importedPoints())
                    .setImportedFrames(stats.importedFrames())
                    .setObservedDifopPackets(stats.observedDifopPackets())
                    .setEndedAt(stats.endTime());
                lidarScanMapper.update(scan);

            LaserLidarImportResponse response = new LaserLidarImportResponse();
                response.setScanId(scan.getId());
            response.setCaptureFile(captureFile);
            response.setImportedPackets(stats.importedPackets());
            response.setImportedPoints(stats.importedPoints());
                response.setImportedFrames(stats.importedFrames());
            response.setObservedDifopPackets(stats.observedDifopPackets());
            response.setMotorRpm(metadata.motorRpm());
            response.setHorizontalCorrectionA1Deg(metadata.a1Deg());
            response.setHorizontalCorrectionA2Deg(metadata.a2Deg());
                response.setHorizontalCorrectionA3Deg(metadata.a3Deg());
                response.setHorizontalCorrectionA4Deg(metadata.a4Deg());
            response.setEchoMode(stats.echoMode());
            return response;
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("保存上传文件失败: " + e.getMessage());
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Override
    public PageResponse<LaserLidarScanResponse> listScans(String captureFile, LocalDateTime startTime, LocalDateTime endTime,
            Integer page, Integer size) {
        QueryCondition condition = null;
        if (captureFile != null && !captureFile.isBlank()) {
            condition = and(condition, LASER_LIDAR_SCAN.CAPTURE_FILE.like("%" + captureFile.trim() + "%"));
        }
        if (startTime != null) {
            condition = and(condition, LASER_LIDAR_SCAN.CREATED_AT.ge(startTime));
        }
        if (endTime != null) {
            condition = and(condition, LASER_LIDAR_SCAN.CREATED_AT.le(endTime));
        }

        List<LaserLidarScan> scans = condition == null ? lidarScanMapper.selectAll() : lidarScanMapper.selectListByCondition(condition);
        scans.sort(Comparator.comparing(LaserLidarScan::getId).reversed());
        return toPageResponse(scans, page, size, this::toScanResponse);
    }

    @Override
    public LaserLidarScanResponse getScan(Integer scanId) {
        LaserLidarScan scan = lidarScanMapper.selectOneById(scanId);
        if (scan == null) {
            throw ICVAnalysisException.NOT_FOUND.with("scan 不存在");
        }
        return toScanResponse(scan);
    }

    @Override
    public PageResponse<LaserLidarFrameResponse> listFrames(Integer scanId, Integer frameIndexStart, Integer frameIndexEnd,
            Integer page, Integer size) {
        QueryCondition condition = LASER_LIDAR_FRAME.SCAN_ID.eq(scanId);
        if (frameIndexStart != null) {
            condition = and(condition, LASER_LIDAR_FRAME.FRAME_INDEX.ge(frameIndexStart));
        }
        if (frameIndexEnd != null) {
            condition = and(condition, LASER_LIDAR_FRAME.FRAME_INDEX.le(frameIndexEnd));
        }
        List<LaserLidarFrame> frames = lidarFrameMapper.selectListByCondition(condition);
        frames.sort(Comparator.comparing(LaserLidarFrame::getFrameIndex));
        return toPageResponse(frames, page, size, this::toFrameResponse);
    }

    @Override
    public PageResponse<LaserLidarPointResponse> listPoints(Integer scanId, Integer frameId, Integer channelIndex,
            LocalDateTime startTime, LocalDateTime endTime, Integer page, Integer size) {
        QueryCondition condition = null;
        if (scanId != null) {
            condition = and(condition, LASER_LIDAR_POINT.SCAN_ID.eq(scanId));
        }
        if (frameId != null) {
            condition = and(condition, LASER_LIDAR_POINT.FRAME_ID.eq(frameId));
        }
        if (channelIndex != null) {
            condition = and(condition, LASER_LIDAR_POINT.CHANNEL_INDEX.eq(channelIndex));
        }
        if (startTime != null) {
            condition = and(condition, LASER_LIDAR_POINT.FIRING_TIME_UTC.ge(startTime));
        }
        if (endTime != null) {
            condition = and(condition, LASER_LIDAR_POINT.FIRING_TIME_UTC.le(endTime));
        }

        List<LaserLidarPoint> points = condition == null ? lidarPointMapper.selectAll() : lidarPointMapper.selectListByCondition(condition);
        points.sort(Comparator.comparing(LaserLidarPoint::getId).reversed());
        return toPageResponse(points, page, size, this::toPointResponse);
    }

    private void validateUpload(MultipartFile pcapFile) {
        if (pcapFile == null || pcapFile.isEmpty()) {
            throw ICVAnalysisException.BAD_REQUEST.with("请上传 PCAP 文件");
        }
        String filename = pcapFile.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            throw ICVAnalysisException.BAD_REQUEST.with("上传文件名不能为空");
        }
        String lower = filename.toLowerCase();
        if (!lower.endsWith(".pcap") && !lower.endsWith(".pcapng")) {
            throw ICVAnalysisException.BAD_REQUEST.with("仅支持上传 .pcap 或 .pcapng 文件");
        }
    }

    private DifopMetadata readFirstDifopMetadata(Path pcapPath) {
        try (InputStream inputStream = new BufferedInputStream(Files.newInputStream(pcapPath))) {
            skipFully(inputStream, PCAP_GLOBAL_HEADER_SIZE);
            while (true) {
                PacketHeader packetHeader = readPacketHeader(inputStream);
                byte[] packetBytes = readPacketBytes(inputStream, packetHeader.includedLength());
                if (packetBytes.length < ETHERNET_IP_UDP_HEADER_SIZE + UDP_PAYLOAD_SIZE) {
                    continue;
                }
                int sourcePort = readUnsignedShortBigEndian(packetBytes, 34);
                int destinationPort = readUnsignedShortBigEndian(packetBytes, 36);
                if (sourcePort != DIFOP_SOURCE_PORT || destinationPort != DIFOP_DESTINATION_PORT) {
                    continue;
                }
                byte[] payload = slicePayload(packetBytes);
                return parseDifop(payload);
            }
        } catch (EOFException e) {
            throw ICVAnalysisException.NOT_FOUND.with("PCAP 中未找到设备信息包(DIFOP)");
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("读取 PCAP 失败: " + e.getMessage());
        }
    }

    private LaserLidarScan createScan(String captureFile, DifopMetadata metadata) {
        LaserLidarScan scan = LaserLidarScan.create()
                .setCaptureFile(captureFile)
                .setMotorRpm(metadata.motorRpm())
                .setHorizontalCorrectionA1Deg(metadata.a1Deg())
                .setHorizontalCorrectionA2Deg(metadata.a2Deg())
                .setHorizontalCorrectionA3Deg(metadata.a3Deg())
                .setHorizontalCorrectionA4Deg(metadata.a4Deg())
                .setImportedPackets(0)
                .setImportedPoints(0)
                .setImportedFrames(0)
                .setObservedDifopPackets(0)
                .setStartedAt(LocalDateTime.now())
                .setCreatedAt(LocalDateTime.now());
        lidarScanMapper.insertSelective(scan);
        return scan;
    }

    private ImportStats importMsopPackets(Path pcapPath, DifopMetadata metadata, int maxPackets, LaserLidarScan scan,
            String captureFile) {
        int importedPackets = 0;
        int importedPoints = 0;
        int importedFrames = 0;
        int observedDifopPackets = 0;
        String echoMode = "UNKNOWN";
        LocalDateTime endTime = null;
        List<LaserLidarPoint> pointBatch = new ArrayList<>(DEFAULT_BATCH_SIZE);

        try (InputStream inputStream = new BufferedInputStream(Files.newInputStream(pcapPath))) {
            skipFully(inputStream, PCAP_GLOBAL_HEADER_SIZE);
            int packetIndex = 0;
            while (importedPackets < maxPackets) {
                PacketHeader packetHeader = readPacketHeader(inputStream);
                byte[] packetBytes = readPacketBytes(inputStream, packetHeader.includedLength());
                if (packetBytes.length < ETHERNET_IP_UDP_HEADER_SIZE + UDP_PAYLOAD_SIZE) {
                    continue;
                }
                int sourcePort = readUnsignedShortBigEndian(packetBytes, 34);
                int destinationPort = readUnsignedShortBigEndian(packetBytes, 36);
                if (sourcePort == DIFOP_SOURCE_PORT && destinationPort == DIFOP_DESTINATION_PORT) {
                    observedDifopPackets++;
                    continue;
                }
                if (sourcePort != MSOP_SOURCE_PORT || destinationPort != MSOP_DESTINATION_PORT) {
                    continue;
                }

                byte[] payload = slicePayload(packetBytes);
                echoMode = resolveEchoMode(Byte.toUnsignedInt(payload[1204]));
        PacketPersistResult result = persistMsopPacket(packetBytes, payload, packetHeader, packetIndex, metadata,
            scan.getId(), captureFile, pointBatch);
        importedPoints += result.pointCount();
        importedFrames++;
        endTime = result.packetUtcTime() != null ? result.packetUtcTime() : endTime;
                importedPackets++;
                packetIndex++;

        flushPointBatch(pointBatch, false);
            }
        flushPointBatch(pointBatch, true);
        } catch (EOFException ignored) {
        flushPointBatch(pointBatch, true);
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("解析 PCAP 失败: " + e.getMessage());
        }

    return new ImportStats(importedPackets, importedPoints, importedFrames, observedDifopPackets, echoMode, endTime);
    }

    private PacketPersistResult persistMsopPacket(byte[] packetBytes, byte[] payload, PacketHeader packetHeader,
        int packetIndex, DifopMetadata metadata, Integer scanId, String captureFile, List<LaserLidarPoint> pointBatch) {
        PacketContext packetContext = buildPacketContext(packetBytes, payload, packetHeader, metadata);
    boolean dualEcho = "DUAL".equals(packetContext.echoMode());

    double frameAzimuthStart = normalizeAzimuth(
        readUnsignedShortLittleEndian(payload, 2) / 100.0d + resolveHorizontalCorrection(0, metadata));
    int lastBlockOffset = (DATA_BLOCK_COUNT - 1) * BLOCK_SIZE;
    int lastAzimuthRaw = readUnsignedShortLittleEndian(payload, lastBlockOffset + 2);
    int nextLastAzimuthRaw = resolveNextAzimuthRaw(payload, DATA_BLOCK_COUNT - 1, lastAzimuthRaw, dualEcho);
    double lastAzimuthStep = normalizedAzimuthDiff(lastAzimuthRaw, nextLastAzimuthRaw) / (double) CHANNEL_COUNT;
    double frameAzimuthEnd = normalizeAzimuth(
        ((lastAzimuthRaw + lastAzimuthStep * (CHANNEL_COUNT - 1)) / 100.0d)
            + resolveHorizontalCorrection(CHANNEL_COUNT - 1, metadata));

    LaserLidarFrame frame = LaserLidarFrame.create()
        .setScanId(scanId)
        .setFrameIndex(packetIndex)
        .setPacketIndex(packetIndex)
        .setPointCount(DATA_BLOCK_COUNT * CHANNEL_COUNT)
        .setPacketUtcTime(packetContext.packetUtcTime())
        .setPcapTimestamp(packetContext.pcapTimestamp())
        .setAzimuthStartDeg(frameAzimuthStart)
        .setAzimuthEndDeg(frameAzimuthEnd)
        .setCreatedAt(LocalDateTime.now());
    lidarFrameMapper.insertSelective(frame);

        int points = 0;
        for (int blockIndex = 0; blockIndex < DATA_BLOCK_COUNT; blockIndex++) {
            int blockOffset = blockIndex * BLOCK_SIZE;
            validateBlockFlag(payload, blockOffset, packetIndex, blockIndex);
            int currentAzimuthRaw = readUnsignedShortLittleEndian(payload, blockOffset + 2);
        int nextAzimuthRaw = resolveNextAzimuthRaw(payload, blockIndex, currentAzimuthRaw, dualEcho);
            double azimuthStep = normalizedAzimuthDiff(currentAzimuthRaw, nextAzimuthRaw) / (double) CHANNEL_COUNT;
        int returnIndex = dualEcho ? (blockIndex % 2) + 1 : 1;

        double blockEndOffsetUs = dualEcho
            ? (6 - (blockIndex / 2 + 1)) * 49.152d
            : (12 - (blockIndex + 1)) * 49.152d;

            for (int channelIndex = 0; channelIndex < CHANNEL_COUNT; channelIndex++) {
                int channelOffset = blockOffset + 4 + channelIndex * CHANNEL_SIZE;
                int rawDistance = readUnsignedShortLittleEndian(payload, channelOffset);
                int intensity = Byte.toUnsignedInt(payload[channelOffset + 2]);
                double distanceMeters = rawDistance * DISTANCE_RESOLUTION_METERS;
                double relativeAzimuthDeg = normalizeAzimuth((currentAzimuthRaw + azimuthStep * channelIndex) / 100.0d);
                double horizontalCorrectionDeg = resolveHorizontalCorrection(channelIndex, metadata);
                double correctedAzimuthDeg = normalizeAzimuth(relativeAzimuthDeg + horizontalCorrectionDeg);
                double verticalAngleDeg = VERTICAL_ANGLES[channelIndex];
                Point3d point3d = convertToCartesian(distanceMeters, verticalAngleDeg, correctedAzimuthDeg);
        double firingOffsetUs = blockEndOffsetUs + (CHANNEL_COUNT - 1 - channelIndex) * 1.536d;
        LocalDateTime firingTimeUtc = resolveFiringTime(packetContext.packetUtcTime(), firingOffsetUs);

                LaserLidarPoint point = LaserLidarPoint.create()
            .setScanId(scanId)
            .setFrameId(frame.getId())
                        .setCaptureFile(captureFile)
                        .setSourceIp(packetContext.sourceIp())
                        .setDestinationIp(packetContext.destinationIp())
                        .setPacketIndex(packetIndex)
                        .setBlockIndex(blockIndex)
                        .setChannelIndex(channelIndex)
                        .setReturnIndex(returnIndex)
                        .setEchoMode(packetContext.echoMode())
                        .setDeviceTimestampUs(packetContext.deviceTimestampUs())
                        .setPacketUtcTime(packetContext.packetUtcTime())
                        .setPcapTimestamp(packetContext.pcapTimestamp())
                        .setFiringTimeUtc(firingTimeUtc)
                        .setChannelFiringOffsetUs(firingOffsetUs)
                        .setRawDistance(rawDistance)
                        .setDistanceMeters(distanceMeters)
                        .setIntensity(intensity)
                        .setRelativeAzimuthDeg(relativeAzimuthDeg)
                        .setHorizontalCorrectionDeg(horizontalCorrectionDeg)
                        .setCorrectedAzimuthDeg(correctedAzimuthDeg)
                        .setVerticalAngleDeg(verticalAngleDeg)
                        .setXMeters(point3d.x())
                        .setYMeters(point3d.y())
                        .setZMeters(point3d.z())
                        .setCreatedAt(LocalDateTime.now());
                pointBatch.add(point);
                points++;
            }
        }
        return new PacketPersistResult(points, packetContext.packetUtcTime());
    }

    private void flushPointBatch(List<LaserLidarPoint> pointBatch, boolean force) {
        if (pointBatch.isEmpty()) {
            return;
        }
        if (!force && pointBatch.size() < DEFAULT_BATCH_SIZE) {
            return;
        }
        lidarPointMapper.insertBatch(pointBatch);
        pointBatch.clear();
    }

    private PacketContext buildPacketContext(byte[] packetBytes, byte[] payload, PacketHeader packetHeader,
            DifopMetadata metadata) {
        long deviceTimestampUs = Integer.toUnsignedLong(readIntLittleEndian(payload, 1200));
        String echoMode = resolveEchoMode(Byte.toUnsignedInt(payload[1204]));
        return new PacketContext(
                resolveIpv4(packetBytes, 26),
                resolveIpv4(packetBytes, 30),
                deviceTimestampUs,
                resolvePacketUtcTime(deviceTimestampUs, metadata.utcDateTime()),
                LocalDateTime.ofInstant(
                        Instant.ofEpochSecond(packetHeader.timestampSeconds(), packetHeader.timestampMicros() * 1000L),
                        ZoneOffset.UTC),
                echoMode);
    }

    private DifopMetadata parseDifop(byte[] payload) {
        if (!matches(payload, 0, new byte[] {(byte) 0xA5, (byte) 0xFF, 0x00, 0x5A, 0x11, 0x11, 0x55, 0x55})) {
            throw ICVAnalysisException.BAD_REQUEST.with("DIFOP 包头不符合 C32 协议");
        }
        if (!matches(payload, 1204, new byte[] {0x0F, (byte) 0xF0})) {
            throw ICVAnalysisException.BAD_REQUEST.with("DIFOP 包尾不符合 C32 协议");
        }

        int motorRpm = readUnsignedShortBigEndian(payload, 8);
        LocalDateTime utcDateTime = parseUtc(payload, 52);
        double a1 = readUnsignedShortBigEndian(payload, 186) / 100.0d;
        double a3 = readUnsignedShortBigEndian(payload, 188) / 100.0d;
        double a2 = readUnsignedShortBigEndian(payload, 190) / 100.0d;
        double a4 = readUnsignedShortBigEndian(payload, 192) / 100.0d;
        return new DifopMetadata(motorRpm, utcDateTime, a1, a2, a3, a4);
    }

    private LocalDateTime parseUtc(byte[] payload, int offset) {
        int year = 2000 + Byte.toUnsignedInt(payload[offset]);
        int month = Byte.toUnsignedInt(payload[offset + 1]);
        int day = Byte.toUnsignedInt(payload[offset + 2]);
        int hour = Byte.toUnsignedInt(payload[offset + 3]);
        int minute = Byte.toUnsignedInt(payload[offset + 4]);
        int second = Byte.toUnsignedInt(payload[offset + 5]);
        if (month == 0 || day == 0) {
            return null;
        }
        return LocalDateTime.of(LocalDate.of(year, month, day), LocalTime.of(hour, minute, second));
    }

    private LocalDateTime resolvePacketUtcTime(long deviceTimestampUs, LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }
        if (deviceTimestampUs < 1_000_000L) {
            return utcDateTime.withNano(0).plusNanos(deviceTimestampUs * 1_000L);
        }
        if (deviceTimestampUs < 3_600_000_000L) {
            return utcDateTime.withMinute(0).withSecond(0).withNano(0).plusNanos(deviceTimestampUs * 1_000L);
        }
        return utcDateTime;
    }

    private double resolveHorizontalCorrection(int channelIndex, DifopMetadata metadata) {
        boolean rightColumn = channelIndex % 2 == 0;
        boolean innerSide = (channelIndex / 2) % 2 == 1;
        if (rightColumn) {
            return innerSide ? metadata.a4Deg() : metadata.a2Deg();
        }
        return innerSide ? metadata.a3Deg() : metadata.a1Deg();
    }

    private Point3d convertToCartesian(double distanceMeters, double verticalAngleDeg, double horizontalAngleDeg) {
        double verticalRadians = Math.toRadians(verticalAngleDeg);
        double horizontalRadians = Math.toRadians(horizontalAngleDeg);
        double x = distanceMeters * Math.cos(verticalRadians) * Math.cos(horizontalRadians);
        double y = distanceMeters * Math.cos(verticalRadians) * Math.sin(horizontalRadians);
        double z = distanceMeters * Math.sin(verticalRadians);
        return new Point3d(x, y, z);
    }

    private int resolveNextAzimuthRaw(byte[] payload, int blockIndex, int currentAzimuthRaw, boolean dualEcho) {
        if (dualEcho) {
            int currentPairIndex = blockIndex / 2;
            int nextPairBlock = (currentPairIndex + 1) * 2;
            if (nextPairBlock < DATA_BLOCK_COUNT) {
                return readUnsignedShortLittleEndian(payload, nextPairBlock * BLOCK_SIZE + 2);
            }
            int previousPairBlock = (currentPairIndex - 1) * 2;
            if (previousPairBlock >= 0) {
                int previousAzimuthRaw = readUnsignedShortLittleEndian(payload, previousPairBlock * BLOCK_SIZE + 2);
                return normalizeAzimuthRaw(currentAzimuthRaw + normalizedAzimuthDiff(previousAzimuthRaw, currentAzimuthRaw));
            }
            return currentAzimuthRaw;
        }
        if (blockIndex < DATA_BLOCK_COUNT - 1) {
            return readUnsignedShortLittleEndian(payload, (blockIndex + 1) * BLOCK_SIZE + 2);
        }
        if (blockIndex > 0) {
            int previousAzimuthRaw = readUnsignedShortLittleEndian(payload, (blockIndex - 1) * BLOCK_SIZE + 2);
            return normalizeAzimuthRaw(currentAzimuthRaw + normalizedAzimuthDiff(previousAzimuthRaw, currentAzimuthRaw));
        }
        return currentAzimuthRaw;
    }

    private double normalizedAzimuthDiff(int currentAzimuthRaw, int nextAzimuthRaw) {
        int diff = nextAzimuthRaw - currentAzimuthRaw;
        if (diff < 0) {
            diff += 36000;
        }
        return diff;
    }

    private double normalizeAzimuth(double degrees) {
        double normalized = degrees % 360.0d;
        return normalized < 0 ? normalized + 360.0d : normalized;
    }

    private int normalizeAzimuthRaw(double raw) {
        int normalized = (int) Math.round(raw) % 36000;
        return normalized < 0 ? normalized + 36000 : normalized;
    }

    private void validateBlockFlag(byte[] payload, int blockOffset, int packetIndex, int blockIndex) {
        if (Byte.toUnsignedInt(payload[blockOffset]) != 0xFF || Byte.toUnsignedInt(payload[blockOffset + 1]) != 0xEE) {
            throw ICVAnalysisException.BAD_REQUEST.with(
                    "MSOP 数据块标志非法: packet=" + packetIndex + ", block=" + blockIndex);
        }
    }

    private byte[] slicePayload(byte[] packetBytes) {
        byte[] payload = new byte[UDP_PAYLOAD_SIZE];
        System.arraycopy(packetBytes, ETHERNET_IP_UDP_HEADER_SIZE, payload, 0, UDP_PAYLOAD_SIZE);
        return payload;
    }

    private PacketHeader readPacketHeader(InputStream inputStream) throws IOException {
        byte[] header = readFully(inputStream, PCAP_PACKET_HEADER_SIZE);
        return new PacketHeader(
                readIntLittleEndian(header, 0) & 0xffffffffL,
                readIntLittleEndian(header, 4) & 0xffffffffL,
                readIntLittleEndian(header, 8),
                readIntLittleEndian(header, 12));
    }

    private byte[] readPacketBytes(InputStream inputStream, int length) throws IOException {
        return readFully(inputStream, length);
    }

    private byte[] readFully(InputStream inputStream, int length) throws IOException {
        byte[] bytes = new byte[length];
        int offset = 0;
        while (offset < length) {
            int read = inputStream.read(bytes, offset, length - offset);
            if (read < 0) {
                throw new EOFException();
            }
            offset += read;
        }
        return bytes;
    }

    private void skipFully(InputStream inputStream, int length) throws IOException {
        long skipped = 0;
        while (skipped < length) {
            long current = inputStream.skip(length - skipped);
            if (current <= 0) {
                if (inputStream.read() == -1) {
                    throw new EOFException();
                }
                current = 1;
            }
            skipped += current;
        }
    }

    private boolean matches(byte[] source, int offset, byte[] expected) {
        for (int i = 0; i < expected.length; i++) {
            if (source[offset + i] != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private String resolveIpv4(byte[] packetBytes, int offset) {
        byte[] address = new byte[4];
        System.arraycopy(packetBytes, offset, address, 0, 4);
        try {
            return InetAddress.getByAddress(address).getHostAddress();
        } catch (UnknownHostException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("解析 IP 地址失败");
        }
    }

    private String resolveEchoMode(int factoryByte) {
        return switch (factoryByte) {
            case 0x37 -> "STRONGEST";
            case 0x38 -> "LAST";
            case 0x39 -> "DUAL";
            default -> "UNKNOWN";
        };
    }

    private int readUnsignedShortLittleEndian(byte[] bytes, int offset) {
        return Byte.toUnsignedInt(bytes[offset]) | (Byte.toUnsignedInt(bytes[offset + 1]) << 8);
    }

    private int readUnsignedShortBigEndian(byte[] bytes, int offset) {
        return (Byte.toUnsignedInt(bytes[offset]) << 8) | Byte.toUnsignedInt(bytes[offset + 1]);
    }

    private int readIntLittleEndian(byte[] bytes, int offset) {
        return Byte.toUnsignedInt(bytes[offset])
                | (Byte.toUnsignedInt(bytes[offset + 1]) << 8)
                | (Byte.toUnsignedInt(bytes[offset + 2]) << 16)
                | (Byte.toUnsignedInt(bytes[offset + 3]) << 24);
    }

    private LocalDateTime resolveFiringTime(LocalDateTime packetUtcTime, double firingOffsetUs) {
        if (packetUtcTime == null) {
            return null;
        }
        long nanosOffset = Math.round(firingOffsetUs * 1_000d);
        return packetUtcTime.minusNanos(nanosOffset);
    }

    private QueryCondition and(QueryCondition source, QueryCondition next) {
        if (source == null) {
            return next;
        }
        if (next == null) {
            return source;
        }
        return source.and(next);
    }

    private LaserLidarScanResponse toScanResponse(LaserLidarScan scan) {
        LaserLidarScanResponse response = new LaserLidarScanResponse();
        response.setId(scan.getId());
        response.setCaptureFile(scan.getCaptureFile());
        response.setMotorRpm(scan.getMotorRpm());
        response.setEchoMode(scan.getEchoMode());
        response.setHorizontalCorrectionA1Deg(scan.getHorizontalCorrectionA1Deg());
        response.setHorizontalCorrectionA2Deg(scan.getHorizontalCorrectionA2Deg());
        response.setHorizontalCorrectionA3Deg(scan.getHorizontalCorrectionA3Deg());
        response.setHorizontalCorrectionA4Deg(scan.getHorizontalCorrectionA4Deg());
        response.setImportedPackets(scan.getImportedPackets());
        response.setImportedPoints(scan.getImportedPoints());
        response.setImportedFrames(scan.getImportedFrames());
        response.setObservedDifopPackets(scan.getObservedDifopPackets());
        response.setStartedAt(scan.getStartedAt());
        response.setEndedAt(scan.getEndedAt());
        response.setCreatedAt(scan.getCreatedAt());
        return response;
    }

    private LaserLidarFrameResponse toFrameResponse(LaserLidarFrame frame) {
        LaserLidarFrameResponse response = new LaserLidarFrameResponse();
        response.setId(frame.getId());
        response.setScanId(frame.getScanId());
        response.setFrameIndex(frame.getFrameIndex());
        response.setPacketIndex(frame.getPacketIndex());
        response.setPointCount(frame.getPointCount());
        response.setPacketUtcTime(frame.getPacketUtcTime());
        response.setPcapTimestamp(frame.getPcapTimestamp());
        response.setAzimuthStartDeg(frame.getAzimuthStartDeg());
        response.setAzimuthEndDeg(frame.getAzimuthEndDeg());
        response.setCreatedAt(frame.getCreatedAt());
        return response;
    }

    private LaserLidarPointResponse toPointResponse(LaserLidarPoint point) {
        LaserLidarPointResponse response = new LaserLidarPointResponse();
        response.setId(point.getId());
        response.setScanId(point.getScanId());
        response.setFrameId(point.getFrameId());
        response.setPacketIndex(point.getPacketIndex());
        response.setBlockIndex(point.getBlockIndex());
        response.setChannelIndex(point.getChannelIndex());
        response.setReturnIndex(point.getReturnIndex());
        response.setEchoMode(point.getEchoMode());
        response.setDeviceTimestampUs(point.getDeviceTimestampUs());
        response.setPacketUtcTime(point.getPacketUtcTime());
        response.setFiringTimeUtc(point.getFiringTimeUtc());
        response.setRawDistance(point.getRawDistance());
        response.setDistanceMeters(point.getDistanceMeters());
        response.setIntensity(point.getIntensity());
        response.setRelativeAzimuthDeg(point.getRelativeAzimuthDeg());
        response.setHorizontalCorrectionDeg(point.getHorizontalCorrectionDeg());
        response.setCorrectedAzimuthDeg(point.getCorrectedAzimuthDeg());
        response.setVerticalAngleDeg(point.getVerticalAngleDeg());
        response.setXMeters(point.getXMeters());
        response.setYMeters(point.getYMeters());
        response.setZMeters(point.getZMeters());
        return response;
    }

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

    private record PacketHeader(long timestampSeconds, long timestampMicros, int includedLength, int originalLength) {
    }

        private record DifopMetadata(int motorRpm, LocalDateTime utcDateTime, double a1Deg, double a2Deg, double a3Deg,
            double a4Deg) {
    }

    private record PacketContext(String sourceIp, String destinationIp, long deviceTimestampUs,
            LocalDateTime packetUtcTime, LocalDateTime pcapTimestamp, String echoMode) {
    }

    private record Point3d(double x, double y, double z) {
    }

    private record ImportStats(int importedPackets, int importedPoints, int importedFrames, int observedDifopPackets,
            String echoMode, LocalDateTime endTime) {
    }

    private record PacketPersistResult(int pointCount, LocalDateTime packetUtcTime) {
    }
}

package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.LidarPoint;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.LidarPointMapper;
import fun.turou.icvanalysis.payload.common.LidarImportResponse;
import fun.turou.icvanalysis.service.ILidarImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LidarImportService implements ILidarImportService {
    private static final int PCAP_GLOBAL_HEADER_SIZE = 24;
    private static final int PCAP_PACKET_HEADER_SIZE = 16;
    private static final int ETHERNET_IP_UDP_HEADER_SIZE = 42;
    private static final int UDP_PAYLOAD_SIZE = 1206;
    private static final int DATA_BLOCK_COUNT = 12;
    private static final int BLOCK_SIZE = 100;
    private static final int CHANNEL_COUNT = 32;
    private static final int CHANNEL_SIZE = 3;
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

    private final LidarPointMapper lidarPointMapper;

    @Value("${icvanalysis.lidar.default-max-packets:50}")
    private Integer defaultMaxPackets;

    @Override
    @Transactional
    public LidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets) {
        validateUpload(pcapFile);
        int actualMaxPackets = maxPackets == null ? defaultMaxPackets : maxPackets;
        if (actualMaxPackets <= 0) {
            throw ICVAnalysisException.BAD_REQUEST.with("maxPackets 必须大于 0");
        }

        String originalFilename = pcapFile.getOriginalFilename();
        String captureFile = (originalFilename == null || originalFilename.isBlank())
                ? "upload-" + UUID.randomUUID() + ".pcap"
                : originalFilename;

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("lidar-upload-", ".pcap");
            pcapFile.transferTo(tempFile);

            DifopMetadata metadata = readFirstDifopMetadata(tempFile);
            ImportStats stats = importMsopPackets(tempFile, metadata, actualMaxPackets, captureFile);

            LidarImportResponse response = new LidarImportResponse();
            response.setCaptureFile(captureFile);
            response.setImportedPackets(stats.importedPackets());
            response.setImportedPoints(stats.importedPoints());
            response.setObservedDifopPackets(stats.observedDifopPackets());
            response.setMotorRpm(metadata.motorRpm());
            response.setHorizontalCorrectionA1Deg(metadata.a1Deg());
            response.setHorizontalCorrectionA2Deg(metadata.a2Deg());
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

    private ImportStats importMsopPackets(Path pcapPath, DifopMetadata metadata, int maxPackets, String captureFile) {
        int importedPackets = 0;
        int importedPoints = 0;
        int observedDifopPackets = 0;
        String echoMode = "UNKNOWN";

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
                importedPoints += persistMsopPacket(packetBytes, payload, packetHeader, packetIndex, metadata,
                        captureFile);
                importedPackets++;
                packetIndex++;
            }
        } catch (EOFException ignored) {
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("解析 PCAP 失败: " + e.getMessage());
        }

        return new ImportStats(importedPackets, importedPoints, observedDifopPackets, echoMode);
    }

    private int persistMsopPacket(byte[] packetBytes, byte[] payload, PacketHeader packetHeader, int packetIndex,
            DifopMetadata metadata, String captureFile) {
        PacketContext packetContext = buildPacketContext(packetBytes, payload, packetHeader, metadata);
        int points = 0;
        for (int blockIndex = 0; blockIndex < DATA_BLOCK_COUNT; blockIndex++) {
            int blockOffset = blockIndex * BLOCK_SIZE;
            validateBlockFlag(payload, blockOffset, packetIndex, blockIndex);
            int currentAzimuthRaw = readUnsignedShortLittleEndian(payload, blockOffset + 2);
            int nextAzimuthRaw = resolveNextAzimuthRaw(payload, blockIndex, currentAzimuthRaw);
            double azimuthStep = normalizedAzimuthDiff(currentAzimuthRaw, nextAzimuthRaw) / (double) CHANNEL_COUNT;
            int returnIndex = packetContext.echoMode().equals("DUAL") ? (blockIndex % 2) + 1 : 1;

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

                LidarPoint point = LidarPoint.create()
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
                        .setRawDistance(rawDistance)
                        .setDistanceMeters(distanceMeters)
                        .setIntensity(intensity)
                        .setRelativeAzimuthDeg(relativeAzimuthDeg)
                        .setCorrectedAzimuthDeg(correctedAzimuthDeg)
                        .setVerticalAngleDeg(verticalAngleDeg)
                        .setXMeters(point3d.x())
                        .setYMeters(point3d.y())
                        .setZMeters(point3d.z())
                        .setCreatedAt(LocalDateTime.now());
                lidarPointMapper.insertSelective(point);
                points++;
            }
        }
        return points;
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
        double a2 = readUnsignedShortBigEndian(payload, 190) / 100.0d;
        return new DifopMetadata(motorRpm, utcDateTime, a1, a2);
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
        return channelIndex % 2 == 0 ? metadata.a2Deg() : metadata.a1Deg();
    }

    private Point3d convertToCartesian(double distanceMeters, double verticalAngleDeg, double horizontalAngleDeg) {
        double verticalRadians = Math.toRadians(verticalAngleDeg);
        double horizontalRadians = Math.toRadians(horizontalAngleDeg);
        double x = distanceMeters * Math.cos(verticalRadians) * Math.cos(horizontalRadians);
        double y = distanceMeters * Math.cos(verticalRadians) * Math.sin(horizontalRadians);
        double z = distanceMeters * Math.sin(verticalRadians);
        return new Point3d(x, y, z);
    }

    private int resolveNextAzimuthRaw(byte[] payload, int blockIndex, int currentAzimuthRaw) {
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

    private record PacketHeader(long timestampSeconds, long timestampMicros, int includedLength, int originalLength) {
    }

    private record DifopMetadata(int motorRpm, LocalDateTime utcDateTime, double a1Deg, double a2Deg) {
    }

    private record PacketContext(String sourceIp, String destinationIp, long deviceTimestampUs,
            LocalDateTime packetUtcTime, LocalDateTime pcapTimestamp, String echoMode) {
    }

    private record Point3d(double x, double y, double z) {
    }

    private record ImportStats(int importedPackets, int importedPoints, int observedDifopPackets, String echoMode) {
    }
}

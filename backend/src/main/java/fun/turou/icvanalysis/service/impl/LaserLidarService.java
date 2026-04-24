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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static fun.turou.icvanalysis.entity.table.LaserLidarFrameTableDef.LASER_LIDAR_FRAME;
import static fun.turou.icvanalysis.entity.table.LaserLidarPointTableDef.LASER_LIDAR_POINT;
import static fun.turou.icvanalysis.entity.table.LaserLidarScanTableDef.LASER_LIDAR_SCAN;

@Service
@RequiredArgsConstructor
public class LaserLidarService implements ILaserLidarService {
    private static final int PCAP_GLOBAL_HEADER_SIZE = 24;
    private static final int ETHERNET_IP_UDP_HEADER_SIZE = 42;
    private static final int UDP_PAYLOAD_SIZE = 1206;
    private static final int DATA_BLOCK_COUNT = 12;
    private static final int BLOCK_SIZE = 100;
    private static final int CHANNEL_COUNT = 32;
    private static final double BASE_VOXEL = 0.1d;
    private static final double DISTANCE_SCALE = 0.005d;
    private static final int DEFAULT_BATCH_SIZE = 1024;
    private static final double DISTANCE_RESOLUTION = 0.01d;
    private static final double MIN_DISTANCE = 1.0d;
    private static final double MAX_DISTANCE = 200.0d;
    private static final int[] VERTICAL_ANGLES = {
            -16, 0, -15, 1, -14, 2, -13, 3,
            -12, 4, -11, 5, -10, 6, -9, 7,
            -8, 8, -7, 9, -6, 10, -5, 11,
            -4, 12, -3, 13, -2, 14, -1, 15
    };
    private static final double[] V_SIN = new double[32];
    private static final double[] V_COS = new double[32];

    static {
        for (int i = 0; i < 32; i++) {
            double rad = Math.toRadians(VERTICAL_ANGLES[i]);
            V_SIN[i] = Math.sin(rad);
            V_COS[i] = Math.cos(rad);
        }
    }

    private final LaserLidarScanMapper lidarScanMapper;
    private final LaserLidarFrameMapper lidarFrameMapper;
    private final LaserLidarPointMapper lidarPointMapper;

    @Override
    @Transactional
    public LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer downsampleRatio) {
        validateUpload(pcapFile);
        int ratio = downsampleRatio == null || downsampleRatio < 1 ? 1 : downsampleRatio;

        String originalFilename = pcapFile.getOriginalFilename();
        String captureFile = (originalFilename == null || originalFilename.isBlank())
                ? "upload-" + UUID.randomUUID() + ".pcap"
                : originalFilename;

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("laser-lidar-upload-", ".pcap");
            pcapFile.transferTo(tempFile);
            ImportResult result = parsePcap(tempFile, captureFile, ratio);
            return result.toResponse();
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("保存上传文件失败: " + e.getMessage());
        } finally {
            if (tempFile != null) {
                try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
            }
        }
    }

    private ImportResult parsePcap(Path pcapPath, String captureFile, int ratio) {
        LaserLidarScan scan = LaserLidarScan.create()
                .setCaptureFile(captureFile)
                .setDownsampleRatio(ratio)
                .setImportedFrames(0)
                .setImportedPoints(0)
                .setCreatedAt(LocalDateTime.now());
        lidarScanMapper.insertSelective(scan);

        int frameIndex = 0;
        double lastAzimuth = -1.0;
        int totalImportedPoints = 0;
        Map<Integer, FrameAccumulator> frameAccumulators = new HashMap<>();

        try (InputStream is = new BufferedInputStream(Files.newInputStream(pcapPath))) {
            skipFully(is, PCAP_GLOBAL_HEADER_SIZE);
            while (true) {
                long tsSec = readUint32LE(is);
                long tsUsec = readUint32LE(is);
                int inclLen = readInt32LE(is);
                readInt32LE(is); // origLen
                double timestamp = tsSec + tsUsec / 1_000_000.0;

                byte[] pktData = readFully(is, inclLen);
                if (pktData.length < ETHERNET_IP_UDP_HEADER_SIZE + UDP_PAYLOAD_SIZE) continue;

                byte[] payload = new byte[UDP_PAYLOAD_SIZE];
                System.arraycopy(pktData, ETHERNET_IP_UDP_HEADER_SIZE, payload, 0, UDP_PAYLOAD_SIZE);

                for (int b = 0; b < DATA_BLOCK_COUNT; b++) {
                    int off = b * BLOCK_SIZE;
                    int flag = u8(payload[off]) | (u8(payload[off + 1]) << 8);
                    if (flag != 0xEEFF) continue;

                    double azDeg = readUint16LE(payload, off + 2) / 100.0;

                    if (lastAzimuth > 300.0 && azDeg < 60.0) {
                        frameIndex++;
                    }
                    lastAzimuth = azDeg;

                    double azRad = Math.toRadians(azDeg);
                    double cosAz = Math.cos(azRad);
                    double sinAz = Math.sin(azRad);

                    for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
                        int cOff = off + 4 + ch * 3;
                        double dist = readUint16LE(payload, cOff) * DISTANCE_RESOLUTION;
                        int intensity = u8(payload[cOff + 2]);

                        if (dist <= MIN_DISTANCE || dist >= MAX_DISTANCE) continue;

                        double x = round3(dist * V_COS[ch] * sinAz);
                        double y = round3(dist * V_COS[ch] * cosAz);
                        double z = round3(dist * V_SIN[ch]);

                        FrameAccumulator acc = frameAccumulators.computeIfAbsent(frameIndex,
                                k -> new FrameAccumulator(k));
                        acc.addPoint(timestamp, x, y, z, intensity);
                    }
                }
            }
        } catch (EOFException ignored) {
        } catch (IOException e) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("解析 PCAP 失败: " + e.getMessage());
        }

        // Create frame records first, then batch-insert points with correct frame_id
        for (FrameAccumulator acc : frameAccumulators.values()) {
            List<RawPoint> framePoints = ratio > 1
                    ? voxelDownsample(acc.points, ratio) : acc.points;
            totalImportedPoints += framePoints.size();

            LaserLidarFrame frame = LaserLidarFrame.create()
                    .setScanId(scan.getId())
                    .setFrameIndex(acc.frameIndex)
                    .setPointCount(framePoints.size())
                    .setTimestampStart(acc.tsStart)
                    .setTimestampEnd(acc.tsEnd);
            lidarFrameMapper.insertSelective(frame);

            List<LaserLidarPoint> batch = new ArrayList<>(DEFAULT_BATCH_SIZE);
            for (RawPoint rp : framePoints) {
                batch.add(LaserLidarPoint.create()
                        .setScanId(scan.getId())
                        .setFrameId(frame.getId())
                        .setTimestamp(rp.timestamp)
                        .setX(rp.x).setY(rp.y).setZ(rp.z)
                        .setIntensity(rp.intensity));
                if (batch.size() >= DEFAULT_BATCH_SIZE) {
                    flushPoints(batch);
                }
            }
            if (!batch.isEmpty()) {
                flushPoints(batch);
            }
        }

        scan.setImportedFrames(frameAccumulators.size())
                .setImportedPoints(totalImportedPoints);
        lidarScanMapper.update(scan);

        return new ImportResult(scan.getId(), captureFile, frameAccumulators.size(),
                totalImportedPoints, ratio);
    }

    private void flushPoints(List<LaserLidarPoint> batch) {
        lidarPointMapper.insertBatch(batch);
        batch.clear();
    }

    private static List<RawPoint> voxelDownsample(List<RawPoint> points, int ratio) {
        double baseVoxel = BASE_VOXEL * Math.sqrt(ratio);
        var seen = new java.util.HashSet<Long>();
        var result = new ArrayList<RawPoint>(points.size() / ratio);
        for (RawPoint p : points) {
            double dist = Math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z);
            double voxel = baseVoxel + DISTANCE_SCALE * dist;
            long kx = Math.round(p.x / voxel);
            long ky = Math.round(p.y / voxel);
            long kz = Math.round(p.z / voxel);
            long key = kx * 73856093L ^ ky * 19349663L ^ kz * 83492791L;
            if (seen.add(key)) {
                result.add(p);
            }
        }
        return result;
    }

    @Override
    public PageResponse<LaserLidarScanResponse> listScans(String captureFile, Double startTime, Double endTime,
            Integer page, Integer size) {
        QueryCondition condition = null;
        if (captureFile != null && !captureFile.isBlank()) {
            condition = and(condition, LASER_LIDAR_SCAN.CAPTURE_FILE.like("%" + captureFile.trim() + "%"));
        }
        if (startTime != null) {
            condition = and(condition, LASER_LIDAR_SCAN.CREATED_AT.ge(
                    LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond((long) Math.floor(startTime)), java.time.ZoneOffset.UTC)));
        }
        if (endTime != null) {
            condition = and(condition, LASER_LIDAR_SCAN.CREATED_AT.le(
                    LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond((long) Math.ceil(endTime)), java.time.ZoneOffset.UTC)));
        }

        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : size;
        int offset = (safePage - 1) * safeSize;

        var scanQuery = com.mybatisflex.core.query.QueryWrapper.create()
            .orderBy(LASER_LIDAR_SCAN.ID.desc())
            .limit(offset, safeSize);
        if (condition != null) {
            scanQuery.where(condition);
        }

        List<LaserLidarScan> scans = lidarScanMapper.selectListByQuery(scanQuery);
        long total = condition == null
            ? lidarScanMapper.selectCountByCondition(LASER_LIDAR_SCAN.ID.ge(0))
            : lidarScanMapper.selectCountByCondition(condition);

        PageResponse<LaserLidarScanResponse> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal(total);
        response.setItems(scans.stream().map(this::toScanResponse).toList());
        return response;
    }

    @Override
    public LaserLidarScanResponse getScan(Integer scanId) {
        LaserLidarScan scan = lidarScanMapper.selectOneById(scanId);
        if (scan == null) throw ICVAnalysisException.NOT_FOUND.with("scan 不存在");
        return toScanResponse(scan);
    }

    @Override
    public PageResponse<LaserLidarFrameResponse> listFrames(Integer scanId, Integer frameIndexStart, Integer frameIndexEnd,
            Integer page, Integer size) {
        QueryCondition condition = LASER_LIDAR_FRAME.SCAN_ID.eq(scanId);
        if (frameIndexStart != null) condition = and(condition, LASER_LIDAR_FRAME.FRAME_INDEX.ge(frameIndexStart));
        if (frameIndexEnd != null) condition = and(condition, LASER_LIDAR_FRAME.FRAME_INDEX.le(frameIndexEnd));

        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : size;
        int offset = (safePage - 1) * safeSize;

        List<LaserLidarFrame> frames = lidarFrameMapper.selectListByQuery(
            com.mybatisflex.core.query.QueryWrapper.create()
                .where(condition)
                .orderBy(LASER_LIDAR_FRAME.FRAME_INDEX.asc())
                .limit(offset, safeSize));

        long total = lidarFrameMapper.selectCountByCondition(condition);

        PageResponse<LaserLidarFrameResponse> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal(total);
        response.setItems(frames.stream().map(this::toFrameResponse).toList());
        return response;
    }

    @Override
    public PageResponse<LaserLidarPointResponse> listPoints(Integer scanId, Integer frameId,
            Double startTime, Double endTime, Integer page, Integer size) {
        QueryCondition condition = null;
        if (scanId != null) condition = and(condition, LASER_LIDAR_POINT.SCAN_ID.eq(scanId));
        if (frameId != null) condition = and(condition, LASER_LIDAR_POINT.FRAME_ID.eq(frameId));
        if (startTime != null) condition = and(condition, LASER_LIDAR_POINT.TIMESTAMP.ge(startTime));
        if (endTime != null) condition = and(condition, LASER_LIDAR_POINT.TIMESTAMP.le(endTime));

        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : size;
        int offset = (safePage - 1) * safeSize;

        var pointQuery = com.mybatisflex.core.query.QueryWrapper.create()
            .orderBy(LASER_LIDAR_POINT.ID.desc())
            .limit(offset, safeSize);
        if (condition != null) {
            pointQuery.where(condition);
        }

        List<LaserLidarPoint> points = lidarPointMapper.selectListByQuery(pointQuery);
        long total = condition == null
            ? lidarPointMapper.selectCountByCondition(LASER_LIDAR_POINT.ID.ge(0))
            : lidarPointMapper.selectCountByCondition(condition);

        PageResponse<LaserLidarPointResponse> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal(total);
        response.setItems(points.stream().map(this::toPointResponse).toList());
        return response;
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

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    private static int u8(byte b) {
        return Byte.toUnsignedInt(b);
    }

    private static int readUint16LE(byte[] buf, int off) {
        return u8(buf[off]) | (u8(buf[off + 1]) << 8);
    }

    private long readUint32LE(InputStream is) throws IOException {
        byte[] b = readFully(is, 4);
        return (u8(b[0]) | (u8(b[1]) << 8) | (u8(b[2]) << 16) | ((long) u8(b[3]) << 24)) & 0xFFFFFFFFL;
    }

    private int readInt32LE(InputStream is) throws IOException {
        byte[] b = readFully(is, 4);
        return u8(b[0]) | (u8(b[1]) << 8) | (u8(b[2]) << 16) | (u8(b[3]) << 24);
    }

    private byte[] readFully(InputStream is, int len) throws IOException {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = is.read(buf, off, len - off);
            if (n < 0) throw new EOFException();
            off += n;
        }
        return buf;
    }

    private void skipFully(InputStream is, int len) throws IOException {
        long skipped = 0;
        while (skipped < len) {
            long n = is.skip(len - skipped);
            if (n <= 0) {
                if (is.read() == -1) throw new EOFException();
                n = 1;
            }
            skipped += n;
        }
    }

    private QueryCondition and(QueryCondition a, QueryCondition b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.and(b);
    }

    private LaserLidarScanResponse toScanResponse(LaserLidarScan s) {
        LaserLidarScanResponse r = new LaserLidarScanResponse();
        r.setId(s.getId());
        r.setCaptureFile(s.getCaptureFile());
        r.setImportedFrames(s.getImportedFrames());
        r.setImportedPoints(s.getImportedPoints());
        r.setDownsampleRatio(s.getDownsampleRatio());
        r.setCreatedAt(s.getCreatedAt());
        return r;
    }

    private LaserLidarFrameResponse toFrameResponse(LaserLidarFrame f) {
        LaserLidarFrameResponse r = new LaserLidarFrameResponse();
        r.setId(f.getId());
        r.setScanId(f.getScanId());
        r.setFrameIndex(f.getFrameIndex());
        r.setPointCount(f.getPointCount());
        r.setTimestampStart(f.getTimestampStart());
        r.setTimestampEnd(f.getTimestampEnd());
        return r;
    }

    private LaserLidarPointResponse toPointResponse(LaserLidarPoint p) {
        LaserLidarPointResponse r = new LaserLidarPointResponse();
        r.setId(p.getId());
        r.setScanId(p.getScanId());
        r.setFrameId(p.getFrameId());
        r.setTimestamp(p.getTimestamp());
        r.setX(p.getX());
        r.setY(p.getY());
        r.setZ(p.getZ());
        r.setIntensity(p.getIntensity());
        return r;
    }

    private record RawPoint(double timestamp, double x, double y, double z, int intensity) {}

    private static class FrameAccumulator {
        final int frameIndex;
        double tsStart = Double.MAX_VALUE;
        double tsEnd = Double.MIN_VALUE;
        final List<RawPoint> points = new ArrayList<>();
        FrameAccumulator(int frameIndex) {
            this.frameIndex = frameIndex;
        }
        void addPoint(double ts, double x, double y, double z, int intensity) {
            points.add(new RawPoint(ts, x, y, z, intensity));
            if (ts < tsStart) tsStart = ts;
            if (ts > tsEnd) tsEnd = ts;
        }
    }

    private record ImportResult(int scanId, String captureFile, int importedFrames,
            int importedPoints, int downsampleRatio) {
        LaserLidarImportResponse toResponse() {
            LaserLidarImportResponse r = new LaserLidarImportResponse();
            r.setScanId(scanId);
            r.setCaptureFile(captureFile);
            r.setImportedFrames(importedFrames);
            r.setImportedPoints(importedPoints);
            r.setDownsampleRatio(downsampleRatio);
            return r;
        }
    }
}

package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.DataSession;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.DataSessionMapper;
import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.CanFrame;
import fun.turou.icvanalysis.service.DataImportService;
import fun.turou.icvanalysis.service.RadarDataProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataImportServiceImpl implements DataImportService {

    private final DataSessionMapper dataSessionMapper;
    private final RadarDataProcessingService processingService;

    @Override
    public Map<String, Object> importRadarFile(MultipartFile file, String sessionName,
                                               String sensorType, int sensorId) {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new ICVAnalysisException(HttpStatus.BAD_REQUEST, "File name is required");
        }

        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();

        // Create session
        DataSession session = DataSession.builder()
                .name(sessionName)
                .sensorType(sensorType)
                .sensorId(sensorId)
                .startTime(LocalDateTime.now())
                .sourceType("IMPORT")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        dataSessionMapper.insert(session);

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

        // Process frames
        processingService.processFrameBatch(frames, session.getId(), sensorId);

        // Update session end time
        session.setEndTime(LocalDateTime.now());
        dataSessionMapper.update(session);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("sessionId", session.getId());
        stats.put("sessionName", sessionName);
        stats.put("totalFrames", frames.size());
        stats.put("sensorType", sensorType);
        stats.put("sensorId", sensorId);
        stats.put("fileName", filename);

        return stats;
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

            frames.add(CanFrame.builder()
                    .canId(canId)
                    .data(data)
                    .timestampMs(timestampMs)
                    .build());

            offset += frameSize;
        }

        log.info("Parsed {} frames from binary file", frames.size());
        return frames;
    }

    /**
     * Parse text-based CAN log file.
     * Expected format per line: "timestamp can_id dlc data_hex"
     * e.g., "1234567890 0x201 8 0102030405060708"
     */
    private List<CanFrame> parseLogFile(InputStream inputStream) throws IOException {
        List<CanFrame> frames = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) {
                    continue;
                }

                try {
                    String[] parts = line.split("\\s+");
                    if (parts.length < 4) {
                        continue;
                    }

                    long timestampMs = parseTimestamp(parts[0]);
                    int canId = parseHexOrDec(parts[1]);
                    int dlc = Integer.parseInt(parts[2]);
                    byte[] data = CanBitUtil.hexToBytes(parts[3]);

                    frames.add(CanFrame.builder()
                            .canId(canId)
                            .data(data)
                            .timestampMs(timestampMs)
                            .build());
                } catch (Exception e) {
                    log.warn("Failed to parse line {}: {}", lineNum, line);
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
}

package fun.turou.icvanalysis.websocket;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.mapper.GnssDataMapper;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class VideoPlaybackWebSocketHandler extends TextWebSocketHandler {
    @Value("${storage.filesystem.path:./uploads}")
    private String filesystemPath;

    private static final int PACKET_MAGIC = 0x50424B32; // PBK2
    private static final String[] FIXED_VIEW_POSITIONS = {"正前", "左前", "右前", "左后", "右后", "正后"};
    private static final int FIXED_IMAGE_SLOTS = 7; // slot0=主画面, slot1..6=固定六视角
    private static final Pattern FILENAME_PATTERN = Pattern.compile("^(.+?)_(正前|正后|左前|左后|右前|右后)_(\\d+)\\.mp4$");

    private final ObjectMapper objectMapper;
    private final VideoFileRecordMapper videoFileMapper;
    private final VideoFrameRecordMapper videoFrameMapper;
    private final GnssDataMapper gnssDataMapper;
    private final ConcurrentHashMap<String, PlaybackSession> sessions = new ConcurrentHashMap<>();

    public VideoPlaybackWebSocketHandler(ObjectMapper objectMapper,
                                         VideoFileRecordMapper videoFileMapper,
                                         VideoFrameRecordMapper videoFrameMapper,
                                         GnssDataMapper gnssDataMapper) {
        this.objectMapper = objectMapper;
        this.videoFileMapper = videoFileMapper;
        this.videoFrameMapper = videoFrameMapper;
        this.gnssDataMapper = gnssDataMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("视频回放 WebSocket 连接建立: {}", session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        PlaybackCommand cmd;
        try {
            cmd = objectMapper.readValue(message.getPayload(), PlaybackCommand.class);
        } catch (Exception e) {
            sendError(session, "无法解析命令: " + e.getMessage());
            return;
        }

        String sessionId = session.getId();
        switch (cmd.action) {
            case "start" -> handleStart(session, sessionId, cmd);
            case "startByTimeRange" -> handleStartByTimeRange(session, sessionId, cmd);
            case "pause" -> handlePause(sessionId);
            case "resume" -> handleResume(sessionId);
            case "stop" -> handleStop(sessionId);
            case "seek" -> handleSeek(sessionId, cmd.seekFrame != null ? cmd.seekFrame : 0);
            case "switchCamera" -> handleSwitchCamera(sessionId, cmd.position);
            case "switchVariant" -> handleSwitchVariant(sessionId, cmd.variant);
            default -> sendError(session, "未知命令: " + cmd.action);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String sessionId = session.getId();
        log.info("视频回放 WebSocket 断开: {}", sessionId);
        cleanupSession(sessionId);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("视频回放 WebSocket 传输错误: {}", session.getId(), exception);
        cleanupSession(session.getId());
        try {
            if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException ignored) {}
    }

    // --- command handlers ---

    private void handleStart(WebSocketSession rawSession, String sessionId, PlaybackCommand cmd) throws Exception {
        cleanupSession(sessionId);

        if (cmd.videoId == null) {
            sendError(rawSession, "start 命令需要 videoId");
            return;
        }

        // look up the video file record
        VideoFileRecord video = videoFileMapper.selectOneById(cmd.videoId);
        if (video == null) {
            sendError(rawSession, "视频文件不存在: " + cmd.videoId);
            return;
        }

        // extract cameraId from original filename
        String cameraId = video.getOriginalName().replace(".mp4", "");

        // extract the camera position from the filename for main view
        String mainPosition = extractPosition(video.getOriginalName());

        // query all frames for this camera, ordered by timestamp
        List<VideoFrameRecord> frames = videoFrameMapper.selectListByQuery(
                QueryWrapper.create()
                        .eq("camera_id", cameraId)
                        .orderBy("timestamp", true)
        );

        if (frames.isEmpty()) {
            sendError(rawSession, "该视频没有已处理的帧数据（摄像头: " + cameraId + "）");
            return;
        }

        // derive time range from frame timestamps for GNSS query
        long firstMs = frames.getFirst().getTimestamp();
        long lastMs = frames.getLast().getTimestamp();
        long videoDurationMs = lastMs - firstMs;

        List<GnssData> gnssList;
        List<PlaybackFrame> playbackFrames;

        if (cmd.gnssStartTime() != null && !cmd.gnssStartTime().isBlank()) {
            // manual GNSS mode: offset-based alignment
            LocalDateTime gnssStart;
            try {
                gnssStart = LocalDateTime.parse(cmd.gnssStartTime(), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (Exception e) {
                sendError(rawSession, "gnssStartTime 格式错误，请使用 ISO 8601: " + e.getMessage());
                return;
            }
            LocalDateTime gnssEnd = gnssStart.plus(videoDurationMs, ChronoUnit.MILLIS);

            // add tolerance: 30 seconds before and after
            LocalDateTime queryStart = gnssStart.minus(30, ChronoUnit.SECONDS);
            LocalDateTime queryEnd = gnssEnd.plus(30, ChronoUnit.SECONDS);

            gnssList = gnssDataMapper.selectListByQuery(
                    QueryWrapper.create()
                            .between("timestamp", queryStart, queryEnd)
                            .orderBy("timestamp", true)
            );

            long gnssStartMs = toEpochMs(gnssStart);
            Map<String, List<VideoFrameRecord>> allCameraFrames = findAllCameraFrames(video);
            playbackFrames = buildPlaybackFramesWithOffset(frames, gnssList, gnssStartMs, firstMs, allCameraFrames, mainPosition);
        } else {
            // automatic mode: use frame datetime (wall-clock time) with tolerance
            LocalDateTime firstDatetime = frames.getFirst().getDatetime();
            LocalDateTime lastDatetime = frames.getLast().getDatetime();

            if (firstDatetime == null || lastDatetime == null) {
                // fallback: treat timestamp as epoch ms (legacy data)
                firstDatetime = LocalDateTime.ofInstant(Instant.ofEpochMilli(firstMs), ZoneId.systemDefault());
                lastDatetime = LocalDateTime.ofInstant(Instant.ofEpochMilli(lastMs), ZoneId.systemDefault());
            }

            // add tolerance: 30 seconds before and after to allow for clock drift
            LocalDateTime startTime = firstDatetime.minus(30, ChronoUnit.SECONDS);
            LocalDateTime endTime = lastDatetime.plus(30, ChronoUnit.SECONDS);

            gnssList = gnssDataMapper.selectListByQuery(
                    QueryWrapper.create()
                            .between("timestamp", startTime, endTime)
                            .orderBy("timestamp", true)
            );

            // use offset-based alignment with the actual datetime range
            long gnssStartMs = toEpochMs(firstDatetime);
            Map<String, List<VideoFrameRecord>> allCameraFrames = findAllCameraFrames(video);
            playbackFrames = buildPlaybackFramesWithOffset(frames, gnssList, gnssStartMs, firstMs, allCameraFrames, mainPosition);
        }

        WebSocketSession decoratedSession = new ConcurrentWebSocketSessionDecorator(rawSession, 10_000, 5 * 1024 * 1024);
        PlaybackSession ps = new PlaybackSession(decoratedSession, playbackFrames, mainPosition);
        sessions.put(sessionId, ps);

        // send ready message with metadata before starting
        PlaybackReadyMessage readyMsg = new PlaybackReadyMessage(
                frames.size(), gnssList.size(), !gnssList.isEmpty(), videoDurationMs, cameraId, mainPosition
        );
        CommonResponse<PlaybackReadyMessage> readyResp = new CommonResponse<>(200, "ready", readyMsg);
        try {
            decoratedSession.sendMessage(new TextMessage(objectMapper.writeValueAsString(readyResp)));
        } catch (IOException | IllegalStateException e) {
            log.warn("发送 ready 消息失败，会话已关闭: {}", e.getMessage());
            cleanupSession(sessionId);
            return;
        }

        log.info("开始回放: session={}, videoId={}, camera={}, frames={}, gnss={}, duration={}ms",
                sessionId, cmd.videoId, cameraId, frames.size(), gnssList.size(), videoDurationMs);

        ps.start();
    }

    private void handlePause(String sessionId) {
        PlaybackSession ps = sessions.get(sessionId);
        if (ps != null) ps.pause();
    }

    /**
     * 按时间段启动回放。
     * 不依赖视频文件 ID，而是通过 startTime/endTime 从帧记录中查询对应帧。
     * 前端通过 GET /video/dates 和 GET /video/time-slots 获取可用时间段。
     */
    private void handleStartByTimeRange(WebSocketSession rawSession, String sessionId, PlaybackCommand cmd) throws Exception {
        cleanupSession(sessionId);

        // 参数校验
        if (cmd.startTime == null || cmd.startTime.isBlank()) {
            sendError(rawSession, "startByTimeRange 命令需要 startTime");
            return;
        }
        if (cmd.endTime == null || cmd.endTime.isBlank()) {
            sendError(rawSession, "startByTimeRange 命令需要 endTime");
            return;
        }

        LocalDateTime rangeStart;
        LocalDateTime rangeEnd;
        try {
            rangeStart = LocalDateTime.parse(cmd.startTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            rangeEnd = LocalDateTime.parse(cmd.endTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) {
            sendError(rawSession, "时间格式错误，请使用 ISO 8601: " + e.getMessage());
            return;
        }

        // 查询正前摄像头在指定时间范围内的帧（优先正前，若无则取任意摄像头）
        List<VideoFrameRecord> frames = videoFrameMapper.selectListByQuery(
                QueryWrapper.create()
                        .like("camera_id", "正前")
                        .between("datetime", rangeStart, rangeEnd)
                        .orderBy("datetime", true)
        );

        // fallback: 如果没有正前帧，取该时间范围内的任意摄像头帧
        if (frames.isEmpty()) {
            frames = videoFrameMapper.selectListByQuery(
                    QueryWrapper.create()
                            .between("datetime", rangeStart, rangeEnd)
                            .orderBy("datetime", true)
                            .limit(5000)
            );
        }

        if (frames.isEmpty()) {
            sendError(rawSession, "该时间段没有帧数据: " + cmd.startTime + " ~ " + cmd.endTime);
            return;
        }

        String cameraId = frames.getFirst().getCameraId();
        String mainPosition = extractPositionFromCameraId(cameraId);

        long firstMs = frames.getFirst().getTimestamp();
        long lastMs = frames.getLast().getTimestamp();
        long videoDurationMs = lastMs - firstMs;

        // 自动模式：使用帧 datetime 进行 GNSS 匹配
        LocalDateTime firstDatetime = frames.getFirst().getDatetime();
        LocalDateTime lastDatetime = frames.getLast().getDatetime();

        if (firstDatetime == null || lastDatetime == null) {
            firstDatetime = LocalDateTime.ofInstant(Instant.ofEpochMilli(firstMs), ZoneId.systemDefault());
            lastDatetime = LocalDateTime.ofInstant(Instant.ofEpochMilli(lastMs), ZoneId.systemDefault());
        }

        // GNSS 查询（±30s 容差）
        LocalDateTime gnssQueryStart = firstDatetime.minus(30, ChronoUnit.SECONDS);
        LocalDateTime gnssQueryEnd = lastDatetime.plus(30, ChronoUnit.SECONDS);

        List<GnssData> gnssList = gnssDataMapper.selectListByQuery(
                QueryWrapper.create()
                        .between("timestamp", gnssQueryStart, gnssQueryEnd)
                        .orderBy("timestamp", true)
        );

        long gnssStartMs = toEpochMs(firstDatetime);
        Map<String, List<VideoFrameRecord>> allCameraFrames = findAllCameraFramesByCameraId(cameraId, rangeStart, rangeEnd);
        List<PlaybackFrame> playbackFrames = buildPlaybackFramesWithOffset(
                frames, gnssList, gnssStartMs, firstMs, allCameraFrames, mainPosition
        );

        WebSocketSession decoratedSession = new ConcurrentWebSocketSessionDecorator(rawSession, 10_000, 5 * 1024 * 1024);
        PlaybackSession ps = new PlaybackSession(decoratedSession, playbackFrames, mainPosition);
        sessions.put(sessionId, ps);

        // 发送 ready 消息
        PlaybackReadyMessage readyMsg = new PlaybackReadyMessage(
                frames.size(), gnssList.size(), !gnssList.isEmpty(), videoDurationMs, cameraId, mainPosition
        );
        CommonResponse<PlaybackReadyMessage> readyResp = new CommonResponse<>(200, "ready", readyMsg);
        try {
            decoratedSession.sendMessage(new TextMessage(objectMapper.writeValueAsString(readyResp)));
        } catch (IOException | IllegalStateException e) {
            log.warn("发送 ready 消息失败，会话已关闭: {}", e.getMessage());
            cleanupSession(sessionId);
            return;
        }

        log.info("按时间段开始回放: session={}, range={} ~ {}, camera={}, frames={}, gnss={}, duration={}ms",
                sessionId, cmd.startTime, cmd.endTime, cameraId, frames.size(), gnssList.size(), videoDurationMs);

        ps.start();
    }

    /**
     * 从 cameraId 中提取摄像头位置。
     * cameraId 格式如 "xxx_正前_001"，与文件名模式一致。
     */
    private String extractPositionFromCameraId(String cameraId) {
        Matcher matcher = FILENAME_PATTERN.matcher(cameraId + ".mp4");
        if (matcher.matches()) {
            return matcher.group(2);
        }
        for (String pos : FIXED_VIEW_POSITIONS) {
            if (cameraId.contains(pos)) {
                return pos;
            }
        }
        return FIXED_VIEW_POSITIONS[0];
    }

    /**
     * 根据 cameraId 前缀查找所有6视角的帧数据（用于时间段回放模式）。
     * 从主摄像头的 cameraId 中提取前缀和序号，构造其他视角的 cameraId 进行查询。
     */
    private Map<String, List<VideoFrameRecord>> findAllCameraFramesByCameraId(
            String mainCameraId, LocalDateTime rangeStart, LocalDateTime rangeEnd) {
        Map<String, List<VideoFrameRecord>> cameraFrames = new LinkedHashMap<>();
        for (String position : FIXED_VIEW_POSITIONS) {
            cameraFrames.put(position, List.of());
        }

        // 从 cameraId 提取前缀和序号，格式如 "prefix_正前_001"
        Matcher matcher = FILENAME_PATTERN.matcher(mainCameraId + ".mp4");
        if (!matcher.matches()) {
            // 如果无法解析，仅用主摄像头的帧
            cameraFrames.put(extractPositionFromCameraId(mainCameraId),
                    videoFrameMapper.selectListByQuery(
                            QueryWrapper.create()
                                    .eq("camera_id", mainCameraId)
                                    .between("datetime", rangeStart, rangeEnd)
                                    .orderBy("timestamp", true)
                    ));
            return cameraFrames;
        }

        String prefix = matcher.group(1);
        String sequence = matcher.group(3);

        for (String position : FIXED_VIEW_POSITIONS) {
            String targetCameraId = prefix + "_" + position + "_" + sequence;
            List<VideoFrameRecord> positionFrames = videoFrameMapper.selectListByQuery(
                    QueryWrapper.create()
                            .eq("camera_id", targetCameraId)
                            .between("datetime", rangeStart, rangeEnd)
                            .orderBy("timestamp", true)
            );
            cameraFrames.put(position, positionFrames != null ? positionFrames : List.of());
        }

        return cameraFrames;
    }

    private void handleResume(String sessionId) {
        PlaybackSession ps = sessions.get(sessionId);
        if (ps != null) ps.resume();
    }

    private void handleStop(String sessionId) {
        cleanupSession(sessionId);
    }

    private void handleSeek(String sessionId, int frameIndex) {
        PlaybackSession ps = sessions.get(sessionId);
        if (ps != null) ps.seek(frameIndex);
    }

    private void handleSwitchCamera(String sessionId, String position) {
        PlaybackSession ps = sessions.get(sessionId);
        if (ps != null && position != null) {
            ps.switchCamera(position);
        }
    }

    private void handleSwitchVariant(String sessionId, String variant) {
        PlaybackSession ps = sessions.get(sessionId);
        if (ps != null && variant != null) {
            ps.switchVariant(variant);
        }
    }

    // --- GNSS matching ---

    private long toEpochMs(LocalDateTime ldt) {
        return ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /**
     * 偏移对齐模式：frame0 对应 gnssStartMs，后续帧按偏移量匹配最近 GNSS 点。
     * 每个 PlaybackFrame 包含所有摄像头位置的 image_path（main 变体）。
     */
    private List<PlaybackFrame> buildPlaybackFramesWithOffset(
            List<VideoFrameRecord> frames,
            List<GnssData> gnssList,
            long gnssStartMs,
            long firstFrameMs,
            Map<String, List<VideoFrameRecord>> allCameraFrames,
            String mainPosition) {
        List<PlaybackFrame> result = new ArrayList<>(frames.size());
        int gnssIdx = 0;
        int totalFrames = frames.size();
        Map<String, Integer> cameraIndexes = new LinkedHashMap<>();
        for (String position : FIXED_VIEW_POSITIONS) {
            cameraIndexes.put(position, 0);
        }

        for (int i = 0; i < totalFrames; i++) {
            VideoFrameRecord frame = frames.get(i);
            long frameOffset = frame.getTimestamp() - firstFrameMs;
            long gnssQueryTimeMs = gnssStartMs + frameOffset;

            GnssPoint gnssPoint = null;
            if (!gnssList.isEmpty()) {
                while (gnssIdx < gnssList.size() - 1) {
                    long currentDiff = Math.abs(toEpochMs(gnssList.get(gnssIdx).getTimestamp()) - gnssQueryTimeMs);
                    long nextDiff = Math.abs(toEpochMs(gnssList.get(gnssIdx + 1).getTimestamp()) - gnssQueryTimeMs);
                    if (nextDiff < currentDiff) {
                        gnssIdx++;
                    } else {
                        break;
                    }
                }
                GnssData matched = gnssList.get(gnssIdx);
                gnssPoint = new GnssPoint(
                        matched.getLatitude(), matched.getLongitude(),
                        matched.getAltitude(), matched.getHeading(), matched.getV()
                );
            }

            Map<String, String> cameraImagePaths = new LinkedHashMap<>();
            for (String position : FIXED_VIEW_POSITIONS) {
                List<VideoFrameRecord> positionFrames = allCameraFrames.get(position);
                if (positionFrames == null || positionFrames.isEmpty()) {
                    continue;
                }
                int currentPosIndex = cameraIndexes.get(position);
                while (currentPosIndex < positionFrames.size() - 1) {
                    long currentDiff = Math.abs(positionFrames.get(currentPosIndex).getTimestamp() - frame.getTimestamp());
                    long nextDiff = Math.abs(positionFrames.get(currentPosIndex + 1).getTimestamp() - frame.getTimestamp());
                    if (nextDiff < currentDiff) {
                        currentPosIndex++;
                    } else {
                        break;
                    }
                }
                cameraIndexes.put(position, currentPosIndex);
                cameraImagePaths.put(position, positionFrames.get(currentPosIndex).getImagePath());
            }

            result.add(new PlaybackFrame(i, totalFrames, frame.getTimestamp(), cameraImagePaths, gnssPoint));
        }
        return result;
    }

    private String extractPosition(String originalName) {
        Matcher matcher = FILENAME_PATTERN.matcher(originalName);
        if (matcher.matches()) {
            return matcher.group(2);
        }
        for (String pos : FIXED_VIEW_POSITIONS) {
            if (originalName.contains(pos)) {
                return pos;
            }
        }
        return FIXED_VIEW_POSITIONS[0];
    }

    private Map<String, List<VideoFrameRecord>> findAllCameraFrames(VideoFileRecord mainVideo) {
        Map<String, List<VideoFrameRecord>> cameraFrames = new LinkedHashMap<>();
        for (String position : FIXED_VIEW_POSITIONS) {
            cameraFrames.put(position, List.of());
        }

        Matcher matcher = FILENAME_PATTERN.matcher(mainVideo.getOriginalName());
        if (!matcher.matches()) {
            return cameraFrames;
        }

        String prefix = matcher.group(1);
        String sequence = matcher.group(3);
        List<VideoFileRecord> allFiles = videoFileMapper.selectListByQuery(QueryWrapper.create());

        for (String position : FIXED_VIEW_POSITIONS) {
            String targetName = prefix + "_" + position + "_" + sequence + ".mp4";
            VideoFileRecord matchedFile = allFiles.stream()
                    .filter(file -> targetName.equals(file.getOriginalName()))
                    .findFirst()
                    .orElse(null);
            if (matchedFile == null) {
                continue;
            }

            String surroundCameraId = matchedFile.getOriginalName().replace(".mp4", "");
            List<VideoFrameRecord> surroundFrames = videoFrameMapper.selectListByQuery(
                    QueryWrapper.create()
                            .eq("camera_id", surroundCameraId)
                            .orderBy("timestamp", true)
            );
            cameraFrames.put(position, surroundFrames != null ? surroundFrames : List.of());
        }

        return cameraFrames;
    }

    // --- session management ---

    private void cleanupSession(String sessionId) {
        PlaybackSession ps = sessions.remove(sessionId);
        if (ps != null) ps.shutdown();
    }

    private void sendError(WebSocketSession session, String msg) throws IOException {
        CommonResponse<String> resp = new CommonResponse<>(400, msg, null);
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(resp)));
    }

    private BinaryMessage buildAggregatedPacket(PlaybackFrameMessage message, PlaybackFrame frame, String mainCameraPosition, String variant)
            throws IOException {
        String metadataJson = objectMapper.writeValueAsString(message);
        byte[] metadataBytes = metadataJson.getBytes(StandardCharsets.UTF_8);

        byte[][] images = new byte[FIXED_IMAGE_SLOTS][];
        Arrays.fill(images, new byte[0]);

        // slot 0: main camera — use requested variant with fallback to main
        String mainPath = frame.cameraImagePaths().get(mainCameraPosition);
        if (mainPath != null && !mainPath.isBlank()) {
            if (!"main".equals(variant)) {
                byte[] variantBytes = readVariantImageBytesOrEmpty(mainPath, variant);
                images[0] = variantBytes.length > 0 ? variantBytes : readImageBytesOrEmpty(mainPath);
            } else {
                images[0] = readImageBytesOrEmpty(mainPath);
            }
        }

        // slots 1-6: all 6 positions as thumbnails
        for (int slot = 0; slot < FIXED_VIEW_POSITIONS.length; slot++) {
            String position = FIXED_VIEW_POSITIONS[slot];
            String imagePath = frame.cameraImagePaths().get(position);
            if (imagePath == null || imagePath.isBlank()) {
                continue;
            }
            images[slot + 1] = readVariantImageBytesOrEmpty(imagePath, "thumbnail");
        }

        int headerSize = 4 + 4 + 4 + 4 + (FIXED_IMAGE_SLOTS * 4);
        int payloadSize = metadataBytes.length;
        for (byte[] image : images) {
            payloadSize += image.length;
        }

        ByteBuffer buffer = ByteBuffer.allocate(headerSize + payloadSize).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(PACKET_MAGIC);
        buffer.putInt(metadataBytes.length);
        buffer.putInt(FIXED_IMAGE_SLOTS);
        buffer.putInt(message.frameSeq());
        for (byte[] image : images) {
            buffer.putInt(image.length);
        }
        buffer.put(metadataBytes);
        for (byte[] image : images) {
            buffer.put(image);
        }
        return new BinaryMessage(buffer.array());
    }

    private byte[] readImageBytesOrEmpty(String relativeImagePath) {
        try {
            Path imagePath = Paths.get(filesystemPath, "images", relativeImagePath);
            if (Files.exists(imagePath)) {
                return Files.readAllBytes(imagePath);
            }
        } catch (IOException e) {
            log.debug("读取图片失败: path={}, err={}", relativeImagePath, e.getMessage());
        }
        return new byte[0];
    }

    private byte[] readVariantImageBytesOrEmpty(String relativeImagePath, String variant) {
        try {
            String variantPath = relativeImagePath.replaceFirst("/main/", "/" + variant + "/");
            Path imagePath = Paths.get(filesystemPath, "images", variantPath);
            if (Files.exists(imagePath)) {
                return Files.readAllBytes(imagePath);
            }
        } catch (IOException e) {
            log.debug("读取变体图片失败: path={}, variant={}, err={}", relativeImagePath, variant, e.getMessage());
        }
        return new byte[0];
    }

    // --- inner classes ---

    private record PlaybackCommand(
            String action,
            Long videoId,
            Integer fps,
            Integer seekFrame,
            String gnssStartTime,
            String position,
            String variant,
            String startTime,
            String endTime
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record GnssPoint(
            Double latitude,
            Double longitude,
            Double altitude,
            Double heading,
            Double speed
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record PlaybackFrame(
            int frameIndex,
            int totalFrames,
            long timestamp,
            Map<String, String> cameraImagePaths,
            GnssPoint gnss
    ) {}

    private record PlaybackFrameMessage(
            int frameSeq,
            int frameIndex,
            int totalFrames,
            long timestamp,
            GnssPoint gnss,
            String state
    ) {}

    private record PlaybackReadyMessage(
            int totalFrames,
            int gnssCount,
            boolean hasGnss,
            long durationMs,
            String cameraId,
            String mainPosition
    ) {}

    private class PlaybackSession {
        private static final long MAX_SCHEDULE_DELAY_MS = 2_000;
        private static final long CATCH_UP_TOLERANCE_MS = 30;

        private final WebSocketSession session;
        private final List<PlaybackFrame> frames;
        private final long firstFrameTimestamp;
        private volatile int currentIndex = 0;
        private volatile boolean paused = false;
        private volatile int frameSeq = 0;
        private volatile long wallClockBaseMs;
        private volatile String mainCameraPosition;
        private volatile String currentVariant = "main";
        private ScheduledExecutorService executor;
        private ScheduledFuture<?> scheduledTask;

        PlaybackSession(WebSocketSession session, List<PlaybackFrame> frames, String mainCameraPosition) {
            this.session = session;
            this.frames = frames;
            this.firstFrameTimestamp = frames.isEmpty() ? 0 : frames.getFirst().timestamp();
            this.mainCameraPosition = mainCameraPosition;
        }

        void switchCamera(String position) {
            this.mainCameraPosition = position;
        }

        void switchVariant(String variant) {
            this.currentVariant = variant;
        }

        void start() {
            executor = Executors.newSingleThreadScheduledExecutor();
            resetWallClockBase();
            scheduleFrame(delayToCurrentFrame());
        }

        void pause() {
            paused = true;
            cancelTask();
            sendCurrentFrame("paused");
        }

        void resume() {
            paused = false;
            resetWallClockBase();
            scheduleFrame(delayToCurrentFrame());
        }

        void seek(int frameIndex) {
            cancelTask();
            currentIndex = Math.max(0, Math.min(frameIndex, frames.size() - 1));
            resetWallClockBase();
            sendCurrentFrame(paused ? "paused" : "playing");
            if (!paused && currentIndex < frames.size() - 1) {
                currentIndex++;
                scheduleFrame(delayToCurrentFrame());
            }
        }

        void shutdown() {
            if (executor != null && !executor.isShutdown()) {
                executor.shutdownNow();
            }
        }

        private void cancelTask() {
            if (scheduledTask != null && !scheduledTask.isCancelled()) {
                scheduledTask.cancel(false);
            }
        }

        private long mediaOffsetMs(int index) {
            if (index < 0 || index >= frames.size()) return 0;
            return Math.max(0, frames.get(index).timestamp() - firstFrameTimestamp);
        }

        private void resetWallClockBase() {
            wallClockBaseMs = System.currentTimeMillis() - mediaOffsetMs(currentIndex);
        }

        private long delayToCurrentFrame() {
            if (currentIndex < 0 || currentIndex >= frames.size()) return 0;
            long targetWallClockMs = wallClockBaseMs + mediaOffsetMs(currentIndex);
            long delay = targetWallClockMs - System.currentTimeMillis();
            if (delay <= 0) {
                return 0;
            }
            return Math.min(delay, MAX_SCHEDULE_DELAY_MS);
        }

        private void catchUpIfBehind() {
            long now = System.currentTimeMillis();
            while (currentIndex < frames.size() - 1) {
                long nextTargetWallClockMs = wallClockBaseMs + mediaOffsetMs(currentIndex + 1);
                if (nextTargetWallClockMs <= now - CATCH_UP_TOLERANCE_MS) {
                    currentIndex++;
                } else {
                    break;
                }
            }
        }

        private void scheduleFrame(long delayMs) {
            if (executor == null || executor.isShutdown()) return;
            cancelTask();
            scheduledTask = executor.schedule(this::pushFrame, delayMs, TimeUnit.MILLISECONDS);
        }

        private void pushFrame() {
            if (paused || !session.isOpen()) return;

            if (currentIndex >= frames.size()) {
                sendFrameMessage(frames.get(frames.size() - 1), "finished");
                return;
            }

            catchUpIfBehind();
            sendFrameMessage(frames.get(currentIndex), "playing");
            currentIndex++;

            if (currentIndex < frames.size()) {
                scheduleFrame(delayToCurrentFrame());
            }
        }

        private void sendCurrentFrame(String state) {
            if (currentIndex < frames.size()) {
                sendFrameMessage(frames.get(currentIndex), state);
            }
        }

        private void sendFrameMessage(PlaybackFrame frame, String state) {
            if (!session.isOpen()) return;
            try {
                PlaybackFrameMessage msg = new PlaybackFrameMessage(
                        frameSeq++,
                        frame.frameIndex(), frame.totalFrames(), frame.timestamp(),
                        frame.gnss(), state
                );
                BinaryMessage packet = buildAggregatedPacket(msg, frame, mainCameraPosition, currentVariant);
                session.sendMessage(packet);
            } catch (IOException | IllegalStateException e) {
                log.warn("发送回放帧失败: {}", e.getMessage());
                shutdown();
            }
        }
    }
}

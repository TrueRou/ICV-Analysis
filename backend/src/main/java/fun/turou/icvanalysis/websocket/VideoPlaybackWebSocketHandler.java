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
import fun.turou.icvanalysis.service.ImageStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Slf4j
@Component
public class VideoPlaybackWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final VideoFileRecordMapper videoFileMapper;
    private final VideoFrameRecordMapper videoFrameMapper;
    private final GnssDataMapper gnssDataMapper;
    private final ImageStorageService imageStorageService;
    private final ConcurrentHashMap<String, PlaybackSession> sessions = new ConcurrentHashMap<>();

    public VideoPlaybackWebSocketHandler(ObjectMapper objectMapper,
                                         VideoFileRecordMapper videoFileMapper,
                                         VideoFrameRecordMapper videoFrameMapper,
                                         GnssDataMapper gnssDataMapper,
                                         ImageStorageService imageStorageService) {
        this.objectMapper = objectMapper;
        this.videoFileMapper = videoFileMapper;
        this.videoFrameMapper = videoFrameMapper;
        this.gnssDataMapper = gnssDataMapper;
        this.imageStorageService = imageStorageService;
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
            case "pause" -> handlePause(sessionId);
            case "resume" -> handleResume(sessionId);
            case "stop" -> handleStop(sessionId);
            case "seek" -> handleSeek(sessionId, cmd.seekFrame != null ? cmd.seekFrame : 0);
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
            playbackFrames = buildPlaybackFramesWithOffset(frames, gnssList, gnssStartMs, firstMs);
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
            playbackFrames = buildPlaybackFramesWithOffset(frames, gnssList, gnssStartMs, firstMs);
        }

        WebSocketSession decoratedSession = new ConcurrentWebSocketSessionDecorator(rawSession, 10_000, 5 * 1024 * 1024);
        PlaybackSession ps = new PlaybackSession(decoratedSession, playbackFrames);
        sessions.put(sessionId, ps);

        // send ready message with metadata before starting
        PlaybackReadyMessage readyMsg = new PlaybackReadyMessage(
                frames.size(), gnssList.size(), !gnssList.isEmpty(), videoDurationMs, cameraId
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

    // --- GNSS matching ---

    private List<PlaybackFrame> buildPlaybackFrames(List<VideoFrameRecord> frames, List<GnssData> gnssList) {
        List<PlaybackFrame> result = new ArrayList<>(frames.size());
        int gnssIdx = 0;
        int totalFrames = frames.size();

        for (int i = 0; i < totalFrames; i++) {
            VideoFrameRecord frame = frames.get(i);
            long frameMs = frame.getTimestamp();

            GnssPoint gnssPoint = null;
            if (!gnssList.isEmpty()) {
                // advance gnssIdx to closest point
                while (gnssIdx < gnssList.size() - 1) {
                    long currentDiff = Math.abs(toEpochMs(gnssList.get(gnssIdx).getTimestamp()) - frameMs);
                    long nextDiff = Math.abs(toEpochMs(gnssList.get(gnssIdx + 1).getTimestamp()) - frameMs);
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

            result.add(new PlaybackFrame(i, totalFrames, frame.getTimestamp(), frame.getImagePath(), gnssPoint));
        }
        return result;
    }

    private long toEpochMs(LocalDateTime ldt) {
        return ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /**
     * 偏移对齐模式：frame0 对应 gnssStartMs，后续帧按偏移量匹配最近 GNSS 点
     */
    private List<PlaybackFrame> buildPlaybackFramesWithOffset(
            List<VideoFrameRecord> frames, List<GnssData> gnssList, long gnssStartMs, long firstFrameMs) {
        List<PlaybackFrame> result = new ArrayList<>(frames.size());
        int gnssIdx = 0;
        int totalFrames = frames.size();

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

            result.add(new PlaybackFrame(i, totalFrames, frame.getTimestamp(), frame.getImagePath(), gnssPoint));
        }
        return result;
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

    // --- helpers ---

    private String extractCameraPosition(String filename) {
        String[] positions = {"右前", "右后", "左前", "左后", "正前", "正后"};
        for (String pos : positions) {
            if (filename.contains(pos)) return pos;
        }
        String nameWithoutExt = filename;
        int dot = filename.lastIndexOf('.');
        if (dot > 0) nameWithoutExt = filename.substring(0, dot);
        String[] parts = nameWithoutExt.split("_");
        if (parts.length >= 2) return parts[1];
        return nameWithoutExt;
    }

    // --- inner classes ---

    private record PlaybackCommand(
            String action,
            Long videoId,
            Integer fps,
            Integer seekFrame,
            String gnssStartTime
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
            String imagePath,
            GnssPoint gnss
    ) {}

    private record PlaybackFrameMessage(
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
            String cameraId
    ) {}

    private class PlaybackSession {
        private final WebSocketSession session;
        private final List<PlaybackFrame> frames;
        private volatile int currentIndex = 0;
        private volatile boolean paused = false;
        private ScheduledExecutorService executor;
        private ScheduledFuture<?> scheduledTask;

        PlaybackSession(WebSocketSession session, List<PlaybackFrame> frames) {
            this.session = session;
            this.frames = frames;
        }

        void start() {
            executor = Executors.newSingleThreadScheduledExecutor();
            scheduleFrame(0);
        }

        void pause() {
            paused = true;
            cancelTask();
            sendCurrentFrame("paused");
        }

        void resume() {
            paused = false;
            scheduleFrame(0);
        }

        void seek(int frameIndex) {
            cancelTask();
            currentIndex = Math.max(0, Math.min(frameIndex, frames.size() - 1));
            sendCurrentFrame(paused ? "paused" : "playing");
            if (!paused) scheduleFrame(delayToNext());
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

        private long delayToNext() {
            if (currentIndex + 1 >= frames.size()) return 0;
            long gap = frames.get(currentIndex + 1).timestamp() - frames.get(currentIndex).timestamp();
            // clamp: at least 1ms, at most 2s (avoid stuck on bad data)
            return Math.max(1, Math.min(gap, 2000));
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

            sendFrameMessage(frames.get(currentIndex), "playing");
            long delay = delayToNext();
            currentIndex++;

            if (currentIndex < frames.size()) {
                scheduleFrame(delay);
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
                        frame.frameIndex(), frame.totalFrames(), frame.timestamp(),
                        frame.gnss(), state
                );
                CommonResponse<PlaybackFrameMessage> resp = CommonResponse.success(msg);
                String json = objectMapper.writeValueAsString(resp);
                session.sendMessage(new TextMessage(json));

                Path imagePath = imageStorageService.getImagePath(frame.imagePath());
                if (Files.exists(imagePath)) {
                    byte[] imageBytes = Files.readAllBytes(imagePath);
                    session.sendMessage(new BinaryMessage(imageBytes));
                }
            } catch (IOException | IllegalStateException e) {
                log.warn("发送回放帧失败: {}", e.getMessage());
                shutdown();
            }
        }
    }
}

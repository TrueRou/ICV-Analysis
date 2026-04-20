package fun.turou.icvanalysis.websocket;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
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
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class SurroundPlaybackWebSocketHandler extends TextWebSocketHandler {

    private static final String[] POSITIONS = {"正前", "正后", "左前", "左后", "右前", "右后"};
    private static final Pattern FILENAME_PATTERN = Pattern.compile("^(.+?)_(正前|正后|左前|左后|右前|右后)_(\\d+)\\.mp4$");

    private final ObjectMapper objectMapper;
    private final VideoFileRecordMapper videoFileMapper;
    private final VideoFrameRecordMapper videoFrameMapper;
    private final ImageStorageService imageStorageService;
    private final ConcurrentHashMap<String, SurroundSession> sessions = new ConcurrentHashMap<>();

    public SurroundPlaybackWebSocketHandler(ObjectMapper objectMapper,
                                            VideoFileRecordMapper videoFileMapper,
                                            VideoFrameRecordMapper videoFrameMapper,
                                            ImageStorageService imageStorageService) {
        this.objectMapper = objectMapper;
        this.videoFileMapper = videoFileMapper;
        this.videoFrameMapper = videoFrameMapper;
        this.imageStorageService = imageStorageService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("环视回放 WebSocket 连接建立: {}", session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        SurroundCommand cmd;
        try {
            cmd = objectMapper.readValue(message.getPayload(), SurroundCommand.class);
        } catch (Exception e) {
            sendError(session, "无法解析命令: " + e.getMessage());
            return;
        }

        String sessionId = session.getId();
        switch (cmd.action()) {
            case "start" -> handleStart(session, sessionId, cmd);
            case "pause" -> handlePause(sessionId);
            case "resume" -> handleResume(sessionId);
            case "stop" -> handleStop(sessionId);
            default -> sendError(session, "未知命令: " + cmd.action());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        log.info("环视回放 WebSocket 断开: {}", session.getId());
        cleanupSession(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("环视回放 WebSocket 传输错误: {}", session.getId(), exception);
        cleanupSession(session.getId());
        try { if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) {}
    }

    private void handleStart(WebSocketSession rawSession, String sessionId, SurroundCommand cmd) throws Exception {
        cleanupSession(sessionId);

        if (cmd.videoId() == null) {
            sendError(rawSession, "start 命令需要 videoId");
            return;
        }

        VideoFileRecord frontVideo = videoFileMapper.selectOneById(cmd.videoId());
        if (frontVideo == null) {
            sendError(rawSession, "视频文件不存在: " + cmd.videoId());
            return;
        }

        Matcher m = FILENAME_PATTERN.matcher(frontVideo.getOriginalName());
        if (!m.matches()) {
            sendError(rawSession, "视频文件名格式不匹配: " + frontVideo.getOriginalName());
            return;
        }

        String prefix = m.group(1);
        String sequence = m.group(3);

        List<VideoFileRecord> allFiles = videoFileMapper.selectListByQuery(QueryWrapper.create());
        Map<String, CameraInfo> cameraMap = new LinkedHashMap<>();

        for (String pos : POSITIONS) {
            String targetName = prefix + "_" + pos + "_" + sequence + ".mp4";
            allFiles.stream()
                    .filter(f -> targetName.equals(f.getOriginalName()))
                    .findFirst()
                    .ifPresent(file -> {
                        String cameraId = file.getOriginalName().replace(".mp4", "");
                        List<VideoFrameRecord> frames = videoFrameMapper.selectListByQuery(
                                QueryWrapper.create().eq("camera_id", cameraId).orderBy("timestamp", true));
                        if (!frames.isEmpty()) {
                            cameraMap.put(pos, new CameraInfo(pos, cameraId, frames));
                        }
                    });
        }

        if (cameraMap.isEmpty()) {
            sendError(rawSession, "未找到任何可用的帧数据");
            return;
        }

        long minTimestamp = cameraMap.values().stream()
                .mapToLong(c -> c.frames().getFirst().getTimestamp()).min().orElse(0);
        long maxTimestamp = cameraMap.values().stream()
                .mapToLong(c -> c.frames().getLast().getTimestamp()).max().orElse(0);
        long durationMs = maxTimestamp - minTimestamp;

        List<SurroundCameraReady> readyCameras = cameraMap.values().stream()
                .map(c -> new SurroundCameraReady(c.position(), c.cameraId(), c.frames().size()))
                .toList();

        List<MergedFrame> mergedFrames = buildMergedFrames(cameraMap, minTimestamp);

        WebSocketSession decorated = new ConcurrentWebSocketSessionDecorator(rawSession, 10_000, 10 * 1024 * 1024);
        SurroundSession ss = new SurroundSession(decorated, mergedFrames);
        sessions.put(sessionId, ss);

        SurroundReadyMessage readyMsg = new SurroundReadyMessage(readyCameras, durationMs);
        CommonResponse<SurroundReadyMessage> readyResp = new CommonResponse<>(200, "ready", readyMsg);
        try {
            decorated.sendMessage(new TextMessage(objectMapper.writeValueAsString(readyResp)));
        } catch (IOException | IllegalStateException e) {
            log.warn("发送 ready 消息失败: {}", e.getMessage());
            cleanupSession(sessionId);
            return;
        }

        log.info("开始环视回放: session={}, cameras={}, mergedFrames={}, duration={}ms",
                sessionId, cameraMap.size(), mergedFrames.size(), durationMs);
        ss.start();
    }

    private List<MergedFrame> buildMergedFrames(Map<String, CameraInfo> cameraMap, long baseTimestamp) {
        TreeMap<Long, List<PositionFrame>> timeSlots = new TreeMap<>();

        for (CameraInfo cam : cameraMap.values()) {
            for (int i = 0; i < cam.frames().size(); i++) {
                VideoFrameRecord frame = cam.frames().get(i);
                long ts = frame.getTimestamp();
                long quantized = ((ts - baseTimestamp) / 50) * 50 + baseTimestamp;
                timeSlots.computeIfAbsent(quantized, k -> new ArrayList<>())
                        .add(new PositionFrame(cam.position(), i, cam.frames().size(), ts, frame.getImagePath()));
            }
        }

        List<MergedFrame> result = new ArrayList<>();
        Long prevTs = null;
        for (Map.Entry<Long, List<PositionFrame>> entry : timeSlots.entrySet()) {
            long delay = prevTs == null ? 0 : Math.max(1, Math.min(entry.getKey() - prevTs, 2000));
            result.add(new MergedFrame(entry.getKey(), delay, entry.getValue()));
            prevTs = entry.getKey();
        }
        return result;
    }

    private void handlePause(String sessionId) {
        SurroundSession ss = sessions.get(sessionId);
        if (ss != null) ss.pause();
    }

    private void handleResume(String sessionId) {
        SurroundSession ss = sessions.get(sessionId);
        if (ss != null) ss.resume();
    }

    private void handleStop(String sessionId) {
        cleanupSession(sessionId);
    }

    private void cleanupSession(String sessionId) {
        SurroundSession ss = sessions.remove(sessionId);
        if (ss != null) ss.shutdown();
    }

    private void sendError(WebSocketSession session, String msg) throws IOException {
        CommonResponse<String> resp = new CommonResponse<>(400, msg, null);
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(resp)));
    }

    // --- inner records ---

    private record SurroundCommand(String action, Long videoId) {}

    private record CameraInfo(String position, String cameraId, List<VideoFrameRecord> frames) {}

    private record PositionFrame(String position, int frameIndex, int totalFrames, long timestamp, String imagePath) {}

    private record MergedFrame(long timestamp, long delayMs, List<PositionFrame> frames) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record SurroundFrameMessage(String position, int frameIndex, int totalFrames, long timestamp, String state) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record SurroundCameraReady(String position, String cameraId, int totalFrames) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record SurroundReadyMessage(List<SurroundCameraReady> cameras, long durationMs) {}

    private class SurroundSession {
        private final WebSocketSession session;
        private final List<MergedFrame> mergedFrames;
        private volatile int currentIndex = 0;
        private volatile boolean paused = false;
        private ScheduledExecutorService executor;
        private ScheduledFuture<?> scheduledTask;

        SurroundSession(WebSocketSession session, List<MergedFrame> mergedFrames) {
            this.session = session;
            this.mergedFrames = mergedFrames;
        }

        void start() {
            executor = Executors.newSingleThreadScheduledExecutor();
            scheduleNext(0);
        }

        void pause() {
            paused = true;
            cancelTask();
            sendStateForCurrent("paused");
        }

        void resume() {
            paused = false;
            scheduleNext(0);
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

        private void scheduleNext(long delayMs) {
            if (executor == null || executor.isShutdown()) return;
            cancelTask();
            scheduledTask = executor.schedule(this::pushCurrentFrame, delayMs, TimeUnit.MILLISECONDS);
        }

        private void pushCurrentFrame() {
            if (paused || !session.isOpen()) return;

            if (currentIndex >= mergedFrames.size()) {
                sendStateForCurrent("finished");
                return;
            }

            MergedFrame merged = mergedFrames.get(currentIndex);
            for (PositionFrame pf : merged.frames()) {
                sendPositionFrame(pf, "playing");
            }

            currentIndex++;
            if (currentIndex < mergedFrames.size()) {
                scheduleNext(mergedFrames.get(currentIndex).delayMs());
            } else {
                sendStateForCurrent("finished");
            }
        }

        private void sendStateForCurrent(String state) {
            if (!session.isOpen()) return;
            if (currentIndex >= mergedFrames.size()) currentIndex = mergedFrames.size() - 1;
            if (currentIndex < 0) return;
            MergedFrame merged = mergedFrames.get(currentIndex);
            for (PositionFrame pf : merged.frames()) {
                sendPositionFrame(pf, state);
            }
        }

        private void sendPositionFrame(PositionFrame pf, String state) {
            if (!session.isOpen()) return;
            try {
                SurroundFrameMessage msg = new SurroundFrameMessage(
                        pf.position(), pf.frameIndex(), pf.totalFrames(), pf.timestamp(), state);
                CommonResponse<SurroundFrameMessage> resp = CommonResponse.success(msg);
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(resp)));

                Path imagePath = imageStorageService.getImagePath(pf.imagePath());
                if (Files.exists(imagePath)) {
                    byte[] imageBytes = Files.readAllBytes(imagePath);
                    session.sendMessage(new BinaryMessage(imageBytes));
                }
            } catch (IOException | IllegalStateException e) {
                log.warn("发送环视帧失败: {}", e.getMessage());
                shutdown();
            }
        }
    }
}

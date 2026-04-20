package fun.turou.icvanalysis.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class GnssDemoWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final AtomicLong sequence = new AtomicLong(0);

    public GnssDemoWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        WebSocketSession decoratedSession = new ConcurrentWebSocketSessionDecorator(session, 10_000, 512 * 1024);
        sessions.add(decoratedSession);
        decoratedSession.sendMessage(new TextMessage(createPayload()));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        removeSession(session);
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (IOException ignored) {
            // ignore close exception
        }
    }

    @Scheduled(fixedRateString = "${icvanalysis.websocket.demo-push-interval-ms:2000}")
    public void pushDemoData() {
        if (sessions.isEmpty()) {
            return;
        }

        String payload = createPayload();
        sessions.removeIf(session -> {
            if (!session.isOpen()) {
                return true;
            }
            try {
                session.sendMessage(new TextMessage(payload));
                return false;
            } catch (IOException e) {
                return true;
            }
        });
    }

    private void removeSession(WebSocketSession session) {
        sessions.removeIf(activeSession -> activeSession.getId().equals(session.getId()));
    }

    private String createPayload() {
        long currentSequence = sequence.incrementAndGet();
        double latitudeBase = 31.2304;
        double longitudeBase = 121.4737;
        double wave = currentSequence / 10.0;

        GnssDemoMessage demoMessage = new GnssDemoMessage(
                currentSequence,
                Instant.now().toString(),
                latitudeBase + Math.sin(wave) * 0.0008,
                longitudeBase + Math.cos(wave) * 0.0008,
                4.5 + Math.sin(wave / 2.0),
                45.0 + (currentSequence % 180),
                8.0 + Math.abs(Math.sin(wave)) * 3.0,
                "demo-websocket"
        );

        CommonResponse<GnssDemoMessage> response = CommonResponse.success(demoMessage);

        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("序列化 WebSocket 消息失败", e);
        }
    }

    public record GnssDemoMessage(
            long sequence,
            String timestamp,
            double latitude,
            double longitude,
            double altitude,
            double heading,
            double speedMps,
            String source
    ) {
    }
}

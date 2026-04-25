package fun.turou.icvanalysis.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class GnssRealtimeWebSocketHandler extends TextWebSocketHandler {

    public record RealtimeGnssMessage(String topic, GnssData data) {}

    private final ObjectMapper objectMapper;
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();

    public GnssRealtimeWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketSession decorated = new ConcurrentWebSocketSessionDecorator(session, 10_000, 512 * 1024);
        sessions.add(decorated);
        log.debug("GNSS 实时展示 WebSocket 连接建立: {}", session.getId());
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
        }
    }

    public void broadcast(String topic, GnssData data) {
        if (sessions.isEmpty()) {
            return;
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(CommonResponse.success(new RealtimeGnssMessage(topic, data)));
        } catch (JsonProcessingException e) {
            log.error("GNSS 实时数据序列化失败", e);
            return;
        }

        TextMessage message = new TextMessage(payload);
        sessions.removeIf(session -> {
            if (!session.isOpen()) {
                return true;
            }
            try {
                session.sendMessage(message);
                return false;
            } catch (IOException e) {
                return true;
            }
        });
    }

    private void removeSession(WebSocketSession session) {
        sessions.removeIf(s -> s.getId().equals(session.getId()));
    }
}

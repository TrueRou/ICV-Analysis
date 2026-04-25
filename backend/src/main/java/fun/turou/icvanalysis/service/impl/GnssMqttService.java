package fun.turou.icvanalysis.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.service.IGnssParserService;
import fun.turou.icvanalysis.websocket.GnssRealtimeWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.MessagingException;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class GnssMqttService implements MessageHandler {

    private static final String REDIS_KEY = "gnss:realtime:latest";

    private final IGnssParserService gnssParserService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final GnssRealtimeWebSocketHandler gnssRealtimeWebSocketHandler;

    @Override
    public void handleMessage(Message<?> message) throws MessagingException {
        String topic = message.getHeaders().get("mqtt_receivedTopic", String.class);
        String payload = message.getPayload().toString();

        log.debug("收到 GNSS MQTT 消息 - Topic: {}, Payload: {}", topic, payload);

        try {
            GnssData data = gnssParserService.parseLine(payload);
            if (data == null) {
                log.warn("GNSS 数据解析失败，格式无效 - Topic: {}, Payload: {}", topic, payload);
                return;
            }

            try {
                String json = objectMapper.writeValueAsString(data);
                stringRedisTemplate.opsForValue().set(REDIS_KEY, json, Duration.ofSeconds(1));
            } catch (Exception e) {
                log.warn("GNSS 数据写入 Redis 失败: {}", e.getMessage());
            }

            gnssRealtimeWebSocketHandler.broadcast(topic, data);
        } catch (Exception e) {
            log.error("处理 GNSS MQTT 消息失败 - Topic: {}, Error: {}", topic, e.getMessage(), e);
        }
    }
}

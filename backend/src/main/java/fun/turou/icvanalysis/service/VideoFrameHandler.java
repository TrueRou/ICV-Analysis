package fun.turou.icvanalysis.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.MessagingException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class VideoFrameHandler implements MessageHandler {

    private final VideoFrameService videoFrameService;

    @Override
    public void handleMessage(Message<?> message) throws MessagingException {
        String topic = message.getHeaders().get("mqtt_receivedTopic", String.class);
        String payload = message.getPayload().toString();

        log.debug("收到 MQTT 消息 - Topic: {}, Payload 长度: {}", topic, payload.length());

        try {
            videoFrameService.processFrameMessage(payload, topic);
            log.debug("消息处理成功: {}", topic);
        } catch (Exception e) {
            log.error("处理 MQTT 消息失败 - Topic: {}, Error: {}", topic, e.getMessage(), e);
            throw new MessagingException("处理视频帧消息失败", e);
        }
    }
}

package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.mapper.GnssDataMapper;
import fun.turou.icvanalysis.service.IGnssParserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.MessagingException;
import org.springframework.stereotype.Service;

/**
 * GNSS MQTT 消息处理服务
 * <p>
 * 订阅 GNSS topic，解析 $GPCHC 格式数据并入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GnssMqttService implements MessageHandler {

    private final IGnssParserService gnssParserService;
    private final GnssDataMapper gnssDataMapper;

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

            gnssDataMapper.insert(data);
            log.debug("GNSS 数据入库成功 - Topic: {}, timestamp: {}, lat: {}, lon: {}",
                    topic, data.getTimestamp(), data.getLatitude(), data.getLongitude());
        } catch (Exception e) {
            log.error("处理 GNSS MQTT 消息失败 - Topic: {}, Error: {}", topic, e.getMessage(), e);
        }
    }
}

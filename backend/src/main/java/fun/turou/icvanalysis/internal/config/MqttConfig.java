package fun.turou.icvanalysis.internal.config;

import fun.turou.icvanalysis.radar.model.CanFrame;
import fun.turou.icvanalysis.service.RadarDataProcessingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.core.MessageProducer;
import org.springframework.integration.mqtt.inbound.MqttPahoMessageDrivenChannelAdapter;
import org.springframework.integration.mqtt.support.DefaultPahoMessageConverter;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * MQTT integration configuration.
 * Only active when mqtt.broker-url is configured.
 * <p>
 * Expected MQTT payload format:
 * - Topic: radar/data/{sensorId}/{sessionId}
 * - Payload: binary [4 bytes canId][8 bytes data]
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "mqtt.broker-url")
public class MqttConfig {

    @Value("${mqtt.broker-url}")
    private String brokerUrl;

    @Value("${mqtt.client-id}")
    private String clientId;

    @Value("${mqtt.topic-radar}")
    private String topicRadar;

    @Bean
    public MessageChannel mqttInputChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageProducer mqttInbound() {
        MqttPahoMessageDrivenChannelAdapter adapter =
                new MqttPahoMessageDrivenChannelAdapter(brokerUrl, clientId, topicRadar);
        adapter.setCompletionTimeout(5000);
        adapter.setConverter(new DefaultPahoMessageConverter(0, true));
        adapter.setQos(1);
        adapter.setOutputChannel(mqttInputChannel());
        return adapter;
    }

    @Bean
    @ServiceActivator(inputChannel = "mqttInputChannel")
    public MessageHandler mqttMessageHandler(RadarDataProcessingService processingService) {
        return message -> {
            try {
                String topic = (String) message.getHeaders().get("mqtt_receivedTopic");
                byte[] payload = (byte[]) message.getPayload();

                if (topic == null || payload == null || payload.length < 12) {
                    log.warn("Invalid MQTT message received");
                    return;
                }

                // Parse topic: radar/data/{sensorId}/{sessionId}
                String[] topicParts = topic.split("/");
                int sensorId = 0;
                String sessionId = "default";
                if (topicParts.length >= 4) {
                    sensorId = Integer.parseInt(topicParts[2]);
                    sessionId = topicParts[3];
                }

                // Parse binary payload: [4 bytes canId][8 bytes data]
                ByteBuffer bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN);
                int canId = bb.getInt();
                byte[] data = new byte[8];
                bb.get(data);

                CanFrame frame = CanFrame.builder()
                        .canId(canId)
                        .data(data)
                        .timestampMs(System.currentTimeMillis())
                        .build();

                processingService.processFrame(frame, sessionId, sensorId);

            } catch (Exception e) {
                log.error("Failed to process MQTT message", e);
            }
        };
    }
}

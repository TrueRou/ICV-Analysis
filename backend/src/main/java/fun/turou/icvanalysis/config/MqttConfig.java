package fun.turou.icvanalysis.config;

import fun.turou.icvanalysis.service.IVideoFrameService;
import fun.turou.icvanalysis.service.impl.GnssMqttService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.core.MessageProducer;
import org.springframework.integration.mqtt.core.DefaultMqttPahoClientFactory;
import org.springframework.integration.mqtt.core.MqttPahoClientFactory;
import org.springframework.integration.mqtt.inbound.MqttPahoMessageDrivenChannelAdapter;
import org.springframework.integration.mqtt.support.DefaultPahoMessageConverter;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;

import java.util.Arrays;

@Slf4j
@Configuration
public class MqttConfig {

    @Value("${mqtt.broker.url:tcp://localhost:1883}")
    private String brokerUrl;

    @Value("${mqtt.client.id:java-video-consumer-${random.uuid}}")
    private String clientId;

    @Value("${mqtt.topics:icv/video/+/frame}")
    private String[] topics;

    @Value("${mqtt.gnss.topics:icv/gnss/+/data}")
    private String[] gnssTopics;

    @Value("${mqtt.qos:1}")
    private int qos;

    @Value("${mqtt.username:}")
    private String username;

    @Value("${mqtt.password:}")
    private String password;

    @Value("${mqtt.connection.timeout:30}")
    private int connectionTimeout;

    @Value("${mqtt.keepalive.interval:60}")
    private int keepAliveInterval;

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    @Bean
    public MqttPahoClientFactory mqttClientFactory() {
        DefaultMqttPahoClientFactory factory = new DefaultMqttPahoClientFactory();
        MqttConnectOptions options = new MqttConnectOptions();

        options.setServerURIs(new String[]{brokerUrl});
        options.setCleanSession(true);
        options.setConnectionTimeout(connectionTimeout);
        options.setKeepAliveInterval(keepAliveInterval);
        options.setAutomaticReconnect(true);

        if (username != null && !username.isEmpty()) {
            options.setUserName(username);
            options.setPassword(password.toCharArray());
        }

        factory.setConnectionOptions(options);
        return factory;
    }

    // ==================== 视频帧通道 ====================

    @Bean
    public MessageChannel videoMqttChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageProducer videoInbound() {
        MqttPahoMessageDrivenChannelAdapter adapter = new MqttPahoMessageDrivenChannelAdapter(
                clientId + "-video",
                mqttClientFactory(),
                topics
        );

        adapter.setCompletionTimeout(5000);
        adapter.setConverter(new DefaultPahoMessageConverter());
        adapter.setQos(qos);
        adapter.setOutputChannel(videoMqttChannel());

        log.info("MQTT Video Inbound 已配置，订阅 topics: {}", Arrays.toString(topics));

        return adapter;
    }

    @Bean
    @ServiceActivator(inputChannel = "videoMqttChannel")
    public MessageHandler videoHandler(IVideoFrameService videoFrameService) {
        return videoFrameService;
    }

    // ==================== GNSS 数据通道 ====================

    @Bean
    public MessageChannel gnssMqttChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageProducer gnssInbound() {
        MqttPahoMessageDrivenChannelAdapter adapter = new MqttPahoMessageDrivenChannelAdapter(
                clientId + "-gnss",
                mqttClientFactory(),
                gnssTopics
        );

        adapter.setCompletionTimeout(5000);
        adapter.setConverter(new DefaultPahoMessageConverter());
        adapter.setQos(qos);
        adapter.setOutputChannel(gnssMqttChannel());

        log.info("MQTT GNSS Inbound 已配置，订阅 topics: {}", Arrays.toString(gnssTopics));

        return adapter;
    }

    @Bean
    @ServiceActivator(inputChannel = "gnssMqttChannel")
    public MessageHandler gnssHandler(GnssMqttService gnssMqttService) {
        return gnssMqttService;
    }
}

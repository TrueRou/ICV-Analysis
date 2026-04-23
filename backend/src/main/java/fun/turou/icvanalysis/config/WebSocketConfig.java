package fun.turou.icvanalysis.config;

import fun.turou.icvanalysis.websocket.GnssRealtimeWebSocketHandler;
import fun.turou.icvanalysis.websocket.VideoPlaybackWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.List;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final VideoPlaybackWebSocketHandler videoPlaybackWebSocketHandler;
    private final GnssRealtimeWebSocketHandler gnssRealtimeWebSocketHandler;

    @Value("${icvanalysis.cors.allowed-origins:http://localhost:3000,http://127.0.0.1:3000}")
    private List<String> allowedOrigins;

    public WebSocketConfig(VideoPlaybackWebSocketHandler videoPlaybackWebSocketHandler,
                           GnssRealtimeWebSocketHandler gnssRealtimeWebSocketHandler) {
        this.videoPlaybackWebSocketHandler = videoPlaybackWebSocketHandler;
        this.gnssRealtimeWebSocketHandler = gnssRealtimeWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String[] origins = allowedOrigins.toArray(new String[0]);
        registry.addHandler(videoPlaybackWebSocketHandler, "/ws/video/playback")
                .setAllowedOriginPatterns(origins);
        registry.addHandler(gnssRealtimeWebSocketHandler, "/ws/gnss/realtime")
                .setAllowedOriginPatterns(origins);
    }
}

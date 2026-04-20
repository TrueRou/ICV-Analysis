package fun.turou.icvanalysis.config;

import fun.turou.icvanalysis.websocket.GnssDemoWebSocketHandler;
import fun.turou.icvanalysis.websocket.GnssRealtimeWebSocketHandler;
import fun.turou.icvanalysis.websocket.SurroundPlaybackWebSocketHandler;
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

    private final GnssDemoWebSocketHandler gnssDemoWebSocketHandler;
    private final VideoPlaybackWebSocketHandler videoPlaybackWebSocketHandler;
    private final SurroundPlaybackWebSocketHandler surroundPlaybackWebSocketHandler;
    private final GnssRealtimeWebSocketHandler gnssRealtimeWebSocketHandler;

    @Value("${icvanalysis.websocket.allowed-origins:http://localhost:3000,http://127.0.0.1:3000}")
    private List<String> allowedOrigins;

    public WebSocketConfig(GnssDemoWebSocketHandler gnssDemoWebSocketHandler,
                           VideoPlaybackWebSocketHandler videoPlaybackWebSocketHandler,
                           SurroundPlaybackWebSocketHandler surroundPlaybackWebSocketHandler,
                           GnssRealtimeWebSocketHandler gnssRealtimeWebSocketHandler) {
        this.gnssDemoWebSocketHandler = gnssDemoWebSocketHandler;
        this.videoPlaybackWebSocketHandler = videoPlaybackWebSocketHandler;
        this.surroundPlaybackWebSocketHandler = surroundPlaybackWebSocketHandler;
        this.gnssRealtimeWebSocketHandler = gnssRealtimeWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String[] origins = allowedOrigins.toArray(new String[0]);
        registry.addHandler(gnssDemoWebSocketHandler, "/ws/gnss/demo")
                .setAllowedOriginPatterns(origins);
        registry.addHandler(videoPlaybackWebSocketHandler, "/ws/video/playback")
                .setAllowedOriginPatterns(origins);
        registry.addHandler(surroundPlaybackWebSocketHandler, "/ws/video/surround")
                .setAllowedOriginPatterns(origins);
        registry.addHandler(gnssRealtimeWebSocketHandler, "/ws/gnss/realtime")
                .setAllowedOriginPatterns(origins);
    }
}

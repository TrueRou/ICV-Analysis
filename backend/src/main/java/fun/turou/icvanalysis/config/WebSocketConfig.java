package fun.turou.icvanalysis.config;

import fun.turou.icvanalysis.websocket.GnssDemoWebSocketHandler;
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

    @Value("${icvanalysis.websocket.allowed-origins:http://localhost:3000,http://127.0.0.1:3000}")
    private List<String> allowedOrigins;

    public WebSocketConfig(GnssDemoWebSocketHandler gnssDemoWebSocketHandler) {
        this.gnssDemoWebSocketHandler = gnssDemoWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(gnssDemoWebSocketHandler, "/ws/gnss/demo")
                .setAllowedOriginPatterns(allowedOrigins.toArray(new String[0]));
    }
}

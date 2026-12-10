package com.raceengineer.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final TelemetryWebSocketHandler telemetryWebSocketHandler;
    private final EngineerWebSocketHandler engineerWebSocketHandler;

    public WebSocketConfig(
            TelemetryWebSocketHandler telemetryWebSocketHandler,
            EngineerWebSocketHandler engineerWebSocketHandler) {
        this.telemetryWebSocketHandler = telemetryWebSocketHandler;
        this.engineerWebSocketHandler = engineerWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(telemetryWebSocketHandler, "/ws/telemetry")
                .setAllowedOriginPatterns("*");
        registry.addHandler(engineerWebSocketHandler, "/ws/engineer")
                .setAllowedOriginPatterns("*");
    }
}

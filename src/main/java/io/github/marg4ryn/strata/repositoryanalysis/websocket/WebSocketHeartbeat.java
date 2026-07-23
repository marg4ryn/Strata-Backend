package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.PingMessage;

@Component
@Slf4j
@RequiredArgsConstructor
public class WebSocketHeartbeat {

    private final AnalysisSessionRegistry sessionRegistry;

    @Scheduled(fixedRate = 30_000) // 30s
    void ping() {
        sessionRegistry.getAllLiveSessions().forEach((sessionId, session) -> {
            try {
                if (session.isOpen()) {
                    session.sendMessage(new PingMessage());
                }
            } catch (Exception e) {
                log.warn("Ping failed for session {}: {}", sessionId, e.getMessage());
            }
        });
    }
}
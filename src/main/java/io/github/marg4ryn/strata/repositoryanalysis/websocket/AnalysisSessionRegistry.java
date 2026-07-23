package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AnalysisSessionRegistry {

    @Value("${analysis.session.retention-hours}")
    private long retentionHours;

    private final Map<String, WebSocketSession> liveSessions = new ConcurrentHashMap<>();
    private final Map<String, StatusSnapshot> lastStatuses = new ConcurrentHashMap<>();

    public void register(String sessionId, WebSocketSession session) {
        liveSessions.put(sessionId, session);
    }

    public void unregister(String sessionId, WebSocketSession session) {
        liveSessions.remove(sessionId, session);
    }

    public WebSocketSession getSession(String sessionId) {
        return liveSessions.get(sessionId);
    }

    public Map<String, WebSocketSession> getAllLiveSessions() {
        return liveSessions;
    }

    public void updateLastStatus(String sessionId, String type, Object data) {
        lastStatuses.put(sessionId, new StatusSnapshot(type, data, Instant.now()));
    }

    public StatusSnapshot getLastStatus(String sessionId) {
        return lastStatuses.get(sessionId);
    }

    @Scheduled(fixedRate = 3_600_000) // 1 hour
    void evictExpired() {
        Instant threshold = Instant.now().minus(Duration.ofHours(retentionHours));
        lastStatuses.entrySet().removeIf(e -> e.getValue().createdAt().isBefore(threshold));
    }

    public record StatusSnapshot(String type, Object data, Instant createdAt) {}
}
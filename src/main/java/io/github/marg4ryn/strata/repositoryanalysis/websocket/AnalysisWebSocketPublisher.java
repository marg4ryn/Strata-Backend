package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
@RequiredArgsConstructor
public class AnalysisWebSocketPublisher {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AnalysisSessionRegistry sessionRegistry;

    public void sendProgress(String sessionId, AnalysisWebSocketStatus status) {
        send(sessionId, "progress", status);
    }

    public void sendSuccess(String sessionId, String analysisId) {
        send(sessionId, "success", analysisId);
        closeIfOpen(sessionId);
    }

    public void sendError(String sessionId, String errorMessage) {
        send(sessionId, "error", errorMessage);
        closeIfOpen(sessionId);
    }

    public void sendAborted(String sessionId) {
        send(sessionId, "aborted", null);
        scheduler.schedule(() -> closeIfOpen(sessionId), 2000, TimeUnit.MILLISECONDS);
    }

    private void send(String sessionId, String type, Object data) {
        sessionRegistry.updateLastStatus(sessionId, type, data);
        WebSocketSession session = sessionRegistry.getSession(sessionId);
        if (session != null) {
            sendRaw(session, type, data);
        }
    }

    private void closeIfOpen(String sessionId) {
        WebSocketSession session = sessionRegistry.getSession(sessionId);
        if (session != null && session.isOpen()) {
            try {
                session.close(CloseStatus.NORMAL);
            } catch (Exception e) {
                log.warn("Failed to close session {}: {}", sessionId, e.getMessage());
            }
        }
    }

    public void replayLastStatus(String sessionId, WebSocketSession session) {
        AnalysisSessionRegistry.StatusSnapshot snapshot = sessionRegistry.getLastStatus(sessionId);
        if (snapshot != null) {
            sendRaw(session, snapshot.type(), snapshot.data());
        } else {
            sendError(sessionId, "The time to receive analysis results has expired. Please restart the analysis.");
        }
    }

    private void sendRaw(WebSocketSession session, String type, Object data) {
        try {
            if (session.isOpen()) {
                var payload = Map.of("type", type, "data", data);
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
        } catch (Exception e) {
            log.error("Failed to send WS message: {}", e.getMessage());
        }
    }
}
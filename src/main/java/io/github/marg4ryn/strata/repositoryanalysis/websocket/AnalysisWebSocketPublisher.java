package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.marg4ryn.strata.common.sse.AnalysisSseStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;

@Component
@Slf4j
public class AnalysisWebSocketPublisher {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public void sendProgress(WebSocketSession session, AnalysisSseStatus status) {
        send(session, "progress", status);
    }

    public void sendSuccess(WebSocketSession session, String analysisId) {
        send(session, "success", analysisId);
    }

    public void sendError(WebSocketSession session, String errorMessage) {
        send(session, "error", errorMessage);
    }

    private void send(WebSocketSession session, String type, Object data) {
        try {
            if (session.isOpen()) {
                var payload = Map.of("type", type, "data", data);
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
        } catch (IOException e) {
            log.error("Failed to send WS message: {}", e.getMessage());
        }
    }
}
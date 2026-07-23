package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.marg4ryn.strata.analysisqueue.AnalysisQueue;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisRequest;
import io.github.marg4ryn.strata.user.model.User;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisWebSocketHandler extends TextWebSocketHandler {

    private final AnalysisQueue analysisQueue;
    private final Validator validator;
    private final AnalysisSessionRegistry sessionRegistry;
    private final AnalysisWebSocketPublisher publisher;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        Map<String, String> params = extractQueryParams(session);
        String sessionId = params.get("sessionId");

        if (sessionId == null || sessionId.isBlank()) {
            closeWithError(session, "sessionId is required");
            return;
        }

        boolean isReconnect = !params.containsKey("repositoryUrl");

        if (isReconnect) {
            handleReconnect(session, sessionId);
        } else {
            handleNewAnalysis(session, sessionId, params);
        }
    }

    private void handleReconnect(WebSocketSession session, String sessionId) {
        sessionRegistry.register(sessionId, session);
        publisher.replayLastStatus(sessionId, session);
        log.info("Reconnected to analysis session {}", sessionId);
    }

    private void handleNewAnalysis(WebSocketSession session, String sessionId, Map<String, String> params) {
        AnalysisRequest request = new AnalysisRequest(
                params.get("repositoryUrl"),
                parseDate(params.get("startDate")),
                parseDate(params.get("endDate")),
                params.get("timezone")
        );

        Set<ConstraintViolation<AnalysisRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String errorMessage = violations.iterator().next().getMessage();
            closeWithError(session, errorMessage);
            return;
        }

        User user = (User) session.getAttributes().get("user");

        sessionRegistry.register(sessionId, session);

        analysisQueue.submitRepositoryAnalysis(
                request.repositoryUrl(),
                request.startDate(),
                request.endDate(),
                request.timezone(),
                sessionId,
                user
        );
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        String sessionId = extractQueryParams(session).get("sessionId");
        if (sessionId == null) return;

        try {
            Map<?, ?> payload = objectMapper.readValue(message.getPayload(), Map.class);
            if ("abort".equals(payload.get("type"))) {
                analysisQueue.abort(sessionId);
                publisher.sendAborted(sessionId);
                session.close(CloseStatus.NORMAL);
            }
        } catch (Exception e) {
            log.error("Failed to process WS message for session {}: {}", sessionId, e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        String sessionId = extractQueryParams(session).get("sessionId");
        if (sessionId != null) {
            sessionRegistry.unregister(sessionId, session);
        }
    }

    private Map<String, String> extractQueryParams(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) {
            log.warn("Session {} has no URI, cannot extract query params", session.getId());
            return Map.of();
        }
        return UriComponentsBuilder.fromUri(uri)
                .build()
                .getQueryParams()
                .toSingleValueMap()
                .entrySet()
                .stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> UriUtils.decode(e.getValue(), StandardCharsets.UTF_8)
                ));
    }

    private LocalDate parseDate(String value) {
        return value != null && !value.isBlank() ? LocalDate.parse(value) : null;
    }

    private void closeWithError(WebSocketSession session, String message) {
        try {
            session.close(CloseStatus.BAD_DATA.withReason(message));
        } catch (Exception e) {
            log.error("Failed to close session: {}", e.getMessage());
        }
    }
}
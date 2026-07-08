package io.github.marg4ryn.strata.repositoryanalysis.websocket;

import io.github.marg4ryn.strata.analysisqueue.AnalysisQueue;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisRequest;
import io.github.marg4ryn.strata.user.model.User;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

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

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Map<String, String> params = extractQueryParams(session);

        AnalysisRequest request = new AnalysisRequest(
                params.get("repositoryUrl"),
                parseDate(params.get("startDate")),
                parseDate(params.get("endDate"))
        );

        Set<ConstraintViolation<AnalysisRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String errorMessage = violations.iterator().next().getMessage();
            closeWithError(session, errorMessage);
            return;
        }

        User user = (User) session.getAttributes().get("user");

        analysisQueue.submitRepositoryAnalysis(
                request.repositoryUrl(),
                request.startDate(),
                request.endDate(),
                session,
                user
        );
    }

    private Map<String, String> extractQueryParams(WebSocketSession session) {
        return UriComponentsBuilder.fromUri(session.getUri())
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
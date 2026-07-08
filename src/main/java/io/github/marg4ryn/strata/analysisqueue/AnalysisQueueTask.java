package io.github.marg4ryn.strata.analysisqueue;

import lombok.Getter;
import org.springframework.web.socket.WebSocketSession;

import java.time.LocalDate;
import java.util.UUID;

@Getter
public class AnalysisQueueTask {

    private final String taskId;
    private final String repositoryUrl;
    private final LocalDate endDate;
    private final WebSocketSession session;
    private final Runnable analysisTask;

    public AnalysisQueueTask(String repositoryUrl, LocalDate endDate, WebSocketSession session, Runnable analysisTask) {
        this.taskId = UUID.randomUUID().toString();
        this.repositoryUrl = repositoryUrl;
        this.endDate = endDate != null ? endDate : LocalDate.now();
        this.session = session;
        this.analysisTask = analysisTask;
    }

    public AnalysisQueueTask(String repositoryUrl, LocalDate endDate, Runnable analysisTask) {
        this.taskId = UUID.randomUUID().toString();
        this.repositoryUrl = repositoryUrl;
        this.endDate = endDate != null ? endDate : LocalDate.now();
        this.session = null;
        this.analysisTask = analysisTask;
    }

}

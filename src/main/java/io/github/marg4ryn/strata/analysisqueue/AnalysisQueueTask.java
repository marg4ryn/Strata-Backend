package io.github.marg4ryn.strata.analysisqueue;

import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
public class AnalysisQueueTask {

    private final String taskId;
    private final String repositoryUrl;
    private final LocalDate endDate;
    private final String sessionId;
    private final Runnable analysisTask;

    public AnalysisQueueTask(String repositoryUrl, LocalDate endDate, String sessionId, Runnable analysisTask) {
        this.taskId = UUID.randomUUID().toString();
        this.repositoryUrl = repositoryUrl;
        this.endDate = endDate != null ? endDate : LocalDate.now();
        this.sessionId = sessionId;
        this.analysisTask = analysisTask;
    }

    public AnalysisQueueTask(String repositoryUrl, LocalDate endDate, Runnable analysisTask) {
        this.taskId = UUID.randomUUID().toString();
        this.repositoryUrl = repositoryUrl;
        this.endDate = endDate != null ? endDate : LocalDate.now();
        this.sessionId = null;
        this.analysisTask = analysisTask;
    }

}

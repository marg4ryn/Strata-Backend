package io.github.marg4ryn.strata.sonar.service;

import lombok.RequiredArgsConstructor;
import lombok.Synchronized;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.sonar.config.SonarProperties;
import io.github.marg4ryn.strata.sonar.model.analysisstatus.SonarAnalysisState;
import io.github.marg4ryn.strata.sonar.model.analysisstatus.SonarAnalysisStatus;
import io.github.marg4ryn.strata.sonar.repository.SonarAnalysisStatusRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class SonarService {
    private static final int PENDING_ANALYSIS_TIMEOUT_MS = 60 * 1000;
    private static final int RUNNING_ANALYSIS_TIMEOUT_MS = PENDING_ANALYSIS_TIMEOUT_MS * 15;

    private final SonarClient sonarClient;
    private final SonarProperties sonarProperties;
    private final SonarAnalysisExecutor sonarAnalysisExecutor;
    private final SonarAnalysisStatusRepository sonarAnalysisStatusRepository;

    public SonarAnalysisStatus getSonarAnalysisStatus(String repoAnalysisId) {
        return sonarAnalysisStatusRepository.findByRepoAnalysisId(repoAnalysisId).orElseThrow(() ->
                new ObjectNotFoundException("SonarQube analysis status not found for ID: " + repoAnalysisId));
    }

    @Synchronized
    public boolean prepareConnection() {
        if (sonarClient.validateToken(sonarProperties.getToken())) {
            return true;
        } else {
            sonarClient.logIn();
            return setNewSonarToken();
        }
    }

    public CompletableFuture<SonarResultDownloader.SonarAnalysisResults> runAnalysis(String repoAnalysisId, Path projectPath, String projectKey, String projectName) {
        projectKey = createValidProjectKey(projectKey);
        if (isAnalysisStarted(projectKey)) {
            log.info("Analysis already started for project key: {}", projectKey);
            throw new IllegalStateException("Analysis already started for this project.");
        }

        if (!Files.exists(projectPath) || !Files.isDirectory(projectPath)) {
            log.error("Project path does not exist or is not a directory: {}", projectPath);
            throw new ObjectNotFoundException("Project path does not exist or is not a directory");
        }

        if (!sonarClient.isAvailable()) {
            log.warn("SonarQube is not available at {}. Skipping static analysis.", sonarProperties.getHostUrl());
            return CompletableFuture.completedFuture(null);
        }

        if (prepareConnection()) {
            SonarAnalysisStatus status = new SonarAnalysisStatus(repoAnalysisId, projectKey, SonarAnalysisState.PENDING, "SonarQube analysis is pending.");
            status = sonarAnalysisStatusRepository.save(status);

            return sonarAnalysisExecutor.runAnalysisAsync(repoAnalysisId, status.getId(), projectPath, status.getProjectKey(), projectName);
        } else {
            log.error("Failed to prepare SonarQube connection. Analysis not started.");
            return CompletableFuture.completedFuture(null);
        }
    }

    private boolean isAnalysisStarted(String projectKey) {
        SonarAnalysisStatus status = sonarAnalysisStatusRepository
                .findFirstByProjectKeyOrderByStartTimeDesc(projectKey)
                .orElse(null);
        if (status == null) {
            return false;
        }

        LocalDateTime start = status.getStartTime();
        if (start == null) {
            return false;
        }

        long elapsedMs = Duration.between(start, LocalDateTime.now()).toMillis();

        return (status.getStatus() == SonarAnalysisState.PENDING && elapsedMs < PENDING_ANALYSIS_TIMEOUT_MS)
                || (status.getStatus() == SonarAnalysisState.RUNNING && elapsedMs < RUNNING_ANALYSIS_TIMEOUT_MS);
    }

    private boolean setNewSonarToken() {
        String tokenName = "strata-token-" + System.currentTimeMillis();
        sonarProperties.setToken(sonarClient.generateToken(tokenName));

        return sonarProperties.getToken() != null;
    }

    private String createValidProjectKey(String projectPath) {
        return projectPath.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }
}

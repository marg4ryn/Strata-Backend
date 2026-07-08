package io.github.marg4ryn.strata.repositoryanalysis.service;

import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.ActivityTrendsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.ActivityTrendsContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.CouplingAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.CouplingAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.FileInfoAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.FileInfoAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.KnowledgeAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.KnowledgeAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.AuthorsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.AuthorsAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.AnalysisStatisticsCalculator;
import io.github.marg4ryn.strata.common.exception.AnalysisException;
import io.github.marg4ryn.strata.common.exception.LogProcessingException;
import io.github.marg4ryn.strata.common.exception.InvalidRepositoryUrlException;
import io.github.marg4ryn.strata.common.exception.RepositoryCloneException;
import io.github.marg4ryn.strata.common.exception.RepositoryUpdateException;
import io.github.marg4ryn.strata.repositoryanalysis.filter.AnalysisFileFilter;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.CommitStream;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.LogExtractor;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.common.sse.AnalysisSseStatus;
import io.github.marg4ryn.strata.common.sse.AnalysisSsePublisher;
import io.github.marg4ryn.strata.common.util.AnalysisUtils;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;
import io.github.marg4ryn.strata.sonar.service.SonarResultDownloader;
import io.github.marg4ryn.strata.sonar.service.SonarService;
import io.github.marg4ryn.strata.user.model.User;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryAnalysisService {

    private final AnalysisInfoRepository analysisInfoRepository;
    private final LogExtractor logExtractor;
    private final AnalysisWebSocketPublisher wsPublisher;
    private final SonarService sonarService;
    private final AnalysisFileFilter analysisFileFilter;

    private final KnowledgeAnalyzer knowledgeAnalyzer;
    private final AuthorsAnalyzer authorsAnalyzer;
    private final FileInfoAnalyzer fileInfoAnalyzer;
    private final ActivityTrendsAnalyzer activityTrendsAnalyzer;
    private final CouplingAnalyzer couplingAnalyzer;
    private final AnalysisStatisticsCalculator analysisStatisticsCalculator;

    public void runRepositoryAnalysis(
            RepositoryInfo repositoryInfo,
            LocalDate startDate,
            LocalDate endDate,
            WebSocketSession session,
            User user
    ) {
        try {
            executeRepositoryAnalysis(repositoryInfo, startDate, endDate, session, user);

        } catch (InvalidRepositoryUrlException e) {
            log.warn("Invalid repository URL {}: {}", repositoryInfo.getRemoteUrl(), e.getMessage());
            wsPublisher.sendError(session, e.getMessage());

        } catch (RepositoryCloneException | RepositoryUpdateException e) {
            log.error("Repository operation failed for {}: {}", repositoryInfo.getRemoteUrl(), e.getMessage());
            wsPublisher.sendError(session, e.getMessage());

        } catch (LogProcessingException e) {
            log.error("Log processing failed for repository {}: {}", repositoryInfo.getRemoteUrl(), e.getMessage());
            wsPublisher.sendError(session, e.getMessage());

        } catch (AnalysisException e) {
            log.error("Analysis failed for repository {}: {}", repositoryInfo.getRemoteUrl(), e.getMessage());
            wsPublisher.sendError(session, e.getMessage());

        } catch (Exception e) {
            log.error("Unexpected error during analysis of repository {}: {}", repositoryInfo.getRemoteUrl(), e.getMessage());
            wsPublisher.sendError(session, e.getMessage());

        } finally {
            try {
                if (session.isOpen()) session.close();
            } catch (IOException e) {
                log.warn("Failed to close WS session: {}", e.getMessage());
            }
        }
    }

    private void executeRepositoryAnalysis(
            RepositoryInfo repositoryInfo,
            LocalDate startDate,
            LocalDate endDate,
            WebSocketSession session,
            User user
    ) {
        log.info("Starting analysis for repository: {}, time range: ({} - {})", repositoryInfo.getRemoteUrl(), startDate, endDate);

        wsPublisher.sendProgress(session, AnalysisSseStatus.PROCESSING_DATA);

        LocalDateTime analysisStartedAt = LocalDateTime.now();
        Path repositoryPath = Path.of(repositoryInfo.getLocalPath());

        AnalysisInfo analysisInfo = createAnalysisInfo(repositoryInfo, startDate, endDate, analysisStartedAt, user);
        String analysisId = analysisInfo.getId();
        analysisInfoRepository.save(analysisInfo);

        wsPublisher.sendProgress(session, AnalysisSseStatus.ANALYZING);

        try {
            CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarAnalysisFuture =
                    sonarService.runAnalysis(analysisId, repositoryPath, analysisId, repositoryInfo.getName());

            KnowledgeAnalyzerContext knowledgeContext = knowledgeAnalyzer.startAnalysis(analysisId, repositoryPath);
            AuthorsAnalyzerContext authorsContext = authorsAnalyzer.startAnalysis(analysisId, endDate);
            FileInfoAnalyzerContext fileInfoContext = fileInfoAnalyzer.startAnalysis(analysisId, repositoryPath, endDate);
            ActivityTrendsContext activityTrendsContext = activityTrendsAnalyzer.startAnalysis(analysisId, endDate);
            CouplingAnalyzerContext couplingContext = couplingAnalyzer.startAnalysis(analysisId, repositoryPath, endDate);

            try (CommitStream commitStream = logExtractor.extractAndParseCommits(repositoryPath, startDate, endDate)) {
                try (Stream<Commit> commits = commitStream.getStream()) {
                    commits.forEach(commit -> {
                        Commit filteredCommit = analysisFileFilter.filterCommit(commit);
                        knowledgeAnalyzer.processCommit(filteredCommit, knowledgeContext);
                        authorsAnalyzer.processCommit(filteredCommit, authorsContext);
                        fileInfoAnalyzer.processCommit(filteredCommit, fileInfoContext);
                        activityTrendsAnalyzer.processCommit(filteredCommit, activityTrendsContext);
                        couplingAnalyzer.processCommit(filteredCommit, couplingContext);
                    });
                }
            }

            try {
                sonarAnalysisFuture.get();
            } catch (Exception e) {
                log.warn("Failed to retrieve SonarQube analysis results for analysis ID {}: {}", analysisId, e.getMessage());
            }

            wsPublisher.sendProgress(session, AnalysisSseStatus.FINALIZING);

            knowledgeAnalyzer.finishAnalysis(knowledgeContext);
            authorsAnalyzer.finishAnalysis(authorsContext);
            fileInfoAnalyzer.finishAnalysis(fileInfoContext, analysisInfo);
            activityTrendsAnalyzer.finishAnalysis(activityTrendsContext);
            couplingAnalyzer.finishAnalysis(couplingContext);

            knowledgeAnalyzer.enrichAnalysisData(knowledgeContext);
            authorsAnalyzer.enrichAnalysisData(authorsContext);

            analysisStatisticsCalculator.calculateStatistics(analysisId);

            setStartDateFromFirstCommitIfEmpty(analysisInfo, activityTrendsContext.getFirstCommitDate());

            analysisInfo.markAsCompleted();
            analysisInfoRepository.save(analysisInfo);

            log.info("Analysis completed for repository {}, ID: {}", repositoryInfo.getRemoteUrl(), analysisId);
            wsPublisher.sendSuccess(session, analysisId);

        } catch (Exception e) {
            analysisInfo.markAsFailed();
            analysisInfoRepository.save(analysisInfo);
            throw e;
        }
    }

    private AnalysisInfo createAnalysisInfo(
            RepositoryInfo repositoryInfo,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime analysisStartedAt,
            User user
    ) {
        String analysisId = UUID.randomUUID().toString();
        LocalDate nonNullEndDate = endDate != null ? endDate : LocalDate.now();

        Path repositoryPath = Path.of(repositoryInfo.getLocalPath());
        String lastCommitHash = AnalysisUtils.getLastCommitHash(repositoryPath);

        return AnalysisInfo.builder()
                .id(analysisId)
                .userId(user != null ? user.getId() : null)
                .repositoryUrl(repositoryInfo.getRemoteUrl())
                .repositoryName(repositoryInfo.getName())
                .repositoryOwner(repositoryInfo.getOwner())
                .repositoryPlatform(repositoryInfo.getPlatform())
                .startDate(startDate)
                .endDate(nonNullEndDate)
                .lastCommitHash(lastCommitHash)
                .analysisStartedAt(analysisStartedAt)
                .build();
    }

    private void setStartDateFromFirstCommitIfEmpty(AnalysisInfo analysisInfo, LocalDate firstCommitDate) {
        if (analysisInfo.getStartDate() == null && firstCommitDate != null) {
            analysisInfo.setStartDate(firstCommitDate);
        }
    }

}

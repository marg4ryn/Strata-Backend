package io.github.marg4ryn.strata.unit.repositoryanalysis.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.WebSocketSession;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.ActivityTrendsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.ActivityTrendsContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.AuthorsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.AuthorsAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.CommitsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.CommitsAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.CouplingAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.CouplingAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.FileInfoAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.FileInfoAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.KnowledgeAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.KnowledgeAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.AnalysisStatisticsCalculator;
import io.github.marg4ryn.strata.common.exception.LogProcessingException;
import io.github.marg4ryn.strata.repositoryanalysis.filter.AnalysisFileFilter;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.CommitStream;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.LogExtractor;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.service.RepositoryAnalysisService;
import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisSessionRegistry;
import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketStatus;
import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketPublisher;
import io.github.marg4ryn.strata.common.exception.InvalidRepositoryUrlException;
import io.github.marg4ryn.strata.common.exception.RepositoryCloneException;
import io.github.marg4ryn.strata.common.exception.RepositoryUpdateException;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;
import io.github.marg4ryn.strata.sonar.model.fileanalysis.SonarIssue;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;
import io.github.marg4ryn.strata.sonar.service.SonarResultDownloader;
import io.github.marg4ryn.strata.sonar.service.SonarService;
import io.github.marg4ryn.strata.user.model.User;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RepositoryAnalysisServiceTest {

    @Mock private AnalysisInfoRepository analysisInfoRepository;
    @Mock private LogExtractor logExtractor;
    @Mock private AnalysisWebSocketPublisher wsPublisher;
    @Mock private SonarService sonarService;
    @Mock private KnowledgeAnalyzer knowledgeAnalyzer;
    @Mock private AuthorsAnalyzer authorsAnalyzer;
    @Mock private FileInfoAnalyzer fileInfoAnalyzer;
    @Mock private ActivityTrendsAnalyzer activityTrendsAnalyzer;
    @Mock private CouplingAnalyzer couplingAnalyzer;
    @Mock private CommitsAnalyzer commitsAnalyzer;
    @Mock private AnalysisStatisticsCalculator analysisStatisticsCalculator;
    @Mock private AnalysisFileFilter analysisFileFilter;
    @Mock private AnalysisSessionRegistry sessionRegistry;

    @InjectMocks
    private RepositoryAnalysisService repositoryAnalysisService;

    @BeforeEach
    void allowSessionToFinish() {
        // No abort in these tests: the running session may always move to FINISHED.
        lenient().when(sessionRegistry.tryTransition(anyString(), any(), any())).thenReturn(true);
    }

    private CommitStream mockCommitStream(Stream<Commit> commits) {
        CommitStream commitStream = mock(CommitStream.class);
        when(commitStream.getStream()).thenReturn(commits);
        return commitStream;
    }

    @Test
    void completesAnalysisSuccessfullyWhenAllStepsSucceed() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        User user = mock(User.class);
        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        AnalysisInfo analysisInfo = mock(AnalysisInfo.class);

        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenReturn(analysisInfo);
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);

        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, user);

        verify(wsPublisher).sendProgress(sessionId, AnalysisWebSocketStatus.PROCESSING_DATA);
        verify(wsPublisher).sendProgress(sessionId, AnalysisWebSocketStatus.ANALYZING);
        verify(wsPublisher).sendProgress(sessionId, AnalysisWebSocketStatus.FINALIZING);
        verify(wsPublisher).sendSuccess(eq(sessionId), anyString());
        verify(commitStream).close();
    }

    @Test
    void extractsRepositoryMetadataFromRepositoryInfo() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://github.com/test/my-repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("my-repo");
        when(repositoryInfo.getOwner()).thenReturn("test-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());
        AnalysisInfo savedAnalysisInfo = captor.getAllValues().getFirst();

        assertEquals("https://github.com/test/my-repo.git", savedAnalysisInfo.getRepositoryUrl());
        assertEquals("my-repo", savedAnalysisInfo.getRepositoryName());
        assertEquals("test-owner", savedAnalysisInfo.getRepositoryOwner());
        assertEquals("GitHub", savedAnalysisInfo.getRepositoryPlatform());
    }

    @Test
    void usesLocalPathFromRepositoryInfo() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/custom/path/to/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path customPath = Path.of("/custom/path/to/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        when(logExtractor.extractAndParseCommits(eq(customPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(customPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(customPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(customPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(customPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(logExtractor).extractAndParseCommits(eq(customPath), eq(startDate), eq(null));
        verify(knowledgeAnalyzer).startAnalysis(anyString(), eq(customPath));
        verify(fileInfoAnalyzer).startAnalysis(anyString(), eq(customPath), eq(null));
        verify(couplingAnalyzer).startAnalysis(anyString(), eq(customPath), eq(null));
        verify(sonarService).runAnalysis(anyString(), eq(customPath), anyString(), anyString());
    }

    @Test
    void startsAllAnalyzersWithCorrectParameters() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        LocalDate endDate = LocalDate.of(2023, 12, 31);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(endDate)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(endDate)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(endDate)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(endDate)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(endDate)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, endDate, sessionId, null);

        verify(knowledgeAnalyzer).startAnalysis(anyString(), eq(repositoryPath));
        verify(authorsAnalyzer).startAnalysis(anyString(), eq(endDate));
        verify(fileInfoAnalyzer).startAnalysis(anyString(), eq(repositoryPath), eq(endDate));
        verify(activityTrendsAnalyzer).startAnalysis(anyString(), eq(endDate));
        verify(couplingAnalyzer).startAnalysis(anyString(), eq(repositoryPath), eq(endDate));
    }

    @Test
    void processesCommitsThroughAllAnalyzers() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        Commit commit1 = mock(Commit.class);
        Commit commit2 = mock(Commit.class);
        Commit commit3 = mock(Commit.class);
        Stream<Commit> commits = Stream.of(commit1, commit2, commit3);
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        KnowledgeAnalyzerContext knowledgeContext = mock(KnowledgeAnalyzerContext.class);
        AuthorsAnalyzerContext authorsContext = mock(AuthorsAnalyzerContext.class);
        FileInfoAnalyzerContext fileInfoContext = mock(FileInfoAnalyzerContext.class);
        ActivityTrendsContext activityTrendsContext = mock(ActivityTrendsContext.class);
        CouplingAnalyzerContext couplingContext = mock(CouplingAnalyzerContext.class);

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);

        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath))).thenReturn(knowledgeContext);
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null))).thenReturn(authorsContext);
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null))).thenReturn(fileInfoContext);
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null))).thenReturn(activityTrendsContext);
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null))).thenReturn(couplingContext);

        when(analysisFileFilter.filterCommit(commit1)).thenReturn(commit1);
        when(analysisFileFilter.filterCommit(commit2)).thenReturn(commit2);
        when(analysisFileFilter.filterCommit(commit3)).thenReturn(commit3);
        when(commit1.hasChangedFiles()).thenReturn(true);
        when(commit2.hasChangedFiles()).thenReturn(true);
        when(commit3.hasChangedFiles()).thenReturn(true);

        CommitsAnalyzerContext commitsContext = mock(CommitsAnalyzerContext.class);
        when(commitsAnalyzer.startAnalysis(anyString())).thenReturn(commitsContext);

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(commitsAnalyzer, times(3)).processCommit(any(Commit.class), eq(commitsContext));
        verify(commitsAnalyzer).finishAnalysis(commitsContext);
        verify(knowledgeAnalyzer, times(3)).processCommit(any(Commit.class), eq(knowledgeContext));
        verify(authorsAnalyzer, times(3)).processCommit(any(Commit.class), eq(authorsContext));
        verify(fileInfoAnalyzer, times(3)).processCommit(any(Commit.class), eq(fileInfoContext));
        verify(activityTrendsAnalyzer, times(3)).processCommit(any(Commit.class), eq(activityTrendsContext));
        verify(couplingAnalyzer, times(3)).processCommit(any(Commit.class), eq(couplingContext));
    }

    @Test
    void listsCommitsWithoutChangedFilesButLeavesThemOutOfTheStatistics() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        Path repositoryPath = Path.of("/local/repo");

        Commit withFiles = mock(Commit.class);
        Commit merge = mock(Commit.class);
        when(withFiles.hasChangedFiles()).thenReturn(true);
        when(merge.hasChangedFiles()).thenReturn(false);
        when(analysisFileFilter.filterCommit(withFiles)).thenReturn(withFiles);
        when(analysisFileFilter.filterCommit(merge)).thenReturn(merge);

        CommitStream commitStream = mockCommitStream(Stream.of(withFiles, merge));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        CommitsAnalyzerContext commitsContext = mock(CommitsAnalyzerContext.class);
        AuthorsAnalyzerContext authorsContext = mock(AuthorsAnalyzerContext.class);
        when(commitsAnalyzer.startAnalysis(anyString())).thenReturn(commitsContext);
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null))).thenReturn(authorsContext);
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null))).thenReturn(mock(ActivityTrendsContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, "test-session-id", null);

        verify(wsPublisher).sendSuccess(eq("test-session-id"), anyString());
        verify(commitsAnalyzer).processCommit(withFiles, commitsContext);
        verify(commitsAnalyzer).processCommit(merge, commitsContext);
        verify(authorsAnalyzer).processCommit(eq(withFiles), eq(authorsContext));
        verify(authorsAnalyzer, never()).processCommit(eq(merge), any());
        verify(knowledgeAnalyzer, never()).processCommit(eq(merge), any());
        verify(fileInfoAnalyzer, never()).processCommit(eq(merge), any());
        verify(activityTrendsAnalyzer, never()).processCommit(eq(merge), any());
        verify(couplingAnalyzer, never()).processCommit(eq(merge), any());
    }

    @Test
    void discardsSavedCommitsWhenAnalysisFails() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        Path repositoryPath = Path.of("/local/repo");

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new LogProcessingException("Log extraction failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, "test-session-id", null);

        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());
        verify(commitsAnalyzer).discardAnalysis(captor.getValue().getId());
        verify(commitsAnalyzer, never()).finishAnalysis(any());
    }

    @Test
    void enrichesDataForCorrectAnalyzers() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.completedFuture(
                        new SonarResultDownloader.SonarAnalysisResults(
                                new SonarRepoAnalysisResult(),
                                List.of(new SonarRepoAnalysisComponent()),
                                List.of(new SonarIssue())
                        )
                );

        KnowledgeAnalyzerContext knowledgeContext = mock(KnowledgeAnalyzerContext.class);
        AuthorsAnalyzerContext authorsContext = mock(AuthorsAnalyzerContext.class);

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath))).thenReturn(knowledgeContext);
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null))).thenReturn(authorsContext);
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(knowledgeAnalyzer).enrichAnalysisData(eq(knowledgeContext));
        verify(authorsAnalyzer).enrichAnalysisData(eq(authorsContext));
    }

    @Test
    void handlesSonarFailureGracefully() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults =
                CompletableFuture.failedFuture(new RuntimeException("Sonar analysis failed"));

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendSuccess(eq(sessionId), anyString());
        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());
        AnalysisInfo finalInfo = captor.getValue();
        assertEquals(AnalysisInfo.AnalysisStatus.COMPLETED, finalInfo.getStatus());
    }

    @Test
    void handlesSonarInterruptedException() throws Exception {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        Stream<Commit> commits = Stream.empty();
        CommitStream commitStream = mockCommitStream(commits);

        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> sonarResults = mock(CompletableFuture.class);
        when(sonarResults.get()).thenThrow(new InterruptedException("Interrupted"));

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenReturn(commitStream);
        when(sonarService.runAnalysis(anyString(), eq(repositoryPath), anyString(), anyString()))
                .thenReturn(sonarResults);
        when(knowledgeAnalyzer.startAnalysis(anyString(), eq(repositoryPath)))
                .thenReturn(mock(KnowledgeAnalyzerContext.class));
        when(authorsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(AuthorsAnalyzerContext.class));
        when(fileInfoAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(FileInfoAnalyzerContext.class));
        when(activityTrendsAnalyzer.startAnalysis(anyString(), eq(null)))
                .thenReturn(mock(ActivityTrendsContext.class));
        when(couplingAnalyzer.startAnalysis(anyString(), eq(repositoryPath), eq(null)))
                .thenReturn(mock(CouplingAnalyzerContext.class));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendSuccess(eq(sessionId), anyString());
        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());
        AnalysisInfo finalInfo = captor.getValue();
        assertEquals(AnalysisInfo.AnalysisStatus.COMPLETED, finalInfo.getStatus());
    }

    @Test
    void handlesInvalidRepositoryUrlExceptionWithSseError() {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("invalid-url");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new InvalidRepositoryUrlException("Invalid URL"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Invalid URL");
    }

    @Test
    void handlesRepositoryCloneExceptionWithSseError() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new RepositoryCloneException("Clone failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Clone failed");
    }

    @Test
    void handlesRepositoryUpdateExceptionWithSseError() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new RepositoryUpdateException("Update failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Update failed");
    }

    @Test
    void handlesLogProcessingExceptionWithSseError() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new LogProcessingException("Log processing failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Log processing failed");
    }

    @Test
    void handlesAnalysisExceptionWithSseError() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new RuntimeException("Parsing failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Parsing failed");
    }

    @Test
    void handlesUnexpectedExceptionWithSseErrorMessage() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");

        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new RuntimeException("Unexpected error"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        verify(wsPublisher).sendError(sessionId, "Unexpected error");
    }

    @Test
    void marksAnalysisAsFailedWhenLogProcessingFails() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        AnalysisInfo analysisInfo = new AnalysisInfo();
        analysisInfo.setId("test-id");

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new LogProcessingException("Log extraction failed"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());

        boolean hasFailedStatus = captor.getAllValues().stream()
                .anyMatch(info -> info.getStatus() == AnalysisInfo.AnalysisStatus.FAILED);
        assertTrue(hasFailedStatus, "Analysis should be marked as FAILED");

        verify(wsPublisher).sendError(sessionId, "Log extraction failed");
    }

    @Test
    void marksAnalysisAsFailedWhenUnexpectedErrorOccurs() throws IOException {
        RepositoryInfo repositoryInfo = mock(RepositoryInfo.class);
        when(repositoryInfo.getRemoteUrl()).thenReturn("https://example.com/repo.git");
        when(repositoryInfo.getLocalPath()).thenReturn("/local/repo");
        when(repositoryInfo.getName()).thenReturn("repo-name");
        when(repositoryInfo.getOwner()).thenReturn("repo-owner");
        when(repositoryInfo.getPlatform()).thenReturn("GitHub");

        LocalDate startDate = LocalDate.of(2023, 1, 1);
        String sessionId = "test-session-id";

        Path repositoryPath = Path.of("/local/repo");
        AnalysisInfo analysisInfo = new AnalysisInfo();
        analysisInfo.setId("test-id");

        when(analysisInfoRepository.save(any(AnalysisInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(logExtractor.extractAndParseCommits(eq(repositoryPath), eq(startDate), eq(null)))
                .thenThrow(new RuntimeException("Unexpected error"));

        repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, null, sessionId, null);

        ArgumentCaptor<AnalysisInfo> captor = ArgumentCaptor.forClass(AnalysisInfo.class);
        verify(analysisInfoRepository, atLeastOnce()).save(captor.capture());

        boolean hasFailedStatus = captor.getAllValues().stream()
                .anyMatch(info -> info.getStatus() == AnalysisInfo.AnalysisStatus.FAILED);
        assertTrue(hasFailedStatus, "Analysis should be marked as FAILED");

        verify(wsPublisher).sendError(sessionId, "Unexpected error");
    }

}

package io.github.marg4ryn.strata.unit.sonar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.sonar.config.SonarProperties;
import io.github.marg4ryn.strata.sonar.model.analysisstatus.SonarAnalysisState;
import io.github.marg4ryn.strata.sonar.model.analysisstatus.SonarAnalysisStatus;
import io.github.marg4ryn.strata.sonar.repository.SonarAnalysisStatusRepository;
import io.github.marg4ryn.strata.sonar.service.SonarAnalysisExecutor;
import io.github.marg4ryn.strata.sonar.service.SonarClient;
import io.github.marg4ryn.strata.sonar.service.SonarResultDownloader;
import io.github.marg4ryn.strata.sonar.service.SonarService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SonarServiceTest {

    @Mock
    private SonarClient sonarClient;
    @Mock
    private SonarProperties sonarProperties;
    @Mock
    private SonarAnalysisExecutor sonarAnalysisExecutor;
    @Mock
    private SonarAnalysisStatusRepository sonarAnalysisStatusRepository;

    @InjectMocks
    private SonarService sonarService;

    @Test
    void getSonarAnalysisStatusShouldReturnStatusWhenExists() {
        String repoAnalysisId = "123";
        SonarAnalysisStatus expectedStatus = new SonarAnalysisStatus();
        when(sonarAnalysisStatusRepository.findByRepoAnalysisId(repoAnalysisId))
                .thenReturn(Optional.of(expectedStatus));

        SonarAnalysisStatus result = sonarService.getSonarAnalysisStatus(repoAnalysisId);

        assertEquals(expectedStatus, result);
    }

    @Test
    void getSonarAnalysisStatusShouldThrowExceptionWhenNotFound() {
        String repoAnalysisId = "123";
        when(sonarAnalysisStatusRepository.findByRepoAnalysisId(repoAnalysisId))
                .thenReturn(Optional.empty());

        assertThrows(ObjectNotFoundException.class, () -> sonarService.getSonarAnalysisStatus(repoAnalysisId));
    }

    @Test
    void prepareConnectionShouldReturnTrueWhenTokenIsValid() {
        when(sonarClient.validateToken(anyString())).thenReturn(true);
        when(sonarProperties.getToken()).thenReturn("token");

        boolean result = sonarService.prepareConnection();

        assertTrue(result);
        verify(sonarClient, never()).logIn();
    }

    @Test
    void prepareConnectionShouldLogInAndSetNewTokenWhenTokenIsInvalid() {
        when(sonarClient.validateToken(null)).thenReturn(false);
        when(sonarClient.generateToken(anyString())).thenReturn("new-token");

        AtomicReference<String> tokenRef = new AtomicReference<>(null);
        when(sonarProperties.getToken()).thenAnswer(_ -> tokenRef.get());
        doAnswer(invocation -> {
            tokenRef.set(invocation.getArgument(0));
            return null;
        }).when(sonarProperties).setToken(anyString());


        boolean result = sonarService.prepareConnection();

        assertTrue(result);
        verify(sonarClient).logIn();
        verify(sonarProperties).setToken("new-token");
    }

    @Test
    void runAnalysisShouldThrowExceptionWhenProjectPathDoesNotExist() {
        Path projectPath = Path.of("/invalid/path");
        try (var filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.exists(projectPath)).thenReturn(false);

            assertThrows(ObjectNotFoundException.class, () -> sonarService.runAnalysis("123", projectPath, "key", "name"));
        }
    }

    @Test
    void runAnalysisShouldThrowExceptionWhenAnalysisAlreadyStarted() {
        String projectKey = "key";
        String repoAnalysisId = "123";
        when(sonarAnalysisStatusRepository.findFirstByProjectKeyOrderByStartTimeDesc(projectKey))
                .thenReturn(Optional.of(new SonarAnalysisStatus(repoAnalysisId, projectKey, SonarAnalysisState.PENDING, "")));

        assertThrows(IllegalStateException.class, () -> sonarService.runAnalysis("123", Path.of("/valid/path"), projectKey, "name"));
    }

    @Test
    void runAnalysisShouldStartAnalysisWhenConditionsAreMet() {
        String repoAnalysisId = "123";
        Path projectPath = Path.of("/valid/path");
        String projectKey = "key";
        String projectName = "name";
        SonarAnalysisStatus status = new SonarAnalysisStatus(repoAnalysisId, projectKey, SonarAnalysisState.PENDING, "Pending");
        status.setId(repoAnalysisId);
        when(sonarClient.isAvailable()).thenReturn(true);
        when(sonarProperties.getToken()).thenReturn("token");
        when(sonarClient.validateToken(anyString())).thenReturn(true);
        when(sonarAnalysisStatusRepository.save(any(SonarAnalysisStatus.class))).thenReturn(status);
        CompletableFuture<SonarResultDownloader.SonarAnalysisResults> future = new CompletableFuture<>();
        when(sonarAnalysisExecutor.runAnalysisAsync(anyString(), anyString(), any(), anyString(), anyString())).thenReturn(future);

        try (var filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.exists(projectPath)).thenReturn(true);
            filesMock.when(() -> Files.isDirectory(projectPath)).thenReturn(true);

            CompletableFuture<SonarResultDownloader.SonarAnalysisResults> result = sonarService.runAnalysis(repoAnalysisId, projectPath, projectKey, projectName);

            assertNotNull(result);
            verify(sonarAnalysisStatusRepository).save(any(SonarAnalysisStatus.class));
            verify(sonarAnalysisExecutor).runAnalysisAsync(anyString(), anyString(), any(), anyString(), anyString());
        }
    }

    @Test
    void runAnalysisShouldSkipAnalysisWhenSonarIsNotAvailable() {
        Path projectPath = Path.of("/valid/path");
        when(sonarClient.isAvailable()).thenReturn(false);

        try (var filesMock = mockStatic(Files.class)) {
            filesMock.when(() -> Files.exists(projectPath)).thenReturn(true);
            filesMock.when(() -> Files.isDirectory(projectPath)).thenReturn(true);

            CompletableFuture<SonarResultDownloader.SonarAnalysisResults> result = sonarService.runAnalysis("123", projectPath, "key", "name");

            assertNotNull(result);
            assertNull(result.join());
            verify(sonarClient, never()).logIn();
            verify(sonarAnalysisStatusRepository, never()).save(any(SonarAnalysisStatus.class));
            verify(sonarAnalysisExecutor, never()).runAnalysisAsync(anyString(), anyString(), any(), anyString(), anyString());
        }
    }
}

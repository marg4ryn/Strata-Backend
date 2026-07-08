package io.github.marg4ryn.strata.repositorymanagement.service;

import io.github.marg4ryn.strata.repositoryanalysis.websocket.AnalysisWebSocketPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import io.github.marg4ryn.strata.common.sse.AnalysisSseStatus;
import io.github.marg4ryn.strata.common.sse.AnalysisSsePublisher;
import io.github.marg4ryn.strata.common.exception.InvalidRepositoryUrlException;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;
import io.github.marg4ryn.strata.repositorymanagement.repository.RepositoryInfoRepository;
import io.github.marg4ryn.strata.repositorymanagement.operation.RepositoryCloner;
import io.github.marg4ryn.strata.repositorymanagement.operation.RepositoryUpdater;
import io.github.marg4ryn.strata.repositorymanagement.parser.RepositoryUrlParser;
import io.github.marg4ryn.strata.repositorymanagement.storage.DiskSpaceManager;
import org.springframework.web.socket.WebSocketSession;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryManagementService {

    private final RepositoryUrlParser repositoryUrlParser;
    private final RepositoryInfoRepository repositoryInfoRepository;
    private final RepositoryCloner repositoryCloner;
    private final RepositoryUpdater repositoryUpdater;
    private final DiskSpaceManager diskSpaceManager;
    private final AnalysisWebSocketPublisher wsPublisher;

    public RepositoryInfo cloneOrUpdateRepository(String repositoryUrl, WebSocketSession session) {
        try {
            RepositoryUrlParser.RepositoryData repositoryData = repositoryUrlParser.parse(repositoryUrl);
            Optional<RepositoryInfo> repositoryInfoOptional = repositoryInfoRepository.findByNameAndOwnerAndPlatform(
                    repositoryData.name(),
                    repositoryData.owner(),
                    repositoryData.platform()
            );
            RepositoryState repositoryState = determineRepositoryState(repositoryInfoOptional);

            return switch (repositoryState) {
                case NONEXISTENT -> {
                    wsPublisher.sendProgress(session, AnalysisSseStatus.CLONING);
                    yield repositoryCloner.clone(repositoryData);
                }
                case VALID -> {
                    wsPublisher.sendProgress(session, AnalysisSseStatus.UPDATING);
                    yield repositoryUpdater.update(repositoryInfoOptional.get());
                }
                case CORRUPTED, DB_ONLY -> {
                    cleanupRepository(repositoryInfoOptional.get());
                    wsPublisher.sendProgress(session, AnalysisSseStatus.CLONING);
                    yield repositoryCloner.clone(repositoryData);
                }
            };

        } catch (InvalidRepositoryUrlException e) {
            log.error("Invalid repository URL {}: {}", repositoryUrl, e.getMessage(), e);
            throw e;
        }
    }

    private RepositoryState determineRepositoryState(Optional<RepositoryInfo> repositoryInfoOptional) {
        if (repositoryInfoOptional.isEmpty()) return RepositoryState.NONEXISTENT;

        RepositoryInfo repositoryInfo = repositoryInfoOptional.get();
        Path localPath = Path.of(repositoryInfo.getLocalPath());

        if (!Files.exists(localPath)) return RepositoryState.DB_ONLY;
        if (!Files.isReadable(localPath) && !Files.isWritable(localPath)) return RepositoryState.CORRUPTED;
        if (!isValidGitRepository(localPath)) return RepositoryState.CORRUPTED;

        return RepositoryState.VALID;
    }

    public boolean isValidGitRepository(Path localPath) {
        try {
            Path gitDir = localPath.resolve(".git");
            if (!Files.exists(gitDir) || !Files.isDirectory(gitDir)) {
                return false;
            }
            try (Git git = Git.open(localPath.toFile())) {
                git.getRepository().getObjectDatabase();
                return true;
            }

        } catch (Exception e) {
            return false;
        }
    }

    private void cleanupRepository(RepositoryInfo repositoryInfo) {
        repositoryInfoRepository.delete(repositoryInfo);
        diskSpaceManager.deleteRepositoryDirectory(
                Path.of(repositoryInfo.getLocalPath()).toFile(),
                repositoryInfo.getRemoteUrl()
        );
    }

    private enum RepositoryState {
        VALID,
        CORRUPTED,
        DB_ONLY,
        NONEXISTENT
    }

}

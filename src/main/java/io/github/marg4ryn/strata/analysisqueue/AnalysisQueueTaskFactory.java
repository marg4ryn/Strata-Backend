package io.github.marg4ryn.strata.analysisqueue;

import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import io.github.marg4ryn.strata.fileanalysis.service.FileAnalysisService;
import io.github.marg4ryn.strata.common.exception.AnalysisException;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.repository.FileInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.service.RepositoryAnalysisService;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;
import io.github.marg4ryn.strata.user.model.User;

import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisQueueTaskFactory {

    private final RepositoryAnalysisService repositoryAnalysisService;
    private final FileAnalysisService fileAnalysisService;
    private final AnalysisInfoRepository analysisInfoRepository;
    private final FileInfoRepository fileInfoRepository;

    @Setter
    private ConcurrentHashMap<String, RepositoryInfo> repositoryInfoCache;

    public AnalysisQueueTask createRepositoryAnalysisTask(
            String repositoryUrl,
            LocalDate startDate,
            LocalDate endDate,
            SseEmitter emitter,
            User user
    ) {
        log.debug("Creating repository analysis task for: {}", repositoryUrl);

        Runnable analysisTask = () -> {
            RepositoryInfo repositoryInfo = repositoryInfoCache.get(repositoryUrl);
            if (repositoryInfo != null) {
                repositoryAnalysisService.runRepositoryAnalysis(repositoryInfo, startDate, endDate, emitter, user);
            } else {
                log.error("Repository info not found in cache for repository: {}", repositoryUrl);
                throw new AnalysisException("Repository information not available");
            }
        };

        return new AnalysisQueueTask(repositoryUrl, endDate, emitter, analysisTask);
    }

    public AnalysisQueueTask createFileAnalysisTask(String analysisId, String filePath, CompletableFuture<Void> future) {
        log.debug("Creating file analysis task for analysisId: {}, file: {}", analysisId, filePath);

        AnalysisInfo analysisInfo = analysisInfoRepository.findById(analysisId)
                .orElseThrow(() -> {
                    log.error("Analysis not found with ID: {}", analysisId);
                    return new IllegalArgumentException("Analysis with ID '" + analysisId + "' does not exist.");
                });

        if (analysisInfo.getStatus() != AnalysisInfo.AnalysisStatus.COMPLETED) {
            log.error("Analysis '{}' is not completed. Current status: {}", analysisId, analysisInfo.getStatus());
            throw new IllegalStateException("Analysis with ID '" + analysisId + "' is not completed.");
        }

        boolean fileExistsInAnalysis = fileInfoRepository.existsByAnalysisIdAndFilePath(analysisId, filePath);
        if (!fileExistsInAnalysis) {
            log.warn("File '{}' does not exist in analysis '{}'", filePath, analysisId);
            throw new IllegalArgumentException("File '" + filePath + "' does not exist in analysis.");
        }

        LocalDate endDate = analysisInfo.getEndDate();

        Runnable analysisTask = () -> {
            RepositoryInfo repositoryInfo = repositoryInfoCache.get(analysisInfo.getRepositoryUrl());
            if (repositoryInfo != null) {
                fileAnalysisService.runFileAnalysis(repositoryInfo, analysisInfo, filePath);
                future.complete(null);
            } else {
                log.error("Repository info not found in cache for analysis ID: {}", analysisId);
                future.completeExceptionally(
                        new AnalysisException("Repository information not available")
                );
            }
        };

        return new AnalysisQueueTask(analysisInfo.getRepositoryUrl(), endDate, analysisTask);
    }

}

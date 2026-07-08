package io.github.marg4ryn.strata.fileanalysis.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.common.cloc.ClocService;
import io.github.marg4ryn.strata.common.cloc.model.FileLinesData;
import io.github.marg4ryn.strata.common.exception.AnalysisException;
import io.github.marg4ryn.strata.common.exception.LogProcessingException;
import io.github.marg4ryn.strata.common.util.RepositoryFileUrlBuilder;
import io.github.marg4ryn.strata.fileanalysis.blame.FileBlameExtractor;
import io.github.marg4ryn.strata.fileanalysis.blame.model.FileAuthorStatistics;
import io.github.marg4ryn.strata.fileanalysis.complexity.model.FileComplexityReport;
import io.github.marg4ryn.strata.fileanalysis.complexity.model.MethodComplexity;
import io.github.marg4ryn.strata.fileanalysis.complexity.service.FileComplexityService;
import io.github.marg4ryn.strata.fileanalysis.config.FileAnalysisConfig;
import io.github.marg4ryn.strata.fileanalysis.logprocessing.FileLogExtractor;
import io.github.marg4ryn.strata.fileanalysis.logprocessing.model.FileCommit;
import io.github.marg4ryn.strata.fileanalysis.methods.MethodsAnalyzer;
import io.github.marg4ryn.strata.fileanalysis.methods.model.MethodStatistics;
import io.github.marg4ryn.strata.fileanalysis.model.FileAnalysisResult;
import io.github.marg4ryn.strata.fileanalysis.model.FileVersionStatistics;
import io.github.marg4ryn.strata.fileanalysis.repository.FileAnalysisResultRepository;
import io.github.marg4ryn.strata.fileanalysis.versionextraction.FileVersionExtractor;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileAnalysisService {

    private final FileAnalysisConfig fileAnalysisConfig;
    private final FileLogExtractor fileLogExtractor;
    private final FileVersionExtractor fileVersionExtractor;
    private final FileComplexityService fileComplexityService;
    private final ClocService clocService;
    private final FileBlameExtractor fileBlameExtractor;
    private final MethodsAnalyzer methodsAnalyzer;
    private final FileAnalysisResultRepository fileAnalysisResultRepository;

    public void runFileAnalysis(
            RepositoryInfo repositoryInfo,
            AnalysisInfo analysisInfo,
            String filePath
    ) {
        try {
            executeFileAnalysis(repositoryInfo, analysisInfo, filePath);

        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument in file analysis: {}", e.getMessage());
            throw e;

        } catch (LogProcessingException e) {
            log.error("Log processing failed for file {}: {}", filePath, e.getMessage());
            throw e;

        } catch (AnalysisException e) {
            log.error("Analysis failed for file {}: {}", filePath, e.getMessage());
            throw e;

        } catch (Exception e) {
            log.error("Unexpected error during file analysis for file {}: {}", filePath, e.getMessage());
            throw e;
        }
    }

    private void executeFileAnalysis(
            RepositoryInfo repositoryInfo,
            AnalysisInfo analysisInfo,
            String filePath
    ) {
        log.info("Starting analysis for file {} in repository: {}", filePath, repositoryInfo.getRemoteUrl());

        FileAnalysisResult fileAnalysisResult = createFileAnalysisResult(analysisInfo.getId(), filePath);
        fileAnalysisResultRepository.save(fileAnalysisResult);

        Path repositoryPath = Path.of(repositoryInfo.getLocalPath());
        Path outputPath = getOutputPath(analysisInfo.getId(), filePath);
        Path currentFilePath = repositoryPath.resolve(filePath);
        String fileExtension = FilenameUtils.getExtension(filePath);

        List<FileCommit> fileCommits = fileLogExtractor.extractAndParseFileCommits(
                repositoryPath,
                filePath,
                analysisInfo.getStartDate(),
                analysisInfo.getEndDate()
        );

        String lastCommitHash = fileCommits.getLast().hash();

        fileAnalysisResult.setFileCommits(fileCommits);
        fileAnalysisResult.setTotalFileVersions(fileCommits.size());

        try {
            fileVersionExtractor.extractFileVersions(repositoryPath, fileCommits, outputPath);

            CompletableFuture<Map<String, FileComplexityReport>> complexityFuture =
                    fileComplexityService.analyze(outputPath, fileExtension);
            CompletableFuture<Map<String, FileLinesData>> clocFuture = clocService.analyzeDirectory(outputPath);

            List<FileAuthorStatistics> currentAuthors = fileBlameExtractor.extractCurrentAuthors(currentFilePath);

            Map<String, FileLinesData> clocResults = collectFutureResults(clocFuture, "cloc");
            Map<String, FileComplexityReport> complexityResults = collectFutureResults(complexityFuture, "complexity");

            List<MethodStatistics> methodsStatistics = methodsAnalyzer.analyzeMethods(
                    repositoryPath, fileCommits, complexityResults, analysisInfo.getEndDate()
            );

            combineClocResults(fileAnalysisResult, clocResults, repositoryInfo);
            combineComplexityResults(fileAnalysisResult, complexityResults);
            combineCurrentAuthorsResults(fileAnalysisResult, currentAuthors);
            combineMethodsStatisticsResults(
                    fileAnalysisResult, methodsStatistics, repositoryInfo, filePath, lastCommitHash, complexityResults
            );

            fileAnalysisResult.markAsCompleted();
            fileAnalysisResultRepository.save(fileAnalysisResult);

            log.info("Analysis completed for file {} in repository: {}", filePath, repositoryInfo.getRemoteUrl());

        } finally {
            try {
                cleanupOutputDirectory(outputPath);
            } catch (IOException e) {
                log.warn("Could not delete directory {}", outputPath, e);
            }
        }
    }

    private FileAnalysisResult createFileAnalysisResult(String analysisId, String filePath) {
        return FileAnalysisResult.builder()
                .analysisId(analysisId)
                .filePath(filePath)
                .build();
    }

    private Path getOutputPath(String analysisId, String filePath) {
        String filePathHash = Integer.toHexString(filePath.hashCode());
        return Path.of(fileAnalysisConfig.getBaseDirectory(), "x-ray", analysisId, filePathHash);
    }

    private <T> Map<String, T> collectFutureResults(CompletableFuture<Map<String, T>> future, String resultType) {
        try {
            return future.get();
        } catch (InterruptedException | ExecutionException e) {
            log.error("Error retrieving {} results: {}", resultType, e.getMessage(), e);
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new HashMap<>();
        }
    }

    private void combineClocResults(
            FileAnalysisResult fileAnalysisResult,
            Map<String, FileLinesData> clocResults,
            RepositoryInfo repositoryInfo
    ) {
        String fileExtension = FilenameUtils.getExtension(fileAnalysisResult.getFilePath());
        List<FileVersionStatistics> statistics = new ArrayList<>();

        for (FileCommit commit : fileAnalysisResult.getFileCommits()) {
            String fileName = commit.hash() + "." + fileExtension;
            FileLinesData fileLinesData = clocResults.get(fileName);

            String url = RepositoryFileUrlBuilder.buildFileUrl(
                    repositoryInfo.getPlatform(),
                    repositoryInfo.getRemoteUrl(),
                    commit.path(),
                    commit.hash()
            );

            FileVersionStatistics.FileVersionStatisticsBuilder builder = FileVersionStatistics.builder()
                    .hash(commit.hash())
                    .date(commit.date())
                    .path(commit.path())
                    .url(url);

            if (fileLinesData != null) {
                builder.totalLines(fileLinesData.total())
                        .codeLines(fileLinesData.code())
                        .commentLines(fileLinesData.comment())
                        .blankLines(fileLinesData.blank());
            } else if (!statistics.isEmpty()) {
                FileVersionStatistics previousStats = statistics.getLast();
                builder.totalLines(previousStats.getTotalLines())
                        .codeLines(previousStats.getCodeLines())
                        .commentLines(previousStats.getCommentLines())
                        .blankLines(previousStats.getBlankLines());
            }

            statistics.add(builder.build());
        }

        fileAnalysisResult.setFileVersionStatistics(statistics);
    }

    private void combineComplexityResults(
            FileAnalysisResult fileAnalysisResult,
            Map<String, FileComplexityReport> complexityResults
    ) {
        List<FileVersionStatistics> statistics = fileAnalysisResult.getFileVersionStatistics();
        if (statistics == null || statistics.isEmpty()) return;

        for (int i = 0; i < statistics.size(); i++) {
            FileVersionStatistics stats = statistics.get(i);
            FileComplexityReport report = complexityResults.get(stats.getHash());

            if (report != null) {
                stats.setComplexity(report.getTotalCCN());
                stats.setNumberOfMethods(report.getMethodsCount());
            } else if (i > 0) {
                FileVersionStatistics previousStats = statistics.get(i - 1);
                stats.setComplexity(previousStats.getComplexity());
                stats.setNumberOfMethods(previousStats.getNumberOfMethods());
            }
        }
    }

    private void combineCurrentAuthorsResults(
            FileAnalysisResult fileAnalysisResult,
            List<FileAuthorStatistics> currentAuthors
    ) {
        fileAnalysisResult.setCurrentAuthors(currentAuthors);
        fileAnalysisResult.setNumberOfCurrentAuthors(currentAuthors.size());
    }

    private void combineMethodsStatisticsResults(
            FileAnalysisResult fileAnalysisResult,
            List<MethodStatistics> methodsStatistics,
            RepositoryInfo repositoryInfo,
            String filePath,
            String lastCommitHash,
            Map<String, FileComplexityReport> complexityResults
    ) {
        FileComplexityReport lastCommitReport = complexityResults.get(lastCommitHash);

        if (lastCommitReport == null || lastCommitReport.getMethods() == null) {
            fileAnalysisResult.setMethodStatistics(List.of());
            return;
        }

        Set<String> validMethodNames = lastCommitReport.getMethods().stream()
                .map(MethodComplexity::getName)
                .collect(Collectors.toSet());

        List<MethodStatistics> filteredMethodsStatistics = methodsStatistics.stream()
                .filter(stats -> validMethodNames.contains(stats.getName()))
                .toList();

        for (MethodStatistics stats : filteredMethodsStatistics) {
            String url = RepositoryFileUrlBuilder.buildFileUrl(
                    repositoryInfo.getPlatform(),
                    repositoryInfo.getRemoteUrl(),
                    filePath,
                    lastCommitHash,
                    stats.getStartLine(),
                    stats.getEndLine()
            );
            stats.setUrl(url);
        }

        fileAnalysisResult.setNumberOfMethods(lastCommitReport.getMethodsCount());
        fileAnalysisResult.setMethodStatistics(filteredMethodsStatistics);
    }

    private void cleanupOutputDirectory(Path outputPath) throws IOException {
        FileUtils.deleteDirectory(outputPath.toFile());

        Path parentPath = outputPath.getParent();
        if (parentPath != null && parentPath.toFile().exists()) {
            if (FileUtils.isEmptyDirectory(parentPath.toFile())) {
                FileUtils.deleteDirectory(parentPath.toFile());
                log.debug("Deleted empty parent directory: {}", parentPath);
            }
        }
    }

}

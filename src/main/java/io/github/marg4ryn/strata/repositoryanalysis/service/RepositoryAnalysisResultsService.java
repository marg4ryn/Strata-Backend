package io.github.marg4ryn.strata.repositoryanalysis.service;

import io.github.marg4ryn.strata.repositoryanalysis.dto.*;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.model.ActivityTrends;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.repository.ActivityTrendsRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.model.AuthorStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.repository.AuthorStatisticsRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.repository.AuthorCouplingRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.repository.FileCouplingRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.model.FileInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.repository.FileInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.FileKnowledge;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.repository.FileKnowledgeRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.model.AnalysisStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.repository.AnalysisStatisticsRepository;
import io.github.marg4ryn.strata.repositoryanalysis.dto.*;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.*;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;
import io.github.marg4ryn.strata.sonar.repository.SonarRepoAnalysisComponentRepository;
import io.github.marg4ryn.strata.sonar.repository.SonarRepoAnalysisRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryAnalysisResultsService {

    private static final int MAX_CODE_AGE_DAYS = 365;

    private final AnalysisInfoRepository analysisInfoRepository;
    private final AnalysisStatisticsRepository analysisStatisticsRepository;
    private final FileInfoRepository fileInfoRepository;
    private final FileCouplingRepository fileCouplingRepository;
    private final FileKnowledgeRepository fileKnowledgeRepository;
    private final AuthorStatisticsRepository authorStatisticsRepository;
    private final AuthorCouplingRepository authorCouplingRepository;
    private final ActivityTrendsRepository activityTrendsRepository;
    private final SonarRepoAnalysisRepository sonarAnalysisRepository;
    private final SonarRepoAnalysisComponentRepository sonarAnalysisComponentRepository;

    private final RepositoryStructureService repositoryStructureService;

    private final AnalysisSummaryMapper analysisSummaryMapper;
    private final FileDataMapper fileDataMapper;
    private final FileInfoMapper fileInfoMapper;
    private final FileCouplingMapper fileCouplingMapper;
    private final FileKnowledgeMapper fileKnowledgeMapper;
    private final AuthorStatisticsMapper authorStatisticsMapper;
    private final AuthorCouplingMapper authorCouplingMapper;
    private final DailyStatsMapper dailyStatsMapper;

    public AnalysisSummaryDTO getAnalysisSummary(String analysisId) {
        checkIfAnalysisCompleted(analysisId);

        AnalysisInfo analysisInfo = analysisInfoRepository.findById(analysisId)
                .orElse(null);
        AnalysisStatistics analysisStatistics = analysisStatisticsRepository.findById(analysisId)
                .orElse(null);
        SonarRepoAnalysisResult sonarAnalysisResult = sonarAnalysisRepository.findByRepoAnalysisId(analysisId)
                .orElse(null);

        return analysisSummaryMapper.toDTO(analysisInfo, analysisStatistics, sonarAnalysisResult);
    }

    public RepositoryStructureNode getRepositoryStructure(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        List<FileInfo> fileInfoData = fileInfoRepository.findAllByAnalysisId(analysisId);
        return repositoryStructureService.buildRepositoryStructure(fileInfoData);
    }

    public List<RepositoryItemDTO> getAllItemsInRepository(String analysisId) {
        checkIfAnalysisCompleted(analysisId);

        var fileProjections = fileInfoRepository.findAllPathNamesByAnalysisId(analysisId);

        List<String> filePaths = fileProjections.stream()
                .map(FileInfoRepository.RepositoryItemProjection::getFilePath)
                .toList();

        Set<String> folderPaths = extractUniqueFolderPaths(filePaths);

        Stream<RepositoryItemDTO> fileItems = fileProjections.stream()
                .map(fileInfoMapper::toRepositoryItemDTO);

        Stream<RepositoryItemDTO> folderItems = folderPaths.stream()
                .map(folderPath -> {
                    String folderName = extractFolderName(folderPath);
                    return new RepositoryItemDTO(folderPath, folderName, "dir");
                });

        return Stream.concat(
                    Stream.of(new RepositoryItemDTO("/", "root", "dir")),
                    Stream.concat(folderItems, fileItems)
                )
                .sorted(Comparator.comparing(RepositoryItemDTO::path))
                .toList();
    }

    private Set<String> extractUniqueFolderPaths(Collection<String> filePaths) {
        Set<String> folderPaths = new HashSet<>();

        for (String filePath : filePaths) {
            int lastSlashIndex = filePath.lastIndexOf('/');
            while (lastSlashIndex > 0) {
                folderPaths.add(filePath.substring(0, lastSlashIndex));
                lastSlashIndex = filePath.lastIndexOf('/', lastSlashIndex - 1);
            }
        }

        return folderPaths;
    }

    private String extractFolderName(String folderPath) {
        int lastSlashIndex = folderPath.lastIndexOf('/');
        return lastSlashIndex >= 0 ? folderPath.substring(lastSlashIndex + 1) : folderPath;
    }

    public List<FileDataDTO> getAllFilesData(String analysisId) {
        checkIfAnalysisCompleted(analysisId);

        List<FileInfo> fileInfoData = fileInfoRepository.findAllByAnalysisId(analysisId);

        List<FileKnowledge> fileKnowledgeData = fileKnowledgeRepository.findAllByAnalysisId(analysisId);
        Map<String, FileKnowledge> knowledgeMap = fileKnowledgeData.stream()
                .collect(Collectors.toMap(FileKnowledge::getFilePath, fk -> fk));

        List<SonarRepoAnalysisComponent> sonarRepoAnalysisComponents = sonarAnalysisComponentRepository
                .findAllByRepoAnalysisId(analysisId);
        Map<String, SonarRepoAnalysisComponent> sonarComponentMap = sonarRepoAnalysisComponents.stream()
                .collect(Collectors.toMap(SonarRepoAnalysisComponent::getPath, sc -> sc));

        return fileInfoData.stream()
                .map(fileInfo -> {
                    FileKnowledge fileKnowledge = knowledgeMap.get(fileInfo.getFilePath());
                    SonarRepoAnalysisComponent sonarAnalysisComponent = sonarComponentMap.get(fileInfo.getFilePath());
                    return fileDataMapper.toDTO(fileInfo, fileKnowledge, sonarAnalysisComponent);
                })
                .toList();
    }

    public FileDataDTO getFileData(String analysisId, String path) {
        checkIfAnalysisCompleted(analysisId);

        FileInfo fileInfo = fileInfoRepository.findByAnalysisIdAndFilePath(analysisId, path)
                .orElseThrow(() -> {
                    log.warn("File with path '{}' not found in analysis with ID '{}'.", path, analysisId);
                    return new ObjectNotFoundException("File with path '" + path + "' not found in analysis.");
                });

        FileKnowledge fileKnowledge = fileKnowledgeRepository.findByAnalysisIdAndFilePath(analysisId, path)
                .orElse(null);
        SonarRepoAnalysisComponent sonarAnalysisComponent = sonarAnalysisComponentRepository
                .findByRepoAnalysisIdAndPath(analysisId, path)
                .orElse(null);

        return fileDataMapper.toDTO(fileInfo, fileKnowledge, sonarAnalysisComponent);
    }

    public List<FileTypeDTO> getAllFilesTypes(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileInfoRepository.findAllTypesByAnalysisId(analysisId);

        return projections.stream()
                .map(fileInfoMapper::toTypeDTO)
                .toList();
    }

    public List<FileCouplingDTO> getAllFilesCoupling(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileCouplingRepository.findAllCouplingDataByAnalysisId(analysisId);

        return projections.stream()
                .map(fileCouplingMapper::toDTO)
                .toList();
    }

    public List<FileCodeAgeDTO> getAllFilesCodeAge(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileInfoRepository.findAllCodeAgesByAnalysisId(analysisId);

        return projections.stream()
                .filter(projection -> projection.getCodeAgeDays() < MAX_CODE_AGE_DAYS)
                .map(projection -> {
                    int cappedCodeAge = Math.min(projection.getCodeAgeDays(), MAX_CODE_AGE_DAYS);
                    double normalizedValue = Math.round(100.0 - cappedCodeAge * 100.0 / MAX_CODE_AGE_DAYS) / 100.0;
                    return fileInfoMapper.toCodeAgeDTO(projection, normalizedValue);
                })
                .toList();
    }

    public List<FileKnowledgeLossRiskDTO> getAllFilesKnowledgeLossRisk(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileKnowledgeRepository.findAllKnowledgeLossRiskByAnalysisId(analysisId);

        return projections.stream()
                .map(projection -> {
                    double normalizedValue = Math.round(projection.getKnowledgeLoss()) / 100.0;
                    return fileKnowledgeMapper.toKnowledgeLossRiskDTO(projection, normalizedValue);
                })
                .toList();
    }

    public List<FileLeadAuthorDTO> getAllFilesLeadAuthors(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileKnowledgeRepository.findAllLeadAuthorsByAnalysisId(analysisId);

        return projections.stream()
                .map(fileKnowledgeMapper::toLeadAuthorDTO)
                .toList();
    }

    public List<HotspotDTO> getHotspots(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = fileInfoRepository.findAllHotspotsByAnalysisId(analysisId);

        int maxCommits = 1;
        int maxCodeLines = 1;
        List<FileInfoRepository.HotspotProjection> codeFiles = new ArrayList<>();

        for (var projection : projections) {
            if (projection.getCodeLines() != null) {
                codeFiles.add(projection);
                maxCommits = Math.max(maxCommits, projection.getCommitsInHotspotAnalysisPeriod());
                maxCodeLines = Math.max(maxCodeLines, projection.getCodeLines());
            }
        }

        if (codeFiles.isEmpty()) {
            return List.of();
        }

        final double invMaxCommits = 1.0 / maxCommits;
        final double invMaxCodeLines = 1.0 / maxCodeLines;

        double maxHotspotScore = codeFiles.stream()
                .mapToDouble(projection -> {
                    double normalizedCommits = projection.getCommitsInHotspotAnalysisPeriod() * invMaxCommits;
                    double normalizedCodeLines = projection.getCodeLines() * invMaxCodeLines;
                    return calculateHotSpotScore(normalizedCommits, normalizedCodeLines);
                })
                .max()
                .orElse(1.0);

        final double invMaxHotspotScore = 1.0 / maxHotspotScore;

        return codeFiles.stream()
                .map(projection -> {
                    double normalizedCommits = projection.getCommitsInHotspotAnalysisPeriod() * invMaxCommits;
                    double normalizedCodeLines = projection.getCodeLines() * invMaxCodeLines;
                    double hotspotScore = calculateHotSpotScore(normalizedCommits, normalizedCodeLines);
                    double normalizedValue = Math.round(hotspotScore * invMaxHotspotScore * 100.0) / 100.0;

                    return fileInfoMapper.toHotspotDTO(projection, normalizedValue);
                })
                .filter(dto -> dto.normalizedValue() != 0.0)
                .toList();
    }

    private double calculateHotSpotScore(double normalizedCommits, double normalizedCodeLines) {
        return Math.pow(normalizedCommits, 0.65) * Math.pow(normalizedCodeLines, 0.35);
    }

    public List<AuthorSummaryDTO> getAllAuthors(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = authorStatisticsRepository.findAllSummariesByAnalysisId(analysisId);

        return projections.stream()
                .map(authorStatisticsMapper::toSummaryDTO)
                .toList();
    }

    public List<AuthorStatisticsDTO> getAllAuthorsStatistics(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        List<AuthorStatistics> authorStatistics = authorStatisticsRepository.findAllByAnalysisId(analysisId);

        return authorStatistics.stream()
                .map(authorStatisticsMapper::toDTO)
                .toList();
    }

    public AuthorStatisticsDTO getAuthorStatistics(String analysisId, String name) {
        checkIfAnalysisCompleted(analysisId);

        AuthorStatistics authorStatistics = authorStatisticsRepository.findByAnalysisIdAndName(analysisId, name)
                .orElseThrow(() -> {
                    log.warn("Author with name '{}' not found in analysis with ID '{}'.", name, analysisId);
                    return new ObjectNotFoundException("Author with name '" + name + "' not found in analysis.");
                });

        return authorStatisticsMapper.toDTO(authorStatistics);
    }

    public List<AuthorCouplingDTO> getAllAuthorsCouplings(String analysisId) {
        checkIfAnalysisCompleted(analysisId);
        var projections = authorCouplingRepository.findAllCouplingDataByAnalysisId(analysisId);

        return projections.stream()
                .map(authorCouplingMapper::toDTO)
                .toList();
    }

    public List<DailyStatsDTO> getActivityTrends(String analysisId) {
        checkIfAnalysisCompleted(analysisId);

        ActivityTrends activityTrends = activityTrendsRepository.findById(analysisId)
                .orElseThrow(() -> {
                    log.warn("Activity trends not found for analysis with ID '{}'.", analysisId);
                    return new ObjectNotFoundException("Activity trends not found for analysis.");
                });

        return activityTrends.getDailyStats().stream()
                .map(dailyStatsMapper::toDTO)
                .toList();
    }

    private void checkIfAnalysisCompleted(String analysisId) {
        if (!analysisInfoRepository.existsById(analysisId)) {
            log.warn("Analysis with ID '{}' does not exist.", analysisId);
            throw new ObjectNotFoundException("Analysis with ID '" + analysisId + "' does not exist.");
        }

        if (!analysisInfoRepository.isAnalysisCompleted(analysisId)) {
            log.warn("Analysis with ID '{}' is not completed.", analysisId);
            throw new IllegalStateException("Analysis with ID '" + analysisId + "' is not completed.");
        }
    }

}

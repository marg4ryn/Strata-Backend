package io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.authors.repository.AuthorStatisticsRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.dto.FileTypeMetrics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.dto.LineStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.repository.FileInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.model.AnalysisStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.model.FileTypeStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.repository.AnalysisStatisticsRepository;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisStatisticsCalculator {

    private final AnalysisStatisticsRepository analysisStatisticsRepository;
    private final FileInfoRepository fileInfoRepository;
    private final AuthorStatisticsRepository authorStatisticsRepository;

    public void calculateStatistics(String analysisId) {
        log.debug("Calculating analysis summary for analysis ID: {}", analysisId);

        int authors = authorStatisticsRepository.countAllByAnalysisId(analysisId);
        int activeAuthors = authorStatisticsRepository.countActiveAuthorsByAnalysisId(analysisId);
        int commits = authorStatisticsRepository.sumCommitsByAnalysisId(analysisId);

        int files = fileInfoRepository.countAllByAnalysisId(analysisId);
        LineStatistics lineStats = fileInfoRepository.getLineStatisticsByAnalysisId(analysisId);
        List<FileTypeStatistics> fileTypeSummaries = convertToFileTypeStatistics(
                fileInfoRepository.getFileTypeMetricsByAnalysisId(analysisId)
        );

        AnalysisStatistics summary = AnalysisStatistics.builder()
                        .analysisId(analysisId)
                        .authors(authors)
                        .activeAuthors(activeAuthors)
                        .commits(commits)
                        .files(files)
                        .codeLines(lineStats != null ? lineStats.getCodeLines() : null)
                        .commentLines(lineStats != null ? lineStats.getCommentLines() : null)
                        .blankLines(lineStats != null ? lineStats.getBlankLines() : null)
                        .fileTypeSummaries(fileTypeSummaries)
                        .build();

        try {
            analysisStatisticsRepository.save(summary);
            log.debug("Saved analysis summary for ID: {}", analysisId);
        } catch (Exception e) {
            log.error("Error saving analysis summary ID: {}: {}", analysisId, e.getMessage(), e);
        }
    }

    private List<FileTypeStatistics> convertToFileTypeStatistics(List<FileTypeMetrics> fileTypeMetrics) {
        return fileTypeMetrics.stream()
                .map(stats -> FileTypeStatistics.builder()
                        .fileType(stats.getFileType())
                        .files(stats.getFiles())
                        .codeLines(stats.getCodeLines())
                        .commentLines(stats.getCommentLines())
                        .blankLines(stats.getBlankLines())
                        .build())
                .toList();
    }

}

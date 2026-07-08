package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.statistics.model.AnalysisStatistics;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisInfoDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisSummaryDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisStatisticsDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.SonarAnalysisResultDTO;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;

@Component
@RequiredArgsConstructor
public class AnalysisSummaryMapper {

    private final AnalysisInfoMapper analysisInfoMapper;
    private final AnalysisStatisticsMapper analysisStatisticsMapper;
    private final SonarAnalysisResultMapper sonarAnalysisResultMapper;

    public AnalysisSummaryDTO toDTO(
            AnalysisInfo analysisInfo,
            AnalysisStatistics analysisStatistics,
            SonarRepoAnalysisResult sonarAnalysisResult
    ) {
        AnalysisInfoDTO analysisInfoDTO = analysisInfoMapper.toDTO(analysisInfo);
        AnalysisStatisticsDTO analysisStatisticsDTO = analysisStatisticsMapper.toDTO(analysisStatistics);
        SonarAnalysisResultDTO sonarAnalysisResultDTO = sonarAnalysisResultMapper.toDTO(sonarAnalysisResult);

        return new AnalysisSummaryDTO(analysisInfoDTO, analysisStatisticsDTO, sonarAnalysisResultDTO);
    }

}

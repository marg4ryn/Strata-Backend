package io.github.marg4ryn.strata.repositoryanalysis.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnalysisSummaryDTO(
        AnalysisInfoDTO info,
        AnalysisStatisticsDTO statistics,
        SonarAnalysisResultDTO staticAnalysis
) { }

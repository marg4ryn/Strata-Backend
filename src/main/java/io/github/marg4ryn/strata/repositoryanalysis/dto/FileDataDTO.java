package io.github.marg4ryn.strata.repositoryanalysis.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FileDataDTO(
    FileInfoDTO info,
    FileKnowledgeDTO knowledge,
    SonarAnalysisResultDTO staticAnalysis
) { }

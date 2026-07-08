package io.github.marg4ryn.strata.repositoryanalysis.dto;

public record SonarAnalysisResultDTO(
        Integer bugs,
        Integer vulnerabilities,
        Integer codeSmells,
        Integer complexity,
        Double duplicatedLinesDensity
) { }

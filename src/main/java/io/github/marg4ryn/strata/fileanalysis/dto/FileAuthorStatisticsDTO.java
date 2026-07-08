package io.github.marg4ryn.strata.fileanalysis.dto;

public record FileAuthorStatisticsDTO(
        String name,
        Integer linesAdded,
        Double percentage
) { }

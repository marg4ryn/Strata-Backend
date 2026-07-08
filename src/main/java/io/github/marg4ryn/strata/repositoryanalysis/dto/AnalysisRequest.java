package io.github.marg4ryn.strata.repositoryanalysis.dto;

import io.github.marg4ryn.strata.repositoryanalysis.validation.ValidDateRange;

import java.time.LocalDate;

@ValidDateRange
public record AnalysisRequest(
        String repositoryUrl,
        LocalDate startDate,
        LocalDate endDate
) { }

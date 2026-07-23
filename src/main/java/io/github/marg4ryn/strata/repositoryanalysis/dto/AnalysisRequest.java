package io.github.marg4ryn.strata.repositoryanalysis.dto;

import io.github.marg4ryn.strata.repositoryanalysis.validation.ValidDateRange;
import io.github.marg4ryn.strata.repositoryanalysis.validation.ValidTimezone;

import java.time.LocalDate;

@ValidDateRange
public record AnalysisRequest(
        String repositoryUrl,
        LocalDate startDate,
        LocalDate endDate,
        @ValidTimezone String timezone
) { }

package io.github.marg4ryn.strata.repositoryanalysis.dto;

import java.util.Set;

public record AuthorSummaryDTO(
        String name,
        Set<String> emails,
        boolean isActive
) { }

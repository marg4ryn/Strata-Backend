package io.github.marg4ryn.strata.repositoryanalysis.dto;

public record FileCodeAgeDTO(
        String path,
        Integer codeAgeDays,
        Double normalizedValue
)
{ }

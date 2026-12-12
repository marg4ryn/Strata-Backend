package io.github.marg4ryn.strata.repositoryanalysis.dto;

public record CommitFileDTO(
        String path,
        String oldPath,
        int linesAdded,
        int linesDeleted,
        boolean binary,
        boolean existsInAnalysis
) { }

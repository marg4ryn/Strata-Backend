package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model;

public record CommitFile(
        String path,
        String oldPath,
        int linesAdded,
        int linesDeleted,
        boolean binary
) { }

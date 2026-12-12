package io.github.marg4ryn.strata.repositoryanalysis.dto;

import java.time.OffsetDateTime;

public record CommitDTO(
        String hash,
        String shortHash,
        OffsetDateTime date,
        String author,
        String message,
        boolean hasDescription,
        boolean merge,
        int filesChanged,
        int linesAdded,
        int linesDeleted,
        String url
) { }

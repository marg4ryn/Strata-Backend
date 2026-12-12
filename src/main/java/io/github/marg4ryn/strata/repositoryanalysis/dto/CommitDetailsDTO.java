package io.github.marg4ryn.strata.repositoryanalysis.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record CommitDetailsDTO(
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
        String url,
        String description,
        List<String> parents,
        List<CommitFileDTO> files
) { }

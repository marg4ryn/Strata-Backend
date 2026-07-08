package io.github.marg4ryn.strata.fileanalysis.logprocessing.model;

import java.time.LocalDate;

public record FileCommit(
        String hash,
        LocalDate date,
        String author,
        String email,
        String path,
        Integer linesAdded,
        Integer linesDeleted
) { }

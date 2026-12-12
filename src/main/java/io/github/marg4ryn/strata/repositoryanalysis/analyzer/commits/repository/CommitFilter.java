package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository;

import java.time.LocalDate;

/**
 * Filters of the commit list. Each null field is not applied.
 *
 * @param author exact author name
 * @param path   a file path, or a folder path matching every file under it
 * @param from   first day, inclusive, of the author date
 * @param to     last day, inclusive, of the author date
 * @param query  text the commit message contains, case ignored
 * @param merges false to leave merge commits out
 */
public record CommitFilter(
        String author,
        String path,
        LocalDate from,
        LocalDate to,
        String query,
        Boolean merges
) {

    public static CommitFilter none() {
        return new CommitFilter(null, null, null, null, null, null);
    }

}

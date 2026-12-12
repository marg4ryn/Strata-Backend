package io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * One commit from git log.
 *
 * @param hash        full commit hash
 * @param date        committer date (yyyy-MM-dd, in the committer's timezone), used by the analyzers
 * @param author      author name
 * @param email       author email
 * @param changedFiles files changed by the commit; empty for merges and commits without changes
 * @param parents     hashes of the parent commits
 * @param authorDate  author date with its timezone offset
 * @param subject     first line of the commit message
 * @param body        rest of the commit message, or null
 */
public record Commit(
        String hash,
        String date,
        String author,
        String email,
        List<FileChange> changedFiles,
        List<String> parents,
        OffsetDateTime authorDate,
        String subject,
        String body
) {

    public Commit(String hash, String date, String author, String email, List<FileChange> changedFiles) {
        this(hash, date, author, email, changedFiles, List.of(), null, null, null);
    }

    public LocalDate getCommitDateAsLocalDate() {
        return LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE);
    }

    public boolean isMerge() {
        return parents != null && parents.size() > 1;
    }

    public boolean hasChangedFiles() {
        return changedFiles != null && !changedFiles.isEmpty();
    }

    public Commit withChangedFiles(List<FileChange> files) {
        return new Commit(hash, date, author, email, files, parents, authorDate, subject, body);
    }

}

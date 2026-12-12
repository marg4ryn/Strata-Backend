package io.github.marg4ryn.strata.repositoryanalysis.logprocessing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.FileChange;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

@Slf4j
@Component
public class LogParser {

    /** Starts every commit record. */
    static final char RECORD_START = '\u001e';
    /** Separates the header fields of a commit. */
    static final char FIELD_SEPARATOR = '\u001f';
    /** Ends the header of a commit; the numstat lines follow. */
    static final char HEADER_END = '\u001d';

    /**
     * The git log format this parser reads: hash, parents, author date, committer date,
     * author name, author email, subject and body, separated by control characters, because
     * the body can span many lines and hold any text.
     */
    public static final String GIT_LOG_FORMAT =
            "%x1e%H%x1f%P%x1f%aI%x1f%cI%x1f%an%x1f%ae%x1f%s%x1f%b%x1d";

    private static final int HEADER_FIELDS = 8;

    private static final Pattern FILE_CHANGE_PATTERN = Pattern.compile(
            "(?<added>\\d+|-)\\s+(?<removed>\\d+|-)\\s+(?<file>[^\\n]+)"
    );
    private static final Pattern FULL_RENAME_PATTERN = Pattern.compile(
            "^(?<old>[^{}]*?)\\s=>\\s(?<current>[^{}]*?)$"
    );
    private static final Pattern PARTIAL_RENAME_PATTERN = Pattern.compile(
            "\\{(?<old>[^{}]*?)\\s=>\\s(?<current>[^{}]*?)}"
    );

    public Stream<Commit> parseLogs(InputStream inputStream) {
        CommitIterator iterator = new CommitIterator(inputStream);
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED),
                false
        ).onClose(iterator::close);
    }

    // ====================================================================================================
    // Commit Stream Iterator
    // ====================================================================================================

    private class CommitIterator implements Iterator<Commit>, AutoCloseable {
        private final BufferedReader reader;
        private final StringBuilder block;
        private Commit nextCommit;
        private boolean hasNextCached = false;
        private boolean closed = false;

        public CommitIterator(InputStream inputStream) {
            this.reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            this.block = new StringBuilder(512);
            cacheNextCommit();
        }

        @Override
        public boolean hasNext() {
            return hasNextCached;
        }

        @Override
        public Commit next() {
            if (!hasNextCached) {
                throw new NoSuchElementException("No more commits available");
            }
            Commit currentCommit = nextCommit;
            cacheNextCommit();
            return currentCommit;
        }

        private void cacheNextCommit() {
            if (closed) {
                hasNextCached = false;
                return;
            }

            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.indexOf(RECORD_START) == 0 && !block.isEmpty()) {
                        nextCommit = parseBlock(block.toString());
                        block.setLength(0);
                        block.append(line).append('\n');

                        if (nextCommit != null) {
                            hasNextCached = true;
                            return;
                        }
                    } else {
                        block.append(line).append('\n');
                    }
                }

                if (!block.isEmpty()) {
                    nextCommit = parseBlock(block.toString());
                    block.setLength(0);
                    if (nextCommit != null) {
                        hasNextCached = true;
                        return;
                    }
                }

                hasNextCached = false;
                nextCommit = null;
                close();

            } catch (IOException e) {
                log.error("Error reading log stream: {}", e.getMessage());
                hasNextCached = false;
                nextCommit = null;
                close();
            }
        }

        @Override
        public void close() {
            if (closed) return;

            closed = true;
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                    log.error("Error closing log stream: {}", e.getMessage());
                }
            }
        }
    }

    private Commit parseBlock(String block) {
        if (block.isEmpty() || block.charAt(0) != RECORD_START) return null;

        int headerEnd = block.indexOf(HEADER_END);
        if (headerEnd < 0) return null;

        String[] fields = block.substring(1, headerEnd).split(String.valueOf(FIELD_SEPARATOR), HEADER_FIELDS);
        if (fields.length < HEADER_FIELDS) return null;

        String hash = fields[0].trim();
        if (hash.isEmpty()) return null;

        OffsetDateTime authorDate;
        OffsetDateTime committerDate;
        try {
            authorDate = OffsetDateTime.parse(fields[2].trim());
            committerDate = OffsetDateTime.parse(fields[3].trim());
        } catch (DateTimeParseException _) {
            log.warn("Skipping commit {} with an unreadable date", hash);
            return null;
        }

        List<String> parents = fields[1].isBlank()
                ? List.of()
                : List.of(fields[1].trim().split("\\s+"));
        String author = fields[4].trim();
        String email = fields[5].trim();
        String subject = fields[6].trim();
        String body = fields[7].strip();

        List<FileChange> changedFiles = parseFileChanges(block.substring(headerEnd + 1).trim());

        return new Commit(
                hash,
                committerDate.toLocalDate().toString(),
                author,
                email,
                changedFiles,
                parents,
                authorDate,
                subject,
                body.isEmpty() ? null : body
        );
    }

    private List<FileChange> parseFileChanges(String filesBlock) {
        if (filesBlock.isBlank()) return List.of();

        List<FileChange> fileChanges = new ArrayList<>();
        Matcher matcher = FILE_CHANGE_PATTERN.matcher(filesBlock);

        while (matcher.find()) {
            String filePath = matcher.group("file").trim();
            String added = matcher.group("added");
            String removed = matcher.group("removed");
            boolean binary = "-".equals(added) && "-".equals(removed);

            FileChange fileChange = checkForFilePathChange(new FileChange(
                    filePath,
                    parseNumberOfLines(added),
                    parseNumberOfLines(removed),
                    null,
                    null,
                    binary
            ));
            fileChanges.add(fileChange);
        }

        return fileChanges;
    }

    private int parseNumberOfLines(String numberStr) {
        try {
            return Integer.parseInt(numberStr);
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    private FileChange checkForFilePathChange(FileChange fileChange) {
        String filePath = fileChange.filePath();

        Matcher fullMatcher = FULL_RENAME_PATTERN.matcher(filePath);
        if (fullMatcher.matches()) {
            return fileChange.withFilePathChange(
                    normalizePath(fullMatcher.group("old")),
                    normalizePath(fullMatcher.group("current"))
            );
        }

        Matcher partialMatcher = PARTIAL_RENAME_PATTERN.matcher(filePath);
        if (!partialMatcher.find()) {
            return fileChange;
        }

        StringBuilder oldFilePath = new StringBuilder();
        StringBuilder newFilePath = new StringBuilder();

        partialMatcher.reset();
        int lastEnd = 0;

        while (partialMatcher.find()) {
            String unchangedPath = filePath.substring(lastEnd, partialMatcher.start());
            oldFilePath.append(unchangedPath);
            newFilePath.append(unchangedPath);

            String oldPart = partialMatcher.group("old");
            String newPart = partialMatcher.group("current");

            oldFilePath.append(oldPart != null ? oldPart : "");
            newFilePath.append(newPart != null ? newPart : "");

            lastEnd = partialMatcher.end();
        }

        oldFilePath.append(filePath.substring(lastEnd));
        newFilePath.append(filePath.substring(lastEnd));

        return fileChange.withFilePathChange(
                normalizePath(oldFilePath.toString()),
                normalizePath(newFilePath.toString())
        );
    }

    private String normalizePath(String path) {
        return path.replaceAll("/{2,}", "/").trim();
    }

}

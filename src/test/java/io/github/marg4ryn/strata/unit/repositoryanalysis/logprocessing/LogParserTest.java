package io.github.marg4ryn.strata.unit.repositoryanalysis.logprocessing;

import org.junit.jupiter.api.Test;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.LogParser;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.FileChange;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

class LogParserTest {

    private static final char RS = '\u001e';
    private static final char US = '\u001f';
    private static final char GS = '\u001d';

    private final LogParser parser = new LogParser();

    /** One commit as git prints it with LogParser.GIT_LOG_FORMAT and --numstat. */
    private static String record(String hash, String parents, String authorDate, String committerDate,
                                 String author, String subject, String body, String... numstat) {
        StringBuilder sb = new StringBuilder()
                .append(RS).append(hash)
                .append(US).append(parents)
                .append(US).append(authorDate)
                .append(US).append(committerDate)
                .append(US).append(author)
                .append(US).append(author.toLowerCase().replace(' ', '.')).append("@example.com")
                .append(US).append(subject)
                .append(US).append(body)
                .append(GS).append('\n');
        if (numstat.length > 0) {
            sb.append('\n');
            for (String line : numstat) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static String simpleRecord(String hash, String date, String author, String... numstat) {
        String timestamp = date + "T12:00:00+01:00";
        return record(hash, "p" + hash, timestamp, timestamp, author, "Commit " + hash, "", numstat);
    }

    private List<Commit> parse(String log) {
        InputStream inputStream = new ByteArrayInputStream(log.getBytes(StandardCharsets.UTF_8));
        try (Stream<Commit> stream = parser.parseLogs(inputStream)) {
            return stream.toList();
        }
    }

    @Test
    void parsesCommitsFromInputStream() {
        List<Commit> commits = parse(
                simpleRecord("hash1", "2024-01-01", "Author One", "5\t3\tsrc/File1.java")
                + simpleRecord("hash2", "2024-01-02", "Author Two", "10\t2\tsrc/File2.java")
        );

        assertThat(commits).hasSize(2);
        assertThat(commits.get(0).hash()).isEqualTo("hash1");
        assertThat(commits.get(0).author()).isEqualTo("Author One");
        assertThat(commits.get(0).email()).isEqualTo("author.one@example.com");
        assertThat(commits.get(1).hash()).isEqualTo("hash2");
        assertThat(commits.get(1).author()).isEqualTo("Author Two");
    }

    @Test
    void parsesMessageParentsAndDates() {
        List<Commit> commits = parse(record(
                "abc123", "p1 p2",
                "2024-03-10T23:30:00+02:00", "2024-03-11T08:15:00-05:00",
                "Dev", "Merge branch 'feature'", "",
                "1\t1\tsrc/A.java"
        ));

        Commit commit = commits.getFirst();
        assertThat(commit.subject()).isEqualTo("Merge branch 'feature'");
        assertThat(commit.body()).isNull();
        assertThat(commit.parents()).containsExactly("p1", "p2");
        assertThat(commit.isMerge()).isTrue();
        assertThat(commit.authorDate()).isEqualTo(OffsetDateTime.parse("2024-03-10T23:30:00+02:00"));
        // The analyzers keep using the committer's day, as with git's --date=short.
        assertThat(commit.date()).isEqualTo("2024-03-11");
    }

    @Test
    void keepsMultiLineBodyIncludingLinesThatLookLikeOldHeaders() {
        String body = "First paragraph.\n\n[WIP] not a header\n- bullet";
        List<Commit> commits = parse(
                record("h1", "p", "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z",
                        "Dev", "[WIP] Subject in brackets", body + "\n", "2\t0\tA.java")
                + simpleRecord("h2", "2024-01-02", "Dev", "1\t0\tB.java")
        );

        assertThat(commits).hasSize(2);
        assertThat(commits.get(0).subject()).isEqualTo("[WIP] Subject in brackets");
        assertThat(commits.get(0).body()).isEqualTo(body);
        assertThat(commits.get(0).changedFiles()).extracting(FileChange::filePath).containsExactly("A.java");
        assertThat(commits.get(1).hash()).isEqualTo("h2");
    }

    @Test
    void keepsCommitsWithoutFileChanges() {
        List<Commit> commits = parse(
                simpleRecord("empty1", "2024-01-01", "Empty Commit")
                + simpleRecord("valid1", "2024-01-02", "Valid Author", "5\t2\tsrc/Main.java")
                + simpleRecord("empty2", "2024-01-03", "Another Empty")
        );

        assertThat(commits).extracting(Commit::hash).containsExactly("empty1", "valid1", "empty2");
        assertThat(commits.get(0).hasChangedFiles()).isFalse();
        assertThat(commits.get(1).hasChangedFiles()).isTrue();
    }

    @Test
    void parsesFileChangesFromInputStream() {
        Commit commit = parse(simpleRecord("abc", "2024-01-01", "Dev",
                "10\t5\tsrc/Main.java", "3\t1\tsrc/Utils.java")).getFirst();

        assertThat(commit.changedFiles()).hasSize(2);
        assertThat(commit.changedFiles().get(0).filePath()).isEqualTo("src/Main.java");
        assertThat(commit.changedFiles().get(0).linesAdded()).isEqualTo(10);
        assertThat(commit.changedFiles().get(0).linesDeleted()).isEqualTo(5);
        assertThat(commit.changedFiles().get(0).binary()).isFalse();
        assertThat(commit.changedFiles().get(1).filePath()).isEqualTo("src/Utils.java");
    }

    @Test
    void handlesFullRenameInInputStream() {
        FileChange fileChange = parse(simpleRecord("rename", "2024-01-01", "Dev",
                "5\t3\told/File.java => new/File.java")).getFirst().changedFiles().getFirst();

        assertThat(fileChange.oldPath()).isEqualTo("old/File.java");
        assertThat(fileChange.newPath()).isEqualTo("new/File.java");
        assertThat(fileChange.currentPath()).isEqualTo("new/File.java");
    }

    @Test
    void handlesPartialRenameInInputStream() {
        FileChange fileChange = parse(simpleRecord("rename", "2024-01-01", "Dev",
                "1\t1\tsrc/{old => new}/File.java")).getFirst().changedFiles().getFirst();

        assertThat(fileChange.oldPath()).isEqualTo("src/old/File.java");
        assertThat(fileChange.newPath()).isEqualTo("src/new/File.java");
    }

    @Test
    void parsesDashAsZeroAndMarksBinaryFiles() {
        FileChange fileChange = parse(simpleRecord("abcd", "2024-01-01", "John",
                "-\t-\tlogo.png")).getFirst().changedFiles().getFirst();

        assertThat(fileChange.linesAdded()).isZero();
        assertThat(fileChange.linesDeleted()).isZero();
        assertThat(fileChange.binary()).isTrue();
    }

    @Test
    void skipsInvalidBlocks() {
        List<Commit> commits = parse(
                "INVALID BLOCK WITHOUT HEADER\n1\t1\tA.java\n"
                + RS + "broken" + US + "only two fields" + GS + "\n"
                + record("abcd", "p", "not-a-date", "2024-01-01T00:00:00Z", "John", "s", "")
                + simpleRecord("good", "2024-01-01", "John", "1\t1\tB.java")
        );

        assertThat(commits).extracting(Commit::hash).containsExactly("good");
    }

    @Test
    void streamCanBeClosedProperly() {
        InputStream inputStream = new ByteArrayInputStream(
                simpleRecord("test", "2024-01-01", "Test", "1\t1\ttest.java").getBytes(StandardCharsets.UTF_8));

        assertThatCode(() -> {
            try (Stream<Commit> stream = parser.parseLogs(inputStream)) {
                assertThat(stream.count()).isEqualTo(1);
            }
        }).doesNotThrowAnyException();
    }

    @Test
    void handlesEmptyInputStream() {
        assertThat(parse("")).isEmpty();
    }

}

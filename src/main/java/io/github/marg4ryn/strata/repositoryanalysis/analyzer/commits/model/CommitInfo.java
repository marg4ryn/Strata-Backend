package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * One commit of an analysis, as the commit list shows it. The changed files are those left
 * after the analysis file filter, like in the other statistics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "commits")
@CompoundIndexes({
        @CompoundIndex(name = "analysis_hash_idx", def = "{'analysisId': 1, 'hash': 1}", unique = true),
        @CompoundIndex(name = "analysis_date_idx", def = "{'analysisId': 1, 'date': -1, 'sequence': -1}"),
        @CompoundIndex(name = "analysis_author_date_idx", def = "{'analysisId': 1, 'author': 1, 'date': -1}"),
        @CompoundIndex(name = "analysis_file_idx", def = "{'analysisId': 1, 'files.path': 1}")
})
public class CommitInfo {

    @Id
    private String id;

    private String analysisId;

    private String hash;

    /** Position in the git log, oldest first: orders commits with the same date. */
    private long sequence;

    /** Author date, as an instant, for sorting. */
    private Instant date;

    /** Timezone offset of the author date, such as +01:00. */
    private String dateOffset;

    /** Author date as a day (yyyy-MM-dd) in the author's timezone, for the date filters. */
    private String day;

    private String author;

    private String message;

    private String description;

    private List<String> parents;

    private boolean merge;

    private int filesChanged;

    private int linesAdded;

    private int linesDeleted;

    private List<CommitFile> files;

}

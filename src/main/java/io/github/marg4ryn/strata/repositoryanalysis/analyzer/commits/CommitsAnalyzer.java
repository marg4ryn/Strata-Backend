package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitFile;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository.CommitInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.FileChange;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Saves the commits of an analysis for the commit list. Commits are written in batches while
 * the log streams, so a large repository is never held in memory whole.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommitsAnalyzer {

    static final int BATCH_SIZE = 1000;

    private final CommitInfoRepository commitInfoRepository;

    public CommitsAnalyzerContext startAnalysis(String analysisId) {
        log.debug("Starting commits analysis for ID: {}", analysisId);
        return new CommitsAnalyzerContext(analysisId);
    }

    /**
     * Records one commit. Give it the commit after the analysis file filter: its file list and
     * line counts are what the list shows.
     */
    public void processCommit(Commit commit, CommitsAnalyzerContext context) {
        if (commit == null || context == null || commit.authorDate() == null) return;

        context.add(toCommitInfo(commit, context));

        if (context.getPendingCommits().size() >= BATCH_SIZE) {
            savePending(context);
        }
    }

    public void finishAnalysis(CommitsAnalyzerContext context) {
        if (context == null) return;

        savePending(context);
        log.debug("Saved {} commits for ID: {}", context.getSavedCommits(), context.getAnalysisId());
    }

    /** Deletes the commits saved so far, for an analysis that did not complete. */
    public void discardAnalysis(String analysisId) {
        try {
            commitInfoRepository.deleteAllByAnalysisId(analysisId);
        } catch (Exception e) {
            log.error("Error deleting commits for ID: {}: {}", analysisId, e.getMessage(), e);
        }
    }

    private void savePending(CommitsAnalyzerContext context) {
        List<CommitInfo> batch = context.drainPendingCommits();
        if (batch.isEmpty()) return;

        try {
            commitInfoRepository.insert(batch);
            context.recordSaved(batch.size());
        } catch (Exception e) {
            log.error("Error saving {} commits for ID: {}: {}", batch.size(), context.getAnalysisId(), e.getMessage(), e);
        }
    }

    private CommitInfo toCommitInfo(Commit commit, CommitsAnalyzerContext context) {
        List<FileChange> changes = commit.changedFiles() != null ? commit.changedFiles() : List.of();
        List<CommitFile> files = changes.stream()
                .map(change -> new CommitFile(
                        change.currentPath(),
                        change.isRenamed() ? change.oldPath() : null,
                        change.linesAdded(),
                        change.linesDeleted(),
                        change.binary()
                ))
                .toList();

        OffsetDateTime authorDate = commit.authorDate();

        return CommitInfo.builder()
                .analysisId(context.getAnalysisId())
                .hash(commit.hash())
                .sequence(context.takeSequence())
                .date(authorDate.toInstant())
                .dateOffset(authorDate.getOffset().getId())
                .day(authorDate.toLocalDate().toString())
                .author(commit.author())
                .message(commit.subject())
                .description(commit.body())
                .parents(commit.parents() != null ? commit.parents() : List.of())
                .merge(commit.isMerge())
                .filesChanged(files.size())
                .linesAdded(files.stream().mapToInt(CommitFile::linesAdded).sum())
                .linesDeleted(files.stream().mapToInt(CommitFile::linesDeleted).sum())
                .files(files)
                .build();
    }

}

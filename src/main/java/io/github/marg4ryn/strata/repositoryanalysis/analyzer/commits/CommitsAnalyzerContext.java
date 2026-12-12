package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits;

import lombok.Getter;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;

import java.util.ArrayList;
import java.util.List;

@Getter
public class CommitsAnalyzerContext {

    private final String analysisId;
    private final List<CommitInfo> pendingCommits = new ArrayList<>();
    private long nextSequence = 0;
    private long savedCommits = 0;

    public CommitsAnalyzerContext(String analysisId) {
        this.analysisId = analysisId;
    }

    public long takeSequence() {
        return nextSequence++;
    }

    public void add(CommitInfo commitInfo) {
        pendingCommits.add(commitInfo);
    }

    public List<CommitInfo> drainPendingCommits() {
        List<CommitInfo> drained = List.copyOf(pendingCommits);
        pendingCommits.clear();
        return drained;
    }

    public void recordSaved(int count) {
        savedCommits += count;
    }

}

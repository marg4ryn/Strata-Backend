package io.github.marg4ryn.strata.unit.repositoryanalysis.analyzer.commits;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.CommitsAnalyzer;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.CommitsAnalyzerContext;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitFile;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository.CommitInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.Commit;
import io.github.marg4ryn.strata.repositoryanalysis.logprocessing.model.FileChange;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommitsAnalyzerTest {

    @Mock
    private CommitInfoRepository commitInfoRepository;

    @InjectMocks
    private CommitsAnalyzer commitsAnalyzer;

    private static Commit commit(String hash, List<String> parents, List<FileChange> files) {
        return new Commit(
                hash, "2024-05-02", "Anna", "anna@example.com", files, parents,
                OffsetDateTime.parse("2024-05-01T23:30:00-02:00"),
                "Fix coupling", "Longer description"
        );
    }

    @SuppressWarnings("unchecked")
    private List<CommitInfo> savedCommits() {
        ArgumentCaptor<List<CommitInfo>> captor = ArgumentCaptor.forClass(List.class);
        verify(commitInfoRepository, atLeastOnce()).insert(captor.capture());
        return captor.getAllValues().stream().flatMap(List::stream).toList();
    }

    @Test
    void savesCommitWithTotalsAndFiles() {
        CommitsAnalyzerContext context = commitsAnalyzer.startAnalysis("analysis-1");

        commitsAnalyzer.processCommit(commit("abc", List.of("p1"), List.of(
                new FileChange("src/A.java", 10, 2),
                new FileChange("src/{old => new}/B.java", 3, 1, "src/old/B.java", "src/new/B.java"),
                new FileChange("logo.png", 0, 0, null, null, true)
        )), context);
        commitsAnalyzer.finishAnalysis(context);

        CommitInfo saved = savedCommits().getFirst();
        assertThat(saved.getAnalysisId()).isEqualTo("analysis-1");
        assertThat(saved.getHash()).isEqualTo("abc");
        assertThat(saved.getSequence()).isZero();
        assertThat(saved.getDate()).isEqualTo(Instant.parse("2024-05-02T01:30:00Z"));
        assertThat(saved.getDateOffset()).isEqualTo("-02:00");
        assertThat(saved.getDay()).isEqualTo("2024-05-01");
        assertThat(saved.getMessage()).isEqualTo("Fix coupling");
        assertThat(saved.getDescription()).isEqualTo("Longer description");
        assertThat(saved.isMerge()).isFalse();
        assertThat(saved.getFilesChanged()).isEqualTo(3);
        assertThat(saved.getLinesAdded()).isEqualTo(13);
        assertThat(saved.getLinesDeleted()).isEqualTo(3);
        assertThat(saved.getFiles()).containsExactly(
                new CommitFile("src/A.java", null, 10, 2, false),
                new CommitFile("src/new/B.java", "src/old/B.java", 3, 1, false),
                new CommitFile("logo.png", null, 0, 0, true)
        );
    }

    @Test
    void savesMergeCommitsWithoutFiles() {
        CommitsAnalyzerContext context = commitsAnalyzer.startAnalysis("analysis-1");

        commitsAnalyzer.processCommit(commit("merge", List.of("p1", "p2"), List.of()), context);
        commitsAnalyzer.finishAnalysis(context);

        CommitInfo saved = savedCommits().getFirst();
        assertThat(saved.isMerge()).isTrue();
        assertThat(saved.getParents()).containsExactly("p1", "p2");
        assertThat(saved.getFilesChanged()).isZero();
    }

    @Test
    void savesInBatchesAndNumbersCommitsInLogOrder() {
        CommitsAnalyzerContext context = commitsAnalyzer.startAnalysis("analysis-1");
        int total = 2500;

        for (int i = 0; i < total; i++) {
            commitsAnalyzer.processCommit(commit("h" + i, List.of(), List.of()), context);
        }
        verify(commitInfoRepository, times(2)).insert(anyList());

        commitsAnalyzer.finishAnalysis(context);

        verify(commitInfoRepository, times(3)).insert(anyList());
        List<CommitInfo> saved = savedCommits();
        assertThat(saved).hasSize(total);
        assertThat(saved.getLast().getSequence()).isEqualTo(total - 1);
        assertThat(context.getSavedCommits()).isEqualTo(total);
    }

    @Test
    void savesNothingWithoutCommits() {
        CommitsAnalyzerContext context = commitsAnalyzer.startAnalysis("analysis-1");
        commitsAnalyzer.finishAnalysis(context);

        verify(commitInfoRepository, never()).insert(anyList());
    }

    @Test
    void discardsCommitsOfAFailedAnalysis() {
        commitsAnalyzer.discardAnalysis("analysis-1");

        verify(commitInfoRepository).deleteAllByAnalysisId("analysis-1");
    }

}

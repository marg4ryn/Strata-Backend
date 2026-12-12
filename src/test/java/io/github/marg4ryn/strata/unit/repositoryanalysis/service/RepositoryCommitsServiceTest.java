package io.github.marg4ryn.strata.unit.repositoryanalysis.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitFile;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository.CommitFilter;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository.CommitInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.repository.FileInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDetailsDTO;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.CommitMapper;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.repositoryanalysis.service.RepositoryCommitsService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepositoryCommitsServiceTest {

    private static final String ANALYSIS_ID = "analysis-1";
    private static final String HASH = "0123456789abcdef0123456789abcdef01234567";

    @Mock private AnalysisInfoRepository analysisInfoRepository;
    @Mock private CommitInfoRepository commitInfoRepository;
    @Mock private FileInfoRepository fileInfoRepository;

    private RepositoryCommitsService service() {
        return new RepositoryCommitsService(analysisInfoRepository, commitInfoRepository, fileInfoRepository, new CommitMapper());
    }

    private AnalysisInfo analysis(AnalysisInfo.AnalysisStatus status) {
        return AnalysisInfo.builder()
                .id(ANALYSIS_ID)
                .repositoryUrl("https://github.com/owner/repo")
                .repositoryName("repo")
                .repositoryOwner("owner")
                .repositoryPlatform("github")
                .status(status)
                .build();
    }

    private CommitInfo commitInfo(List<CommitFile> files) {
        return CommitInfo.builder()
                .analysisId(ANALYSIS_ID)
                .hash(HASH)
                .date(Instant.parse("2026-12-10T13:32:05Z"))
                .dateOffset("+01:00")
                .day("2026-12-10")
                .author("Anna")
                .message("Fix coupling calculation")
                .description("Details")
                .parents(List.of("parent"))
                .filesChanged(files.size())
                .linesAdded(files.stream().mapToInt(CommitFile::linesAdded).sum())
                .linesDeleted(files.stream().mapToInt(CommitFile::linesDeleted).sum())
                .files(files)
                .build();
    }

    @Test
    void listsCommitsAsRowsWithShortHashLocalDateAndLink() {
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.COMPLETED)));
        when(commitInfoRepository.findPage(eq(ANALYSIS_ID), any(), any()))
                .thenReturn(new PageImpl<>(List.of(commitInfo(List.of())), PageRequest.of(0, 20), 41));

        Page<CommitDTO> page = service().getCommits(ANALYSIS_ID, CommitFilter.none(), PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(41);
        CommitDTO row = page.getContent().getFirst();
        assertThat(row.shortHash()).isEqualTo("0123456");
        assertThat(row.date()).hasToString("2026-12-10T14:32:05+01:00");
        assertThat(row.hasDescription()).isTrue();
        assertThat(row.url()).isEqualTo("https://github.com/owner/repo/commit/" + HASH);
    }

    @Test
    void normalizesFiltersAndCapsPageSize() {
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.COMPLETED)));
        when(commitInfoRepository.findPage(any(), any(), any())).thenReturn(Page.empty());

        service().getCommits(ANALYSIS_ID,
                new CommitFilter(" ", "/src/app/", null, null, "  fix ", false),
                PageRequest.of(2, 500));

        ArgumentCaptor<CommitFilter> filter = ArgumentCaptor.forClass(CommitFilter.class);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(commitInfoRepository).findPage(eq(ANALYSIS_ID), filter.capture(), pageable.capture());

        assertThat(filter.getValue()).isEqualTo(new CommitFilter(null, "src/app", null, null, "fix", false));
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(RepositoryCommitsService.MAX_PAGE_SIZE);
    }

    @Test
    void rejectsFromAfterTo() {
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.COMPLETED)));

        CommitFilter filter = new CommitFilter(null, null, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1), null, null);

        assertThatThrownBy(() -> service().getCommits(ANALYSIS_ID, filter, PageRequest.of(0, 20)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesMissingOrUnfinishedAnalysis() {
        when(analysisInfoRepository.findById("missing")).thenReturn(Optional.empty());
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.IN_PROGRESS)));

        assertThatThrownBy(() -> service().getCommits("missing", CommitFilter.none(), PageRequest.of(0, 20)))
                .isInstanceOf(ObjectNotFoundException.class);
        assertThatThrownBy(() -> service().getCommit(ANALYSIS_ID, HASH))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnsDetailsMarkingFilesThatAreInTheAnalysis() {
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.COMPLETED)));
        when(commitInfoRepository.findByAnalysisIdAndHash(ANALYSIS_ID, HASH))
                .thenReturn(Optional.of(commitInfo(List.of(
                        new CommitFile("src/Kept.java", "src/Old.java", 4, 1, false),
                        new CommitFile("src/Deleted.java", null, 0, 9, false)
                ))));

        FileInfoRepository.RepositoryItemProjection kept = mock(FileInfoRepository.RepositoryItemProjection.class);
        when(kept.getFilePath()).thenReturn("src/Kept.java");
        when(fileInfoRepository.findAllPathNamesByAnalysisIdAndFilePathIn(eq(ANALYSIS_ID), anyCollection()))
                .thenReturn(List.of(kept));

        CommitDetailsDTO details = service().getCommit(ANALYSIS_ID, HASH);

        assertThat(details.description()).isEqualTo("Details");
        assertThat(details.parents()).containsExactly("parent");
        assertThat(details.linesAdded()).isEqualTo(4);
        assertThat(details.files()).hasSize(2);
        assertThat(details.files().get(0).oldPath()).isEqualTo("src/Old.java");
        assertThat(details.files().get(0).existsInAnalysis()).isTrue();
        assertThat(details.files().get(1).existsInAnalysis()).isFalse();
    }

    @Test
    void reportsUnknownCommit() {
        when(analysisInfoRepository.findById(ANALYSIS_ID))
                .thenReturn(Optional.of(analysis(AnalysisInfo.AnalysisStatus.COMPLETED)));
        when(commitInfoRepository.findByAnalysisIdAndHash(ANALYSIS_ID, "nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().getCommit(ANALYSIS_ID, "nope"))
                .isInstanceOf(ObjectNotFoundException.class);
    }

}

package io.github.marg4ryn.strata.repositoryanalysis.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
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

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepositoryCommitsService {

    public static final int MAX_PAGE_SIZE = 100;

    private final AnalysisInfoRepository analysisInfoRepository;
    private final CommitInfoRepository commitInfoRepository;
    private final FileInfoRepository fileInfoRepository;
    private final CommitMapper commitMapper;

    public Page<CommitDTO> getCommits(String analysisId, CommitFilter filter, Pageable pageable) {
        AnalysisInfo analysisInfo = getCompletedAnalysis(analysisId);
        CommitFilter normalizedFilter = normalize(filter);

        Pageable page = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));

        return commitInfoRepository.findPage(analysisId, normalizedFilter, page)
                .map(commit -> commitMapper.toDTO(commit, analysisInfo));
    }

    public CommitDetailsDTO getCommit(String analysisId, String hash) {
        AnalysisInfo analysisInfo = getCompletedAnalysis(analysisId);

        CommitInfo commit = commitInfoRepository.findByAnalysisIdAndHash(analysisId, hash)
                .orElseThrow(() -> new ObjectNotFoundException(
                        "Commit '" + hash + "' does not exist in analysis '" + analysisId + "'."));

        List<String> paths = commit.getFiles() != null
                ? commit.getFiles().stream().map(CommitFile::path).toList()
                : List.of();

        Set<String> filesInAnalysis = paths.isEmpty()
                ? Set.of()
                : fileInfoRepository.findAllPathNamesByAnalysisIdAndFilePathIn(analysisId, paths).stream()
                        .map(FileInfoRepository.RepositoryItemProjection::getFilePath)
                        .collect(Collectors.toSet());

        return commitMapper.toDetailsDTO(commit, analysisInfo, filesInAnalysis);
    }

    private AnalysisInfo getCompletedAnalysis(String analysisId) {
        AnalysisInfo analysisInfo = analysisInfoRepository.findById(analysisId)
                .orElseThrow(() -> {
                    log.warn("Analysis with ID '{}' does not exist.", analysisId);
                    return new ObjectNotFoundException("Analysis with ID '" + analysisId + "' does not exist.");
                });

        if (analysisInfo.getStatus() != AnalysisInfo.AnalysisStatus.COMPLETED) {
            log.warn("Analysis with ID '{}' is not completed.", analysisId);
            throw new IllegalStateException("Analysis with ID '" + analysisId + "' is not completed.");
        }

        return analysisInfo;
    }

    private CommitFilter normalize(CommitFilter filter) {
        if (filter == null) return CommitFilter.none();

        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new IllegalArgumentException("The 'from' date must not be after the 'to' date.");
        }

        return new CommitFilter(
                blankToNull(filter.author()),
                normalizePath(filter.path()),
                filter.from(),
                filter.to(),
                blankToNull(filter.query()),
                filter.merges()
        );
    }

    private String normalizePath(String path) {
        String trimmed = blankToNull(path);
        if (trimmed == null) return null;

        String normalized = trimmed.replace('\\', '/').replaceAll("^/+", "").replaceAll("/+$", "");
        return normalized.isEmpty() ? null : normalized;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

}

package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.common.util.RepositoryFileUrlBuilder;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitFile;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDetailsDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitFileDTO;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

@Component
public class CommitMapper {

    private static final int SHORT_HASH_LENGTH = 7;

    public CommitDTO toDTO(CommitInfo commit, AnalysisInfo analysisInfo) {
        if (commit == null) return null;

        return new CommitDTO(
                commit.getHash(),
                shortHash(commit.getHash()),
                date(commit),
                commit.getAuthor(),
                commit.getMessage(),
                hasDescription(commit),
                commit.isMerge(),
                commit.getFilesChanged(),
                commit.getLinesAdded(),
                commit.getLinesDeleted(),
                url(commit, analysisInfo)
        );
    }

    /**
     * @param filesInAnalysis paths of the commit's files that are in the analysis
     */
    public CommitDetailsDTO toDetailsDTO(CommitInfo commit, AnalysisInfo analysisInfo, Set<String> filesInAnalysis) {
        if (commit == null) return null;

        List<CommitFile> files = commit.getFiles() != null ? commit.getFiles() : List.of();
        List<CommitFileDTO> fileDTOs = files.stream()
                .map(file -> new CommitFileDTO(
                        file.path(),
                        file.oldPath(),
                        file.linesAdded(),
                        file.linesDeleted(),
                        file.binary(),
                        filesInAnalysis.contains(file.path())
                ))
                .toList();

        return new CommitDetailsDTO(
                commit.getHash(),
                shortHash(commit.getHash()),
                date(commit),
                commit.getAuthor(),
                commit.getMessage(),
                hasDescription(commit),
                commit.isMerge(),
                commit.getFilesChanged(),
                commit.getLinesAdded(),
                commit.getLinesDeleted(),
                url(commit, analysisInfo),
                commit.getDescription(),
                commit.getParents() != null ? commit.getParents() : List.of(),
                fileDTOs
        );
    }

    private String shortHash(String hash) {
        if (hash == null) return null;
        return hash.length() > SHORT_HASH_LENGTH ? hash.substring(0, SHORT_HASH_LENGTH) : hash;
    }

    private OffsetDateTime date(CommitInfo commit) {
        if (commit.getDate() == null) return null;
        ZoneOffset offset = commit.getDateOffset() != null ? ZoneOffset.of(commit.getDateOffset()) : ZoneOffset.UTC;
        return OffsetDateTime.ofInstant(commit.getDate(), offset);
    }

    private boolean hasDescription(CommitInfo commit) {
        return commit.getDescription() != null && !commit.getDescription().isBlank();
    }

    private String url(CommitInfo commit, AnalysisInfo analysisInfo) {
        if (analysisInfo == null) return null;
        return RepositoryFileUrlBuilder.buildCommitUrl(
                analysisInfo.getRepositoryPlatform(),
                analysisInfo.getRepositoryUrl(),
                commit.getHash()
        );
    }

}

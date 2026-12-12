package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;

public interface CommitInfoRepositoryCustom {

    /**
     * Returns one page of an analysis's commits that match the filter, newest first.
     * The sort of the pageable is ignored.
     */
    Page<CommitInfo> findPage(String analysisId, CommitFilter filter, Pageable pageable);

}

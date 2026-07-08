package io.github.marg4ryn.strata.repositoryanalysis.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;

import java.util.List;

@Repository
public interface AnalysisInfoRepository extends MongoRepository<AnalysisInfo, String> {

    List<AnalysisInfo> findByRepositoryUrl(String repositoryUrl);

    Page<AnalysisInfo> findByUserId(String userId, Pageable pageable);

    boolean existsByIdAndStatus(String id, AnalysisInfo.AnalysisStatus status);

    default boolean isAnalysisCompleted(String id) {
        return existsByIdAndStatus(id, AnalysisInfo.AnalysisStatus.COMPLETED);
    }

}

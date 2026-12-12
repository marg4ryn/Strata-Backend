package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;

import java.util.Optional;

@Repository
public interface CommitInfoRepository extends MongoRepository<CommitInfo, String>, CommitInfoRepositoryCustom {

    Optional<CommitInfo> findByAnalysisIdAndHash(String analysisId, String hash);

    void deleteAllByAnalysisId(String analysisId);

}

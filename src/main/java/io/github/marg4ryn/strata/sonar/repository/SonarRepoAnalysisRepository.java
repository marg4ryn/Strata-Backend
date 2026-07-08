package io.github.marg4ryn.strata.sonar.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;

import java.util.Optional;

@Repository
public interface SonarRepoAnalysisRepository extends MongoRepository<SonarRepoAnalysisResult, String> {
    Optional<SonarRepoAnalysisResult> findByRepoAnalysisId(String repoAnalysisId);
}

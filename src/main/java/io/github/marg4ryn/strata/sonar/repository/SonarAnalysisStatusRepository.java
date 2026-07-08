package io.github.marg4ryn.strata.sonar.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.sonar.model.analysisstatus.SonarAnalysisStatus;

import java.util.Optional;

@Repository
public interface SonarAnalysisStatusRepository extends MongoRepository<SonarAnalysisStatus, String> {
    Optional<SonarAnalysisStatus> findFirstByProjectKeyOrderByStartTimeDesc(String projectKey);
    Optional<SonarAnalysisStatus> findByRepoAnalysisId(String repoAnalysisId);
}

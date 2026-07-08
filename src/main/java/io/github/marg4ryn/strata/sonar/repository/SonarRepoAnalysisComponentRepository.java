package io.github.marg4ryn.strata.sonar.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;

import java.util.List;
import java.util.Optional;

@Repository
public interface SonarRepoAnalysisComponentRepository extends MongoRepository<SonarRepoAnalysisComponent, String> {

    List<SonarRepoAnalysisComponent> findAllByRepoAnalysisId(String repoAnalysisId);

    Optional<SonarRepoAnalysisComponent> findByRepoAnalysisIdAndPath(String repoAnalysisId, String path);

}

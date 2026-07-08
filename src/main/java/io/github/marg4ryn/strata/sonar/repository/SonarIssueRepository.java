package io.github.marg4ryn.strata.sonar.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.sonar.model.fileanalysis.SonarIssue;

import java.util.List;

@Repository
public interface SonarIssueRepository extends MongoRepository<SonarIssue, String> {
    List<SonarIssue> findAllByRepoAnalysisIdAndPath(String repoAnalysisId, String filePath);
}

package io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.model.ActivityTrends;

@Repository
public interface ActivityTrendsRepository extends MongoRepository<ActivityTrends, String> { }

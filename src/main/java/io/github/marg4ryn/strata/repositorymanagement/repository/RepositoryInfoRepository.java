package io.github.marg4ryn.strata.repositorymanagement.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.repositorymanagement.model.RepositoryInfo;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositoryInfoRepository extends MongoRepository<RepositoryInfo, String> {

    Optional<RepositoryInfo> findByNameAndOwnerAndPlatform(String name, String owner, String platform);

    List<RepositoryInfo> findAllByOrderByLastAccessedAtAsc();

    List<RepositoryInfo> findAllByOrderByAccessCountAsc();

}

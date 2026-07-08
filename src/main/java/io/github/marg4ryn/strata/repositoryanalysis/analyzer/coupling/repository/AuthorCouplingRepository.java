package io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.model.AuthorCoupling;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.model.CoupledAuthor;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuthorCouplingRepository extends MongoRepository<AuthorCoupling, String> {

    List<AuthorCoupling> findAllByAnalysisId(String analysisId);

    Optional<AuthorCoupling> findByAnalysisIdAndAuthor(String analysisId, String author);

    long countAllByAnalysisId(String analysisId);

    void deleteAllByAnalysisId(String analysisId);


    interface AuthorCouplingDataProjection {
        String getAuthor();
        Integer getFilesChanged();
        Integer getTotalChanges();
        List<CoupledAuthor> getCoupledAuthors();
    }


    List<AuthorCouplingDataProjection> findAllCouplingDataByAnalysisId(String analysisId);

}

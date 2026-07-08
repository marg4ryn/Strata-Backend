package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.dto.SonarAnalysisResultDTO;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;

@Component
public class SonarAnalysisResultMapper {

    public SonarAnalysisResultDTO toDTO(SonarRepoAnalysisComponent component) {
        if (component == null) return null;

        return new SonarAnalysisResultDTO(
                component.getBugs(),
                component.getVulnerabilities(),
                component.getCodeSmells(),
                component.getComplexity(),
                component.getDuplicatedLinesDensity()
        );
    }

    public SonarAnalysisResultDTO toDTO(SonarRepoAnalysisResult result) {
        if (result == null) return null;

        return new SonarAnalysisResultDTO(
                result.getBugs(),
                result.getVulnerabilities(),
                result.getCodeSmells(),
                result.getComplexity(),
                result.getDuplicatedLinesDensity()
        );
    }

}

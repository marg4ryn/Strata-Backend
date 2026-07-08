package io.github.marg4ryn.strata.sonar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.sonar.dto.SonarIssueDTO;
import io.github.marg4ryn.strata.sonar.mapper.SonarIssueMapper;
import io.github.marg4ryn.strata.sonar.model.fileanalysis.SonarIssue;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisResult;
import io.github.marg4ryn.strata.sonar.repository.SonarIssueRepository;
import io.github.marg4ryn.strata.sonar.repository.SonarRepoAnalysisRepository;
import io.github.marg4ryn.strata.sonar.translation.SonarIssueTranslatorService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SonarResultService {
    private final SonarRepoAnalysisRepository sonarRepoAnalysisRepository;
    private final SonarIssueRepository sonarIssueRepository;
    private final SonarIssueMapper sonarIssueMapper;
    private final SonarIssueTranslatorService sonarIssueTranslatorService;

    public SonarRepoAnalysisResult getSonarRepoAnalysisResult(String repoAnalysisId) {
        return sonarRepoAnalysisRepository.findByRepoAnalysisId(repoAnalysisId).orElseThrow(() ->
                new ObjectNotFoundException("SonarQube analysis result not found for ID: " + repoAnalysisId));
    }

    public List<SonarIssueDTO> getSonarIssuesDTOForFile(String repoAnalysisId, String filePath, String targetLanguage) {
        List<SonarIssue> issues = sonarIssueRepository.findAllByRepoAnalysisIdAndPath(repoAnalysisId, filePath);
        sonarIssueTranslatorService.translateIssueMessagesBulk(issues, targetLanguage);
        return issues.stream()
                .map(issue -> sonarIssueMapper.toDTO(issue, targetLanguage))
                .toList();
    }
}

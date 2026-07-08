package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisHistoryEntryDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisInfoDTO;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;

@Component
public class AnalysisInfoMapper {

    public AnalysisInfoDTO toDTO(AnalysisInfo analysisInfo) {
        if (analysisInfo == null) return null;

        return new AnalysisInfoDTO(
                analysisInfo.getId(),
                analysisInfo.getRepositoryUrl(),
                analysisInfo.getRepositoryName(),
                analysisInfo.getRepositoryOwner(),
                analysisInfo.getRepositoryPlatform(),
                analysisInfo.getStartDate(),
                analysisInfo.getEndDate(),
                analysisInfo.getAnalysisStartedAt(),
                analysisInfo.getAnalysisFinishedAt(),
                analysisInfo.getAnalysisTimeInSeconds()
        );
    }

    public AnalysisHistoryEntryDTO toHistoryDTO(AnalysisInfo analysisInfo) {
        if (analysisInfo == null) return null;

        return new AnalysisHistoryEntryDTO(
                analysisInfo.getId(),
                analysisInfo.getRepositoryUrl(),
                analysisInfo.getAnalysisStartedAt(),
                analysisInfo.getStartDate(),
                analysisInfo.getEndDate(),
                analysisInfo.getStatus().name()
        );
    }

}

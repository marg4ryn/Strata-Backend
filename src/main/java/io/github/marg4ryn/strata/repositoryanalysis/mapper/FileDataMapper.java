package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import io.github.marg4ryn.strata.repositoryanalysis.dto.FileDataDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileInfoDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileKnowledgeDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.SonarAnalysisResultDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.model.FileInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.FileKnowledge;
import io.github.marg4ryn.strata.repositoryanalysis.dto.*;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;

@Component
@RequiredArgsConstructor
public class FileDataMapper {

    private final FileInfoMapper fileInfoMapper;
    private final FileKnowledgeMapper fileKnowledgeMapper;
    private final SonarAnalysisResultMapper sonarAnalysisResultMapper;

    public FileDataDTO toDTO(
            FileInfo fileInfo,
            FileKnowledge fileKnowledge,
            SonarRepoAnalysisComponent sonarAnalysisComponent
    ) {
        FileInfoDTO fileInfoDTO = fileInfoMapper.toDTO(fileInfo);
        FileKnowledgeDTO fileKnowledgeDTO = fileKnowledgeMapper.toReducedDTO(fileKnowledge);
        SonarAnalysisResultDTO sonarAnalysisResultDTO = sonarAnalysisResultMapper.toDTO(sonarAnalysisComponent);

        return new FileDataDTO(fileInfoDTO, fileKnowledgeDTO, sonarAnalysisResultDTO);
    }

}

package io.github.marg4ryn.strata.unit.repositoryanalysis.mapper;

import io.github.marg4ryn.strata.repositoryanalysis.dto.FileDataDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileInfoDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileKnowledgeDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.SonarAnalysisResultDTO;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.FileDataMapper;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.FileInfoMapper;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.FileKnowledgeMapper;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.SonarAnalysisResultMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.model.FileInfo;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.FileKnowledge;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.KnowledgeRisk;
import io.github.marg4ryn.strata.repositoryanalysis.dto.*;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.*;
import io.github.marg4ryn.strata.sonar.model.repoanalysis.SonarRepoAnalysisComponent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileDataMapperTest {

    @Mock
    private FileInfoMapper fileInfoMapper;
    @Mock
    private FileKnowledgeMapper fileKnowledgeMapper;
    @Mock
    private SonarAnalysisResultMapper sonarAnalysisResultMapper;

    @InjectMocks
    private FileDataMapper mapper;

    @Test
    void mapsAllComponentsToDTO() {
        FileInfo fileInfo = new FileInfo();
        FileKnowledge fileKnowledge = new FileKnowledge();
        SonarRepoAnalysisComponent sonarRepoAnalysisComponent = new SonarRepoAnalysisComponent();

        FileInfoDTO infoDTO = new FileInfoDTO("path", "name", "type", String.valueOf(1L), "url", 1,1,1,1,1,1,1,null,null,1);
        FileKnowledgeDTO knowledgeDTO = new FileKnowledgeDTO(1, "", 1.0, 1,1,1.0, KnowledgeRisk.SINGLE_OWNER, null);
        SonarAnalysisResultDTO sonarDTO = new SonarAnalysisResultDTO(0,0,0,0,0.0);

        when(fileInfoMapper.toDTO(fileInfo)).thenReturn(infoDTO);
        when(fileKnowledgeMapper.toReducedDTO(fileKnowledge)).thenReturn(knowledgeDTO);
        when(sonarAnalysisResultMapper.toDTO(sonarRepoAnalysisComponent)).thenReturn(sonarDTO);

        FileDataDTO result = mapper.toDTO(fileInfo, fileKnowledge, sonarRepoAnalysisComponent);

        assertThat(result.info()).isEqualTo(infoDTO);
        assertThat(result.knowledge()).isEqualTo(knowledgeDTO);
        assertThat(result.staticAnalysis()).isEqualTo(sonarDTO);
    }

}

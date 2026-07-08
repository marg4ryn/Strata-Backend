package io.github.marg4ryn.strata.repositoryanalysis.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisHistoryEntryDTO;
import io.github.marg4ryn.strata.repositoryanalysis.mapper.AnalysisInfoMapper;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.user.model.User;

@Service
@RequiredArgsConstructor
public class RepositoryAnalysisHistoryService {

    private final AnalysisInfoRepository analysisInfoRepository;
    private final AnalysisInfoMapper analysisInfoMapper;

    public Page<AnalysisHistoryEntryDTO> getUserAnalysisHistory(User user, Pageable pageable) {
        Page<AnalysisInfo> analysisPage = analysisInfoRepository.findByUserId(user.getId(), pageable);
        return analysisPage.map(analysisInfoMapper::toHistoryDTO);
    }

}

package io.github.marg4ryn.strata.fileanalysis.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;
import io.github.marg4ryn.strata.fileanalysis.mapper.FileAnalysisResultMapper;
import io.github.marg4ryn.strata.fileanalysis.model.FileAnalysisResult;
import io.github.marg4ryn.strata.fileanalysis.repository.FileAnalysisResultRepository;
import io.github.marg4ryn.strata.fileanalysis.dto.FileAnalysisResultDTO;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileAnalysisResultsService {

    private final FileAnalysisResultRepository fileAnalysisResultRepository;

    private final FileAnalysisResultMapper fileAnalysisResultMapper;

    public boolean checkIfFileAnalysisResultExists(String analysisId, String filePath) {
        return fileAnalysisResultRepository.existsByAnalysisIdAndFilePath(analysisId, filePath);
    }

    public boolean checkIfFileAnalysisCompleted(String analysisId, String filePath) {
        return fileAnalysisResultRepository.isAnalysisCompleted(analysisId, filePath);
    }

    public FileAnalysisResultDTO getFileAnalysisResult(String analysisId, String filePath) {
        FileAnalysisResult fileAnalysisResult = fileAnalysisResultRepository
                .findByAnalysisIdAndFilePath(analysisId, filePath)
                .orElseThrow(() -> {
                    log.warn("File analysis result not found for analysis ID: {} and file path: {}", analysisId, filePath);
                    return new ObjectNotFoundException("File analysis result not found.");
                });

        return fileAnalysisResultMapper.toDTO(fileAnalysisResult);
    }

}

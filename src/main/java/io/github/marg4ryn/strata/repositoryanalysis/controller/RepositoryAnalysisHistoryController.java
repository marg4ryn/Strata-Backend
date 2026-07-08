package io.github.marg4ryn.strata.repositoryanalysis.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.github.marg4ryn.strata.authentication.annotation.CurrentUser;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisHistoryEntryDTO;
import io.github.marg4ryn.strata.repositoryanalysis.service.RepositoryAnalysisHistoryService;
import io.github.marg4ryn.strata.user.model.User;

@RestController
@RequiredArgsConstructor
@RequestMapping("/analysis")
public class RepositoryAnalysisHistoryController {

    private final RepositoryAnalysisHistoryService repositoryAnalysisHistoryService;

    @GetMapping("/history")
    public ResponseEntity<Page<AnalysisHistoryEntryDTO>> getAnalysisHistory(
            @CurrentUser User user,
            @PageableDefault(size = 20, sort = "analysisStartedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<AnalysisHistoryEntryDTO> history = repositoryAnalysisHistoryService.getUserAnalysisHistory(user, pageable);
        return ResponseEntity.ok(history);
    }

}

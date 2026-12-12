package io.github.marg4ryn.strata.repositoryanalysis.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository.CommitFilter;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.CommitDetailsDTO;
import io.github.marg4ryn.strata.repositoryanalysis.service.RepositoryCommitsService;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/analysis")
public class RepositoryCommitsController {

    private final RepositoryCommitsService repositoryCommitsService;

    /**
     * Lists the analysis's commits, newest first. Page size is capped at
     * {@value RepositoryCommitsService#MAX_PAGE_SIZE}; any sort parameter is ignored.
     */
    @GetMapping("/{analysisId}/commits")
    @PreAuthorize("@analysisSecurity.canRead(authentication, #analysisId)")
    public ResponseEntity<Page<CommitDTO>> getCommits(
            @PathVariable String analysisId,
            @RequestParam(required = false) String author,
            @RequestParam(required = false) String path,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Boolean merges,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        CommitFilter filter = new CommitFilter(author, path, from, to, query, merges);
        Page<CommitDTO> commits = repositoryCommitsService.getCommits(analysisId, filter, pageable);
        return ResponseEntity.ok(commits);
    }

    @GetMapping("/{analysisId}/commits/{hash}")
    @PreAuthorize("@analysisSecurity.canRead(authentication, #analysisId)")
    public ResponseEntity<CommitDetailsDTO> getCommit(
            @PathVariable String analysisId,
            @PathVariable String hash
    ) {
        CommitDetailsDTO commit = repositoryCommitsService.getCommit(analysisId, hash);
        return ResponseEntity.ok(commit);
    }

}

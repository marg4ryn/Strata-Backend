package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.AuthorContribution;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.FileKnowledge;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.repository.FileKnowledgeRepository.*;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileKnowledgeDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileKnowledgeLossRiskDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileLeadAuthorDTO;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AuthorContributionDTO;

import java.util.List;

@Component
public class FileKnowledgeMapper {

    private static final int CONTRIBUTIONS_MAX_SIZE = 20;

    public FileKnowledgeDTO toDTO(FileKnowledge fileKnowledge) {
        if (fileKnowledge == null) return null;

        List<AuthorContributionDTO> contributionsDTOs = fileKnowledge.getAuthorContributions().stream()
                .map(this::toAuthorContributionDTO)
                .toList();

        return new FileKnowledgeDTO(
                fileKnowledge.getLinesAdded(),
                fileKnowledge.getLeadAuthor(),
                fileKnowledge.getLeadAuthorKnowledgePercentage(),
                fileKnowledge.getAuthors(),
                fileKnowledge.getActiveAuthors(),
                fileKnowledge.getKnowledgeLoss(),
                fileKnowledge.getKnowledgeRisk(),
                contributionsDTOs
        );
    }

    public FileKnowledgeDTO toReducedDTO(FileKnowledge fileKnowledge) {
        if (fileKnowledge == null) return null;

        List<AuthorContributionDTO> contributionsDTOs = fileKnowledge.getAuthorContributions().stream()
                .limit(CONTRIBUTIONS_MAX_SIZE)
                .map(this::toAuthorContributionDTO)
                .toList();

        return new FileKnowledgeDTO(
                fileKnowledge.getLinesAdded(),
                fileKnowledge.getLeadAuthor(),
                fileKnowledge.getLeadAuthorKnowledgePercentage(),
                fileKnowledge.getAuthors(),
                fileKnowledge.getActiveAuthors(),
                fileKnowledge.getKnowledgeLoss(),
                fileKnowledge.getKnowledgeRisk(),
                contributionsDTOs
        );
    }

    public FileKnowledgeLossRiskDTO toKnowledgeLossRiskDTO(FileKnowledgeLossRiskProjection projection, double normalizedValue) {
        if (projection == null) return null;

        return new FileKnowledgeLossRiskDTO(
                projection.getFilePath(),
                projection.getKnowledgeRisk(),
                projection.getKnowledgeLoss(),
                normalizedValue
        );
    }

    public FileLeadAuthorDTO toLeadAuthorDTO(FileLeadAuthorProjection projection) {
        if (projection == null) return null;

        return new FileLeadAuthorDTO(
                projection.getFilePath(),
                projection.getLeadAuthor()
        );
    }

    public AuthorContributionDTO toAuthorContributionDTO(AuthorContribution contribution) {
        return new AuthorContributionDTO(
                contribution.getName(),
                contribution.getLinesAdded(),
                contribution.getCommits(),
                contribution.getContributionPercentage()
        );
    }

}

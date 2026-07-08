package io.github.marg4ryn.strata.repositoryanalysis.dto;

import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.KnowledgeRisk;

import java.util.List;

public record FileKnowledgeDTO(
    Integer totalLinesAdded,
    String leadAuthor,
    Double leadAuthorPercentage,
    Integer authors,
    Integer activeAuthors,
    Double knowledgeLoss,
    KnowledgeRisk knowledgeRisk,
    List<AuthorContributionDTO> contributions
) { }

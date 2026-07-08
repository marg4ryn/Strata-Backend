package io.github.marg4ryn.strata.repositoryanalysis.dto;

import io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model.KnowledgeRisk;

public record FileKnowledgeLossRiskDTO(
        String path,
        KnowledgeRisk knowledgeRisk,
        Double knowledgeLoss,
        Double normalizedValue
) { }

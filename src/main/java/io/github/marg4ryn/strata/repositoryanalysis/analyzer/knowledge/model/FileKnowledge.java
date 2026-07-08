package io.github.marg4ryn.strata.repositoryanalysis.analyzer.knowledge.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "file_knowledge")
@CompoundIndex(name = "analysis_file_idx", def = "{'analysisId': 1, 'filePath': 1}", unique = true)
public class FileKnowledge {

    @Id
    private String id;

    @Indexed
    @NotBlank(message = "Analysis ID is required")
    private String analysisId;

    @Indexed
    @NotBlank(message = "File path is required")
    private String filePath;

    @NotBlank(message = "File name is required")
    private String fileName;

    private Integer linesAdded;

    @NotNull(message = "Total commits is required")
    private Integer commits;

    @NotNull(message = "Author contributions are required")
    private List<AuthorContribution> authorContributions;

    private String leadAuthor;

    private Double leadAuthorKnowledgePercentage;

    @NotNull(message = "Number of authors is required")
    private Integer authors;

    private Integer activeAuthors;

    @Builder.Default
    private Double knowledgeLoss = 0.0;

    private KnowledgeRisk knowledgeRisk;

}

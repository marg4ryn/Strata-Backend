package io.github.marg4ryn.strata.repositoryanalysis.analyzer.fileinfo.model;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "file_info")
@CompoundIndex(name = "analysis_file_idx", def = "{'analysisId': 1, 'filePath': 1}", unique = true)
public class FileInfo {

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

    private String fileType;

    private String fileSize;

    private String fileUrl;

    @Builder.Default
    private Integer totalLines = 0;

    @Builder.Default
    private Integer codeLines = 0;

    @Builder.Default
    private Integer commentLines = 0;

    @Builder.Default
    private Integer blankLines = 0;

    @Builder.Default
    private Integer commitsLastMonth = 0;

    @Builder.Default
    private Integer commitsInHotspotAnalysisPeriod = 0;

    @Builder.Default
    private Integer commitsLastYear = 0;

    @Builder.Default
    private Integer totalCommits = 0;

    private LocalDate firstCommitDate;

    private LocalDate lastCommitDate;

    private Integer codeAgeDays;

    private Integer codeAgeMonths;

    public void incrementCommitsInHotspotAnalysisPeriod() {
        commitsInHotspotAnalysisPeriod++;
    }

    public void incrementCommitsLastMonth() {
        commitsLastMonth++;
    }

    public void incrementCommitsLastYear() {
        commitsLastYear++;
    }

    public void incrementTotalCommits() {
        totalCommits++;
    }

}

package io.github.marg4ryn.strata.repositoryanalysis.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import io.github.marg4ryn.strata.user.model.User;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "analyses")
public class AnalysisInfo {

    @Id
    private String id;

    @Indexed
    private String userId;

    @NotBlank(message = "Repository URL is required")
    private String repositoryUrl;

    @NotBlank(message = "Repository name is required")
    private String repositoryName;

    @NotBlank(message = "Repository owner is required")
    private String repositoryOwner;

    @NotBlank(message = "Repository platform is required")
    private String repositoryPlatform;

    @Builder.Default
    @NotNull(message = "Analysis date is required")
    private LocalDateTime analysisStartedAt = LocalDateTime.now();

    private LocalDateTime analysisFinishedAt;

    @Builder.Default
    @NotNull(message = "Analysis status is required")
    private AnalysisStatus status = AnalysisStatus.IN_PROGRESS;

    private Long analysisTimeInSeconds;

    private LocalDate startDate;

    private LocalDate endDate;

    private String lastCommitHash;

    public enum AnalysisStatus {
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }

    public void markAsCompleted() {
        this.status = AnalysisStatus.COMPLETED;
        this.analysisFinishedAt = LocalDateTime.now();
        this.analysisTimeInSeconds = Duration.between(analysisStartedAt, analysisFinishedAt).getSeconds();
    }

    public void markAsFailed() {
        this.status = AnalysisStatus.FAILED;
    }

    public boolean isPublic() {
        return this.userId == null;
    }

    public boolean isOwnedByUser(User user) {
        if (user == null) {
            return false;
        }
        return !isPublic() && this.userId.equals(user.getId());
    }

}

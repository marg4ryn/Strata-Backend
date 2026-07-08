package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.activitytrends.model.ActivityTrendsDailyStats;
import io.github.marg4ryn.strata.repositoryanalysis.dto.DailyStatsDTO;

@Component
public class DailyStatsMapper {

    public DailyStatsDTO toDTO(ActivityTrendsDailyStats dailyStats) {
        if (dailyStats == null) return null;

        return new DailyStatsDTO(
                dailyStats.getDate(),
                dailyStats.getCommits(),
                dailyStats.getUniqueAuthors(),
                dailyStats.getActiveAuthors(),
                dailyStats.getLinesAdded(),
                dailyStats.getLinesDeleted()
        );
    }

}

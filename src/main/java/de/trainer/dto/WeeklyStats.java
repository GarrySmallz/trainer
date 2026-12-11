package de.trainer.dto;

import java.time.LocalDate;
import java.util.List;

public record WeeklyStats(
        LocalDate weekStartMonday,
        boolean weekInProgress,
        int activityCount,
        String totalDuration,
        Double totalTrainingLoad,
        List<SportWeeklyStats> bySport
) {

    public WeeklyStats {
        bySport = List.copyOf(bySport);
    }
}

package de.trainer.dto;


import java.time.LocalDateTime;

public record ActivityOverview(
        String activityId,
        LocalDateTime startTime,
        String name,
        Sport sport,
        String subSport,
        String elapsedTime,
        Double distance,
        String avgPace,
        Double trainingLoad,
        Double trainingEffect
) {
    public static ActivityOverview from(ActivitySummary a) {
        return new ActivityOverview(
                a.activityId(),
                a.startTime(),
                a.name(),
                a.sport(),
                a.subSport(),
                a.elapsedTime(),
                a.distance(),
                a.avgPace(),
                a.trainingLoad(),
                a.trainingEffect()
        );
    }

}

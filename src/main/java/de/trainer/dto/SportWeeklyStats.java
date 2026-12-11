package de.trainer.dto;

public record SportWeeklyStats(
        Sport sport,
        int activityCount,
        String totalDuration,
        Double distanceKm,
        Double indoorDistanceKm,
        Double trainingLoad,
        Double avgVo2Max
) {
}

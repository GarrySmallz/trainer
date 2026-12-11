package de.trainer.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.stream.Stream;

@Builder(toBuilder = true)
public record ActivitySummary(
        String activityId,
        String name,
        Sport sport,
        String subSport,
        LocalDateTime startTime,
        String elapsedTime,
        String movingTime,
        Double distance,
        Double avgSpeed,
        Double maxSpeed,
        Integer avgCadence,
        Integer maxCadence,
        Double ascent,
        Double descent,
        Double cycles,
        Integer avgHr,
        Integer maxHr,
        Integer calories,
        Double avgTemperature,
        Double trainingLoad,
        Double trainingEffect,
        Double anaerobicTrainingEffect,
        String heartRateZoneOneTime,
        String heartRateZoneTwoTime,
        String heartRateZoneThreeTime,
        String heartRateZoneFourTime,
        String heartRateZoneFiveTime,
        Integer steps,
        String avgPace,
        String avgMovingPace,
        String maxPace,
        Integer avgStepsPerMin,
        Integer maxStepsPerMin,
        Double vo2Max,
        PowerData power
) {

    private static final String ZERO_DURATION_PREFIX = "00:00:00";

    public boolean hasRecordedHeartRateZones() {
        return Stream.of(
                        heartRateZoneOneTime,
                        heartRateZoneTwoTime,
                        heartRateZoneThreeTime,
                        heartRateZoneFourTime,
                        heartRateZoneFiveTime)
                .anyMatch(zoneTime -> zoneTime != null && !zoneTime.startsWith(ZERO_DURATION_PREFIX));
    }
}

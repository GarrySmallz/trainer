package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.Sport;
import de.trainer.dto.SportWeeklyStats;
import de.trainer.dto.WeeklyStats;
import de.trainer.repository.GarminActivityRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

class WeeklySummaryServiceTest {

    private static final LocalDate THURSDAY = LocalDate.of(2026, 12, 10);
    private static final LocalDate MONDAY_OF_CURRENT_WEEK = LocalDate.of(2026, 12, 7);

    private ActivitySummary run(LocalDateTime startTime, Double distance, Double vo2Max) {
        return ActivitySummary.builder()
                .sport(Sport.RUNNING)
                .subSport("generic")
                .startTime(startTime)
                .elapsedTime("00:30:00.000000")
                .distance(distance)
                .trainingLoad(50.0)
                .vo2Max(vo2Max)
                .build();
    }

    private ActivitySummary zwiftRide(LocalDateTime startTime, Double distance) {
        return ActivitySummary.builder()
                .sport(Sport.CYCLING)
                .subSport("virtual_ride")
                .startTime(startTime)
                .elapsedTime("01:00:00.000000")
                .distance(distance)
                .trainingLoad(100.0)
                .build();
    }

    private List<WeeklyStats> summaryFor(List<ActivitySummary> activities) {
        GarminActivityRepository mockRepository = Mockito.mock(GarminActivityRepository.class);
        Mockito.when(mockRepository.findSince(any(), any())).thenReturn(activities);
        return new WeeklySummaryService(mockRepository).weeklySummary(THURSDAY);
    }

    private WeeklyStats weekStartingOn(List<WeeklyStats> weeks, LocalDate monday) {
        return weeks.stream().filter(w -> w.weekStartMonday().equals(monday)).findFirst().orElseThrow();
    }

    @Test
    void aktivitaetenDerselbenWocheWerdenKorrektAggregiert() {
        List<WeeklyStats> result = summaryFor(List.of(
                run(THURSDAY.minusDays(1).atTime(18, 0), 10.0, 45.0),
                run(THURSDAY.minusDays(2).atTime(18, 0), 10.0, 47.0)));

        WeeklyStats currentWeek = weekStartingOn(result, MONDAY_OF_CURRENT_WEEK);
        assertThat(currentWeek.weekInProgress()).isTrue();
        assertThat(currentWeek.activityCount()).isEqualTo(2);
        assertThat(currentWeek.totalDuration()).isEqualTo("1:00 h");
        assertThat(currentWeek.totalTrainingLoad()).isEqualTo(100.0);

        SportWeeklyStats running = currentWeek.bySport().getFirst();
        assertThat(running.sport()).isEqualTo(Sport.RUNNING);
        assertThat(running.distanceKm()).isEqualTo(20.0);
        assertThat(running.avgVo2Max()).isEqualTo(46.0);
    }

    @Test
    void aktivitaetenVerschiedenerKalenderwochenWerdenGetrennt() {
        List<WeeklyStats> result = summaryFor(List.of(
                run(MONDAY_OF_CURRENT_WEEK.atTime(7, 0), 10.0, 45.0),
                run(MONDAY_OF_CURRENT_WEEK.minusDays(1).atTime(20, 0), 5.0, 40.0)));

        assertThat(weekStartingOn(result, MONDAY_OF_CURRENT_WEEK).activityCount()).isEqualTo(1);
        WeeklyStats previousWeek = weekStartingOn(result, MONDAY_OF_CURRENT_WEEK.minusWeeks(1));
        assertThat(previousWeek.activityCount()).isEqualTo(1);
        assertThat(previousWeek.weekInProgress()).isFalse();
    }

    @Test
    void wochenOhneTrainingWerdenMitNullAusgewiesen() {
        List<WeeklyStats> result = summaryFor(List.of());

        assertThat(result).hasSize(8);
        assertThat(result.getFirst().weekStartMonday()).isEqualTo(MONDAY_OF_CURRENT_WEEK.minusWeeks(7));
        assertThat(result).allSatisfy(week -> assertThat(week.activityCount()).isZero());
    }

    @Test
    void indoorDistanzWirdGetrenntUndVo2MaxNurBeimLaufenAusgewiesen() {
        List<WeeklyStats> result = summaryFor(List.of(zwiftRide(THURSDAY.atTime(17, 0), 40.0)));

        SportWeeklyStats cycling = weekStartingOn(result, MONDAY_OF_CURRENT_WEEK).bySport().getFirst();
        assertThat(cycling.sport()).isEqualTo(Sport.CYCLING);
        assertThat(cycling.distanceKm()).isNull();
        assertThat(cycling.indoorDistanceKm()).isEqualTo(40.0);
        assertThat(cycling.avgVo2Max()).isNull();
    }
}

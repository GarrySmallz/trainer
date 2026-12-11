package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.Sport;
import de.trainer.dto.SportWeeklyStats;
import de.trainer.dto.WeeklyStats;
import de.trainer.repository.GarminActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class WeeklySummaryService {

    private static final int WEEKS_TO_SUMMARIZE = 8;
    private static final Sport ALL_SPORTS = null;

    private final GarminActivityRepository garminActivityRepository;

    public List<WeeklyStats> weeklySummary() {
        return weeklySummary(LocalDate.now());
    }

    List<WeeklyStats> weeklySummary(LocalDate today) {
        LocalDate currentWeekStart = mondayOf(today);
        LocalDate firstWeekStart = currentWeekStart.minusWeeks(WEEKS_TO_SUMMARIZE - 1);

        Map<LocalDate, List<ActivitySummary>> activitiesByWeekStart = garminActivityRepository
                .findSince(firstWeekStart.atStartOfDay(), ALL_SPORTS)
                .stream()
                .collect(Collectors.groupingBy(activity -> mondayOf(activity.startTime().toLocalDate())));

        return Stream.iterate(firstWeekStart, weekStart -> weekStart.plusWeeks(1))
                .limit(WEEKS_TO_SUMMARIZE)
                .map(weekStart -> weeklyStats(
                        weekStart,
                        weekStart.equals(currentWeekStart),
                        activitiesByWeekStart.getOrDefault(weekStart, List.of())))
                .toList();
    }

    private static WeeklyStats weeklyStats(LocalDate weekStart, boolean weekInProgress, List<ActivitySummary> activities) {
        Map<Sport, List<ActivitySummary>> activitiesBySport = activities.stream()
                .collect(Collectors.groupingBy(ActivitySummary::sport, () -> new EnumMap<>(Sport.class), Collectors.toList()));

        List<SportWeeklyStats> bySport = activitiesBySport.entrySet().stream()
                .map(entry -> sportWeeklyStats(entry.getKey(), entry.getValue()))
                .toList();

        return new WeeklyStats(
                weekStart,
                weekInProgress,
                activities.size(),
                hoursAndMinutes(totalDuration(activities)),
                totalTrainingLoad(activities),
                bySport);
    }

    private static SportWeeklyStats sportWeeklyStats(Sport sport, List<ActivitySummary> activities) {
        return new SportWeeklyStats(
                sport,
                activities.size(),
                hoursAndMinutes(totalDuration(activities)),
                distanceKmOrNull(activities, activity -> !activity.isIndoor()),
                distanceKmOrNull(activities, ActivitySummary::isIndoor),
                totalTrainingLoad(activities),
                sport == Sport.RUNNING ? avgVo2MaxOrNull(activities) : null);
    }

    private static Double distanceKmOrNull(List<ActivitySummary> activities, Predicate<ActivitySummary> included) {
        List<Double> distances = activities.stream()
                .filter(included)
                .map(ActivitySummary::distance)
                .filter(distance -> distance != null && distance > 0)
                .toList();
        if (distances.isEmpty()) {
            return null;
        }
        return roundedToTwoDecimals(distances.stream().mapToDouble(Double::doubleValue).sum());
    }

    private static Double totalTrainingLoad(List<ActivitySummary> activities) {
        return roundedToTwoDecimals(activities.stream()
                .map(ActivitySummary::trainingLoad)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .sum());
    }

    private static Double avgVo2MaxOrNull(List<ActivitySummary> activities) {
        OptionalDouble average = activities.stream()
                .map(ActivitySummary::vo2Max)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average();
        return average.isPresent() ? roundedToTwoDecimals(average.getAsDouble()) : null;
    }

    private static Duration totalDuration(List<ActivitySummary> activities) {
        return activities.stream()
                .map(activity -> durationOrZero(activity.elapsedTime()))
                .reduce(Duration.ZERO, Duration::plus);
    }

    private static Duration durationOrZero(String elapsedTime) {
        if (elapsedTime == null) {
            return Duration.ZERO;
        }
        try {
            return Duration.between(LocalTime.MIN, LocalTime.parse(elapsedTime));
        } catch (DateTimeParseException unparsableElapsedTime) {
            return Duration.ZERO;
        }
    }

    private static String hoursAndMinutes(Duration duration) {
        return "%d:%02d h".formatted(duration.toHours(), duration.toMinutesPart());
    }

    private static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static Double roundedToTwoDecimals(double value) {
        return Math.round(value * 100) / 100.0;
    }
}

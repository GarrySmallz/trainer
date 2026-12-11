package de.trainer.repository;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.LapSummary;
import de.trainer.dto.Sport;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class GarminActivityRepository {

    private static final double GARMIN_MISSING_TEMPERATURE_MARKER = 127.0;

    private static final String SELECT_ACTIVITIES = """
            SELECT a.activity_id, a.name, a.sport, a.sub_sport,
                   a.start_time, a.elapsed_time, a.moving_time,
                   a.distance, a.avg_speed, a.max_speed,
                   a.avg_cadence, a.max_cadence, a.ascent, a.descent, a.cycles,
                   a.avg_hr, a.max_hr, a.calories, a.avg_temperature,
                   a.training_load, a.training_effect, a.anaerobic_training_effect,
                   a.hrz_1_time, a.hrz_2_time, a.hrz_3_time, a.hrz_4_time, a.hrz_5_time,
                   s.steps, s.avg_pace, s.avg_moving_pace, s.max_pace,
                   s.avg_steps_per_min, s.max_steps_per_min,
                   COALESCE(s.vo2_max, c.vo2_max) AS vo2_max
            FROM activities a
            LEFT JOIN steps_activities s ON s.activity_id = a.activity_id
            LEFT JOIN cycle_activities c ON c.activity_id = a.activity_id
            """;

    private static final String MATCHES_SPORT_OR_ALL = """
            (? IS NULL OR a.sport = ?)
            AND (? IS NULL OR a.sub_sport = ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<ActivitySummary> activityMapper = (rs, rowNum) ->
        ActivitySummary.builder()
                .activityId(rs.getString("activity_id"))
                .name(rs.getString("name"))
                .sport(Sport.fromGarmin(rs.getString("sport"), rs.getString("sub_sport")))
                .subSport(rs.getString("sub_sport"))
                .startTime(toLocalDateTime(rs, "start_time"))
                .elapsedTime(rs.getString("elapsed_time"))
                .movingTime(rs.getString("moving_time"))
                .distance(getRoundedDouble(rs, "distance"))
                .avgSpeed(getRoundedDouble(rs, "avg_speed"))
                .maxSpeed(getRoundedDouble(rs, "max_speed"))
                .avgCadence(getInteger(rs, "avg_cadence"))
                .maxCadence(getInteger(rs, "max_cadence"))
                .ascent(getRoundedDouble(rs, "ascent"))
                .descent(getRoundedDouble(rs, "descent"))
                .cycles(getDouble(rs, "cycles"))
                .avgHr(getInteger(rs, "avg_hr"))
                .maxHr(getInteger(rs, "max_hr"))
                .calories(getInteger(rs, "calories"))
                .avgTemperature(withoutMissingMarker(getDouble(rs, "avg_temperature")))
                .trainingLoad(getRoundedDouble(rs, "training_load"))
                .trainingEffect(getRoundedDouble(rs, "training_effect"))
                .anaerobicTrainingEffect(getRoundedDouble(rs, "anaerobic_training_effect"))
                .heartRateZoneOneTime(rs.getString("hrz_1_time"))
                .heartRateZoneTwoTime(rs.getString("hrz_2_time"))
                .heartRateZoneThreeTime(rs.getString("hrz_3_time"))
                .heartRateZoneFourTime(rs.getString("hrz_4_time"))
                .heartRateZoneFiveTime(rs.getString("hrz_5_time"))
                .steps(getInteger(rs, "steps"))
                .avgPace(rs.getString("avg_pace"))
                .avgMovingPace(rs.getString("avg_moving_pace"))
                .maxPace(rs.getString("max_pace"))
                .avgStepsPerMin(getInteger(rs, "avg_steps_per_min"))
                .maxStepsPerMin(getInteger(rs, "max_steps_per_min"))
                .vo2Max(getRoundedDouble(rs, "vo2_max"))
                .build();

    private final RowMapper<LapSummary> lapMapper = (rs, rowNum) -> new LapSummary(
            getInteger(rs, "lap"),
            getRoundedDouble(rs, "distance"),
            getRoundedDouble(rs, "avg_speed"),
            rs.getString("elapsed_time"),
            getInteger(rs, "avg_hr"),
            getInteger(rs, "max_hr"),
            rs.getString("hrz_1_time"),
            rs.getString("hrz_2_time"),
            rs.getString("hrz_3_time"),
            rs.getString("hrz_4_time"),
            rs.getString("hrz_5_time")
    );

    public GarminActivityRepository(
            @Qualifier("garminJdbcTemplate") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ActivitySummary> findRecent(int limit, Sport sportOrNullForAll) {
        String sql = SELECT_ACTIVITIES + """
                WHERE %s
                ORDER BY a.start_time DESC
                LIMIT ?
                """.formatted(MATCHES_SPORT_OR_ALL);
        return jdbcTemplate.query(sql, activityMapper, sportFilterArgs(sportOrNullForAll, limit));
    }

    public Optional<ActivitySummary> findLatest(Sport sportOrNullForAll) {
        return findRecent(1, sportOrNullForAll).stream().findFirst();
    }

    public Optional<ActivitySummary> findById(String activityId) {
        String sql = SELECT_ACTIVITIES + """
                WHERE a.activity_id = ?
                """;
        return jdbcTemplate.query(sql, activityMapper, activityId).stream().findFirst();
    }

    public List<ActivitySummary> findSince(LocalDateTime cutoffDate, Sport sportOrNullForAll) {
        String sql = SELECT_ACTIVITIES + """
                WHERE %s
                AND a.start_time >= ?
                ORDER BY a.start_time DESC
                """.formatted(MATCHES_SPORT_OR_ALL);
        return jdbcTemplate.query(sql, activityMapper, sportFilterArgs(sportOrNullForAll, cutoffDate));
    }

    public List<LapSummary> findLaps(String activityId) {
        String sql = """
                SELECT lap, distance, avg_speed, elapsed_time,
                       avg_hr, max_hr,
                       hrz_1_time, hrz_2_time, hrz_3_time, hrz_4_time, hrz_5_time
                FROM activity_laps
                WHERE activity_id = ?
                ORDER BY lap
                """;
        return jdbcTemplate.query(sql, lapMapper, activityId);
    }

    private static Object[] sportFilterArgs(Sport sportOrNullForAll, Object... trailingArgs) {
        String garminSport = sportOrNullForAll != null ? sportOrNullForAll.garminSport() : null;
        String garminSubSport = sportOrNullForAll != null ? sportOrNullForAll.garminSubSportOrNullForAll() : null;
        Object[] args = new Object[4 + trailingArgs.length];
        args[0] = garminSport;
        args[1] = garminSport;
        args[2] = garminSubSport;
        args[3] = garminSubSport;
        System.arraycopy(trailingArgs, 0, args, 4, trailingArgs.length);
        return args;
    }

    static Double withoutMissingMarker(Double temperature) {
        return temperature != null && temperature == GARMIN_MISSING_TEMPERATURE_MARKER ? null : temperature;
    }

    private static LocalDateTime toLocalDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp != null ? timestamp.toLocalDateTime() : null;
    }

    static Double getDouble(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value != null ? rs.getDouble(column) : null;
    }

    static Double getRoundedDouble(ResultSet rs, String column) throws SQLException {
        Double value = getDouble(rs, column);
        return value != null ? Math.round(value * 100) / 100.0 : null;
    }

    static Integer getInteger(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value != null ? rs.getInt(column) : null;
    }
}

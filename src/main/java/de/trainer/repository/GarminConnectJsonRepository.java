package de.trainer.repository;

import de.trainer.dto.GarminConnectActivityDetails;
import de.trainer.dto.PowerData;
import de.trainer.dto.PowerData.BestAveragePower;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

@Slf4j
@Repository
public class GarminConnectJsonRepository {

    private static final Pattern NUMERIC_ACTIVITY_ID = Pattern.compile("\\d{1,20}");
    private static final int HEART_RATE_ZONE_COUNT = 5;
    private static final int POWER_ZONE_COUNT = 7;
    private static final Map<String, String> BEST_AVERAGE_POWER_FIELDS = bestAveragePowerFields();

    private final Path activitiesDirectory;
    private final ObjectMapper objectMapper;

    public GarminConnectJsonRepository(
            @Value("${garmin.activities.json.dir}") String activitiesDirectory,
            ObjectMapper objectMapper) {
        this.activitiesDirectory = Path.of(activitiesDirectory).toAbsolutePath().normalize();
        this.objectMapper = objectMapper;
    }

    public Optional<GarminConnectActivityDetails> findDetails(String activityId) {
        if (!isNumericActivityId(activityId)) {
            log.warn("Rejected non-numeric activity id for Garmin Connect JSON lookup");
            return Optional.empty();
        }
        Path file = activitiesDirectory.resolve("activity_" + activityId + ".json").normalize();
        if (!file.startsWith(activitiesDirectory) || !Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return readDetails(file);
    }

    private Optional<GarminConnectActivityDetails> readDetails(Path file) {
        try {
            JsonNode root = objectMapper.readTree(file.toFile());
            return Optional.of(new GarminConnectActivityDetails(powerData(root), heartRateZoneTimes(root)));
        } catch (JacksonException unreadableJson) {
            log.warn("Could not read Garmin Connect JSON {}", file.getFileName(), unreadableJson);
            return Optional.empty();
        }
    }

    private static PowerData powerData(JsonNode root) {
        Integer avgPower = wattsOrNull(root, "avgPower");
        if (avgPower == null) {
            return null;
        }
        return new PowerData(
                avgPower,
                wattsOrNull(root, "normPower"),
                wattsOrNull(root, "maxPower"),
                bestAveragePowers(root),
                zoneTimesOrNull(root, "powerTimeInZone_", POWER_ZONE_COUNT));
    }

    private static List<String> heartRateZoneTimes(JsonNode root) {
        return zoneTimesOrNull(root, "hrTimeInZone_", HEART_RATE_ZONE_COUNT);
    }

    private static List<BestAveragePower> bestAveragePowers(JsonNode root) {
        return BEST_AVERAGE_POWER_FIELDS.entrySet().stream()
                .map(field -> new BestAveragePower(field.getKey(), wattsOrNull(root, field.getValue())))
                .filter(bestAveragePower -> bestAveragePower.watts() != null)
                .toList();
    }

    private static List<String> zoneTimesOrNull(JsonNode root, String fieldPrefix, int zoneCount) {
        List<JsonNode> zoneSeconds = IntStream.rangeClosed(1, zoneCount)
                .mapToObj(zone -> root.path(fieldPrefix + zone))
                .toList();
        boolean allZonesPresent = zoneSeconds.stream().allMatch(JsonNode::isNumber);
        if (!allZonesPresent) {
            return null;
        }
        return zoneSeconds.stream()
                .map(seconds -> asHoursMinutesSeconds(Math.round(seconds.asDouble())))
                .toList();
    }

    private static Integer wattsOrNull(JsonNode root, String field) {
        JsonNode node = root.path(field);
        return node.isNumber() ? (int) Math.round(node.asDouble()) : null;
    }

    private static String asHoursMinutesSeconds(long totalSeconds) {
        return "%02d:%02d:%02d".formatted(totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60);
    }

    private static boolean isNumericActivityId(String activityId) {
        return activityId != null && NUMERIC_ACTIVITY_ID.matcher(activityId).matches();
    }

    private static Map<String, String> bestAveragePowerFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("5 s", "maxAvgPower_5");
        fields.put("1 min", "maxAvgPower_60");
        fields.put("5 min", "maxAvgPower_300");
        fields.put("20 min", "maxAvgPower_1200");
        fields.put("60 min", "maxAvgPower_3600");
        return fields;
    }
}

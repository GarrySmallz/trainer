package de.trainer.repository;

import de.trainer.dto.GarminConnectActivityDetails;
import de.trainer.dto.PowerData;
import de.trainer.dto.PowerData.BestAveragePower;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class GarminConnectJsonRepositoryTest {

    private static final String ZWIFT_RIDE_JSON = """
            {
              "avgPower": 156.4, "normPower": 184.65, "maxPower": 243.0,
              "maxAvgPower_5": 241, "maxAvgPower_60": 240, "maxAvgPower_300": 216,
              "maxAvgPower_1200": 192, "maxAvgPower_3600": 170,
              "powerTimeInZone_1": 777.0, "powerTimeInZone_2": 2295.0, "powerTimeInZone_3": 10.0,
              "powerTimeInZone_4": 44.0, "powerTimeInZone_5": 1438.0, "powerTimeInZone_6": 0.0,
              "powerTimeInZone_7": 0.0,
              "hrTimeInZone_1": 269.0, "hrTimeInZone_2": 2440.0, "hrTimeInZone_3": 601.0,
              "hrTimeInZone_4": 1082.0, "hrTimeInZone_5": 156.0
            }
            """;

    @TempDir
    Path tempDir;

    private Path activitiesDir;
    private GarminConnectJsonRepository repository;

    @BeforeEach
    void setUp() throws IOException {
        activitiesDir = Files.createDirectory(tempDir.resolve("activities"));
        repository = new GarminConnectJsonRepository(activitiesDir.toString(), JsonMapper.builder().build());
    }

    private void writeActivityJson(String activityId, String json) throws IOException {
        Files.writeString(activitiesDir.resolve("activity_" + activityId + ".json"), json);
    }

    @Test
    void liestWattPowerKurveUndZonen() throws IOException {
        writeActivityJson("123", ZWIFT_RIDE_JSON);

        GarminConnectActivityDetails details = repository.findDetails("123").orElseThrow();
        PowerData power = details.powerOrNull();

        assertThat(power.avgPower()).isEqualTo(156);
        assertThat(power.normalizedPower()).isEqualTo(185);
        assertThat(power.maxPower()).isEqualTo(243);
        assertThat(power.bestAveragePowers()).containsExactly(
                new BestAveragePower("5 s", 241),
                new BestAveragePower("1 min", 240),
                new BestAveragePower("5 min", 216),
                new BestAveragePower("20 min", 192),
                new BestAveragePower("60 min", 170));
        assertThat(power.timeInPowerZones()).hasSize(7).startsWith("00:12:57", "00:38:15");
        assertThat(details.heartRateZoneTimesOrNull())
                .containsExactly("00:04:29", "00:40:40", "00:10:01", "00:18:02", "00:02:36");
    }

    @Test
    void ohneWattGibtEsKeinePowerDataAberZonen() throws IOException {
        writeActivityJson("123", """
                {"hrTimeInZone_1": 60, "hrTimeInZone_2": 60, "hrTimeInZone_3": 60,
                 "hrTimeInZone_4": 60, "hrTimeInZone_5": 60}
                """);

        GarminConnectActivityDetails details = repository.findDetails("123").orElseThrow();

        assertThat(details.powerOrNull()).isNull();
        assertThat(details.heartRateZoneTimesOrNull()).containsOnly("00:01:00");
    }

    @Test
    void unvollstaendigeZonenWerdenNichtUebernommen() throws IOException {
        writeActivityJson("123", """
                {"hrTimeInZone_1": 60, "hrTimeInZone_2": 60}
                """);

        assertThat(repository.findDetails("123").orElseThrow().heartRateZoneTimesOrNull()).isNull();
    }

    @Test
    void fehlendeDateiLiefertLeeresErgebnis() {
        assertThat(repository.findDetails("999")).isEmpty();
    }

    @Test
    void kaputteJsonLiefertLeeresErgebnisStattAbsturz() throws IOException {
        writeActivityJson("123", "{ kein gültiges json");

        assertThat(repository.findDetails("123")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "../secret",
            "..\\secret",
            "123/../../secret",
            "123abc",
            "/etc/passwd",
            "C:\\Windows\\win.ini"
    })
    void pathTraversalUndNichtNumerischeIdsWerdenAbgewiesen(String maliciousActivityId) throws IOException {
        Files.writeString(tempDir.resolve("secret.json"), ZWIFT_RIDE_JSON);
        Files.writeString(tempDir.resolve("activity_secret.json"), ZWIFT_RIDE_JSON);

        assertThat(repository.findDetails(maliciousActivityId)).isEmpty();
    }
}

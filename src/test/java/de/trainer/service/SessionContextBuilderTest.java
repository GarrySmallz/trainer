package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.AthleteProfile;
import de.trainer.dto.PowerData;
import de.trainer.dto.Sport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;


class SessionContextBuilderTest {

    private ActivitySummary minimalActivity(String activityId, String name) {
        return ActivitySummary.builder()
                .activityId(activityId)
                .name(name)
                .build();
    }

    private AthleteProfile minimalAthleteProfile(String name, String sport) {
        return new AthleteProfile(name, sport, null, null,
                null, null, null, null);
    }

    @Test
    @DisplayName("Builds session context without athlete profile")
    void build() {
        SessionContextBuilder sessionContextBuilder = new SessionContextBuilder(Optional.empty());

        String output = sessionContextBuilder.build(minimalActivity("123", "Morning Run"));

        assertThat(output).contains("123").contains("Morning Run");
    }

    @Test
    @DisplayName("Does not include athlete profile when not available")
    void keinAthletProfil() {
        SessionContextBuilder sessionContextBuilder = new SessionContextBuilder(Optional.empty());

        String output = sessionContextBuilder.build(minimalActivity("123", "Morning Run"));

        assertThat(output).doesNotContain("Athlet");
    }

    @Test
    @DisplayName("Includes athlete profile when available")
    void athletenProfilWennVerfuegbar() {
        SessionContextBuilder sessionContextBuilder = new SessionContextBuilder(Optional.of(
                minimalAthleteProfile("John Doe", "Running")));

        String output = sessionContextBuilder.build(minimalActivity("123", "Morning Run"));

        assertThat(output).contains("John Doe");

    }

    private static final String NO_ZONE_TIME = "00:00:00.000000";

    private final SessionContextBuilder builderWithoutProfile = new SessionContextBuilder(Optional.empty());

    private ActivitySummary.ActivitySummaryBuilder activityOf(Sport sport, String subSport) {
        return ActivitySummary.builder()
                .activityId("1")
                .sport(sport)
                .subSport(subSport)
                .heartRateZoneOneTime(NO_ZONE_TIME)
                .heartRateZoneTwoTime(NO_ZONE_TIME)
                .heartRateZoneThreeTime(NO_ZONE_TIME)
                .heartRateZoneFourTime(NO_ZONE_TIME)
                .heartRateZoneFiveTime(NO_ZONE_TIME);
    }

    @Test
    void laufenZeigtLaufAbschnittOhneWatt() {
        String output = builderWithoutProfile.build(activityOf(Sport.RUNNING, "generic")
                .avgPace("00:06:53.907285")
                .vo2Max(51.0)
                .power(new PowerData(250, 255, 400, List.of(), null))
                .build());

        assertThat(output)
                .contains("## Laufen")
                .contains("Ø Pace (min/km): 00:06:53")
                .contains("VO2max: 51.0")
                .doesNotContain("Leistung (Watt)");
    }

    @Test
    void radMitWattZeigtLeistungUndKeinenFehlendeWattHinweis() {
        String output = builderWithoutProfile.build(activityOf(Sport.CYCLING, "virtual_ride")
                .ascent(18.0)
                .power(new PowerData(156, 185, 243,
                        List.of(new PowerData.BestAveragePower("20 min", 192)),
                        List.of("00:12:57", "00:38:15", "00:00:10", "00:00:44", "00:23:58", "00:00:00", "00:00:00")))
                .build());

        assertThat(output)
                .contains("## Leistung (Watt)")
                .contains("Normalized Power (W): 185")
                .contains("Beste Ø-Leistung 20 min (W): 192")
                .contains("Zeit Leistungszone 5: 00:23:58")
                .contains("Höhenmeter Anstieg (m, virtuell): 18.0")
                .doesNotContain("Keine Leistungsdaten");
    }

    @Test
    void radOhneWattWeistAufFehlendeLeistungsdatenHin() {
        String output = builderWithoutProfile.build(activityOf(Sport.CYCLING, "generic").build());

        assertThat(output).contains("Keine Leistungsdaten (Watt) vorhanden");
    }

    @Test
    void schwimmenBerechnetPaceProHundertMeter() {
        String output = builderWithoutProfile.build(activityOf(Sport.SWIMMING, "lap_swimming")
                .avgSpeed(2.48)
                .cycles(1226.0)
                .build());

        assertThat(output)
                .contains("## Schwimmen")
                .contains("Ø Pace (min/100 m): 2:25")
                .contains("Züge gesamt: 1226")
                .doesNotContain("1226.0");
    }

    @Test
    void krafttrainingWarntVorUeberinterpretation() {
        String output = builderWithoutProfile.build(activityOf(Sport.STRENGTH, "strength_training").build());

        assertThat(output)
                .contains("Sportart: Krafttraining")
                .contains("nicht überinterpretieren")
                .doesNotContain("## Laufen");
    }

    @Test
    void zonenOhneZeitWerdenAusgeblendetUndBenannt() {
        String output = builderWithoutProfile.build(activityOf(Sport.CYCLING, "virtual_ride").build());

        assertThat(output)
                .doesNotContain("Zeit Z1")
                .contains("keine HF-Zonenzeiten erfasst");
    }

    @Test
    void erfassteZonenWerdenOhneMikrosekundenAusgegeben() {
        String output = builderWithoutProfile.build(activityOf(Sport.RUNNING, "generic")
                .heartRateZoneThreeTime("00:26:22.123000")
                .build());

        assertThat(output)
                .contains("Zeit Z3: 00:26:22")
                .doesNotContain("keine HF-Zonenzeiten");
    }



}

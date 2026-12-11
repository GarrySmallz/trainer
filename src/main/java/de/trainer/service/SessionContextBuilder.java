package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.AthleteProfile;
import de.trainer.dto.LapSummary;
import de.trainer.dto.PowerData;
import de.trainer.dto.Sport;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

@Service
public class SessionContextBuilder {

    private static final String ZERO_DURATION = "00:00:00";
    private static final String VIRTUAL_RIDE = "virtual_ride";
    private static final double SECONDS_PER_100_M_AT_1_KMH = 360.0;

    private final Optional<AthleteProfile> athleteProfile;

    public SessionContextBuilder(Optional<AthleteProfile> athleteProfile) {
        this.athleteProfile = athleteProfile;
    }

    public String build(ActivitySummary a) {
        Sport sport = Objects.requireNonNullElse(a.sport(), Sport.OTHER);
        StringBuilder md = new StringBuilder();

        appendAthleteProfile(md, athleteProfile);
        md.append("# Session-Kontext (Garmin)\n\n");
        appendMeta(md, a, sport);
        appendSportDetails(md, a, sport);
        appendHeartRate(md, a);
        appendLoad(md, a);
        appendHints(md, a, sport);
        return md.toString();
    }

    public String build(ActivitySummary a, List<LapSummary> laps) {
        StringBuilder md = new StringBuilder(build(a));
        md.append("\n## Laps / Abschnitte\n");
        if (laps == null || laps.isEmpty()) {
            md.append("- Keine Lap-Daten vorhanden.\n");
            return md.toString();
        }
        md.append("- Distanz/Tempo pro Lap können in GarminDB fehlen (Issue #317).\n");
        laps.forEach(lap -> appendLap(md, lap));
        return md.toString();
    }

    static void appendAthleteProfile(StringBuilder md, Optional<AthleteProfile> athleteProfile) {
        athleteProfile.ifPresent(profile -> {
            md.append("# Session-Kontext (Athlete)\n\n");
            line(md, "Name", profile.name());
            line(md, "Sport", profile.sport());
            line(md, "Level", profile.level());
            line(md, "Aktuelles Ziel", profile.currentGoal());
            line(md, "Ziel Datum", profile.goalDate());
            line(md, "Coach Notes", profile.coachNotes());
            line(md, "Einschränkungen", profile.constraints());
            line(md, "Bevorzugte Sprache", profile.preferredLanguage());
        });
    }

    static void line(StringBuilder md, String label, Object value) {
        if (value == null) {
            return;
        }
        md.append("- ").append(label).append(": ").append(value).append("\n");
    }

    private void appendMeta(StringBuilder md, ActivitySummary a, Sport sport) {
        md.append("## Meta\n");
        line(md, "Activity-ID", a.activityId());
        line(md, "Name", a.name());
        line(md, "Sportart", displayName(sport));
        line(md, "Sub-Sport", a.subSport());
        line(md, "Start", a.startTime());
        line(md, "Dauer", withoutFraction(a.elapsedTime()));
        line(md, "Bewegungszeit", withoutFraction(a.movingTime()));
    }

    private void appendSportDetails(StringBuilder md, ActivitySummary a, Sport sport) {
        switch (sport) {
            case RUNNING -> appendRunningDetails(md, a);
            case CYCLING -> appendCyclingDetails(md, a);
            case SWIMMING -> appendSwimmingDetails(md, a);
            case STRENGTH, OTHER -> { }
        }
    }

    private void appendRunningDetails(StringBuilder md, ActivitySummary a) {
        md.append("\n## Laufen\n");
        line(md, "Distanz (km)", roundedToTwoDecimals(a.distance()));
        line(md, "Ø Pace (min/km)", withoutFraction(a.avgPace()));
        line(md, "Ø Moving Pace (min/km)", withoutFraction(a.avgMovingPace()));
        line(md, "Max Pace (min/km)", withoutFraction(a.maxPace()));
        line(md, "Schritte", a.steps());
        line(md, "Ø Schrittfrequenz (spm)", a.avgStepsPerMin());
        line(md, "Max Schrittfrequenz (spm)", a.maxStepsPerMin());
        line(md, "Höhenmeter Anstieg (m)", a.ascent());
        line(md, "VO2max", a.vo2Max());
        line(md, "Temperatur (°C)", a.avgTemperature());
    }

    private void appendCyclingDetails(StringBuilder md, ActivitySummary a) {
        md.append("\n## Radfahren\n");
        line(md, "Distanz (km)", roundedToTwoDecimals(a.distance()));
        line(md, "Ø Geschwindigkeit (km/h)", roundedToTwoDecimals(a.avgSpeed()));
        line(md, "Max Geschwindigkeit (km/h)", roundedToTwoDecimals(a.maxSpeed()));
        line(md, "Ø Trittfrequenz (rpm)", a.avgCadence());
        line(md, "Max Trittfrequenz (rpm)", a.maxCadence());
        line(md, isVirtualRide(a) ? "Höhenmeter Anstieg (m, virtuell)" : "Höhenmeter Anstieg (m)", a.ascent());
        line(md, "VO2max", a.vo2Max());
        if (a.power() != null) {
            appendPower(md, a.power());
        }
    }

    private void appendPower(StringBuilder md, PowerData power) {
        md.append("\n## Leistung (Watt)\n");
        line(md, "Ø Leistung (W)", power.avgPower());
        line(md, "Normalized Power (W)", power.normalizedPower());
        line(md, "Max Leistung (W)", power.maxPower());
        power.bestAveragePowers().forEach(best ->
                line(md, "Beste Ø-Leistung " + best.duration() + " (W)", best.watts()));
        List<String> zoneTimes = power.timeInPowerZones();
        if (zoneTimes != null) {
            IntStream.range(0, zoneTimes.size()).forEach(zoneIndex ->
                    line(md, "Zeit Leistungszone " + (zoneIndex + 1), zoneTimes.get(zoneIndex)));
        }
    }

    private void appendSwimmingDetails(StringBuilder md, ActivitySummary a) {
        md.append("\n## Schwimmen\n");
        line(md, "Distanz (km)", roundedToTwoDecimals(a.distance()));
        line(md, "Ø Pace (min/100 m)", swimPacePer100m(a.avgSpeed()));
        line(md, "Züge gesamt", roundedToWholeNumber(a.cycles()));
        line(md, "Ø Zugfrequenz (Züge/min)", a.avgCadence());
    }

    private void appendHeartRate(StringBuilder md, ActivitySummary a) {
        md.append("\n## Herzfrequenz\n");
        line(md, "Ø HF (bpm)", a.avgHr());
        line(md, "Max HF (bpm)", a.maxHr());
        if (!a.hasRecordedHeartRateZones()) {
            return;
        }
        line(md, "Zeit Z1", withoutFraction(a.heartRateZoneOneTime()));
        line(md, "Zeit Z2", withoutFraction(a.heartRateZoneTwoTime()));
        line(md, "Zeit Z3", withoutFraction(a.heartRateZoneThreeTime()));
        line(md, "Zeit Z4", withoutFraction(a.heartRateZoneFourTime()));
        line(md, "Zeit Z5", withoutFraction(a.heartRateZoneFiveTime()));
    }

    private void appendLoad(StringBuilder md, ActivitySummary a) {
        md.append("\n## Belastung\n");
        line(md, "Training Load", roundedToTwoDecimals(a.trainingLoad()));
        line(md, "Training Effect (aerob)", roundedToTwoDecimals(a.trainingEffect()));
        line(md, "Training Effect (anaerob)", roundedToTwoDecimals(a.anaerobicTrainingEffect()));
        line(md, "Kalorien", a.calories());
    }

    private void appendHints(StringBuilder md, ActivitySummary a, Sport sport) {
        md.append("\n## Hinweise\n");
        md.append("- Interpretiere nur die genannten Werte\n");
        md.append("- Antworte aus sportwissenschaftlicher Sicht\n");
        md.append("- Keine Trainingspläne vorschlagen\n");
        md.append("- Bei fehlenden Werten nicht spekulieren\n");
        if (!a.hasRecordedHeartRateZones()) {
            md.append("- Für diese Einheit wurden keine HF-Zonenzeiten erfasst\n");
        }
        switch (sport) {
            case CYCLING -> {
                if (a.power() == null) {
                    md.append("- Keine Leistungsdaten (Watt) vorhanden: keine Aussagen zu FTP oder Leistung\n");
                }
            }
            case SWIMMING -> md.append("- Pace pro 100 m ist aus der Ø-Geschwindigkeit berechnet\n");
            case STRENGTH -> md.append("- Krafttraining: nur Dauer und Herzfrequenz erfasst, keine Übungen, Sätze oder Gewichte. "
                    + "Nur Häufigkeit und Umfang bewerten, nicht überinterpretieren\n");
            case OTHER -> md.append("- Sportart ohne eigene Auswertung: nur Basisdaten vorhanden\n");
            case RUNNING -> { }
        }
    }

    private void appendLap(StringBuilder md, LapSummary lap) {
        md.append("- Lap ").append(lap.lapNumber()).append(":");
        appendIfPresent(md, "Distanz (km)", roundedToTwoDecimals(lap.distance()));
        appendIfPresent(md, "Ø Speed (km/h)", roundedToTwoDecimals(lap.avgSpeed()));
        appendIfPresent(md, "Dauer", withoutFraction(lap.elapsedTime()));
        appendIfPresent(md, "Ø HF", lap.avgHr());
        appendIfPresent(md, "Max HF", lap.maxHr());
        appendIfPresent(md, "Z1", withoutFraction(lap.heartRateZoneOneTime()));
        appendIfPresent(md, "Z2", withoutFraction(lap.heartRateZoneTwoTime()));
        appendIfPresent(md, "Z3", withoutFraction(lap.heartRateZoneThreeTime()));
        appendIfPresent(md, "Z4", withoutFraction(lap.heartRateZoneFourTime()));
        appendIfPresent(md, "Z5", withoutFraction(lap.heartRateZoneFiveTime()));
        md.append("\n");
    }

    private void appendIfPresent(StringBuilder md, String label, Object value) {
        if (value == null || isZeroOrBlank(value)) {
            return;
        }
        md.append(" ").append(label).append("=").append(value).append(";");
    }

    private static String displayName(Sport sport) {
        return switch (sport) {
            case RUNNING -> "Laufen";
            case CYCLING -> "Radfahren";
            case SWIMMING -> "Schwimmen";
            case STRENGTH -> "Krafttraining";
            case OTHER -> "Sonstiges";
        };
    }

    private static boolean isVirtualRide(ActivitySummary a) {
        return VIRTUAL_RIDE.equals(a.subSport());
    }

    private static boolean isZeroOrBlank(Object value) {
        return value instanceof String s && (s.isBlank() || ZERO_DURATION.equals(s));
    }

    private static String withoutFraction(String time) {
        if (time == null) {
            return null;
        }
        int fractionStart = time.indexOf('.');
        return fractionStart >= 0 ? time.substring(0, fractionStart) : time;
    }

    private static Double roundedToTwoDecimals(Double value) {
        return value != null ? Math.round(value * 100) / 100.0 : null;
    }

    private static Long roundedToWholeNumber(Double value) {
        return value != null ? Math.round(value) : null;
    }

    private static String swimPacePer100m(Double avgSpeedKmh) {
        if (avgSpeedKmh == null || avgSpeedKmh <= 0) {
            return null;
        }
        long secondsPer100m = Math.round(SECONDS_PER_100_M_AT_1_KMH / avgSpeedKmh);
        return "%d:%02d".formatted(secondsPer100m / 60, secondsPer100m % 60);
    }
}

package de.trainer.dto;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public enum Sport {

    RUNNING("running", "running", null),
    CYCLING("cycling", "cycling", null),
    SWIMMING("swimming", "swimming", null),
    STRENGTH("strength", "fitness_equipment", "strength_training"),
    OTHER("other", null, null);

    private final String paramValue;
    private final String garminSport;
    private final String garminSubSport;

    Sport(String paramValue, String garminSport, String garminSubSport) {
        this.paramValue = paramValue;
        this.garminSport = garminSport;
        this.garminSubSport = garminSubSport;
    }

    public String garminSport() {
        return garminSport;
    }

    public String garminSubSportOrNullForAll() {
        return garminSubSport;
    }

    public boolean isFilterable() {
        return this != OTHER;
    }

    public static Sport fromGarmin(String sport, String subSport) {
        return filterableSports()
                .filter(s -> s.matchesGarmin(sport, subSport))
                .findFirst()
                .orElse(OTHER);
    }

    public static Sport fromParamOrNullForAll(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return filterableSports()
                .filter(s -> s.paramValue.equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unbekannte Sportart '" + value + "'. Erlaubt: " + allowedParamValues()));
    }

    public static List<String> allowedParamValues() {
        return filterableSports()
                .map(s -> s.paramValue)
                .toList();
    }

    private boolean matchesGarmin(String sport, String subSport) {
        boolean sportMatches = garminSport.equals(sport);
        boolean subSportMatches = coversAllSubSports() || garminSubSport.equals(subSport);
        return sportMatches && subSportMatches;
    }

    private boolean coversAllSubSports() {
        return garminSubSport == null;
    }

    private static Stream<Sport> filterableSports() {
        return Arrays.stream(values()).filter(Sport::isFilterable);
    }
}

package de.trainer.dto;

import java.util.List;

public record PowerData(
        Integer avgPower,
        Integer normalizedPower,
        Integer maxPower,
        List<BestAveragePower> bestAveragePowers,
        List<String> timeInPowerZones
) {

    public PowerData {
        bestAveragePowers = List.copyOf(bestAveragePowers);
        timeInPowerZones = timeInPowerZones != null ? List.copyOf(timeInPowerZones) : null;
    }

    public record BestAveragePower(String duration, Integer watts) {}
}

package de.trainer.dto;

import java.util.List;

public record GarminConnectActivityDetails(
        PowerData powerOrNull,
        List<String> heartRateZoneTimesOrNull
) {

    public GarminConnectActivityDetails {
        heartRateZoneTimesOrNull = heartRateZoneTimesOrNull != null ? List.copyOf(heartRateZoneTimesOrNull) : null;
    }
}

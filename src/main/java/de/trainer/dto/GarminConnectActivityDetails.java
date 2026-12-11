package de.trainer.dto;

import java.util.List;

public record GarminConnectActivityDetails(
        PowerData powerOrNull,
        List<String> heartRateZoneTimesOrNull
) {}

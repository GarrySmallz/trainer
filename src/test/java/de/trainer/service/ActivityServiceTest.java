package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.GarminConnectActivityDetails;
import de.trainer.dto.PowerData;
import de.trainer.dto.Sport;
import de.trainer.repository.GarminActivityRepository;
import de.trainer.repository.GarminConnectJsonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class ActivityServiceTest {

    private static final String ACTIVITY_ID = "123";
    private static final String NO_ZONE_TIME = "00:00:00.000000";
    private static final PowerData POWER = new PowerData(156, 185, 243, List.of(), null);
    private static final List<String> CONNECT_ZONES =
            List.of("00:04:29", "00:40:40", "00:10:01", "00:18:02", "00:02:36");

    private GarminActivityRepository activityRepository;
    private GarminConnectJsonRepository connectJsonRepository;
    private ActivityService service;

    @BeforeEach
    void setUp() {
        activityRepository = Mockito.mock(GarminActivityRepository.class);
        connectJsonRepository = Mockito.mock(GarminConnectJsonRepository.class);
        service = new ActivityService(activityRepository, connectJsonRepository);
        when(connectJsonRepository.findDetails(ACTIVITY_ID))
                .thenReturn(Optional.of(new GarminConnectActivityDetails(POWER, CONNECT_ZONES)));
    }

    private ActivitySummary activity(Sport sport, String zoneOneTime) {
        return ActivitySummary.builder()
                .activityId(ACTIVITY_ID)
                .sport(sport)
                .heartRateZoneOneTime(zoneOneTime)
                .heartRateZoneTwoTime(NO_ZONE_TIME)
                .heartRateZoneThreeTime(NO_ZONE_TIME)
                .heartRateZoneFourTime(NO_ZONE_TIME)
                .heartRateZoneFiveTime(NO_ZONE_TIME)
                .build();
    }

    private ActivitySummary loadedWithDetails(ActivitySummary fromDatabase) {
        when(activityRepository.findById(ACTIVITY_ID)).thenReturn(Optional.of(fromDatabase));
        return service.findByIdWithDetails(ACTIVITY_ID).orElseThrow();
    }

    @Test
    void wattWerdenBeimRadUebernommen() {
        ActivitySummary result = loadedWithDetails(activity(Sport.CYCLING, NO_ZONE_TIME));

        assertThat(result.power()).isEqualTo(POWER);
    }

    @Test
    void wattWerdenBeimLaufenNichtUebernommen() {
        ActivitySummary result = loadedWithDetails(activity(Sport.RUNNING, NO_ZONE_TIME));

        assertThat(result.power()).isNull();
    }

    @Test
    void jsonZonenFuellenLeereDatenbankZonen() {
        ActivitySummary result = loadedWithDetails(activity(Sport.CYCLING, NO_ZONE_TIME));

        assertThat(result.heartRateZoneOneTime()).isEqualTo("00:04:29");
        assertThat(result.heartRateZoneFiveTime()).isEqualTo("00:02:36");
    }

    @Test
    void datenbankZonenHabenVorrang() {
        ActivitySummary result = loadedWithDetails(activity(Sport.RUNNING, "00:10:00.000000"));

        assertThat(result.heartRateZoneOneTime()).isEqualTo("00:10:00.000000");
        assertThat(result.heartRateZoneTwoTime()).isEqualTo(NO_ZONE_TIME);
    }

    @Test
    void ohneJsonBleibtDieAktivitaetUnveraendert() {
        ActivitySummary fromDatabase = activity(Sport.CYCLING, NO_ZONE_TIME);
        when(connectJsonRepository.findDetails(ACTIVITY_ID)).thenReturn(Optional.empty());

        assertThat(loadedWithDetails(fromDatabase)).isSameAs(fromDatabase);
    }

    @Test
    void unbekannteIdLiefertLeeresErgebnis() {
        when(activityRepository.findById("999")).thenReturn(Optional.empty());

        assertThat(service.findByIdWithDetails("999")).isEmpty();
    }
}

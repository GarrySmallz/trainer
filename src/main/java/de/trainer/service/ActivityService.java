package de.trainer.service;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.GarminConnectActivityDetails;
import de.trainer.dto.LapSummary;
import de.trainer.dto.Sport;
import de.trainer.repository.GarminActivityRepository;
import de.trainer.repository.GarminConnectJsonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ActivityService {

    private final GarminActivityRepository activityRepository;
    private final GarminConnectJsonRepository connectJsonRepository;

    public List<ActivitySummary> findRecent(int limit, Sport sportOrNullForAll) {
        return activityRepository.findRecent(limit, sportOrNullForAll);
    }

    public ActivitySummary findLatestWithDetails(Sport sportOrNullForAll) {
        return withConnectDetails(activityRepository.findLatest(sportOrNullForAll));
    }

    public ActivitySummary findByIdWithDetails(String activityId) {
        return withConnectDetails(activityRepository.findById(activityId));
    }

    public List<LapSummary> findLaps(String activityId) {
        return activityRepository.findLaps(activityId);
    }

    private ActivitySummary withConnectDetails(ActivitySummary activity) {
        return connectJsonRepository.findDetails(activity.activityId())
                .map(details -> mergedWith(activity, details))
                .orElse(activity);
    }

    private static ActivitySummary mergedWith(ActivitySummary activity, GarminConnectActivityDetails details) {
        ActivitySummary.ActivitySummaryBuilder merged = activity.toBuilder();
        if (activity.sport() == Sport.CYCLING) {
            merged.power(details.powerOrNull());
        }
        List<String> connectZones = details.heartRateZoneTimesOrNull();
        if (!activity.hasRecordedHeartRateZones() && connectZones != null) {
            merged.heartRateZoneOneTime(connectZones.get(0))
                    .heartRateZoneTwoTime(connectZones.get(1))
                    .heartRateZoneThreeTime(connectZones.get(2))
                    .heartRateZoneFourTime(connectZones.get(3))
                    .heartRateZoneFiveTime(connectZones.get(4));
        }
        return merged.build();
    }
}

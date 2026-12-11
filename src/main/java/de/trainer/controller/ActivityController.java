package de.trainer.controller;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.Sport;
import de.trainer.service.ActivityService;
import de.trainer.service.SessionContextBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/activities")
public class ActivityController {

    private final ActivityService activityService;

    private final SessionContextBuilder contextBuilder;

    public ActivityController(ActivityService activityService, SessionContextBuilder contextBuilder) {
        this.activityService = activityService;
        this.contextBuilder = contextBuilder;
    }

    @GetMapping
    public List<ActivitySummary> list(@RequestParam(defaultValue = "10") int limit) {
        return activityService.findRecent(limit, Sport.RUNNING);
    }

    @GetMapping("/latest")
    public ActivitySummary latest() {
        return activityService.findLatestWithDetails(Sport.RUNNING);
    }

    @GetMapping("/latest/context")
    public String latestContext() {
        return contextBuilder.build(activityService.findLatestWithDetails(Sport.RUNNING));
    }

    @GetMapping("/latest/laps/context")
    public String latestLapsContext() {
        ActivitySummary latestActivity = activityService.findLatestWithDetails(Sport.RUNNING);
        return contextBuilder.build(latestActivity, activityService.findLaps(latestActivity.activityId()));
    }
}

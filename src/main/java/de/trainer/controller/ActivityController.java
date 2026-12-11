package de.trainer.controller;

import de.trainer.dto.ActivitySummary;
import de.trainer.dto.Sport;
import de.trainer.dto.UnknownSportException;
import de.trainer.service.ActivityService;
import de.trainer.service.SessionContextBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
    public List<ActivitySummary> list(@RequestParam(defaultValue = "10") int limit,
                                      @RequestParam(required = false) String sport) {
        return activityService.findRecent(limit, Sport.fromParamOrNullForAll(sport));
    }

    @GetMapping("/latest")
    public ActivitySummary latest(@RequestParam(required = false) String sport) {
        return latestOrNotFound(sport);
    }

    @GetMapping("/latest/context")
    public String latestContext(@RequestParam(required = false) String sport) {
        return contextBuilder.build(latestOrNotFound(sport));
    }

    @GetMapping("/latest/laps/context")
    public String latestLapsContext(@RequestParam(required = false) String sport) {
        ActivitySummary latestActivity = latestOrNotFound(sport);
        return contextBuilder.build(latestActivity, activityService.findLaps(latestActivity.activityId()));
    }

    @ExceptionHandler(UnknownSportException.class)
    public ResponseEntity<String> handleUnknownSport(UnknownSportException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }

    private ActivitySummary latestOrNotFound(String sport) {
        return activityService.findLatestWithDetails(Sport.fromParamOrNullForAll(sport))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Keine Aktivität gefunden"));
    }
}

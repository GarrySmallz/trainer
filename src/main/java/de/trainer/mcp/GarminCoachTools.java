package de.trainer.mcp;

import de.trainer.dto.ActivityOverview;
import de.trainer.dto.Sport;
import de.trainer.dto.WeeklyStats;
import de.trainer.repository.GarminHealthRepository;
import de.trainer.service.ActivityService;
import de.trainer.service.GarminSyncService;
import de.trainer.service.HealthContextBuilder;
import de.trainer.service.SessionContextBuilder;
import de.trainer.service.WeeklySummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

import static de.trainer.service.SyncStatus.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class GarminCoachTools {

    private static final String SPORT_PARAM_DESCRIPTION =
            "Optionaler Sportart-Filter: running, cycling, swimming oder strength. Weglassen für alle Sportarten";

    private final ActivityService activityService;

    private final SessionContextBuilder contextBuilder;

    private final GarminHealthRepository healthRepository;
    private final HealthContextBuilder healthContextBuilder;

    private final GarminSyncService garminSyncService;
    private final WeeklySummaryService weeklySummaryService;

    @McpTool(name = "get_latest_activity_context",
                description = "Liefert den vollständigen sportwissenschaftlichen Kontext " +
                        "(Athlet + letzte Aktivität) der neuesten Garmin-Session. Ohne sport: neueste Einheit " +
                        "aller Sportarten, mit sport: neueste Einheit dieser Sportart")
    public String getLatestActivityContext(
            @McpToolParam(description = SPORT_PARAM_DESCRIPTION, required = false) String sport) {
        Sport sportOrNullForAll = Sport.fromParamOrNullForAll(sport);
        return activityService.findLatestWithDetails(sportOrNullForAll)
                .map(contextBuilder::build)
                .orElseGet(() -> noActivityFoundMessage(sportOrNullForAll));
    }

    @McpTool(name = "list_recent_activities", description = "Listet die letzten N Aktivitäten mit Kurzübersicht " +
            "(Datum, Name, Sportart, Dauer, Distanz, Pace, Training Load, Training Effect). " +
            "Ohne sport: alle Sportarten gemischt")
    public List<ActivityOverview> listRecentActivities(
            @McpToolParam(description = "Anzahl der zurückzugebenden Aktivitäten", required = false) Integer limit,
            @McpToolParam(description = SPORT_PARAM_DESCRIPTION, required = false) String sport) {
        int actualLimit = limit != null ? limit : 10;
        return activityService
                .findRecent(actualLimit, Sport.fromParamOrNullForAll(sport))
                .stream()
                .map(ActivityOverview::from)
                .toList();
    }

    @McpTool(name = "sync_garmin_data",
            description = "Startet den Garmin-Sync im Hintergrund und kehrt sofort zurück")
    public String syncGarminData() {
        if (garminSyncService.getStatus().equals(RUNNING)) {
            return "Sync läuft bereits";
        }
        garminSyncService.syncAsync();
        return "Sync gestartet: Nutze get_sync_status, um den Fortschritt zu überprüfen.";
    }

    @McpTool(name = "get_sync_status", description = "Prüft den Status des zuletzt gestarteten Garmin-Syncs")
    public String getSyncStatus() {
        return switch (garminSyncService.getStatus()) {
            case IDLE -> "Noch kein Sync gestartet.";
            case RUNNING -> "Sync läuft noch.";
            case SUCCESS -> "Sync erfolgreich abgeschlossen." + garminSyncService.getLastResult();
            case FAILURE -> "Sync fehlgeschlagen: " + garminSyncService.getLastResult();
            default -> throw new IllegalStateException("Unexpected value: " + garminSyncService.getStatus());
        };
    }

    @McpTool(name = "get_activity_context",
            description = "Liefert den vollständigen sportwissenschaftlichen Kontext (Athlet + Aktivität) für eine bestimmte Aktivität")
    public String getActivityContext(
            @McpToolParam(description = "Die Garmin activity_id der gewünschten Aktivität", required = true) String activityId) {
        return activityService.findByIdWithDetails(activityId)
                .map(contextBuilder::build)
                .orElse("Keine Aktivität mit dieser activity_id gefunden.");
    }

    @McpTool(name = "get_weekly_summary",
    description = "Liefert eine Zusammenfassung der letzten 8 Kalenderwochen (Mo–So, inkl. aktueller, noch laufender Woche " +
            "und Wochen ohne Training): pro Woche Anzahl, Gesamtdauer und Training Load, aufgeschlüsselt nach Sportart " +
            "mit Distanz, getrennter Indoor-Distanz (Zwift/Indoor-Rad/Laufband, nicht mit draußen vergleichbar) " +
            "und Ø VO2max nur beim Laufen")
    public List<WeeklyStats> getWeeklySummary() {
        return weeklySummaryService.weeklySummary();

    }

    @McpTool(name = "get_health_context", description = "Liefert Erholungs- und Gesundheitsdaten (Ruhepuls, Schlaf, Stress, Body Battery) " +
            "der letzten N Tage als Kontext. Nutzen bei Fragen zu Erholung, Schlafqualität, " +
            "Stress-Level oder Übertraining – nicht für einzelne Trainingsaktivitäten.")
    public String getHealthContext(
            @McpToolParam(description = "Anzahl der Tage, für die Health-Daten zurückgegeben werden sollen", required = false) Integer limit) {
        int actualLimit = limit != null ? limit : 14;
        return healthContextBuilder.build(healthRepository.findRecent(actualLimit));
    }

    private static String noActivityFoundMessage(Sport sportOrNullForAll) {
        return sportOrNullForAll == null
                ? "Noch keine Aktivitäten vorhanden."
                : "Keine Aktivität für die Sportart " + sportOrNullForAll.name().toLowerCase() + " gefunden.";
    }


}

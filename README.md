# Garmin Co-Trainer

Spring-Boot-Server, der Garmin-Trainingsdaten als MCP-Tools bereitstellt,
damit Claude direkt als sportwissenschaftlicher Co-Trainer genutzt werden kann. Der Chat läuft auch mobil aus der App.

**Problem:** Trainingsdaten interpretieren (HF-Zonen, Training Effect, Watt, VO2max-Trend) ist mühsam, wenn man sie nur als Rohzahlen in Garmin Connect sieht.
Ein eigener Trainer erstellt Pläne, aber Session für Session analysieren und Feedback geben ist zeitaufwendig.
Claude kann das übernehmen, wenn er die Daten direkt abrufen kann.

**Lösung:** Garmin-Daten liegen lokal in SQLite (via [GarminDB](https://github.com/tcgoetz/GarminDB)), der Server macht sie über MCP für Claude nutzbar.
Claude ruft sich die Daten selbst, wenn's im Chat gebraucht wird – über alle Sportarten hinweg, nicht nur fürs Laufen.

## Architektur

```mermaid
flowchart TB
    User[Ich] --> ClaudeApp[Claude App / Chat]

    subgraph internet [Internet]
        Funnel[Tailscale Funnel<br/>öffentliche HTTPS-URL]
    end

    subgraph lokal [Laptop]
        KC[Keycloak<br/>OAuth 2.1 Authorization Server]
        RS[Spring Security<br/>OAuth2 Resource Server, JWT]
        Tools[GarminCoachTools<br/>7 MCP-Tools]
        Services[ActivityService<br/>WeeklySummaryService<br/>SessionContextBuilder]
        ActRepo[GarminActivityRepository]
        JsonRepo[GarminConnectJsonRepository]
        HealthRepo[GarminHealthRepository]
        Sync[GarminSyncService]
        DB[(SQLite-DBs)]
        Json[(Garmin-Connect-JSON<br/>pro Aktivität)]
        CLI[garmindb_cli.py]
    end

    GC[Garmin Connect]

    ClaudeApp -->|Login /authorize, /token| Funnel
    ClaudeApp -->|MCP-Aufruf /mcp + Bearer-Token| Funnel
    Funnel -->|/realms, /authorize, /token| KC
    Funnel -->|/mcp| RS
    RS -->|JWT gültig| Tools
    RS -.->|JWT fehlt/ungültig: 401| ClaudeApp

    Tools --> Services
    Tools -->|Sync anstoßen| Sync
    Services --> ActRepo
    Services --> JsonRepo
    Tools --> HealthRepo
    ActRepo --> DB
    HealthRepo --> DB
    JsonRepo --> Json

    Sync -->|ProcessBuilder, async| CLI
    CLI -->|Download| GC
    CLI -->|Import| DB
    CLI -->|Download| Json
```

**Datenquellen:**
- `garmin_activities.db` – alle Aktivitäten (Tabelle `activities`), Lauf-Kennzahlen aus `steps_activities`, Rad-VO2max aus `cycle_activities`
- `garmin.db` – Ruhepuls, Schlaf, Stress, Body Battery
- `FitFiles/Activities/activity_<id>.json` – Garmin-Connect-Rohdaten pro Aktivität. GarminDB übernimmt **Watt und Leistungszonen nicht** in die DB, deshalb liest der Server sie direkt aus diesen Dateien (z. B. für Zwift-Fahrten)

## Tech-Stack

- Java 21, Spring Boot 4.1
- Spring AI 2.0 (MCP Server, STREAMABLE HTTP)
- Spring Security als OAuth2 Resource Server, Keycloak als Authorization Server
- SQLite (`org.xerial:sqlite-jdbc`), Datenquelle: [GarminDB](https://github.com/tcgoetz/GarminDB)
- Tailscale Funnel für den öffentlichen HTTPS-Zugriff
- CI: Tests, SpotBugs, Container-Scan, DAST

## MCP-Tools

| Tool | Beschreibung |
|---|---|
| `get_latest_activity_context` | Voller Kontext (Athlet + Aktivität) der neuesten Einheit. Optional `sport` |
| `list_recent_activities` | Kurzübersicht der letzten N Einheiten (Sportart, Dauer, Distanz, Pace, Training Load/Effect). Optional `sport` |
| `get_activity_context` | Voller Kontext für eine bestimmte Aktivität (`activity_id`) |
| `get_weekly_summary` | Letzte 8 Kalenderwochen (Mo–So), pro Woche Anzahl, Dauer, Training Load, aufgeschlüsselt nach Sportart |
| `get_health_context` | Ruhepuls, Schlaf, Stress, Body Battery der letzten N Tage |
| `sync_garmin_data` | Startet Garmin-Sync im Hintergrund, kehrt sofort zurück |
| `get_sync_status` | Status des zuletzt gestarteten Syncs |

`sport` akzeptiert `running`, `cycling`, `swimming` oder `strength`. Ohne Parameter werden alle Sportarten geliefert, unbekannte Werte werden mit der Liste der erlaubten Werte abgelehnt.

## Was pro Sportart ausgewertet wird

| Sportart | Kontext |
|---|---|
| Laufen | Distanz, Pace, Schrittfrequenz, Höhenmeter, VO2max, HF-Zonen |
| Radfahren | Distanz, Geschwindigkeit, Trittfrequenz, Höhenmeter (bei Zwift als virtuell markiert), **Watt, Normalized Power, Power-Kurve, Leistungszonen** |
| Schwimmen | Distanz, Pace pro 100 m, Züge, Zugfrequenz |
| Krafttraining | Nur Dauer und Herzfrequenz – Claude wird angewiesen, nicht zu überinterpretieren |
| Sonstiges (Yoga, Cardio …) | Basisdaten (Dauer, HF, Training Load) |

In der Wochensicht wird Indoor-Distanz (Zwift, Indoor-Rad, Laufband) getrennt ausgewiesen, da sie nicht mit draußen vergleichbar ist.

## Setup

Lokale Config (`src/main/resources/application-local.properties`, gitignored):
```properties
garmin.activities.datasource.url=jdbc:sqlite:PFAD/ZU/HealthData/DBs/garmin_activities.db
garmin.activities.json.dir=PFAD/ZU/HealthData/FitFiles/Activities
garmin.health.datasource.url=jdbc:sqlite:PFAD/ZU/HealthData/DBs/garmin.db
garmin.monitoring.datasource.url=jdbc:sqlite:PFAD/ZU/HealthData/DBs/garmin_monitoring.db
garmin.sync.script.path=PFAD/ZU/garmindb_cli.py
garmin.sync.python.path=PFAD/ZU/python.exe
spring.security.oauth2.resourceserver.jwt.issuer-uri=https://DEINE-FUNNEL-URL/realms/co-trainer
server.forward-headers-strategy=framework
spring.ai.mcp.server.instructions=...
```

Athlet-Profil (`src/main/resources/athlete-profile.json`, gitignored) – optional, macht den Kontext persönlicher (Ziel, Constraints, Coach-Notizen). Fehlt die Datei, läuft die App trotzdem.

```bash
./mvnw clean package
java -jar target/trainer-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

**Tailscale Funnel + Keycloak:** Claude erwartet `/authorize` und `/token` unter derselben Origin wie den MCP-Server. Deshalb werden `/realms`, `/authorize` und `/token` per Funnel-Pfad-Routing auf Keycloak gelegt, alles andere auf Spring Boot. Keycloak braucht dafür `KC_HOSTNAME=<öffentliche URL>` und `KC_PROXY_HEADERS=xforwarded`. Die Connector-URL in Claude endet auf `/mcp`.

## Bekannte Einschränkungen

- **Sync mit `--latest` lädt nur die neuesten 25 Aktivitäten** (`download_latest_activities` in `GarminConnectConfig.json`). Nach einer längeren Sync-Pause entstehen Lücken – dann einmal ohne `--latest` synchronisieren:
  `garmindb_cli.py --activities --download --import --analyze`
- **Garmin-Login kann an MFA scheitern** (`Failed to retrieve social profile`) – dann den Sync im Terminal starten und den Code direkt eingeben.
- **Krafttraining:** Garmin liefert hier nur Dauer und HF, keine Übungen, Sätze oder Gewichte.
- **Temperatur:** GarminDB speichert für fehlende Werte den Platzhalter `127`; dieser wird herausgefiltert.

## Aktueller Stand

Alle 7 Tools laufen, der Custom Connector mit Keycloak-OAuth funktioniert end-to-end in der Claude-App (inkl. mobil). Der Server läuft aktuell lokal auf dem Laptop, erreichbar über Tailscale Funnel.

## Nicht im Scope

- Kein Trainingsplan-Ersteller – das bleibt Aufgabe des menschlichen Trainers
- Keine mobile App, kein eigenes Frontend

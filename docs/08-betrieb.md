# 08 – Betrieb

## 1. Lokal mit Docker Compose

Voraussetzungen: Docker Desktop (≥ 8 GB RAM zugewiesen), Java 25 nur für lokale Builds außerhalb von Docker.

```bash
docker compose up -d --build     # alles bauen und starten (erster Start dauert einige Minuten)
docker compose ps                # Status, alle Services sollten "healthy" sein
docker compose down -v           # stoppen und Daten löschen
```

| Oberfläche | URL | Zugang |
| --- | --- | --- |
| Frontend | http://localhost:3000 | Demo-Benutzer, siehe README |
| API-Gateway | http://localhost:8080 | – |
| Kafka UI | http://localhost:8085 | – |
| Mailpit | http://localhost:8025 | – |
| Grafana | http://localhost:3001 | anonym (Demo) |
| Swagger UI | http://localhost:8081-8083/swagger-ui.html | Token aus Login |
| PostgreSQL (z. B. DataGrip) | `localhost:5433`, Datenbanken `auth_db`, `catalog_db`, `claim_db`, `notification_db` | Benutzer je Service (`claim` / `claim-demo` usw.) oder `postgres` / `postgres-demo`; Port über `POSTGRES_HOST_PORT` änderbar |

## 2. Kubernetes (kind)

```bash
./scripts/kind-up.sh       # Cluster anlegen, Images bauen und laden, alles deployen
kubectl -n praxis get pods
./scripts/kind-down.sh     # Cluster löschen
```

Details stehen nach Phase 6 in `k8s/README.md`.

## 3. Konfiguration

| Wo | Was |
| --- | --- |
| `application.yml` je Service | Defaults für lokale Entwicklung, gebunden an `@ConfigurationProperties`-Klassen |
| Umgebungsvariablen | Alles, was sich je Umgebung ändert: DB-URL, Passwörter, Kafka-Adresse, Service-URLs |
| `.env` (nicht im Repo) | Optional: eigene Passwörter für Compose; `docker-compose.yml` enthält nur als Demo markierte Defaults |
| K8s `ConfigMap` / `Secret` | Gleiche Variablen im Cluster |

Secrets stehen nie im Repository. Die Demo-Passwörter sind ausschließlich für lokale Umgebungen gedacht.

## 4. Beobachtbarkeit

Alle Services senden per OpenTelemetry Java Agent an `otel-lgtm`.

Grafana: http://localhost:3001 (Datenquellen Tempo, Loki und Prometheus sind vorkonfiguriert).

| Frage | Wo in Grafana |
| --- | --- |
| Was ist mit Request X passiert? | Explore → Tempo → Search, Service `api-gateway`, Span `POST claim-service`. Eine Entscheidung zeigt in einem Trace: Gateway → claim-service (HTTP, SQL, Outbox) → `claim.decided publish` → notification-service (`claim.decided process`, SQL). |
| Trace-ID aus einem Log | Jede Logzeile enthält `[service,traceId,spanId]`, z. B. `docker compose logs notification-service`. Die ID in Tempo suchen. |
| Logs zu einem Trace | Im Trace „Logs for this span“ oder Explore → Loki: `{service_name="claim-service"} |= "<trace_id>"` |
| Fehlerrate, Latenz | Explore → Prometheus: `http_server_request_duration_seconds_count` |
| Outbox-Rückstau | Log-Meldungen des Relays; SQL: `select count(*) from outbox_event where published_at is null` |

Hinweise: Der Agent steckt in jedem Image, ist aber nur aktiv, wenn `OTEL_SDK_DISABLED=false` und ein OTLP-Endpunkt gesetzt sind (Compose und Kubernetes tun das). Der Outbox-Relay erzeugt alle 500 ms einen kurzen Trace (`OutboxRelay.publishPending`); bei der Suche nach Anfragen nach Service `api-gateway` filtern.

## 5. Deployment und Rollback

- CI baut bei jedem Push nach `main` Images mit dem Tag `<commit-sha>` und pusht sie nach GHCR.
- Deployment = Image-Tag im Kustomize-Overlay ändern und `kubectl apply -k`.
- Rolling Update (`maxUnavailable: 0`, `maxSurge: 1`): neue Pods bekommen erst Traffic, wenn die Readiness-Probe grün ist.
- Graceful Shutdown: `server.shutdown=graceful`, 20 s Wartezeit; laufende Requests werden fertig bearbeitet.
- Rollback: `kubectl -n praxis rollout undo deployment/claim-service` oder vorherigen SHA erneut deployen. Flyway-Migrationen sind nur vorwärts; deshalb jede Migration abwärtskompatibel schreiben (erst Spalte hinzufügen, später alte entfernen).

## 6. Runbook: Dead-Letter-Topic `claim.decided.DLT`

**Symptom:** Praxis meldet fehlende E-Mail, oder Log-Meldung `Message moved to DLT` im notification-service.

1. Ursache ansehen:
   ```sql
   -- notification_db
   select failed_at, message_key, attempts, error from dead_letter_event order by failed_at desc;
   ```
   oder Kafka UI → Topic `claim.decided.DLT` → Header `kafka_dlt-exception-message`.
2. Einordnen:
   - **Mailserver war down** (`MailSendException`): Ursache beheben, dann erneut zustellen (Schritt 3).
   - **Giftnachricht** (JSON nicht lesbar): Producer-Fehler. Nachricht nicht erneut senden, Fehler im claim-service beheben.
3. Erneut zustellen: Payload aus `dead_letter_event.payload` unverändert auf `claim.decided` produzieren (Kafka UI → „Produce Message“, Key = `message_key`). Da der Consumer über `processed_event` idempotent ist, ist doppeltes Zustellen ungefährlich.
4. Zeile in `dead_letter_event` nach erfolgreicher Zustellung löschen.

# praxis-abrechnung

Demo-System für eine **vereinfachte ambulante Abrechnung**: Praxen erfassen Leistungen pro Quartal und reichen sie ein, das System prüft sie auf Plausibilität, Prüfer geben frei oder lehnen ab, die Praxis bekommt eine E-Mail. Die Fachlichkeit ist bewusst vereinfacht (kein EBM/GOÄ); im Mittelpunkt stehen Architektur- und Engineering-Entscheidungen.

Java 25 · Spring Boot 4.2 · Spring Cloud 2026.0 · Kafka 4.4 (KRaft) · PostgreSQL 18 · Redis · React 19 · OpenTelemetry · Kubernetes (kind)

## Architektur

```mermaid
flowchart LR
    ui["Frontend<br/>React"] --> gw["api-gateway<br/>JWT, Rate Limit, CORS"]
    gw --> auth["auth-service<br/>JWT RS256, Refresh-Rotation"]
    gw --> cat["catalog-service<br/>CRUD + Redis-Cache"]
    gw --> claim["claim-service<br/>hexagonal, DDD"]
    cat -- "Outbox → catalog.item-changed (compacted)" --> k[(Kafka)]
    k -- "Replikat (ACL)" --> claim
    claim -. "Fallback: Feign + Circuit Breaker" .-> cat
    claim -- "Outbox → claim.decided" --> k
    k --> notif["notification-service<br/>idempotent, DLT"]
    notif --> mail["Mailpit"]
```

Eine PostgreSQL-Instanz mit **einer Datenbank pro Service**. Alle Services senden Logs, Metriken und Traces per OpenTelemetry an Grafana LGTM. Details: [docs/03-architektur.md](docs/03-architektur.md).

## Schnellstart

Voraussetzung: Docker (mit mindestens 6 GB Speicher). Java und Node braucht man nur für Builds außerhalb von Docker.

```bash
git clone <repo-url> praxis-abrechnung && cd praxis-abrechnung
docker compose up -d --build
# nach 2-4 Minuten: http://localhost:3000
```

| Oberfläche | URL |
| --- | --- |
| Frontend | http://localhost:3000 |
| API-Gateway | http://localhost:8080 |
| Kafka UI | http://localhost:8085 |
| Mailpit | http://localhost:8025 |
| Grafana (Traces, Logs, Metriken) | http://localhost:3001 |
| Swagger UI | http://localhost:8081/swagger-ui.html (auth), :8082 (catalog), :8083 (claim) |

### Demo-Benutzer (nur lokal)

| Benutzer | Passwort | Rolle |
| --- | --- | --- |
| `praxis1` | `praxis1-demo` | Praxis |
| `pruefer1` | `pruefer1-demo` | Prüfer |
| `admin` | `admin-demo` | Administration |

Alle Passwörter in `docker-compose.yml` und in den Migrationen sind Demo-Werte für lokale Umgebungen.

## Bauen und testen

```bash
./mvnw verify                          # alle Java-Services, Testcontainers braucht Docker
./mvnw -pl claim-service verify        # ein Service
cd frontend && npm ci && npm test      # Frontend
./scripts/kind-up.sh                   # alles in einem lokalen kind-Cluster (siehe k8s/README.md)
```

## Dokumentation

| Dokument | Inhalt |
| --- | --- |
| [01 Anforderungsanalyse](docs/01-anforderungsanalyse.md) | Stakeholder, User Stories, FR/NFR |
| [02 Fachliches Modell](docs/02-fachliches-modell.md) | Glossar, Bounded Contexts, Aggregat, Zustandsautomat |
| [03 Architektur](docs/03-architektur.md) | C4, Kommunikation, Sequenzen, Fehlerszenarien |
| [04 API](docs/04-api.md) | Endpunkte, Fehlermodell, Versionierung |
| [05 Datenmodell](docs/05-datenmodell.md) | ER-Diagramme, Indizes |
| [06 ADRs](docs/06-adr/README.md) | Architekturentscheidungen |
| [07 Teststrategie](docs/07-teststrategie.md) | Testpyramide |
| [08 Betrieb](docs/08-betrieb.md) | Start, Konfiguration, Observability, Runbook |
| [09 Bewusst weggelassen](docs/09-bewusst-weggelassen.md) | Was ein echtes System zusätzlich bräuchte |
| [10 Konzept-Landkarte](docs/10-konzept-landkarte.md) | Jedes Konzept mit Dateipfad und Erklärung |
| [11 Demo-Skript](docs/11-demo-skript.md) | 15-Minuten-Demo inkl. Fehlerszenarien |
| [Architekturregeln](docs/architecture-constraints.md), [CLAUDE.md](CLAUDE.md) | Regeln für Entwickler und KI-Agenten |
| [Fortschritt](docs/progress.md) | Stand pro Phase |

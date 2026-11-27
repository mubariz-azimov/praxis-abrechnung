# Fortschritt

| Phase | Inhalt | Status |
| --- | --- | --- |
| 0 | Dokumentation: Anforderungen, Modell, Architektur, API, Daten, ADRs, Tests, Betrieb | erledigt |
| 1 | claim-service (Domäne, hexagonal), catalog-service, PostgreSQL, Redis, Compose | erledigt |
| 2 | Kafka, Outbox, Replikat, Feign-Fallback, notification-service | erledigt |
| 3 | auth-service, api-gateway, Security | erledigt |
| 4 | Frontend | erledigt |
| 5 | Observability, CI/CD | erledigt |
| 6 | Kubernetes, Konzept-Landkarte, Demo-Skript, README | erledigt |

## Phase 0 – Dokumentation

**Erledigt:** `docs/01` bis `docs/09`, zehn ADRs, `architecture-constraints.md`, `CLAUDE.md`.

**Geprüft:** Versionen auf Maven Central am 26.11.2026 (ADR-0008). Diagramme als Mermaid.

**Offen:** `docs/10-konzept-landkarte.md`, `docs/11-demo-skript.md`, `README.md` folgen in Phase 6. `08-betrieb.md` wird mit Phase 5/6 präzisiert.

## Phase 1 – Kerndomäne

**Erledigt**
- Root-POM (Spring Boot 4.2.0, Java 25), Maven Wrapper 3.9.16.
- claim-service hexagonal: Aggregat `Claim` mit Zustandsautomat, Statushistorie, `Money`/`Quarter`/`ServiceCode`/`PatientPseudonym`, vier Plausibilitätsregeln, Ports und Adapter, getrenntes JPA-Modell mit Mapper, Optimistic Locking, idempotentes Einreichen (`Idempotency-Key`), N+1-sichere Seitenabfrage (IDs, dann Items, dann Historie), Regelprüfung auf virtuellen Threads, Outbox-Schreiber (Relay folgt in Phase 2).
- catalog-service: CRUD (`PUT` = Upsert), Redis-Cache-aside (`@Cacheable`/`@CacheEvict`, TTL, transaktionsbewusst, JSON), Flyway mit Demo-Katalog.
- ProblemDetail-Fehlerbehandlung, OpenAPI (springdoc), Actuator-Probes, Graceful Shutdown.
- Dockerfiles (Multi-Stage, Non-Root), `docker-compose.yml` mit PostgreSQL (eine DB pro Service) und Redis.

**Geprüft**
- `./mvnw verify`: 78 Tests grün, darunter ArchUnit, Concurrency-Test (10 Threads, genau ein Erfolg), N+1-Test (4 Statements für 10 Abrechnungen mit je 3 Positionen), Testcontainers für PostgreSQL und Redis.
- `docker compose up -d --build`: Abrechnung anlegen, Positionen hinzufügen, Einreichen mit Regelverstoß → 422 mit `violations`.

**Offen / temporär**
- claim-service liest den Katalog noch synchron per `RestClient` (`CatalogRestAdapter`); ersetzt in Phase 2 durch Replikat + Feign.
- Aufrufer-Identität kommt noch aus Demo-Headern (`X-User-Id`, `X-User-Role`); ersetzt in Phase 3 durch JWT.

## Phase 2 – Asynchrone Kommunikation

**Erledigt**
- Kafka 4.4 (KRaft, ein Broker), Kafka UI, Mailpit in `docker-compose.yml`. Topics deklarieren die besitzenden Services als `NewTopic`-Beans; `catalog.item-changed` ist log-kompaktiert.
- Outbox-Relay in catalog- und claim-service (`FOR UPDATE SKIP LOCKED`, at-least-once, `traceparent` wird gespeichert und beim Senden fortgesetzt). Seed-Katalog wird per Migration einmal in die Outbox geschrieben.
- claim-service: Kafka-Listener als Anti-Corruption Layer, Replikat `catalog_item_replica` mit Versionsprüfung, Lookup „Replikat zuerst, dann Feign“, Feign mit Resilience4j (Retry 3× exponentiell, Circuit Breaker, Timeouts, Fallback → 503 + `Retry-After`), Regelprüfung auf injiziertem Virtual-Thread-Executor. Temporärer `CatalogRestAdapter` entfernt.
- notification-service: idempotenter Consumer (`processed_event`, `Persistable.isNew()=true`), Mail an Mailpit, `DefaultErrorHandler` mit exponentiellem Backoff (3 Retries), danach `claim.decided.DLT`; Giftnachrichten ohne Retry ins DLT; DLT-Listener protokolliert und speichert in `dead_letter_event` (Fehler, Versuche, Zeitpunkt).

**Geprüft**
- `./mvnw verify`: 97 Tests grün. Neu: Outbox → Kafka (beide Producer, Key = Aggregat-ID), Topic ist `compact`, Replikat übernimmt nur neuere Versionen und ignoriert unbekannte Felder, WireMock: 404 zählt nicht als Fehler, 500 → 3 Versuche, Timeout, offener Circuit ruft den Katalog nicht mehr auf, HTTP 503 mit `Retry-After`; Duplikat → genau eine Mail, Giftnachricht → DLT (1 Versuch), Mailausfall → DLT (4 Versuche).
- `docker compose up`: Replikat wird beim Start aus dem Topic aufgebaut; Einreichen → Ablehnen → E-Mail in Mailpit.

**Offen**
- Aufrufer-Identität weiterhin aus Demo-Headern (in Phase 3 erledigt).

## Phase 3 – Sicherheit und Gateway

**Erledigt**
- auth-service: Login (BCrypt), Access-Token JWT RS256 (5 min, Claims `sub`, `roles`, `email`, `iss`), JWKS unter `/api/auth/jwks`, Refresh-Token (256 Bit, nur SHA-256-Hash gespeichert, 8 h) im Cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/auth`, Rotation bei jeder Nutzung, Reuse Detection sperrt die Familie (Zeilensperre gegen parallele Refreshs, `noRollbackFor`), Logout. Schlüssel aus Umgebung oder beim Start erzeugt. Demo-Benutzer per Flyway.
- api-gateway (Spring Cloud Gateway, WebFlux): Routen per DNS-Namen, JWT-Prüfung inkl. Issuer, Rate Limit pro Benutzer (Redis Token Bucket, anonym pro IP), CORS nur für das Frontend.
- catalog- und claim-service als Resource Server mit Rollenregeln (Defense in Depth), 401/403 als ProblemDetail. Demo-Header-Resolver durch JWT ersetzt. Feign leitet das Token weiter; der Virtual-Thread-Executor übernimmt den SecurityContext (`DelegatingSecurityContextExecutorService`).
- **Fehler gefunden und behoben:** Spring Data Redis 4 schreibt und löscht Cache-Einträge standardmäßig asynchron. Ein Lesezugriff direkt nach einer Katalogänderung lieferte gelegentlich den alten Preis. Lösung: `RedisCacheWriter` mit `immediateWrites(true)`; der Cache-Test prüft jetzt das Verhalten statt Interna (8 von 8 Läufen grün, vorher ca. 1 von 6 rot).

**Geprüft**
- `./mvnw verify`: 114 Tests grün. Neu: Login liefert per JWKS prüfbares RS256-Token und korrektes Cookie, falsches Passwort → 401, Rotation, Reuse → ganze Familie gesperrt, Logout; Gateway: ohne Token 401, gültiges Token wird weitergereicht, fremder Issuer 401, Rate Limit 429, CORS-Preflight erlaubt/abgelehnt; Rollen: Praxis darf nicht entscheiden, Prüfer nicht anlegen/einreichen, Admin keine Abrechnungen, nur Admin ändert den Katalog.
- `docker compose up`: kompletter Ablauf über das Gateway mit echten Tokens; neue Katalogposition wird beim Einreichen per Feign-Fallback (mit weitergeleitetem Token) gefunden; Refresh per Cookie.

**Demo-Benutzer (nur lokal):** `praxis1` / `praxis1-demo`, `pruefer1` / `pruefer1-demo`, `admin` / `admin-demo`.

## Phase 4 – Frontend

**Erledigt**
- React 19 + TypeScript + Vite 8, reines CSS (eine Akzentfarbe, Hell/Dunkel nach Systemeinstellung), keine UI-Bibliothek.
- `HttpClient`: Access-Token nur im Speicher, bei 401 genau ein Refresh (parallele Requests teilen sich den Refresh, sonst würde die Reuse Detection die Sitzung sperren), danach Wiederholung; Sitzung nach Reload über das Refresh-Cookie.
- Praxis: Abrechnung anlegen, Positionen hinzufügen/entfernen, Einreichen mit stabilem `Idempotency-Key` pro Abrechnung, Regelverstöße und 503 als verständliche Meldung, Verlauf. Prüfer: seitenweise Liste mit Positionen, Freigeben, Ablehnen mit Pflichtbegründung, klare Meldung bei 409. Admin: Katalogliste und Bearbeiten.
- Docker: Build mit Node, Auslieferung mit nginx (unprivileged), `/api` wird an das Gateway weitergeleitet (gleicher Origin für das Cookie). Compose-Port 3000.

**Geprüft**
- `npm test`: 4 Vitest-Tests (Refresh und Wiederholung, ein Refresh für parallele Requests, abgelaufene Sitzung, kein Refresh bei falschem Login). `npm run build` grün.
- Container: Seite unter http://localhost:3000 erreichbar, Login über den nginx-Proxy liefert ein Token.

**Offen**
- Ein manueller Klicktest im Browser steht aus (Browser-Automatisierung war in dieser Sitzung nicht verbunden).

## Phase 5 – Observability und CI/CD

**Erledigt**
- OpenTelemetry Java Agent 2.34.0 in jedem Java-Image (von Maven Central, per `OTEL_SDK_DISABLED` schaltbar), `grafana/otel-lgtm` in Compose (Grafana auf Port 3001). Logs, Metriken und Traces per OTLP; Trace- und Span-ID in jeder Logzeile.
- GitHub Actions `.github/workflows/ci.yml`: Build und Test pro Service (Matrix, inkl. Testcontainers), Frontend-Test und -Build, Images mit Commit-SHA-Tag, Trivy-Scan (nur CRITICAL bricht ab), Push nach GHCR nur auf `main`. Mit actionlint geprüft.
- **Gefunden über den Trace:** ein überflüssiges `UPDATE claim_status_history` (Join-Spalte jetzt `updatable = false`) und ein `SELECT` vor jedem Outbox-Insert (`Persistable.isNew()`).
- **Flaky Test behoben:** Der N+1-Test zählt Statements des ganzen Pools; seit Phase 2 lief der Outbox-Relay parallel. Relay startet jetzt erst nach einem Intervall, der Test setzt das Intervall auf 1 h.
- **Trivy-Fund behoben:** kritische, bereits gefixte CVE in `brotli-libs` des nginx-Basisimages; das Frontend-Image installiert jetzt OS-Updates (`apk upgrade`).

**Geprüft**
- Ein Trace (Tempo-API) enthält: `api-gateway POST claim-service` → `claim-service POST /api/claims/{id}/decision` → SQL → `claim.decided publish` → `notification-service claim.decided process` → SQL. Der Outbox-Relay setzt den gespeicherten `traceparent` fort.
- Trivy lokal: claim-service, api-gateway und frontend ohne CRITICAL.
- `./mvnw verify` für claim- und catalog-service grün (98 Tests); Frontend-Tests grün.

**Offen**
- CI wurde noch nicht auf GitHub ausgeführt: `gh` ist auf diesem Rechner nicht angemeldet, das Repository existiert noch nicht.

## Phase 6 – Kubernetes und Demo

**Erledigt**
- Kustomize-Base und kind-Overlay (`k8s/`): Deployments, Services, ConfigMap, Secrets aus Generator (zufällig erzeugt, nicht im Git), Startup-/Liveness-/Readiness-Probes, Requests und Limits, Rolling Updates, `preStop`, claim-service mit 2 Replikas, Infrastruktur als einzelne Pods.
- `scripts/kind-up.sh`, `kind-down.sh`, `smoke-test.sh`; optionaler CI-Job `kind-smoke`.
- `docs/10-konzept-landkarte.md`, `docs/11-demo-skript.md`, `README.md`, `k8s/README.md`.
- Frontend zeigt Regelverstöße mit deutschen Texten.

**Geprüft**
- `./scripts/kind-up.sh` auf diesem Rechner: alle 12 Deployments ausgerollt; `smoke-test.sh` grün.
- 4 Entscheidungen im Cluster: beide claim-service-Pods haben Outbox-Ereignisse veröffentlicht (je 2), genau 4 Mails versendet, keine Duplikate.

**Offen**
- CI-Job `kind-smoke` läuft nur noch manuell (`workflow_dispatch`). Auf dem GitHub-Runner (4 CPUs) bestanden auth-, catalog-, claim- und notification-service ihre Startup-Probes nicht innerhalb von 180 s (`CrashLoopBackOff`). Vermutung: zu wenig CPU für alle JVMs gleichzeitig; nicht analysiert, weil die Pod-Logs im CI fehlen.
- Manueller Klicktest des Frontends im Browser.

# Fortschritt

| Phase | Inhalt | Status |
| --- | --- | --- |
| 0 | Dokumentation: Anforderungen, Modell, Architektur, API, Daten, ADRs, Tests, Betrieb | erledigt |
| 1 | claim-service (Domäne, hexagonal), catalog-service, PostgreSQL, Redis, Compose | erledigt |
| 2 | Kafka, Outbox, Replikat, Feign-Fallback, notification-service | offen |
| 3 | auth-service, api-gateway, Security | offen |
| 4 | Frontend | offen |
| 5 | Observability, CI/CD | offen |
| 6 | Kubernetes, Konzept-Landkarte, Demo-Skript, README | offen |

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

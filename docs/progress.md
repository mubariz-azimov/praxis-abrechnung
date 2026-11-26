# Fortschritt

| Phase | Inhalt | Status |
| --- | --- | --- |
| 0 | Dokumentation: Anforderungen, Modell, Architektur, API, Daten, ADRs, Tests, Betrieb | erledigt |
| 1 | claim-service (Domäne, hexagonal), catalog-service, PostgreSQL, Redis, Compose | offen |
| 2 | Kafka, Outbox, Replikat, Feign-Fallback, notification-service | offen |
| 3 | auth-service, api-gateway, Security | offen |
| 4 | Frontend | offen |
| 5 | Observability, CI/CD | offen |
| 6 | Kubernetes, Konzept-Landkarte, Demo-Skript, README | offen |

## Phase 0 – Dokumentation

**Erledigt:** `docs/01` bis `docs/09`, zehn ADRs, `architecture-constraints.md`, `CLAUDE.md`.

**Geprüft:** Versionen auf Maven Central am 26.11.2026 (ADR-0008). Diagramme als Mermaid.

**Offen:** `docs/10-konzept-landkarte.md`, `docs/11-demo-skript.md`, `README.md` folgen in Phase 6. `08-betrieb.md` wird mit Phase 5/6 präzisiert.

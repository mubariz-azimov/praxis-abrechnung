# CLAUDE.md – Hinweise für KI-Agenten und neue Entwickler

Demo-System „praxis-abrechnung“: vereinfachte ambulante Abrechnung, Microservices mit Java 25, Spring Boot 4.2, Kafka, PostgreSQL, React.

## Zuerst lesen
1. `docs/architecture-constraints.md` – verbindliche Architekturregeln
2. `docs/02-fachliches-modell.md` – Glossar (deutsch ↔ englisch), Aggregat, Invarianten
3. `docs/03-architektur.md` – Services, Kommunikation, Fehlerszenarien
4. `docs/06-adr/` – Entscheidungen; nicht ohne neues ADR davon abweichen

## Wichtigste Regeln
- Nur der `claim-service` ist hexagonal. `domain` hat keine Framework-Abhängigkeit; ArchUnit prüft das. Andere Services bleiben einfach geschichtet.
- Ereignisse nie direkt an Kafka senden, sondern über die Outbox (ADR-0003). Consumer müssen idempotent sein.
- Geld als `Money`/Cent, nie `double`. DTOs und Events als Records. Konstruktor-Injection.
- Fehler als `ProblemDetail`. Konfiguration über `@ConfigurationProperties`. Keine Secrets im Repo.
- Dokumentation deutsch; Code, Logs, Commits, API-Pfade englisch.
- Klein halten: Wenn unklar ist, ob etwas gebraucht wird, weglassen und in `docs/09-bewusst-weggelassen.md` eintragen.

## Befehle
```bash
./mvnw verify                          # alle Java-Services inkl. Testcontainers (Docker nötig)
./mvnw -pl claim-service verify        # ein Service
cd frontend && npm ci && npm test      # Frontend
docker compose up -d --build           # gesamtes System lokal
```

## Fortschritt
Stand der Phasen und offene Punkte: `docs/progress.md`.

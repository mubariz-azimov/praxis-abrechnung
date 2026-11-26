# 07 – Teststrategie

## Testpyramide

```mermaid
flowchart TB
    e2e["Smoke-Test nach kind-Deploy<br/>(wenige, langsam)"]
    it["Integrationstests mit Testcontainers<br/>PostgreSQL, Kafka, Redis, WireMock"]
    slice["Slice-Tests<br/>@WebMvcTest, Application Services mit Fakes"]
    unit["Domänen-Unit-Tests ohne Spring<br/>(viele, Millisekunden)"]
    e2e --- it --- slice --- unit
```

| Ebene | Werkzeug | Was | Warum |
| --- | --- | --- | --- |
| Domäne | JUnit 5, AssertJ | Jede Invariante, jeder Statusübergang, jede Plausibilitätsregel, `Money`, `Quarter` | Fachlogik ist das Wertvollste und am billigsten zu testen. Kein Spring-Kontext. |
| Architektur | ArchUnit | Domäne hängt von nichts ab, Adapter nicht voneinander, keine Paketzyklen | Regeln, die nur im Wiki stehen, erodieren. |
| Application | JUnit 5 + handgeschriebene Fakes der Outbound-Ports | Use Cases: Einreichen (inkl. Idempotenz, Fallback), Entscheiden, Replikat-Versionsprüfung | Fakes statt Mocks: lesbarer, testen Verhalten statt Aufrufe. |
| Web | `@WebMvcTest` + `spring-security-test` | Statuscodes, Validierung, ProblemDetail, Rollen | Schnell, ohne Datenbank. |
| Persistenz | `@SpringBootTest` + Testcontainers PostgreSQL | Mapping, Optimistic Locking (10 Threads), N+1-Zählung, Outbox `SKIP LOCKED` | Echte Datenbank statt H2: gleiche SQL-Semantik (`FOR UPDATE SKIP LOCKED`, `jsonb`). |
| Messaging | Testcontainers Kafka | Outbox → Kafka → Consumer, Duplikat → genau eine Mail, Giftnachricht → DLT | Retry/DLT-Verhalten lässt sich nur mit echtem Broker sinnvoll prüfen. |
| Resilienz | WireMock | Feign-Fallback: Timeout, Retry, offener Circuit → 503 | Fehler des Nachbarn reproduzierbar simulieren. |
| Frontend | Vitest | Token-Refresh-Logik des HTTP-Clients | Die heikelste Logik im Frontend. |
| Smoke | `curl` im CI nach kind-Deploy | Login → Katalog lesen | Prüft, dass Manifeste und Images zusammenpassen. |

## Regeln

- Domänentests starten nie Spring.
- Jeder öffentliche Use Case hat mindestens einen Test.
- Integrationstests nutzen Testcontainers mit `@ServiceConnection`; keine In-Memory-Ersatzdatenbank.
- Tests prüfen Verhalten (Ergebnis, Zustand), nicht Implementierungsdetails, mit einer Ausnahme: Der N+1-Test zählt bewusst SQL-Statements.
- Testnamen beschreiben das Verhalten: `rejectWithoutReasonFails()`.

## Ausführen

```bash
./mvnw verify                      # alle Services, braucht Docker für Testcontainers
./mvnw -pl claim-service verify    # ein Service
cd frontend && npm test            # Frontend
```

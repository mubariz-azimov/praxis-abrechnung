# Architekturregeln

Diese Regeln gelten für Menschen und KI-Agenten gleichermaßen. Was automatisch geprüft wird, ist markiert.

## 1. Stil je Service

| Service | Stil | Pakete (Basis `de.praxis.<service>`) |
| --- | --- | --- |
| claim-service | hexagonal | `domain`, `application` (`port.in`, `port.out`, Services), `adapter.in.web`, `adapter.in.kafka`, `adapter.out.persistence`, `adapter.out.catalog`, `adapter.out.messaging`, `config` |
| catalog-service, notification-service, auth-service | Schichten | `web`, `service`, `persistence`, `messaging`, `config` (nur was gebraucht wird) |
| api-gateway | Konfiguration | `config` |

## 2. Abhängigkeitsregeln im claim-service (ArchUnit, `ArchitectureTest`)

1. `domain` hängt nur von `java..` ab. Kein Spring, kein JPA, kein Jackson. **geprüft**
2. `application` hängt von `domain` ab, darf Spring nur für `@Service`/`@Transactional` nutzen, kennt keine Adapter. **geprüft**
3. Adapter hängen nicht voneinander ab (`adapter.in.web` kennt `adapter.out.persistence` nicht usw.). **geprüft**
4. Keine Paketzyklen. **geprüft**
5. Inbound-Adapter rufen nur Inbound-Ports (`application.port.in`), nie Application-Services direkt. **geprüft**
6. JPA-Entities verlassen `adapter.out.persistence` nicht; Controller geben DTO-Records zurück.

## 3. Code-Regeln (alle Services)

- Konstruktor-Injection, `final`-Felder, kein Field-Injection, kein Lombok in der Domäne.
- DTOs und Ereignisse sind Java-Records.
- Keine Geschäftslogik in Controllern oder JPA-Entities.
- Geld immer als `long` Cent bzw. `Money`, nie `double`.
- Konfiguration über `@ConfigurationProperties`-Records, keine verstreuten `@Value`-Konstanten.
- Fehler als `ProblemDetail` über einen `@RestControllerAdvice` pro Service.
- Secrets nur aus Umgebungsvariablen.
- Nicht offensichtliche Entscheidungen bekommen einen kurzen Kommentar mit Verweis auf das ADR (`// ADR-0003`).
- Namen: Code, Logs, Commits, API-Pfade englisch; Dokumentation deutsch.

## 4. Testregeln

- Domänentests ohne Spring.
- Jeder Use Case hat einen Test; Application-Tests mit Fakes für Outbound-Ports.
- Datenbank- und Kafka-Tests mit Testcontainers, nicht H2/Embedded Kafka.
- Neue Plausibilitätsregel = neue Klasse + eigener Test.

## 5. Wie füge ich … hinzu?

**Einen neuen Use Case im claim-service**
1. Fachliche Methode am Aggregat `Claim` (mit Invarianten) + Domänentest.
2. Inbound-Port in `application.port.in` (Interface + Command-Record).
3. Implementierung im Application Service, Outbound-Ports nur über Interfaces; Test mit Fakes.
4. Controller-Methode in `adapter.in.web`, Request/Response-Records, `@WebMvcTest`.
5. Ggf. Flyway-Migration `V<n>__beschreibung.sql` (nie bestehende Migrationen ändern).
6. `docs/04-api.md` ergänzen.

**Ein neues Ereignis**
1. Payload-Record + `eventType`-Konstante beim Producer; Umschlag mit `schemaVersion: 1`.
2. Über den Outbound-Port in die Outbox schreiben (nie direkt `KafkaTemplate` im Use Case).
3. Partition-Key = ID des Aggregats.
4. Consumer: eigener Record (Tolerant Reader), Idempotenz (processed-event oder Version), Retry + DLT.
5. Topic in `docker-compose.yml`/K8s anlegen, `docs/02` und `docs/03` ergänzen.

**Eine neue Plausibilitätsregel**
1. Klasse in `domain.rule` implementiert `PlausibilityRule`.
2. In `PlausibilityRules.all()` registrieren.
3. Unit-Test mit passendem und verletzendem Fall.

# ADR-0008: Java- und Spring-Boot-Versionen

## Kontext
Vorgabe: neueste Java-LTS mit neuester stabiler Spring-Boot-Version, sofern Spring Cloud Gateway, Resilience4j, springdoc-openapi, Testcontainers und der OpenTelemetry Java Agent sie unterstützen. Stand der Prüfung: 26.11.2026, Maven Central.

## Entscheidung

| Komponente | Version | Begründung |
| --- | --- | --- |
| Java | 25 (LTS) | neueste LTS |
| Spring Boot | 4.2.0 | neueste stabile Version |
| Spring Cloud | 2026.0.0 (Gateway, OpenFeign 5.1.0) | deklariert `spring-boot.version` 4.2.0 |
| Resilience4j | 2.4.0 (`resilience4j-spring-boot4`) | Modul für Boot 4 vorhanden |
| springdoc-openapi | 3.2.1 | Linie 3.x für Spring Boot 4 |
| Testcontainers | 2.0.5 | aktuell, Java 25 |
| OpenTelemetry Java Agent | 2.34.0 | unterstützt Java 25 |
| ArchUnit | 1.5.1 | unterstützt Java-25-Bytecode |
| WireMock | 3.13.2 (standalone) | neueste stabile Version (4.x nur Beta) |
| Maven | 3.9.16 (Wrapper) | Maven 4 ist noch Release Candidate |
| Node.js | 22 LTS, React 19, Vite | Frontend |

## Konsequenzen
- Spring Boot 4 nutzt Jackson 3 (`tools.jackson`) und modulare Starter; Beispiele aus Boot-3-Tutorials passen nicht immer 1:1.
- Virtuelle Threads sind ab Java 21 stabil; Java 25 behebt das Pinning bei `synchronized`.

## Alternativen
- **Java 21 + Spring Boot 3.5:** breitere Tutorial-Basis, aber nicht mehr die neueste Kombination.

# ADR-0009: Maven Multi-Modul-Projekt

## Kontext
Fünf Java-Services in einem Repository. Versionen sollen zentral gepflegt werden, jeder Service soll aber einzeln gebaut und deployt werden können.

## Entscheidung
Ein Root-`pom.xml` (Aggregator und Parent) mit `spring-boot-starter-parent`, zentralem `dependencyManagement` (Spring Cloud, Testcontainers, Resilience4j, springdoc, ArchUnit, WireMock) und je einem Modul pro Service. Es gibt **kein** gemeinsames Code-Modul: Ereignis-DTOs werden pro Service definiert (Tolerant Reader statt geteilter Klassen). Maven Wrapper (`mvnw`) im Repository.

## Konsequenzen
- `./mvnw verify` baut alles; `./mvnw -pl claim-service -am verify` baut einen Service (so auch die CI-Matrix).
- Alle Services teilen dieselben Bibliotheksversionen; ein Upgrade betrifft alle gleichzeitig. Für ein Team mit einem Repository ist das gewollt.
- Keine Kopplung über geteilte Klassen; kleine Duplikate (Outbox-Relay, Event-Umschlag) werden bewusst in Kauf genommen.

## Alternativen
- **Ein Maven-Projekt pro Service ohne Parent:** maximale Unabhängigkeit, aber Versionen driften auseinander.
- **Shared-Kernel-Modul für Events:** weniger Duplikat, aber Deploy-Kopplung.

# ADR-0001: Hexagonal nur im claim-service

## Kontext
Die Services haben sehr unterschiedlich viel Fachlogik. Der claim-service enthält Zustandsautomat, Plausibilitätsregeln, Preis-Einfrieren und Audit-Trail. Die übrigen Services sind CRUD (Katalog), Integration (Benachrichtigung) oder Technik (Auth, Gateway).

## Entscheidung
Nur der claim-service wird hexagonal gebaut (`domain`, `application` mit Ports, `adapter/in`, `adapter/out`). Die übrigen Services nutzen eine einfache Schichtung Controller → Service → Repository.

## Konsequenzen
- Die Domäne des claim-service ist ohne Spring und ohne Datenbank testbar; ArchUnit sichert die Abhängigkeitsrichtung.
- Technikwechsel (z. B. Feign → RestClient, Kafka → andere Messaging-Lösung) betreffen nur Adapter.
- Mehr Klassen im claim-service (Ports, Mapper). Das ist dort gerechtfertigt, in den anderen Services wäre es reine Zeremonie.
- Zwei Stile im Repository; `CLAUDE.md` und `docs/architecture-constraints.md` erklären, wann welcher gilt.

## Alternativen
- **Überall hexagonal:** einheitlich, aber viel Code ohne Nutzen in CRUD-Services.
- **Überall Schichten:** weniger Code, aber JPA und Spring würden in die Fachlogik des claim-service wandern.

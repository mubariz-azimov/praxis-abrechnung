# ADR-0003: Transactional Outbox statt Dual Write

## Kontext
Nach einer Entscheidung muss der claim-service den Zustand speichern **und** ein Ereignis an Kafka senden. Zwei getrennte Schreibvorgänge (DB, dann Kafka) können auseinanderlaufen: DB-Commit klappt, Kafka-Send nicht (Ereignis verloren) oder umgekehrt (Ereignis ohne Zustand).

## Entscheidung
Das Ereignis wird in derselben DB-Transaktion in die Tabelle `outbox_event` geschrieben. Ein Relay (`@Scheduled`, alle 500 ms) liest unveröffentlichte Zeilen mit `SELECT … FOR UPDATE SKIP LOCKED LIMIT 50`, sendet sie synchron an Kafka und setzt `published_at`. Gleiches Muster im catalog-service.

## Konsequenzen
- Kein Ereignisverlust und keine Ereignisse ohne Zustand.
- Zustellung ist **at-least-once**: Stirbt der Relay nach dem Senden, aber vor dem Commit, wird erneut gesendet. Consumer müssen idempotent sein (ADR-konform umgesetzt: `processed_event`, Versionsprüfung).
- `SKIP LOCKED` erlaubt mehrere Replikas ohne Leader-Wahl: Jede Zeile wird nur von einer Replika bearbeitet.
- Latenz bis zu einem Relay-Intervall. Die Outbox muss aufgeräumt werden (in der Demo nicht umgesetzt, siehe 09).
- Der Relay setzt den beim Schreiben gespeicherten Trace-Kontext (`traceparent`) fort, sonst riss der Trace an der Outbox ab.
- Der Relay-Code ist im catalog- und claim-service bewusst dupliziert statt in eine Shared Library ausgelagert: Shared Libraries koppeln Release-Zyklen.

## Alternativen
- **Debezium/CDC auf der Outbox:** keine Polling-Last, aber zusätzliche Infrastruktur (Kafka Connect).
- **Kafka-Transaktionen + DB-Transaktion (ChainedTransactionManager):** kein echtes 2PC, gleiche Lücke.
- **Event Sourcing:** löst das Problem grundsätzlich, ist aber für die Demo zu groß.

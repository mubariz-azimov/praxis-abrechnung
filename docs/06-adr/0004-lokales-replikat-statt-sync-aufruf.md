# ADR-0004: Lokales Katalog-Replikat über Ereignisse

## Kontext
Beim Einreichen braucht der claim-service Preis, Gültigkeit und Höchstmenge jeder Leistung. Ein synchroner Aufruf pro Einreichen würde den claim-service zur Laufzeit an den catalog-service koppeln: Fällt der Katalog aus, kann niemand einreichen.

## Entscheidung
Der catalog-service veröffentlicht jede Änderung als `CatalogItemChanged` auf dem log-kompaktierten Topic `catalog.item-changed` (Key = Code). Der claim-service hält eine lokale Tabelle `catalog_item_replica` (Event-Carried State Transfer). Der Kafka-Adapter ist ein Anti-Corruption Layer: Er übersetzt das fremde Ereignis in das eigene `CatalogEntry` und übernimmt nur neuere Versionen. Fehlt ein Code im Replikat, fragt der claim-service einmalig synchron per Feign nach (Circuit Breaker, Retry, Timeout).

## Konsequenzen
- Einreichen funktioniert auch bei Ausfall des Katalogs (für bekannte Codes).
- Eventual Consistency: Eine Preisänderung kommt mit kurzer Verzögerung an. Fachlich unkritisch, weil Preise mit Gültigkeitsdatum gepflegt werden.
- Log Compaction behält den letzten Stand je Code; ein neuer Consumer (oder ein geleertes Replikat) liest das Topic von vorn und ist vollständig.
- Daten liegen doppelt; die Hoheit bleibt beim catalog-service.

## Alternativen
- **Nur synchroner Aufruf:** einfach, aber Laufzeitkopplung und zusätzliche Latenz.
- **Gemeinsame Datenbank:** widerspricht Database-per-Service.

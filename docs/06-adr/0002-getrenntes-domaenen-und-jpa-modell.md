# ADR-0002: Getrenntes Domänen- und JPA-Modell

## Kontext
JPA-Entities brauchen einen Default-Konstruktor, veränderbare Felder, Annotationen und Lazy-Proxies. Das widerspricht einem Aggregat, das seine Invarianten selbst schützt.

## Entscheidung
Im claim-service gibt es zwei Modelle: das Domänenmodell (`domain`, reines Java) und JPA-Entities (`adapter/out/persistence`). Ein Mapper (`ClaimMapper`) übersetzt zwischen beiden. Die Optimistic-Locking-Version wird als einfacher Wert durch das Domänenmodell gereicht.

## Konsequenzen
- Die Domäne kennt weder JPA noch Hibernate; Konstruktoren und Methoden erzwingen die Invarianten.
- Mehr Code: Entities und Mapper doppeln die Struktur. Jede neue Eigenschaft muss an drei Stellen ergänzt werden.
- Gespeichert wird per `merge` des gemappten Entity-Graphen; Hibernate prüft dabei die Version.
- In den einfachen Services (Katalog, Auth, Benachrichtigung) sind die Entities zugleich das Modell; dort lohnt die Trennung nicht.

## Alternativen
- **JPA-Annotationen direkt am Domänenmodell:** weniger Code, aber die Domäne hängt von JPA ab und muss dessen Regeln folgen (Setter, offene Konstruktoren).
- **jOOQ/JDBC ohne ORM:** volle Kontrolle, aber mehr handgeschriebenes SQL; für die Demo ist JPA der erwartete Standard.

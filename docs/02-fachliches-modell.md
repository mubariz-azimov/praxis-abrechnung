# 02 – Fachliches Modell

## 1. Glossar (Ubiquitous Language)

Deutsche Fachbegriffe in Dokumenten und Gesprächen, englische Namen im Code.

| Deutsch | Code | Definition |
| --- | --- | --- |
| Abrechnung | `Claim` | Sammlung der Leistungen einer Praxis für einen Patienten in einem Quartal. Aggregat-Wurzel. |
| Leistungsposition | `ClaimItem` | Eine abgerechnete Leistung: Code, Menge, Behandlungsdatum, nach Einreichen der eingefrorene Preis. |
| Leistungskatalog | `Catalog` | Verzeichnis aller abrechenbaren Leistungen. |
| Katalogposition | `CatalogItem` (catalog-service), `CatalogEntry` (claim-service) | Eine Leistung im Katalog mit Preis, Gültigkeit und Höchstmenge. |
| Leistungscode | `ServiceCode` | Fünfstellige Kennung einer Leistung, z. B. `03000`. |
| Quartal | `Quarter` | Abrechnungszeitraum, Schreibweise `2026-Q4`. |
| Betrag | `Money` | Geldbetrag in Euro-Cent (ganzzahlig). |
| Patienten-Pseudonym | `PatientPseudonym` | Extern erzeugte ID, die keinen Rückschluss auf die Person erlaubt. |
| Praxis | `Practice`, `practiceId` | Abrechnende Arztpraxis; im Demo-System ein Benutzer mit Rolle `PRACTICE`. |
| Prüfer | `Reviewer` | Mitarbeiter der Abrechnungsstelle; entscheidet über Abrechnungen. |
| Plausibilitätsprüfung | `PlausibilityRule` | Einzelne Regel, die beim Einreichen geprüft wird. |
| Regelverstoß | `RuleViolation` | Ergebnis einer fehlgeschlagenen Regel, mit Code und Meldung. |
| Einreichen | `submit` | Übergang `DRAFT → SUBMITTED` nach erfolgreicher Prüfung. |
| Freigeben / Ablehnen | `approve` / `reject` | Entscheidung des Prüfers (`Decision`). |
| Statushistorie | `StatusChange` | Protokolleintrag eines Statuswechsels (Audit-Trail). |
| Preis einfrieren | `freezePrice` | Übernahme des am Behandlungsdatum gültigen Katalogpreises in die Position. |
| Katalog-Replikat | `CatalogEntry` in `catalog_item_replica` | Lokale, eventuell leicht veraltete Kopie des Katalogs im claim-service. |

## 2. Bounded Contexts und Context Map

| Bounded Context | Service | Kernfrage |
| --- | --- | --- |
| Identität | auth-service | Wer ist der Benutzer, welche Rolle hat er? |
| Leistungskatalog | catalog-service | Was darf zu welchem Preis abgerechnet werden? |
| Abrechnung (Core Domain) | claim-service | Ist diese Abrechnung plausibel und wie wurde entschieden? |
| Benachrichtigung | notification-service | Wer muss worüber informiert werden? |

```mermaid
flowchart LR
    AUTH["Identität<br/>(auth-service)"]
    CAT["Leistungskatalog<br/>(catalog-service)<br/>Upstream"]
    CLAIM["Abrechnung<br/>(claim-service)<br/>Core Domain"]
    NOTIF["Benachrichtigung<br/>(notification-service)"]

    CAT -- "Published Language: CatalogItemChanged<br/>→ Anti-Corruption Layer im claim-service" --> CLAIM
    CLAIM -- "Customer/Supplier: Fallback-Abfrage per REST" --> CAT
    CLAIM -- "Published Language: ClaimDecided" --> NOTIF
    AUTH -- "Open Host Service: JWT + JWKS" --> CAT
    AUTH -- "JWT + JWKS" --> CLAIM
```

- **Leistungskatalog → Abrechnung:** Upstream/Downstream. Der Katalog veröffentlicht `CatalogItemChanged` als Published Language. Der claim-service übersetzt das Ereignis in seinem Anti-Corruption Layer (`adapter/in/kafka`) in sein eigenes Modell `CatalogEntry` und übernimmt nur, was er braucht (die Beschreibung z. B. nicht).
- **Abrechnung → Benachrichtigung:** Der claim-service veröffentlicht `ClaimDecided`. Der notification-service kennt kein Abrechnungsmodell, nur das Ereignis.
- **Identität:** Open Host Service. Alle Services vertrauen den signierten Tokens und holen den öffentlichen Schlüssel über JWKS.

## 3. Aggregat `Claim`

```mermaid
classDiagram
    class Claim {
        ClaimId id
        String practiceId
        String practiceEmail
        PatientPseudonym patient
        Quarter quarter
        ClaimStatus status
        Long version
        addItem(code, quantity, date)
        removeItem(itemId)
        submit(catalog, actor, now)
        approve(actor, now)
        reject(actor, reason, now)
        totalAmount() Money
    }
    class ClaimItem {
        UUID id
        ServiceCode code
        int quantity
        LocalDate treatmentDate
        Money frozenPrice
        lineTotal() Money
    }
    class StatusChange {
        ClaimStatus from
        ClaimStatus to
        String changedBy
        Instant changedAt
        String reason
    }
    Claim "1" *-- "0..*" ClaimItem
    Claim "1" *-- "1..*" StatusChange
```

Änderungen an Positionen und Status laufen ausschließlich über die Aggregat-Wurzel `Claim`. Ein Repository lädt und speichert immer das ganze Aggregat.

### Invarianten

1. Status folgt nur `DRAFT → SUBMITTED → APPROVED | REJECTED`.
2. Positionen hinzufügen/entfernen nur in `DRAFT`.
3. Einreichen nur mit mindestens einer Position.
4. Nach dem Einreichen hat jede Position einen eingefrorenen Preis.
5. Menge ≥ 1.
6. Ablehnen nur mit nicht-leerer Begründung.
7. Jeder Statuswechsel erzeugt genau einen `StatusChange`; die Historie wird nur ergänzt, nie geändert.

### Plausibilitätsregeln (beim Einreichen)

Jede Regel ist eine eigene Klasse mit einer Methode `check(claim, catalog)` und eigenem Unit-Test.

| Regel | Klasse | Verstoß |
| --- | --- | --- |
| Code existiert im Katalog | `CodeExistsRule` | `UNKNOWN_CODE` |
| Behandlungsdatum liegt im Quartal | `TreatmentDateInQuarterRule` | `DATE_OUTSIDE_QUARTER` |
| Katalogposition gilt am Behandlungsdatum | `CatalogEntryValidOnDateRule` | `CODE_NOT_VALID_ON_DATE` |
| Summe der Menge pro Code ≤ Höchstmenge | `MaxQuantityPerQuarterRule` | `MAX_QUANTITY_EXCEEDED` |

## 4. Value Objects

| Value Object | Inhalt | Regeln |
| --- | --- | --- |
| `Money` | `long cents` | nicht negativ, `plus`, `times(int)`; kein `double` |
| `Quarter` | `int year`, `int quarter` | Format `JJJJ-Qn`, `contains(LocalDate)`, `start()`, `end()` |
| `ServiceCode` | `String value` | genau 5 Ziffern |
| `PatientPseudonym` | `String value` | 8–64 Zeichen `[A-Za-z0-9-]`, keine Namen |
| `ClaimId` | `UUID value` | – |
| `CatalogEntry` | Code, Preis, gültig von/bis, Höchstmenge, Version | `isValidOn(LocalDate)` |
| `StatusChange` | von, nach, wer, wann, Begründung | unveränderlich |

## 5. Zustandsautomat

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Abrechnung anlegen
    DRAFT --> DRAFT: Position hinzufügen / entfernen
    DRAFT --> SUBMITTED: einreichen (Prüfung ok, Preise eingefroren)
    SUBMITTED --> APPROVED: freigeben
    SUBMITTED --> REJECTED: ablehnen (Begründung Pflicht)
    APPROVED --> [*]
    REJECTED --> [*]
```

Umgesetzt als Enum `ClaimStatus` mit expliziter Menge erlaubter Folgezustände. Jeder andere Übergang wirft `InvalidStatusTransitionException` (HTTP 409).

## 6. Domänenereignisse

| Ereignis | Ausgelöst durch | Inhalt | Konsumenten |
| --- | --- | --- | --- |
| `ClaimDecided` | `Claim.approve` / `Claim.reject` | claimId, practiceId, practiceEmail, decision, reason, totalAmount | notification-service |
| `CatalogItemChanged` | Anlegen/Ändern einer Katalogposition (catalog-service) | code, description, priceCents, validFrom, validTo, maxPerQuarter, version | claim-service (Replikat) |

Das Aggregat sammelt Domänenereignisse in einer Liste. Der Application Service holt sie nach dem Speichern ab und übergibt sie dem Outbound-Port `ClaimEventPublisher`, der sie in derselben Transaktion in die Outbox schreibt.

Alle Ereignisse werden in einem Umschlag verschickt:

```json
{
  "eventId": "6f1c…",
  "eventType": "ClaimDecided",
  "schemaVersion": 1,
  "occurredAt": "2026-11-26T10:15:30Z",
  "payload": { "...": "..." }
}
```

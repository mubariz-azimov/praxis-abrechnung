# 05 – Datenmodell

Ein PostgreSQL-Container, **eine Datenbank pro Service** mit eigenem Benutzer (`auth_db`, `catalog_db`, `claim_db`, `notification_db`). Kein Service liest die Datenbank eines anderen. Schemas entstehen ausschließlich über Flyway-Migrationen.

## 1. claim_db

```mermaid
erDiagram
    claim ||--o{ claim_item : enthält
    claim ||--o{ claim_status_history : protokolliert
    claim ||--o| idempotency_record : "einreichen mit"
    claim {
        uuid id PK
        varchar practice_id
        varchar practice_email
        varchar patient_pseudonym
        varchar quarter
        varchar status
        timestamptz created_at
        bigint version
    }
    claim_item {
        uuid id PK
        uuid claim_id FK
        varchar service_code
        int quantity
        date treatment_date
        bigint frozen_price_cents
        int position
    }
    claim_status_history {
        uuid id PK
        uuid claim_id FK
        varchar from_status
        varchar to_status
        varchar changed_by
        timestamptz changed_at
        varchar reason
    }
    idempotency_record {
        varchar idempotency_key PK
        uuid claim_id
        timestamptz created_at
    }
    catalog_item_replica {
        varchar code PK
        bigint price_cents
        date valid_from
        date valid_to
        int max_per_quarter
        bigint version
    }
    outbox_event {
        uuid id PK
        varchar aggregate_id
        varchar topic
        varchar event_type
        text payload
        varchar traceparent
        timestamptz created_at
        timestamptz published_at
    }
```

| Index | Warum |
| --- | --- |
| `claim(status, created_at desc)` | Prüferliste: Filter nach Status, neueste zuerst |
| `claim(practice_id, created_at desc)` | Praxisliste: nur eigene Abrechnungen, neueste zuerst |
| `claim_item(claim_id)`, `claim_status_history(claim_id)` | Nachladen der Kinder per `IN (…)`; PostgreSQL legt für Fremdschlüssel keinen Index automatisch an |
| `outbox_event(created_at) WHERE published_at IS NULL` | Partieller Index: Der Relay sucht nur unveröffentlichte Zeilen, der Index bleibt klein |

`claim_status_history` ist append-only (Audit-Trail). `catalog_item_replica.version` ist die Version aus dem Ereignis und dient der idempotenten Übernahme.

## 2. catalog_db

```mermaid
erDiagram
    catalog_item {
        varchar code PK
        varchar description
        bigint price_cents
        date valid_from
        date valid_to
        int max_per_quarter
        bigint version
    }
    outbox_event {
        uuid id PK
        varchar aggregate_id
        varchar topic
        varchar event_type
        text payload
        varchar traceparent
        timestamptz created_at
        timestamptz published_at
    }
```

`catalog_item.version` ist zugleich JPA-`@Version` und Ereignisversion. Gleiche Outbox-Tabelle und gleicher Index wie im claim-service.

## 3. notification_db

```mermaid
erDiagram
    processed_event {
        uuid event_id PK
        timestamptz processed_at
    }
    dead_letter_event {
        uuid id PK
        varchar topic
        int kafka_partition
        bigint kafka_offset
        varchar message_key
        text payload
        varchar error
        int attempts
        timestamptz failed_at
    }
```

Der Primärschlüssel von `processed_event` ist die Idempotenz-Garantie: Ein zweites Einfügen derselben `event_id` scheitert und rollt die Transaktion zurück.

## 4. auth_db

```mermaid
erDiagram
    app_user ||--o{ refresh_token : besitzt
    app_user {
        varchar username PK
        varchar password_hash
        varchar role
        varchar email
    }
    refresh_token {
        uuid id PK
        varchar token_hash UK
        uuid family_id
        varchar username FK
        timestamptz expires_at
        timestamptz used_at
        timestamptz revoked_at
        timestamptz created_at
    }
```

| Index | Warum |
| --- | --- |
| `refresh_token(token_hash)` unique | Lookup beim Refresh; es wird nur der SHA-256-Hash gespeichert, nie das Token |
| `refresh_token(family_id)` | Bei Wiederverwendung wird die ganze Familie gesperrt |

Passwörter sind mit BCrypt gehasht.

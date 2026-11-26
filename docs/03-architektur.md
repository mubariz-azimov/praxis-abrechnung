# 03 – Architektur

## 1. Systemkontext (C4 Level 1)

```mermaid
flowchart TB
    praxis["Praxis<br/>[Person]"]
    pruefer["Prüfer<br/>[Person]"]
    admin["Administrator<br/>[Person]"]
    system["Praxis-Abrechnung<br/>[Software System]<br/>Erfassen, Prüfen, Entscheiden"]
    mail["Mailserver<br/>[Externes System]<br/>lokal: Mailpit"]

    praxis -- "erfasst und reicht Abrechnungen ein" --> system
    pruefer -- "gibt frei / lehnt ab" --> system
    admin -- "pflegt Katalog" --> system
    system -- "sendet Entscheidungs-Mail (SMTP)" --> mail
    mail -- "stellt zu" --> praxis
```

## 2. Container (C4 Level 2)

```mermaid
flowchart TB
    browser["Frontend<br/>[React, TypeScript, Vite]"]
    gw["api-gateway<br/>[Spring Cloud Gateway]<br/>Routing, JWT, Rate Limit, CORS"]
    auth["auth-service<br/>[Spring Boot]<br/>Login, Tokens, JWKS"]
    cat["catalog-service<br/>[Spring Boot]<br/>Katalog CRUD, Cache"]
    claim["claim-service<br/>[Spring Boot, hexagonal]<br/>Abrechnung, Regeln, Entscheidung"]
    notif["notification-service<br/>[Spring Boot]<br/>E-Mails"]
    kafka[("Kafka<br/>[KRaft]")]
    pg[("PostgreSQL<br/>eine DB pro Service")]
    redis[("Redis")]
    mail["Mailpit"]
    lgtm["grafana/otel-lgtm<br/>Grafana, Loki, Tempo, Mimir"]

    browser -- "HTTPS/JSON" --> gw
    gw --> auth & cat & claim
    gw -- "Rate Limit" --> redis
    cat -- "Cache" --> redis
    cat -- "Outbox → catalog.item-changed" --> kafka
    kafka -- "catalog.item-changed" --> claim
    claim -. "Fallback: Feign + Circuit Breaker" .-> cat
    claim -- "Outbox → claim.decided" --> kafka
    kafka -- "claim.decided" --> notif
    notif -- "SMTP" --> mail
    auth & cat & claim & notif --> pg
    gw & auth & cat & claim & notif -. "OTLP" .-> lgtm
```

## 3. Service-Schnitt

Der Schnitt folgt den Bounded Contexts aus [02-fachliches-modell.md](02-fachliches-modell.md).

| Service | Stil | Begründung |
| --- | --- | --- |
| `claim-service` | Hexagonal, DDD | Hier liegt die Fachlogik: Zustandsautomat, Regeln, Preis-Einfrieren. Die Domäne soll ohne Spring testbar und vor Technik-Entscheidungen geschützt sein. |
| `catalog-service` | Schichten (Controller → Service → Repository) | Reines CRUD mit Cache und Ereignis. Hexagonal wäre hier Zeremonie ohne Nutzen. |
| `notification-service` | Schichten | Ereignis empfangen, Mail senden. Wenig Logik, viel Integration. |
| `auth-service` | Schichten | Technischer Service, keine Fachdomäne. |
| `api-gateway` | Konfiguration + wenige Beans | Querschnitt: Routing, Authentifizierung, Rate Limit. |

Siehe [ADR-0001](06-adr/0001-hexagonal-nur-im-claim-service.md).

## 4. Synchron oder asynchron?

| Von → Nach | Art | Warum |
| --- | --- | --- |
| Browser → Gateway → Services | REST synchron | Der Benutzer wartet auf das Ergebnis. |
| catalog-service → claim-service | Kafka `catalog.item-changed` (compacted, Key = Code) | Vermeidet Laufzeitkopplung: Der claim-service prüft gegen ein lokales Replikat und funktioniert auch, wenn der Katalog-Service ausfällt (Event-Carried State Transfer). |
| claim-service → catalog-service | REST synchron per OpenFeign, Resilience4j | Nur als Fallback, wenn ein Code im Replikat fehlt (z. B. direkt nach dem Anlegen). Bei offenem Circuit: HTTP 503 mit `Retry-After`. |
| claim-service → notification-service | Kafka `claim.decided` (Key = claimId) | Der Prüfer soll nicht auf den Mailserver warten; ein Mailserver-Ausfall darf keine Entscheidung verhindern. |

### Topics

| Topic | Partitionen | Key | Cleanup | Zweck |
| --- | --- | --- | --- | --- |
| `catalog.item-changed` | 3 | Leistungscode | `compact` | Letzter Stand je Code bleibt erhalten; ein neuer Consumer baut das Replikat vollständig auf. |
| `claim.decided` | 3 | claimId | `delete` | Reihenfolge pro Abrechnung |
| `claim.decided.DLT` | 3 | claimId | `delete` | Nachrichten, die nach allen Retries scheitern |

## 5. Sequenzdiagramme

### 5.1 Abrechnung einreichen (inkl. Fallback)

```mermaid
sequenceDiagram
    autonumber
    actor P as Praxis
    participant GW as api-gateway
    participant C as claim-service
    participant DB as claim_db
    participant CAT as catalog-service

    P->>GW: POST /api/claims/{id}/submit (Idempotency-Key)
    GW->>GW: JWT prüfen, Rate Limit
    GW->>C: weiterleiten (JWT)
    C->>C: JWT prüfen, Rolle PRACTICE
    C->>DB: Idempotency-Key schon bekannt?
    alt bekannt
        C-->>P: 200 (aktueller Stand, keine erneute Ausführung)
    else neu
        C->>DB: Claim laden
        par pro Code auf virtuellem Thread
            C->>DB: catalog_item_replica lesen
            opt Code fehlt im Replikat
                C->>CAT: GET /api/catalog/items/{code} (Feign, Retry, Circuit Breaker)
            end
        end
        par pro Regel auf virtuellem Thread
            C->>C: 4 Plausibilitätsregeln
        end
        alt Verstöße
            C-->>P: 422 ProblemDetail mit violations
        else Circuit offen / Katalog nicht erreichbar
            C-->>P: 503 + Retry-After
        else ok
            C->>C: claim.submit(): Preise einfrieren, Historie
            C->>DB: Claim + Idempotency-Key in einer Transaktion
            C-->>P: 200 Claim (SUBMITTED, Gesamtbetrag)
        end
    end
```

### 5.2 Entscheidung → E-Mail

```mermaid
sequenceDiagram
    autonumber
    actor R as Prüfer
    participant C as claim-service
    participant DB as claim_db
    participant RL as Outbox-Relay
    participant K as Kafka
    participant N as notification-service
    participant M as Mailpit

    R->>C: POST /api/claims/{id}/decision
    C->>DB: Claim (Version prüfen) + outbox_event in einer Transaktion
    C-->>R: 200
    loop alle 500 ms
        RL->>DB: SELECT … FOR UPDATE SKIP LOCKED
        RL->>K: claim.decided (Key = claimId)
        RL->>DB: published_at setzen
    end
    K->>N: ClaimDecided
    N->>N: processed_event einfügen (eventId)
    alt eventId schon vorhanden
        N->>N: ignorieren
    else neu
        N->>M: E-Mail senden
    end
```

### 5.3 Katalogänderung → Replikat

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant CAT as catalog-service
    participant CDB as catalog_db
    participant K as Kafka
    participant C as claim-service (ACL)
    participant DB as claim_db

    A->>CAT: PUT /api/catalog/items/03000
    CAT->>CDB: catalog_item (version+1) + outbox_event
    CAT->>CAT: Cache-Eintrag nach Commit entfernen
    CAT-->>A: 200
    CAT->>K: Relay: catalog.item-changed (Key = 03000)
    K->>C: CatalogItemChanged v7
    C->>C: in CatalogEntry übersetzen (Beschreibung verwerfen)
    C->>DB: nur übernehmen, wenn v7 > gespeicherte Version
```

### 5.4 Login und Refresh-Token-Rotation

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser
    participant A as auth-service
    participant DB as auth_db

    B->>A: POST /api/auth/login
    A->>DB: Passwort-Hash prüfen
    A->>DB: Refresh-Token R1 (Hash, neue Familie F)
    A-->>B: Access-Token (5 min) + Cookie R1 (HttpOnly, Secure, SameSite=Strict)
    Note over B: Access-Token läuft ab
    B->>A: POST /api/auth/refresh (Cookie R1)
    A->>DB: R1 als benutzt markieren, R2 in Familie F
    A-->>B: neues Access-Token + Cookie R2
    Note over B,A: Angreifer spielt das gestohlene R1 erneut ein
    B->>A: POST /api/auth/refresh (Cookie R1)
    A->>DB: R1 ist bereits benutzt → Familie F komplett sperren
    A-->>B: 401
```

## 6. Fehlerszenarien

| Szenario | Verhalten |
| --- | --- |
| Kafka nicht erreichbar | Entscheidungen und Katalogänderungen funktionieren weiter; Ereignisse bleiben in der Outbox (`published_at IS NULL`). Der Relay versucht es im nächsten Durchlauf erneut. Mails kommen verspätet. |
| catalog-service nicht erreichbar | Einreichen funktioniert mit dem Replikat. Fehlt ein Code im Replikat: Retry mit exponentiellem Backoff (3 Versuche), danach bzw. bei offenem Circuit HTTP 503 mit `Retry-After`. |
| Mailserver nicht erreichbar | Der Consumer wiederholt mit Backoff (4 Versuche insgesamt), danach landet die Nachricht im `claim.decided.DLT`, wird geloggt und in `dead_letter_event` gespeichert. Runbook in [08-betrieb.md](08-betrieb.md). |
| Doppelte Ereignisse | notification-service: `processed_event` (eventId als Primärschlüssel) in derselben Transaktion → genau eine Mail. claim-service: Replikat übernimmt nur neuere Versionen. |
| Gleichzeitige Entscheidungen | Optimistic Locking (`@Version`); die zweite Transaktion scheitert → HTTP 409. |
| Doppeltes Einreichen (Timeout, Doppelklick) | `Idempotency-Key`: zweiter Request liefert den gespeicherten Stand, keine zweite Ausführung. |
| Giftnachricht (kein gültiges JSON) | Nicht wiederholbar markiert → sofort ins DLT. |
| Zwei claim-service-Replikas lesen die Outbox | `FOR UPDATE SKIP LOCKED`: jede Zeile wird nur von einer Replika gesperrt und versendet. |
| auth-service nicht erreichbar | Bestehende Access-Tokens bleiben gültig (JWKS ist gecacht); Login und Refresh schlagen fehl. |

## 7. Querschnittliche Konzepte

- **Sicherheit:** Gateway prüft JWT (RS256, JWKS vom auth-service), jeder Service prüft erneut als Resource Server und autorisiert per Rolle ([ADR-0006](06-adr/0006-jwt-rs256-refresh-rotation.md)).
- **Fehlerformat:** überall `ProblemDetail` (RFC 9457), siehe [04-api.md](04-api.md).
- **Konfiguration:** `@ConfigurationProperties`, Profile `default` (lokal) und `docker`/`k8s` über Umgebungsvariablen; Secrets nur über Umgebung/K8s-Secrets.
- **Service Discovery:** DNS von Docker Compose bzw. Kubernetes Services, kein Eureka ([ADR-0005](06-adr/0005-kubernetes-services-statt-eureka.md)).
- **Beobachtbarkeit:** OpenTelemetry Java Agent → OTLP → grafana/otel-lgtm ([ADR-0007](06-adr/0007-opentelemetry-grafana-lgtm.md)). Der Outbox-Relay setzt den gespeicherten Trace-Kontext fort, damit der Trace über Kafka nicht abreißt.

# 04 – API

Alle Endpunkte werden über das Gateway (`http://localhost:8080`) aufgerufen. Die generierten OpenAPI-Spezifikationen sind die verbindliche Quelle; dieses Dokument gibt den Überblick.

| Service | Swagger UI (direkt, lokal) | OpenAPI JSON |
| --- | --- | --- |
| auth-service | http://localhost:8081/swagger-ui.html | `/v3/api-docs` |
| catalog-service | http://localhost:8082/swagger-ui.html | `/v3/api-docs` |
| claim-service | http://localhost:8083/swagger-ui.html | `/v3/api-docs` |

## 1. auth-service

| Methode | Pfad | Rolle | Request | Response | Status |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/auth/login` | – | `{username, password}` | `{accessToken, tokenType, expiresIn, username, role}` + Cookie `refresh_token` | 200, 400, 401 |
| POST | `/api/auth/refresh` | – (Cookie) | – | wie Login, neues Cookie | 200, 401 |
| POST | `/api/auth/logout` | – (Cookie) | – | – , Cookie gelöscht | 204 |
| GET | `/api/auth/jwks` | – | – | JWK Set (öffentlicher Schlüssel) | 200 |

Das Cookie `refresh_token` ist `HttpOnly; Secure; SameSite=Strict; Path=/api/auth`.

## 2. catalog-service

| Methode | Pfad | Rolle | Request | Response | Status |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/catalog/items` | alle angemeldeten | – | `CatalogItemResponse[]` | 200 |
| GET | `/api/catalog/items/{code}` | alle angemeldeten | – | `CatalogItemResponse` | 200, 404 |
| PUT | `/api/catalog/items/{code}` | `ADMIN` | `{description, priceCents, validFrom, validTo, maxPerQuarter}` | `CatalogItemResponse` | 201 (neu), 200 (geändert), 400, 403 |

`PUT` ist idempotent und ressourcenorientiert: Der Code ist die fachliche ID, der Client bestimmt sie.

## 3. claim-service

| Methode | Pfad | Rolle | Request | Response | Status |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/claims` | `PRACTICE` | `{quarter, patientPseudonym}` | `ClaimResponse`, Header `Location` | 201, 400 |
| GET | `/api/claims?status=&page=&size=` | `PRACTICE`, `REVIEWER` | – | `PageResponse<ClaimResponse>`; Praxis sieht nur eigene, Prüfer nur nicht-Entwürfe (Standard `SUBMITTED`) | 200 |
| GET | `/api/claims/{id}` | `PRACTICE` (eigene), `REVIEWER` | – | `ClaimResponse` inkl. Historie | 200, 404 |
| POST | `/api/claims/{id}/items` | `PRACTICE` | `{serviceCode, quantity, treatmentDate}` | `ClaimResponse` | 201, 400, 404, 409 |
| DELETE | `/api/claims/{id}/items/{itemId}` | `PRACTICE` | – | `ClaimResponse` | 200, 404, 409 |
| POST | `/api/claims/{id}/submit` | `PRACTICE` | Header `Idempotency-Key` (Pflicht) | `ClaimResponse` | 200, 400, 404, 409, 422, 503 |
| POST | `/api/claims/{id}/decision` | `REVIEWER` | `{decision: APPROVED\|REJECTED, reason}` | `ClaimResponse` | 200, 400, 404, 409 |

`ClaimResponse`:

```json
{
  "id": "3b0e…",
  "practiceId": "praxis1",
  "patientPseudonym": "PSN-4711-AB",
  "quarter": "2026-Q4",
  "status": "SUBMITTED",
  "totalAmountCents": 2468,
  "version": 2,
  "items": [
    { "id": "…", "serviceCode": "03000", "quantity": 2, "treatmentDate": "2026-11-10", "frozenPriceCents": 1234 }
  ],
  "history": [
    { "from": null, "to": "DRAFT", "changedBy": "praxis1", "changedAt": "…", "reason": null },
    { "from": "DRAFT", "to": "SUBMITTED", "changedBy": "praxis1", "changedAt": "…", "reason": null }
  ]
}
```

Fremde Abrechnungen liefern 404 statt 403, damit die Existenz einer ID nicht verraten wird.

## 4. Fehlermodell (RFC 9457 ProblemDetail)

Alle Services antworten im Fehlerfall mit `Content-Type: application/problem+json`:

```json
{
  "type": "https://praxis-abrechnung.example/problems/plausibility-failed",
  "title": "Plausibility check failed",
  "status": 422,
  "detail": "2 rule(s) violated",
  "instance": "/api/claims/3b0e…/submit",
  "violations": [
    { "rule": "DATE_OUTSIDE_QUARTER", "itemId": "…", "message": "Treatment date 2026-09-30 is outside quarter 2026-Q4" }
  ]
}
```

| Status | `type` (Suffix) | Wann |
| --- | --- | --- |
| 400 | `validation-failed` | Bean Validation (`@Valid`), fehlender Header, ungültiges Format; Erweiterung `errors` |
| 401 | – | fehlendes/ungültiges Token |
| 403 | – | falsche Rolle |
| 404 | `not-found` | Ressource fehlt oder gehört nicht dem Benutzer |
| 409 | `invalid-state` / `concurrent-modification` | Statusübergang nicht erlaubt / Optimistic Lock |
| 422 | `plausibility-failed` | Regelverstöße beim Einreichen; Erweiterung `violations` |
| 429 | – | Rate Limit am Gateway |
| 503 | `catalog-unavailable` | Katalog nicht erreichbar, Header `Retry-After: 30` |

## 5. Versionierung

- **REST:** Pfade ohne Versionsnummer, solange nur abwärtskompatibel erweitert wird (neue optionale Felder). Eine inkompatible Änderung bekäme einen neuen Pfad `/api/v2/...`, der alte bliebe für eine Übergangszeit bestehen.
- **Ereignisse:** Feld `schemaVersion` im Umschlag. Consumer sind Tolerant Reader und ignorieren unbekannte Felder. Neue Felder → gleiche Version; Entfernen/Umbenennen → neue Version, Producer schreibt für eine Übergangszeit beide.

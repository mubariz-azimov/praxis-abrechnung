# ADR-0010: Keine Saga

## Kontext
Sagas koordinieren Geschäftsvorgänge, die mehrere Services verändern und bei Fehlern kompensiert werden müssen.

## Entscheidung
Keine Saga. Jeder Vorgang ändert genau ein Aggregat in genau einem Service: Einreichen und Entscheiden im claim-service, Katalogänderung im catalog-service. Die E-Mail ist eine Folgereaktion ohne Rückwirkung; schlägt sie fehl, wird die Entscheidung nicht zurückgenommen (Retry, DLT).

## Konsequenzen
- Lokale ACID-Transaktion plus Outbox genügt.
- Eine Saga wäre nötig, sobald z. B. eine Freigabe zusätzlich eine Zahlung im Abrechnungskonto der Praxis auslöst und bei Fehlschlag die Freigabe kompensiert werden müsste (Orchestrierung mit Zustandsautomat oder Choreografie über Ereignisse).

## Alternativen
- **Choreografierte Saga für Einreichen → Prüfung:** würde Komplexität ohne fachlichen Bedarf einführen.

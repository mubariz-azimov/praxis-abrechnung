# 01 – Anforderungsanalyse

> **Hinweis:** Die Domäne ist bewusst stark vereinfacht. Sie lehnt sich an die ambulante Abrechnung in Deutschland an (Praxis rechnet quartalsweise Leistungen bei einer Abrechnungsstelle ab), bildet aber weder EBM noch GOÄ, KV-Regeln oder echte Prüfalgorithmen nach. Ziel ist ein Demo-System, an dem sich Architektur- und Engineering-Entscheidungen zeigen lassen.

## 1. Ausgangslage und Ziel

Praxen erfassen ihre Abrechnungen heute (fiktiv) per Tabelle und schicken sie per Mail. Prüfer kontrollieren sie manuell gegen einen Leistungskatalog, der als PDF verteilt wird. Fehler fallen spät auf: falscher Preis, Leistung außerhalb des Quartals, zu oft abgerechnet.

Ziel ist ein kleines webbasiertes System, in dem

- Administratoren den Leistungskatalog pflegen,
- Praxen Abrechnungen erfassen und einreichen, wobei Plausibilitätsprüfungen sofort laufen,
- Prüfer eingereichte Abrechnungen freigeben oder ablehnen,
- die Praxis per E-Mail über die Entscheidung informiert wird.

## 2. Stakeholder und Rollen

| Stakeholder | Rolle im System | Interesse |
| --- | --- | --- |
| Praxis (Ärztin/Arzt, MFA) | `PRACTICE` | Schnell und fehlerfrei abrechnen, Status sehen |
| Prüfer der Abrechnungsstelle | `REVIEWER` | Nur plausible Abrechnungen prüfen, nachvollziehbar entscheiden |
| Administrator | `ADMIN` | Katalog aktuell halten (Preise, Gültigkeiten) |
| Datenschutzbeauftragte/r | – | Keine unnötigen Patientendaten, Nachvollziehbarkeit |
| Betrieb | – | Einfache Fehlersuche, stabile Deployments |

## 3. Scope

**Im Scope**

- Login mit drei Rollen, Token-basierte Sitzung
- Pflege des Leistungskatalogs (anlegen, ändern, lesen)
- Abrechnung anlegen, Positionen hinzufügen/entfernen, einreichen
- Plausibilitätsprüfung beim Einreichen, Preis-Einfrieren
- Freigabe/Ablehnung durch Prüfer, Statushistorie (Audit-Trail)
- E-Mail-Benachrichtigung der Praxis

**Außerhalb des Scopes**

- Echte Abrechnungsregeln (EBM/GOÄ), Budgets, Fallzählung
- Stammdatenverwaltung für Praxen und Benutzer (Demo-Benutzer sind fest angelegt)
- Korrektur und erneutes Einreichen abgelehnter Abrechnungen
- Export an echte Abrechnungsstellen, Zahlungsabwicklung
- Mandantenfähigkeit, Mehrsprachigkeit

## 4. User Stories

| ID | Als … | möchte ich … | damit … |
| --- | --- | --- | --- |
| US-01 | Admin | eine Katalogposition anlegen oder ändern | Praxen mit aktuellen Preisen abrechnen |
| US-02 | Praxis | eine Abrechnung für ein Quartal und einen pseudonymisierten Patienten anlegen | ich Leistungen erfassen kann |
| US-03 | Praxis | Positionen hinzufügen und entfernen, solange die Abrechnung ein Entwurf ist | ich Fehler vor dem Einreichen korrigiere |
| US-04 | Praxis | die Abrechnung einreichen und Prüffehler sofort sehen | ich nichts Unplausibles einreiche |
| US-05 | Prüfer | eingereichte Abrechnungen seitenweise mit ihren Positionen sehen | ich effizient prüfen kann |
| US-06 | Prüfer | eine Abrechnung freigeben oder mit Begründung ablehnen | die Entscheidung nachvollziehbar ist |
| US-07 | Praxis | per E-Mail über die Entscheidung informiert werden | ich nicht ständig nachsehen muss |
| US-08 | Praxis | meine Abrechnungen mit Status und Gesamtbetrag sehen | ich den Überblick behalte |

### Akzeptanzkriterien (Auswahl)

**US-04 Einreichen – erfolgreich**

- *Given* ein Entwurf für `2026-Q4` mit Position `03000`, Menge 1, Behandlungsdatum `2026-11-10`
- *And* `03000` ist im Katalog am `2026-11-10` gültig mit Preis 12,34 €
- *When* die Praxis die Abrechnung einreicht
- *Then* ist der Status `SUBMITTED`, der Preis der Position ist auf 12,34 € eingefroren und der Gesamtbetrag 12,34 €
- *And* die Statushistorie enthält `DRAFT → SUBMITTED` mit Benutzer und Zeitpunkt

**US-04 Einreichen – Plausibilitätsfehler**

- *Given* ein Entwurf für `2026-Q4` mit einer Position mit Behandlungsdatum `2026-09-30`
- *When* die Praxis einreicht
- *Then* antwortet das System mit HTTP 422 und nennt die verletzte Regel pro Position
- *And* die Abrechnung bleibt `DRAFT`

**US-04 Einreichen – doppelt gesendet**

- *Given* die Praxis hat mit `Idempotency-Key: abc` erfolgreich eingereicht
- *When* der Client denselben Request mit demselben Schlüssel wiederholt (z. B. nach Timeout)
- *Then* erhält er dieselbe erfolgreiche Antwort, ohne dass erneut geprüft oder ein zweiter Historieneintrag geschrieben wird

**US-06 Entscheidung – gleichzeitig**

- *Given* eine eingereichte Abrechnung
- *When* zwei Prüfer sie gleichzeitig entscheiden
- *Then* gewinnt genau eine Entscheidung, die andere erhält HTTP 409

**US-06 Ablehnung ohne Begründung**

- *When* ein Prüfer ohne Begründung ablehnt
- *Then* antwortet das System mit HTTP 400 und der Status bleibt `SUBMITTED`

**US-07 E-Mail genau einmal**

- *Given* das Ereignis „Abrechnung entschieden“ wird (z. B. nach einem Neustart) doppelt zugestellt
- *Then* erhält die Praxis genau eine E-Mail

## 5. Funktionale Anforderungen

| ID | Anforderung |
| --- | --- |
| FR-01 | Benutzer melden sich mit Benutzername und Passwort an und erhalten ein kurzlebiges Access-Token und ein Refresh-Token. |
| FR-02 | Das Refresh-Token wird bei jeder Nutzung rotiert. Die Wiederverwendung eines bereits genutzten Tokens sperrt die gesamte Token-Familie. |
| FR-03 | Logout sperrt das Refresh-Token und löscht das Cookie. |
| FR-04 | Ein Admin legt Katalogpositionen an oder ändert sie (Code, Beschreibung, Preis in Cent, gültig von/bis, Höchstmenge pro Quartal). |
| FR-05 | Jede Katalogänderung wird als Ereignis veröffentlicht. |
| FR-06 | Eine Praxis legt eine Abrechnung für ein Quartal (`JJJJ-Qn`) und eine Patienten-Pseudonym-ID an. |
| FR-07 | Positionen (Code, Menge ≥ 1, Behandlungsdatum) können nur im Status `DRAFT` hinzugefügt oder entfernt werden. |
| FR-08 | Einreichen ist nur mit mindestens einer Position möglich. |
| FR-09 | Beim Einreichen prüft das System: Code existiert, Behandlungsdatum liegt im Quartal, Katalogposition ist am Behandlungsdatum gültig, Summe der Menge pro Code ≤ Höchstmenge pro Quartal. |
| FR-10 | Bei erfolgreicher Prüfung wird der Preis jeder Position zum Behandlungsdatum eingefroren; der Status wird `SUBMITTED`. |
| FR-11 | Der Gesamtbetrag ist die Summe aus eingefrorenem Preis × Menge. |
| FR-12 | Einreichen ist mit einem `Idempotency-Key` wiederholbar, ohne doppelte Wirkung. |
| FR-13 | Prüfer sehen eingereichte Abrechnungen seitenweise inklusive Positionen. |
| FR-14 | Prüfer geben eine eingereichte Abrechnung frei oder lehnen sie mit Pflichtbegründung ab. |
| FR-15 | Statusübergänge sind nur `DRAFT → SUBMITTED → APPROVED/REJECTED`. |
| FR-16 | Jeder Statuswechsel wird mit Benutzer, Zeitpunkt, alt, neu und Begründung protokolliert. |
| FR-17 | Nach einer Entscheidung erhält die Praxis genau eine E-Mail. |
| FR-18 | Praxen sehen nur ihre eigenen Abrechnungen. |
| FR-19 | Ist der Katalog-Service beim Einreichen nicht erreichbar und fehlt ein Code in der lokalen Kopie, antwortet das System mit HTTP 503 und `Retry-After`. |

## 6. Nicht-funktionale Anforderungen

| ID | Kategorie | Anforderung | Messung / Nachweis |
| --- | --- | --- | --- |
| NFR-01 | Antwortzeit | 95 % der Lese- und Schreib-Requests < 300 ms, Einreichen < 800 ms bei ≤ 20 Positionen | Metriken `http.server.request.duration` in Grafana |
| NFR-02 | Verfügbarkeit | Einreichen funktioniert auch, wenn der Katalog-Service ausfällt, solange die Codes in der lokalen Kopie vorhanden sind | Demo: Katalog-Service stoppen |
| NFR-03 | Entkopplung | Ein Ausfall von Mailserver oder Kafka blockiert keine Prüferentscheidung | Outbox, asynchrone Zustellung |
| NFR-04 | Sicherheit | Access-Token ≤ 5 min gültig, RS256 signiert; Refresh-Token nur als HttpOnly/Secure/SameSite-Cookie, nur gehasht gespeichert | Tests in auth-service |
| NFR-05 | Sicherheit | Jeder Service prüft das JWT selbst (Defense in Depth), Rollen werden pro Endpunkt geprüft | `@WebMvcTest`-Tests je Rolle |
| NFR-06 | Missbrauchsschutz | Rate-Limit pro Benutzer am Gateway (Standard: 20 Requests/s, Burst 40), Überschreitung → HTTP 429 | Gateway-Test |
| NFR-07 | Datenschutz (DSGVO) | Es werden keine Klardaten von Patienten gespeichert, nur eine Pseudonym-ID (Datenminimierung, Art. 5 Abs. 1 lit. c DSGVO). E-Mails enthalten keine Patientendaten. | Datenmodell, Code-Review |
| NFR-08 | Nachvollziehbarkeit | Jeder Statuswechsel ist mit Benutzer und Zeitpunkt unveränderlich protokolliert | Tabelle `claim_status_history` |
| NFR-09 | Konsistenz | Keine Dual Writes: Zustandsänderung und Ereignis werden in einer DB-Transaktion geschrieben; Zustellung mindestens einmal, Verarbeitung idempotent | Outbox, Integrationstests |
| NFR-10 | Wartbarkeit | Architekturregeln (Abhängigkeitsrichtung, keine Paketzyklen) werden automatisch geprüft | ArchUnit-Tests im Build |
| NFR-11 | Beobachtbarkeit | Logs, Metriken und Traces aller Services zentral in Grafana; ein Trace reicht vom Gateway über Kafka bis zum Notification-Service; jede Logzeile enthält die Trace-ID | Demo in Grafana Tempo/Loki |
| NFR-12 | Betrieb | Health-, Readiness- und Liveness-Endpunkte; Graceful Shutdown ≤ 20 s; Rolling Updates ohne Downtime | Actuator, K8s-Probes |
| NFR-13 | Skalierbarkeit | claim-service läuft mit 2 Replikas; der Outbox-Relay ist dafür sicher | `FOR UPDATE SKIP LOCKED` |
| NFR-14 | Lieferfähigkeit | Jeder Push baut und testet alle Services; Images tragen den Commit-SHA; kritische CVEs brechen den Build | GitHub Actions, Trivy |

## 7. Annahmen und Vereinfachungen

- Ein Benutzer mit Rolle `PRACTICE` entspricht genau einer Praxis; die Praxis-ID ist der Benutzername.
- Die Patienten-Pseudonym-ID wird außerhalb des Systems erzeugt (z. B. im Praxisverwaltungssystem). Das System prüft nur das Format.
- Preise sind in Euro-Cent, ohne Punktwerte, Zuschläge oder Steuern.
- Die Höchstmenge pro Quartal gilt pro Abrechnung, nicht über alle Abrechnungen einer Praxis hinweg.
- Eine abgelehnte Abrechnung ist endgültig; Korrekturen erfolgen über eine neue Abrechnung.
- Demo-Benutzer und -Passwörter sind fest angelegt und nur für lokale Umgebungen gedacht.

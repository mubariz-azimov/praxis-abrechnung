# 09 – Bewusst weggelassen

Ein echtes System bräuchte mehr. Die Demo lässt Folgendes bewusst weg, damit jedes gezeigte Konzept klein und erklärbar bleibt.

| Thema | Warum weggelassen |
| --- | --- |
| Schema Registry (Avro/Protobuf) | JSON mit `schemaVersion` und Tolerant Reader reicht für zwei Ereignistypen. |
| Kafka-Cluster mit Replikation (RF 3, `min.insync.replicas`) | Ein Broker genügt lokal; Ausfallsicherheit des Brokers ist nicht Thema der Demo. |
| Saga für mehrstufige Workflows | Kein Vorgang ändert mehrere Services (ADR-0010). |
| Consumer-Driven Contract Tests (Pact, Spring Cloud Contract) | Wichtig bei mehreren Teams; hier ein Repository, Integrationstests decken die Ereignisse ab. |
| CQRS-Read-Models | Prüferliste wird per Zwei-Query-Ansatz direkt aus dem Schreibmodell gelesen. |
| HA-Datenbanken, Backups, Point-in-Time-Recovery | Infrastruktur-Thema, ein Container genügt. |
| Secrets Manager (Vault, External Secrets) | K8s-Secrets und Umgebungsvariablen zeigen das Prinzip „keine Secrets im Repo“. |
| Vollständiges DSGVO-Konzept (VVT, DSFA, Löschkonzept, Auskunft) | Gezeigt wird nur Datenminimierung per Pseudonym. |
| Nicht-blockierende Retry-Topics (`@RetryableTopic`) | Blockierende Retries pausieren die Partition für ca. 7 s; bei wenig Last vertretbar und einfacher zu erklären. |
| Outbox-Aufräumjob | Veröffentlichte Zeilen bleiben liegen; produktiv: Löschen nach N Tagen. |
| Gnadenfrist bei Refresh-Token-Rotation | Gleichzeitige Refreshs aus zwei Tabs sperren die Familie (ADR-0006). |
| `If-Match`/ETag für Lost-Update-Schutz über HTTP | Optimistic Locking schützt gleichzeitige Transaktionen; ein Versions-Header für „Stand beim Anzeigen“ wäre die nächste Stufe. |
| Event Sourcing | Statushistorie als Audit-Trail genügt. |
| Service Mesh, mTLS zwischen Services | Netzwerk im Cluster gilt als vertrauenswürdig; Defense in Depth über JWT. |
| Eureka / clientseitiges Load Balancing | Plattform übernimmt das (ADR-0005). |
| Mandantenfähigkeit, Praxis-Stammdaten, Benutzerverwaltung | Feste Demo-Benutzer. |
| Korrektur abgelehnter Abrechnungen | Würde den Zustandsautomaten erweitern, ohne ein neues Konzept zu zeigen. |
| Persistente Observability-Daten, Alerting | `otel-lgtm` ist ein Demo-Container. |
| Ingress-Controller und TLS im kind-Cluster | Zugriff per `kubectl port-forward`. |
| Produktive Rate-Limits pro Rolle/Endpunkt | Ein Limit pro Benutzer zeigt das Prinzip. |

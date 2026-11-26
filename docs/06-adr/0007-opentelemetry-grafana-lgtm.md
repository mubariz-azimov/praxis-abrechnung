# ADR-0007: OpenTelemetry mit Grafana LGTM

## Kontext
Bei fünf Services und Kafka muss sich ein Request über Prozessgrenzen verfolgen lassen. Logs, Metriken und Traces sollen an einer Stelle liegen.

## Entscheidung
Jedes Service-Image enthält den **OpenTelemetry Java Agent**. Er instrumentiert HTTP, JDBC, Kafka und Logback ohne Code-Änderung und exportiert Logs, Metriken und Traces per OTLP an den Container `grafana/otel-lgtm` (Grafana, Loki, Tempo, Mimir/Prometheus). Logzeilen enthalten `trace_id` und `span_id` über den MDC.

Im Code gibt es genau eine bewusste Stelle mit OpenTelemetry-API: Der Outbox-Relay speichert beim Schreiben den W3C-`traceparent` und setzt ihn beim Senden fort.

## Konsequenzen
- Herstellerneutral (OTLP); Backend austauschbar.
- Ein Container für die Demo; nicht für Produktion gedacht (keine Persistenz, kein HA).
- Agent erhöht Startzeit und Speicherbedarf leicht.

## Alternativen
- **Micrometer Tracing + Prometheus + Zipkin:** mehr Code-Abhängigkeiten, mehrere Container.
- **Elastic/ELK:** schwerer, primär Logs.

# Kubernetes (kind)

```
k8s/
├── kind-config.yaml           # Cluster "praxis", ein Knoten
├── base/                      # Kustomize-Base, umgebungsneutral
│   ├── infra/                 # PostgreSQL, Redis, Kafka, Mailpit, otel-lgtm (je 1 Replika, Demo)
│   └── apps/                  # 5 Services + Frontend, ConfigMap app-config
└── overlays/kind/             # Namespace, Image-Tags, Secrets (generiert, nicht im Git)
```

## Start und Stopp

```bash
./scripts/kind-up.sh      # Cluster, Secrets, Images bauen und laden, deployen, auf Rollout warten
./scripts/smoke-test.sh   # Login und Katalog über das Gateway
./scripts/kind-down.sh    # Cluster löschen
```

`kind-up.sh` erzeugt beim ersten Lauf `overlays/kind/secrets.env` (zufällige DB-Passwörter) und ein RSA-Schlüsselpaar für den auth-service. Beides ist in `.gitignore`; Kustomize macht daraus die Secrets `app-secrets` und `auth-keys`.

Zugriff per Port-Forward (kein Ingress, siehe docs/09):

```bash
kubectl -n praxis port-forward svc/frontend 3000:8080
kubectl -n praxis port-forward svc/otel-lgtm 3001:3000
kubectl -n praxis port-forward svc/mailpit 8025:8025
```

## Was die Manifeste zeigen

| Thema | Umsetzung |
| --- | --- |
| Service Discovery, Load Balancing | `Service` pro Deployment, Aufruf per DNS-Name (`http://claim-service:8083`), kein Eureka (ADR-0005) |
| 2 Replikas | `claim-service`: zwei Pods teilen sich Requests; der Outbox-Relay läuft in beiden, `SKIP LOCKED` verhindert doppeltes Senden |
| Probes | `startupProbe` (JVM-Start), `livenessProbe`, `readinessProbe` auf Actuator |
| Rolling Update | `maxUnavailable: 0`, `maxSurge: 1`, `preStop: sleep 5` plus Graceful Shutdown |
| Ressourcen | Requests und Limits pro Container; JVM nutzt 75 % des Limits |
| Konfiguration | `ConfigMap app-config` (envFrom), Secrets per `secretKeyRef` |
| Stolperfalle | `enableServiceLinks: false`: sonst setzt Kubernetes `KAFKA_PORT=tcp://…` in den Kafka-Container, den das Image als Kafka-Einstellung liest |

Rollback: `kubectl -n praxis rollout undo deployment/claim-service`.

Beim ersten Start sind 2-3 Neustarts der Java-Pods normal: Sie starten schneller als PostgreSQL, Flyway bekommt keine Verbindung, Kubernetes startet sie neu, bis die Datenbank bereit ist. Ein `initContainer`, der auf PostgreSQL wartet, würde das vermeiden; für die Demo ist die Selbstheilung das anschaulichere Verhalten.

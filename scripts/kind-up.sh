#!/usr/bin/env bash
# Creates a local kind cluster and deploys the whole system into namespace "praxis".
# Needs: docker, kind, kubectl, openssl.
set -euo pipefail
cd "$(dirname "$0")/.."

CLUSTER=praxis
OVERLAY=k8s/overlays/kind
SERVICES=(api-gateway auth-service catalog-service claim-service notification-service frontend)

if ! kind get clusters | grep -qx "$CLUSTER"; then
  kind create cluster --config k8s/kind-config.yaml
fi

# Secrets are generated locally with random values and never committed.
if [ ! -f "$OVERLAY/secrets.env" ]; then
  for key in POSTGRES_PASSWORD AUTH_DB_PASSWORD CATALOG_DB_PASSWORD CLAIM_DB_PASSWORD NOTIFICATION_DB_PASSWORD; do
    echo "$key=$(openssl rand -hex 16)"
  done > "$OVERLAY/secrets.env"
fi
# Fixed signing key for the auth-service (survives pod restarts, unlike the generated fallback).
if [ ! -f "$OVERLAY/private.pem" ]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$OVERLAY/private.pem" 2>/dev/null
  openssl pkey -in "$OVERLAY/private.pem" -pubout -out "$OVERLAY/public.pem"
fi

echo "Building images ..."
docker compose build "${SERVICES[@]}"
for service in "${SERVICES[@]}"; do
  docker tag "praxis-abrechnung-$service" "praxis-abrechnung/$service:dev"
  kind load docker-image "praxis-abrechnung/$service:dev" --name "$CLUSTER"
done

echo "Deploying ..."
# The load restrictor allows the shared Postgres init script from infra/ (same file as Docker Compose).
kubectl kustomize --load-restrictor=LoadRestrictionsNone "$OVERLAY" | kubectl apply -f -
for deployment in $(kubectl -n praxis get deployments -o name); do
  kubectl -n praxis rollout status "$deployment" --timeout=10m
done

cat <<'MSG'

Ready. Open the system with port-forwards (one terminal each):
  kubectl -n praxis port-forward svc/frontend 3000:8080     -> http://localhost:3000
  kubectl -n praxis port-forward svc/otel-lgtm 3001:3000    -> Grafana
  kubectl -n praxis port-forward svc/mailpit 8025:8025      -> Mailpit
Smoke test: ./scripts/smoke-test.sh
MSG

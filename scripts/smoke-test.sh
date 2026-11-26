#!/usr/bin/env bash
# Logs in through the gateway inside the kind cluster and reads the catalogue.
set -euo pipefail

PORT=18080
kubectl -n praxis port-forward svc/api-gateway "$PORT:8080" >/dev/null 2>&1 &
FORWARD_PID=$!
trap 'kill $FORWARD_PID 2>/dev/null || true' EXIT
for _ in $(seq 1 30); do curl -s "localhost:$PORT/actuator/health" >/dev/null && break; sleep 1; done

TOKEN=$(curl -sf -H 'Content-Type: application/json' -d '{"username":"praxis1","password":"praxis1-demo"}' \
  "localhost:$PORT/api/auth/login" | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
ITEMS=$(curl -sf -H "Authorization: Bearer $TOKEN" "localhost:$PORT/api/catalog/items")

echo "$ITEMS" | grep -q '"code":"03000"' || { echo "Smoke test FAILED: catalogue not readable"; exit 1; }
echo "Smoke test OK: login and catalogue via gateway work."

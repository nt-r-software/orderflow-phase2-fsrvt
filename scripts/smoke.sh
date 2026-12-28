#!/usr/bin/env bash
# End-to-end check of a running stack: order, replay, then event delivery. Needs curl.
set -euo pipefail
BASE=${BASE_URL:-http://localhost:8080}
fail() { echo "SMOKE FAILED: $*" >&2; exit 1; }
field() { grep -o "\"$1\":[0-9]*" | cut -d: -f2; }

for _ in $(seq 60); do curl -fs "$BASE/actuator/health" >/dev/null && break; sleep 2; done
curl -fs "$BASE/actuator/health" | grep -q UP || fail "app is not healthy"
curl -fs "$BASE/api/products" | grep -q CAP-CLAY-U || fail "demo catalogue missing"

before=$(curl -fs "$BASE/api/pipeline" | field pickingTickets)
key="smoke-$(date +%s)-$RANDOM"
body='{"customerName":"Smoke Test","lines":[{"sku":"CAP-CLAY-U","quantity":1}]}'
post() { curl -s -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' -H "Idempotency-Key: $key" -d "$body" "$BASE/api/orders"; }

[ "$(post)" = 201 ] || fail "order not created (demo stock used up? docker compose down -v)"
[ "$(post)" = 200 ] || fail "retry was not replayed"

for _ in $(seq 30); do
  after=$(curl -fs "$BASE/api/pipeline" | field pickingTickets)
  [ "$after" -gt "$before" ] && { echo "SMOKE OK: order placed, retry replayed, OrderPlaced consumed"; exit 0; }
  sleep 1
done
fail "event never reached the consumer"

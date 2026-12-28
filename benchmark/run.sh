#!/usr/bin/env bash
# Usage:  RATES="1000 2000 4000" RUNS=3 benchmark/run.sh
#         RESULTS=benchmark/results-sweep benchmark/run.sh      (results dir must be under benchmark/)
set -euo pipefail
cd "$(dirname "$0")/.."

RATES="${RATES:-1000}"
RUNS="${RUNS:-3}"
RESULTS="${RESULTS:-benchmark/results}"
RESULTS_IN_CONTAINER="/bench/${RESULTS#benchmark/}"
NETWORK="$(basename "$PWD")_default"
mkdir -p "$RESULTS"

[ -s benchmark/codes.txt ] || { echo "benchmark/codes.txt is missing: run the seeding step first"; exit 1; }

wait_healthy() { until curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; do sleep 2; done; }
psql_exec() { docker compose exec -T postgres psql -U admin -d url-shortener -At -c "$1"; }

for rate in $RATES; do
  for run in $(seq 1 "$RUNS"); do
    # alternate the order so slow drift (heat, background load) cannot favour one mode
    modes=$([ $((run % 2)) -eq 1 ] && echo "off on" || echo "on off")
    for mode in $modes; do
      enabled=$([ "$mode" = on ] && echo true || echo false)
      name="cache-$mode-rate$rate-run$run"
      echo "--------------- $name ---------------"

      APP_RATELIMIT_ENABLED=false APP_CACHE_ENABLED=$enabled docker compose up -d --force-recreate app >/dev/null
      wait_healthy
      sleep 5

      docker compose exec -T redis redis-cli flushall >/dev/null
      docker compose exec -T redis redis-cli config resetstat >/dev/null
      psql_exec "update urls set click_count = 0 where original_url like 'https://example.com/benchmark/%';" >/dev/null

      set +e
      docker run --rm -t --user "$(id -u):$(id -g)" --network "$NETWORK" \
        -e BASE_URL=http://app:8080 -e RATE="$rate" \
        -v "$PWD/benchmark:/bench" \
        grafana/k6 run --summary-export "$RESULTS_IN_CONTAINER/$name.json" /bench/redirects.js 2>&1
      status=${PIPESTATUS[0]}
      set -e

      if [ "$status" -ne 0 ]; then
        echo "!!! $name FAILED ITS THRESHOLDS (drops or failures in the measure window): do not use this run" \
          | tee -a "$RESULTS/INVALID.txt"
      fi

      sleep 3   # let the async click queue drain
      echo "redis:  $(docker compose exec -T redis redis-cli info stats | tr -d '\r' | grep -E 'keyspace_(hits|misses)' | tr '\n' ' ')"
      echo "redis keys cached: $(docker compose exec -T redis redis-cli dbsize | tr -d '\r')"
      echo "clicks recorded in Postgres: $(psql_exec "select coalesce(sum(click_count),0) from urls where original_url like 'https://example.com/benchmark/%';")"
      echo "click queue overflows: $(docker compose logs app 2>/dev/null | grep -c 'queue is full' || true)"
    done
  done
done

echo "Restoring normal settings..."
docker compose up -d --force-recreate app
echo "Done. Raw results are in $RESULTS (check for INVALID.txt)"

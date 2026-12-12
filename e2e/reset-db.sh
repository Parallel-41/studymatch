#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
docker compose down -v
docker compose up -d mysql
for attempt in $(seq 1 30); do
  if docker compose exec -T mysql mysqladmin ping -h localhost -uroot -proot --silent >/dev/null 2>&1; then
    exit 0
  fi
  sleep 1
done
echo "Database did not become ready" >&2
exit 1

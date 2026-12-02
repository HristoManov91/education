#!/usr/bin/env bash
# Real Redis proof in an isolated disposable Docker container, no published port.
set -euo pipefail
name=$(docker run --rm -d --network none redis:8.10.2)
trap 'docker rm -f "$name" >/dev/null 2>&1 || true' EXIT
cli() { docker exec "$name" redis-cli --raw "$@"; }
for i in {1..30}; do
  if [[ "$(cli PING 2>/dev/null || true)" == PONG ]]; then break; fi
  sleep 1
done
[[ "$(cli PING)" == PONG ]]
[[ "$(cli SET sec02:public demo)" == OK ]]
[[ "$(cli SET sec02:private fixture)" == OK ]]
# User lives only in this container; password is a synthetic fixture.
[[ "$(cli ACL SETUSER sec02 reset on '>local-sec02-only' '~sec02:public' +get)" == OK ]]
as_runtime() { docker exec -e REDISCLI_AUTH=local-sec02-only "$name" redis-cli --raw --user sec02 "$@" 2>&1; }
[[ "$(as_runtime GET sec02:public)" == demo ]]
# redis-cli may return zero for server errors, assert response content.
[[ "$(as_runtime GET sec02:private)" == *NOPERM* ]]
[[ "$(as_runtime SET sec02:public changed)" == *NOPERM* ]]
[[ "$(as_runtime ACL LIST)" == *NOPERM* ]]
[[ "$(cli GET sec02:public)" == demo ]]
echo 'Redis ACL: allowed read, denied other key/write/admin; data unchanged'

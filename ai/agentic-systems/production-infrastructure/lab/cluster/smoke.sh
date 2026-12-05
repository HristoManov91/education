#!/usr/bin/env bash
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
context=kind-education-aig
k() { kubectl --context "$context" "$@"; }
# Guard against deploying into a non-disposable cluster.
kind get clusters | grep -Fx education-aig
k cluster-info
test "$(k config view --minify -o jsonpath='{.current-context}')" = "$context"
if k get namespace aig >/dev/null 2>&1; then echo "Refusing existing lab namespace"; exit 1; fi
# CNI install only on explicitly disposable kind cluster, pinned tagged upstream manifest.
k apply -f https://raw.githubusercontent.com/projectcalico/calico/v3.32.3/manifests/calico.yaml
k -n kube-system rollout status daemonset/calico-node --timeout=300s
k -n kube-system rollout status deployment/calico-kube-controllers --timeout=300s
k wait --for=condition=Ready node --all --timeout=300s
k -n kube-system rollout status deployment/coredns --timeout=180s
docker build -f "$here/Dockerfile" -t education-aig-fixture:dev "$here/.."
kind load docker-image education-aig-fixture:dev --name education-aig
k apply -f "$here/namespace.yaml"
k -n aig create configmap gateway-config --from-file="$here/gateway.yaml" --from-file="$here/openapi.json"
# Ephemeral random gateway session key; never committed or printed.
k -n aig create secret generic gateway-session --from-literal=key="$(openssl rand -hex 32)"
k apply -f "$here/workloads.yaml"
for d in fixture agent gateway; do k -n aig rollout status deployment/"$d" --timeout=180s; done
probe() { k -n aig exec deployment/agent -- java -cp /app/classes bg.hristomanov.education.aig.Probe "$@"; }
backend() { k -n aig exec deployment/fixture -- java -cp /app/classes bg.hristomanov.education.aig.Probe "$@"; }
ip="$(k -n aig get pod -l app=fixture -o jsonpath='{.items[0].status.podIP}')"
direct="http://$ip:8080/read"
gateway="http://gateway.aig.svc.cluster.local:8080"
probe "$direct" GET 200 '"value":42'
probe "$gateway/read" GET 200 '"value":42'
probe no-token
test "$(k auth can-i get secrets -n aig --as=system:serviceaccount:aig:agent 2>/dev/null || true)" = no
echo "BASELINE_AND_RBAC_PASS"
k apply -f "$here/policies.yaml"
# Wait for positive/negative control, then independently repeat both.
passed=0
for i in $(seq 1 12); do
  if probe "$direct" GET blocked && probe "$gateway/read" GET 200 '"value":42'; then passed=1; break; fi
  sleep 2
done
test "$passed" -eq 1
probe "$direct" GET blocked
probe "$gateway/read" GET 200 '"value":42'
probe "$gateway/write" POST 403
backend http://127.0.0.1:8080/effects GET 200 '"effects":0'
echo "L4_L7_EFFECT_PASS"
# Privileged diagnostic tunnel, separate from the CNI assertions above.
k -n aig port-forward --address 127.0.0.1 deployment/gateway 13000:3000 >"$here/port-forward.log" 2>&1 &
pf=$!
trap 'kill "$pf" 2>/dev/null || true; wait "$pf" 2>/dev/null || true' EXIT
for i in $(seq 1 40); do
  kill -0 "$pf"
  if grep -q 'Forwarding from 127.0.0.1:13000' "$here/port-forward.log"; then break; fi
  sleep 1
done
python3 "$here/mcp_check.py" http://127.0.0.1:13000/mcp
backend http://127.0.0.1:8080/effects GET 200 '"effects":0'
echo "AIG_CLUSTER_PASS"

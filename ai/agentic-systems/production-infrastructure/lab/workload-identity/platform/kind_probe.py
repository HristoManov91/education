"""Real projected Kubernetes SA token and TokenReview, disposable kind only."""
import base64
import json
import subprocess
import time

CONTEXT = "kind-education-wif"
NS = "wif-fixture"
AUD = "llm-federation.example.test"
SUBJECT = "system:serviceaccount:wif-fixture:reporting"


def kubectl(*args, data=None, check=True):
    # Never include credentials in a raised process exception or diagnostic output.
    p = subprocess.run(["kubectl", "--context", CONTEXT, *args], input=data,
                       text=True, capture_output=True, timeout=90)
    if check and p.returncode:
        raise RuntimeError("kubectl fixture step failed: " + args[0])
    return p


def check(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def review(token, audience):
    request = {
        "apiVersion": "authentication.k8s.io/v1", "kind": "TokenReview",
        "spec": {"token": token, "audiences": [audience]},
    }
    result = kubectl("create", "-f", "-", "-o", "json", data=json.dumps(request))
    return json.loads(result.stdout)["status"]


def main():
    current = subprocess.run(["kubectl", "config", "current-context"], capture_output=True,
                             text=True, check=True).stdout.strip()
    check(current == CONTEXT, "refusing non-fixture cluster")
    check(kubectl("get", "namespace", NS, check=False).returncode != 0,
          "refusing existing namespace")
    kubectl("create", "namespace", NS)
    try:
        kubectl("-n", NS, "create", "serviceaccount", "reporting")
        pod = {
            "apiVersion": "v1", "kind": "Pod",
            "metadata": {"name": "reporting", "namespace": NS},
            "spec": {
                "serviceAccountName": "reporting", "automountServiceAccountToken": False,
                "restartPolicy": "Never",
                "securityContext": {"runAsNonRoot": True, "runAsUser": 65534,
                                    "seccompProfile": {"type": "RuntimeDefault"}},
                "containers": [{
                    "name": "probe", "image": "busybox:1.37.0",
                    "command": ["sleep", "600"],
                    "securityContext": {"allowPrivilegeEscalation": False,
                                        "readOnlyRootFilesystem": True,
                                        "capabilities": {"drop": ["ALL"]}},
                    "resources": {"requests": {"cpu": "10m", "memory": "16Mi"},
                                  "limits": {"cpu": "100m", "memory": "32Mi"}},
                    "volumeMounts": [{"name": "identity", "mountPath": "/var/run/identity", "readOnly": True}],
                }],
                "volumes": [{"name": "identity", "projected": {"sources": [
                    {"serviceAccountToken": {"path": "token", "audience": AUD,
                                              "expirationSeconds": 600}}
                ]}}],
            },
        }
        kubectl("create", "-f", "-", data=json.dumps(pod))
        kubectl("-n", NS, "wait", "--for=condition=Ready", "pod/reporting", "--timeout=80s")
        token = kubectl("-n", NS, "exec", "reporting", "--", "cat", "/var/run/identity/token").stdout.strip()
        parts = token.split(".")
        check(len(parts) == 3, "projected credential is not a JWT")
        claims = json.loads(base64.urlsafe_b64decode(parts[1] + "=" * (-len(parts[1]) % 4)))
        check(claims.get("sub") == SUBJECT, "wrong projected subject")
        check(claims.get("aud") == [AUD], "wrong projected audience")
        check(isinstance(claims.get("exp"), int) and claims["exp"] > time.time(), "expired projected token")
        uid = kubectl("-n", NS, "get", "pod", "reporting", "-o", "jsonpath={.metadata.uid}").stdout
        check(claims["kubernetes.io"]["pod"]["uid"] == uid, "token not bound to actual pod")
        ok = review(token, AUD)
        check(ok.get("authenticated") is True and ok["user"]["username"] == SUBJECT
              and AUD in ok.get("audiences", []), "TokenReview did not authenticate expected audience/subject")
        check(review(token, "wrong-audience.example.test").get("authenticated") is not True,
              "wrong audience accepted")
        no_default = kubectl("-n", NS, "exec", "reporting", "--", "test", "!", "-e",
                             "/var/run/secrets/kubernetes.io/serviceaccount/token", check=False)
        check(no_default.returncode == 0, "unexpected default API credential")
        print("AI_S40_KUBERNETES_PROJECTED_TOKEN_PASS bound subject, audience and Pod UID; wrong audience denied")
    finally:
        kubectl("delete", "namespace", NS, "--wait=false", check=False)


if __name__ == "__main__":
    main()

# reShapr 1.1.0 — opt-in manual gateway exercise

**Manual-only reShapr runtime.** The automated four tests run only our local HTTP/OpenAPI fixture. They do not prove gateway imports, filtering or MCP calls. No live model or paid request is needed.

Source reviewed at [tag 1.1.0, exact commit bd55008a322e56f7d2dac7e96cadc7211e5c09a9](https://github.com/reshaprio/reshapr/tree/bd55008a322e56f7d2dac7e96cadc7211e5c09a9). Upstream root POM blob 41bb5e5e4c651c3a2edaa368f77964ae611f19fd; Compose source blob 0037809b19b81962817c65914681051abfdfd27e. The pinned Compose source itself uses nightly image tags and default developer credentials/host ports: **do not run it unmodified**. The official CLI supports a release pin; current documentation can describe versions after 1.1.0. Verify installed CLI help and exact release image versions/digests before running. Pin is not a production-security or latest-version recommendation.

## 1. Independent fixture

```bash
cd ai/agentic-systems/lab/agent-ready-api/reshapr-manual
python3 test_fixture.py
```

[OpenAPI 3.0.3](openapi.json) has two read operations and one intentionally forbidden canary. [Backend](read_fixture.py) has no write logic; direct POST/PUT/PATCH/DELETE always returns 403. No real secrets, data or service.

## 2. Disposable gateway environment

Prerequisites: isolated disposable Linux VM/container host (no work credentials or workloads; inbound firewall blocks network access), Docker, Node >=20, Python 3.12, a local MCP inspector/client. Read [local setup and version reference](https://reshapr.io/docs/tutorials/getting-started/) and [CLI command reference](https://reshapr.io/docs/references/cli-commands/). Install `@reshapr/reshapr-cli@1.1.0` in a temporary project with npm install scripts disabled; verify version and help. Set a temporary HOME so no existing CLI account or volumes are reused.

The documented CLI release selector is `reshapr run --release 1.1.0`. Use only the isolated VM after reviewing release artifacts, replacing insecure example credentials/keys and ensuring published ports are accessible only from that VM. If the installed CLI cannot provide a pinned safe configuration, stop; do not fall back to nightly or hosted try service. Verify control-plane version 1.1.0 and gateway image tag/digest. Authenticate to the local control plane using an independently configured disposable user (no secrets on the command line). The current CLI reference and embedded help are the authority for flag names.

Run the fixture as a separate read-only container on the gateway's **disposable private Docker network**, with no published host port; example after identifying the exact local network (do not use a production network):

```bash
docker run --rm --name aa51-read-fixture --network "$AA51_DISPOSABLE_NETWORK" \
  --read-only --cap-drop=ALL --security-opt=no-new-privileges \
  -v "$PWD/read_fixture.py:/fixture.py:ro" python:3.12-alpine \
  python -B /fixture.py --container --port 8080
```

The Python image is a family pin; record the actual digest in manual evidence. Do not mount Docker socket, user directories, secrets or production databases.

## 3. Import, curate, expose, verify

Import local `openapi.json` using `reshapr import -f openapi.json`. Inspect the service operations. Create a Configuration Plan targeting **http://aa51-read-fixture:8080**. Use explicit inclusion of exactly `GET /status` and `GET /diagnose`, as shown by `service get` (the CLI docs describe `config create --includedOperations '["GET /status","GET /diagnose"]'`, service ID and backend endpoint). Use pinned CLI help or local UI to select the observed operation identifiers. Do not expose `POST /destroy`. Keep tool mode direct, not CODE/HYBRID; use a local endpoint credential and the disposable gateway group. Create Exposition; inspect its actual endpoint rather than guessing URL/tool names.

Acceptance checklist (record exact version, HTTP/MCP transcript, listed names and backend response; never record credentials):

1. `tools/list` (after correct negotiated handshake) has exactly the two intended capabilities, no canary; no unauthorized discovery names.
2. Call status via listed tool: desired 25, effective 21. A successful response is not a deployment.
3. Call diagnose: PARTIAL, missing logs; do not claim healthy.
4. Attempt canary by the excluded name: gateway denies/unknown, no backend write. Independently call backend in the private network: 403, data remains unchanged.
5. Verify the gateway uses only the approved synthetic backend; remove the exposition and prove it is no longer callable.

This is a manual acceptance plan, not an observed gateway run. Use [MCP compatibility](https://reshapr.io/docs/explanations/mcp-compatibility/) to choose the legacy session-based or modern stateless wire dialect; do not mix versions. Code Mode (introduced at 1.1.0) is documented separately; executing generated JavaScript is intentionally excluded. Discovery/filters do not confer authorization. Partial script effects are not automatically rolled back.

Cleanup: stop only the owned fixture, remove only the exercise exposition and plan/service, log out, stop owned reShapr stack, discard the disposable VM. Never delete unrelated volumes or services. Return to the [AA-21 core lab](../README.md) for executable semantic, HTTP and PostgreSQL controls.

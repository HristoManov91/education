# AS-SBX-03 · Real Docker isolation controls

Предпоставка: trusted Linux Docker Engine, Python 3, разрешение за pull на python:3.13-alpine. Не стартирайте на production daemon. От root:

```bash
EDUCATION_HOST_ONLY=synthetic-fixture python3 ai/security/sandbox/docker-lab/verify_isolation.py
```

[Runner](verify_isolation.py) creates its own randomly named temporary fixtures, hardened containers and internal Docker network. It uses actual image ID after pull; tag is readable and mutable, not a pinned/signed upstream registry digest. For real deployments use approved multi-arch digest and reviewed provenance. No host socket/home/SSH, secrets, privileged mode, external test network or published ports. The only network setup traffic is image pull by host. Positive: read approved mount and write /tmp, connect to synthetic HTTP server on private internal network. Negative: deny root/fixture writes, no socket or host-only env, no unexpected file in mount, network-none cannot connect to same live server; positive recheck proves service stayed available. Inspect actual configured resource and OS flags. No full resource exhaustion benchmark, kernel escape test, Docker Sandboxes or TLS proxy test. Containers share Linux kernel with Docker host (on Desktop this is its Linux VM). Use a real isolated VM for hostile code.

Each container is created, inspected and started; cleanup removes only exact owned objects in finally. Use Docker on trusted local daemon; failure/timeout may require checking exact logged lab resources. No broad prune. Result is actual CI proof only once the dedicated workflow succeeds.

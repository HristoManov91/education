# Manual Docker Sandboxes exercise — no agents, no provider keys

Checked Docker docs 2026-12-04. Prerequisites: supported OS/hypervisor, reviewed installed sbx version >=0.45 for V3, trusted local Docker/Buildx for local mixin build, approved image pulls. Verify local backend and terms, do not log in to any model or attach cloud resources. Use unique unused names (examples below); no real project or secrets. Do not run if platform requires unapproved enrollment or cost. [Shell docs](https://docs.docker.com/ai/sandboxes/agents/shell/), [usage](https://docs.docker.com/ai/sandboxes/usage/), [MCP modes](https://docs.docker.com/ai/sandboxes/mcp-gateway/).

Mountless: unlike sbx run shell without path, sbx create without path (>=0.42) avoids mounting current directory. Start with fixed MCP set none.

```bash
sbx ls
# Only if this name is unused:
sbx create --name education-sbx-shell --static-mcp none shell
sbx inspect education-sbx-shell
sbx run --name education-sbx-shell
```

Inside shell inspect id, uname -a, pwd, ls and docker info if installed; write only a synthetic marker in VM. Do not inspect real secret values; no inference calls. Confirm no host workspace/mount, private engine from metadata. Test stopped/reopened marker persists, verify policy log and effective rules via sbx policy ls education-sbx-shell. Do not change global policy; if testing egress choose authorized benign controlled destination and scoped deny/allow, not external credentials. Exit; on host:

```bash
sbx stop education-sbx-shell
sbx rm education-sbx-shell
```

Remove only this lab sandbox after confirming name and no needed state. Do not reset broad policy or delete others.

## Optional V3 local mixin (manual)
From repository root, review [descriptor](kit-example/education-fixture.yaml) and [Dockerfile](kit-example/education-fixture.dockerfile). No credential or network capabilities. With supported CLI use local --kit and unused sandbox name, mountless create; inspect sbx create --help for installed version before proceeding:

```bash
sbx create --name education-sbx-kit --static-mcp none --kit ./ai/security/sandbox/kit-example shell
sbx run --name education-sbx-kit
# In guest:
cat /usr/local/share/education-sbx/marker.txt
```

Expected marker: education sandbox fixture. Exit and stop/remove only education-sbx-kit. If kit creation rejected, record version and diagnostic; do not broaden permissions. No publish, push, model, cloud or credential setup. This example uses V3 Early Access; actual build/run and microVM isolation are manual, not validated in CI. See [authoring](https://docs.docker.com/ai/sandboxes/customize/author/tool-mixins/).

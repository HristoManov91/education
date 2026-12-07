# DSF labs — isolated, no paid AI

Use a disposable workspace. CI `.github/workflows/living-architecture.yml` runs the real scanner and PostgreSQL jobs separately. Groma scanner installation requires network; the subsequent scan needs no model. Do not run these scripts with real production credentials.

## Lab 1/2 — Real Groma scan, curation, exact Git diff, duplicate finding

CI uses a verified standalone Linux x64 release asset v0.8.0, Java scanner @groma/scanner-java@0.2.3 and Java 17 Maven compilation of the synthetic Spring source. Source tag package.json reports a different internal CLI version (0.7.8); capture actual `--version` and verify the release asset hash, not a guessed CLI string. For local Linux x64 use:

```sh
curl -fL https://github.com/MrLesk/groma.md/releases/download/v0.8.0/groma-bun-linux-x64-baseline -o /tmp/dsf-groma
echo 'c40675ccd7c41372fbef98fbb1d708ff7089e8ea8602ad56618061f2b2a85808  /tmp/dsf-groma' | sha256sum -c -
chmod +x /tmp/dsf-groma
python3 -m pip install PyYAML==6.0.2
cd ai/agentic-development/living-architecture/lab
python3 -m unittest -v test_map_delta.py
python3 run_map.py --groma /tmp/dsf-groma --out ./target/map-evidence
```

Use the release asset matching your architecture/OS, verify its published digest; the runner assumes a POSIX environment. It creates a fresh Git repo and home in a temporary directory, copies [Spring fixture](fixture/pom.xml), bootstraps the documented Groma profile, installs the exact plugin, scans, edits a description, rescans, compiles both source revisions, tests a real duplicate finding and exports a real Git comparison to target. Check `report.json`, `*.log`, and comparison export. The map report validates only the supported subset of YAML/profile and known Java source scope; it is not a generic OKF validator. Opening the static site manually is optional. Never upload real code to a public map.

Inspect the unchanged AccessPolicy and new ReportController. A scanner observes source ownership and clone evidence, not whether the duplicate is semantically valid. The fixture intentionally copies policy logic to expose a negative signal. It is not an executable authorization framework. Maven compile verifies the source builds, not runtime Spring authentication.

Optional manual: in a separate disposable clone initialize Groma with `groma init` or `groma web`, confirm exact plugin settings; try live watch, review flows and Backlog integration as in [DSF-07](../07.md). Keep network bound to loopback.

## Lab 3/4 — PostgreSQL membership and AI-independent recovery

CI starts disposable PostgreSQL 17.9 on loopback. Local command example:

```sh
docker run --rm -d --name dsf-postgres -p 127.0.0.1:55432:5432 \
  -e POSTGRES_DB=dsf_lab -e POSTGRES_USER=dsf_admin \
  -e POSTGRES_PASSWORD=dsf_admin_local postgres:17.9
# wait for pg_isready inside the disposable container
python3 -m pip install 'psycopg[binary]==3.2.9'
PGPORT=55432 python3 recovery.py --out ./target/recovery-evidence
docker stop dsf-postgres
```

The runner only connects to loopback, fixed disposable database and synthetic credentials, refuses an already-initialized database/schema, creates fixture and restricted login, measures actual SQL behavior, starts a loopback HTTP server, captures redacted request IDs/diagnostics and verifies data preservation. The 1000 bind budget is our simulated application guard, not a PG limit. The script uses fixed DB fixture data and never connects to real prod; run once per fresh container. [Manual incident runbook](RECOVERY-RUNBOOK.md), [Oracle manual exercise](ORACLE.md).

## Lab 5 — integrated review

Use output from both jobs plus existing AOG/RHE/CAH tests. Fill in [review record](REVIEW-RECORD.md) against exact head; explain unknowns and recovery. No automatic release or human approval claimed.

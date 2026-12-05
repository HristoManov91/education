# Official ACP TCK — opt-in, not certification

Default CI runs our independent wire subset, not the upstream TCK. Upstream [README](https://github.com/agentclientprotocol/acp-tck) describes experimental v1-unstable/v2-draft suites. Choose an immutable reviewed release tag or SHA from upstream; record it and its spec revision, inspect its dependencies and source before running. Install uv per upstream. Use a disposable workspace and known fixture; no real user credentials or external agents. After building and generating classpath in lab/acp, from that directory: 

```bash
# Set to a reviewed actual upstream tag/SHA, not a moving branch.
: "${TCK_REF:?Set reviewed ACP TCK tag or SHA}"
CP="$PWD/target/classes:$(cat target/classpath.txt)"
uvx --from "git+https://github.com/agentclientprotocol/acp-tck@$TCK_REF" acp-tck \
  --protocol-version 1 --cancel-prompt "wait" --report-json tck-report.json -- \
  java -cp "$CP" bg.hristomanov.education.bba.FixtureAgent implementer
```

This lab implements only a subset; expect some unsupported or unexercised rows. Inspect every result and distinguish FAIL, SKIP, NOT APPLICABLE. Record agent head, exact tool version and report, no official conformance claim. Never modify independent suite solely to make candidate pass. For application-specific contracts use local JUnit and Python wire tests. No upstream TCK execution claimed.

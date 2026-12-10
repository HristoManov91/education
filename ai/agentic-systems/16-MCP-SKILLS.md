# AA-16 · Skills over MCP and SkillsJars delivery

P1 · **EXTEND TOOLS-SKILLS**, not a second explanation of skill basics. Read [canonical skills/tool distinction](../agentic-development/SKILLS-TOOLS-AND-MCP.md) and [AS-10](../security/10-SKILLS-SUPPLY-CHAIN.md). AI-S34 ~38:30–44:00 and Q&A. [Skills extension beta](https://skills.extensions.modelcontextprotocol.io/specification/beta/skills) is separately versioned; do not represent it as an unconditional stable core feature.

The transport maps each file to resources/read. Server advertises io.modelcontextprotocol/skills plus resources. skills/list returns complete entries; skills/get by URI returns one matching entry. A skill URI identifies its SKILL.md, not the directory. Host identity of originating server + URI form the identity, not skill name alone. Each entry contains verbatim frontmatter and file manifest with URI, raw-byte SHA-256 digest and size (or dynamic when a stable manifest is impossible). Optional resources/directory/read requires a declared capability. No bundled JAR retrieval in the wire spec; the JAR is a packaging mechanism on the server/build side. Don't use the skill:// authority as a network hostname.

## Trust and progressive disclosure

List metadata first; approve exact server, URI and manifest before fetching a selected file. Read only manifest entries; independently verify bytes, length and YAML frontmatter against the approved entry. Reject tampered bytes, name/path mismatch, unknown resource and changed manifest; require new approval for changed or dynamic content. Digest proves integrity relative to a trusted expected value, not author authenticity. Cache by server identity and immutable manifest; a TTL is only freshness. Scripts, references and nested skill activations need their own policy; no automatic execution or inherited privilege.

## Java delivery

[SkillsJars Maven plugin](https://github.com/skillsjars/skillsjars-maven-plugin) packages curated skills into META-INF/skills and extracts dependency-provided skills. Pin the artifact/version, review transitives and inspect packaged files before adding to any agent discovery directory. Packaging does not authorize invocation. The fixture uses an isolated local Maven provider and consumer, not a remote third-party skill or user directory. Tests compare original, actual JAR and actual extracted bytes and then serve those bytes via a small HTTP protocol fixture. No official Java Skills extension runtime claim; the existing [SME-03](../evaluation/skills-mcp/03.md) retains actual tool/skill eval ownership. [SA-HARNESS-09](spring-harness/09-RUNTIME-SKILLS.md) retains actual SkillsTool activation.

## AI-S43 — extension lifecycle

[BBA-15](../agentic-development/build-the-builder/15.md) distinguishes MCP Skills transport from discovery draft 0.2.0, JIT catalog admission and Agent Plugins 1.0.0 package format; existing wire and JAR proof remains canonical.

## AI-S47 — toxic-flow and curated skill admission

[AS-09/10](../security/09-MCP-SECURITY.md) add actual modern SDK cross-server tool identity and a separate local package review gate, including same-name tool controls, exact digest/coverage and origin/version binding. Existing Skills beta wire and SkillsJars delivery remain canonical.

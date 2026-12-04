# AE-FLEET-05 · Java LSP and semantic navigation

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 20:15–22:40. LSP (Language Server Protocol) separates editor/client and language server through JSON-RPC. Java language servers (Eclipse JDT LS, other implementations) resolve typed source, dependencies and symbols. Use host-supported configuration; no automatic installation or model credentials. Later [BootUI Java skill](https://github.com/jdubois/boot-ui/blob/main/.github/skills/bootui-java-development/SKILL.md) describes reliable navigation and fallback.

| Question | LSP operation |
| --- | --- |
| Exact type / declaration | textDocument/hover, textDocument/definition |
| Callers | textDocument/references, call hierarchy (when supported) |
| Implementation of interface | textDocument/implementation |
| File / workspace symbol | textDocument/documentSymbol, workspace/symbol |
| Rename | textDocument/rename + review WorkspaceEdit |

Manual exercise: open a Maven Java project in a configured JDT LS client, wait for build import, query at actual position in current file, confirm one known declaration/caller, then inspect references across modules. Introduce two classes with find(int); text search sees both, typed resolution distinguishes owners. Add string-based registration, reflection, Spring bean name or JPA mapping: semantic rename cannot prove all consumers updated. Missing result from stale/unimported workspace is unknown, not zero. Check client capabilities, diagnostics, symbol positions/encoding, fallback to targeted grep and compile/test. Resource cost of multiple language servers can outweigh token savings.

[SemanticNavigationTest](../../decision-engineering/lab/src/test/java/bg/hristomanov/education/ai/fleet/SemanticNavigationTest.java) uses actual JDK compiler Trees/JavacTask to resolve owners, show string registration outside invocation tree and reject invalid source. Three JUnit cases; **not a running JDT LS server or LSP transport test**. No measured latency/token savings. Actual LSP manual exercise requires installed trusted server/client; Java25 support is version-dependent.

## Decision contract
Кога: multi-module call chain, overloads, interface usage. Кога НЕ: trivial text lookup, unsupported/stale index; don't trust empty search. Benefit: precise semantic evidence; cost: indexing, JVM resources, tooling compatibility. Alternative: IDE navigation/manual grep + compiler/tests. [LSP 3.17](https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/), [Eclipse JDT LS](https://github.com/eclipse-jdtls/eclipse.jdt.ls), [Trees JDK25](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.compiler/com/sun/source/util/Trees.html).

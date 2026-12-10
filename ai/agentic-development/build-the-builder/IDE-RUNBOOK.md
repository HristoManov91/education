# Manual IntelliJ / ACP / MCP exercise

Use a disposable local project, no production credentials and no external coding provider by default. IntelliJ menus and supported capabilities depend on installed version/plugin. Follow [ACP client documentation](https://agentclientprotocol.com/) and [JetBrains MCP documentation](https://www.jetbrains.com/help/ai-assistant/mcp.html). Build the Java agent in lab/acp and resolve classpath (README). Add custom ACP agent with absolute Java executable and separate argv: -cp, classpath, bg.hristomanov.education.bba.FixtureAgent, implementer. Use no key/env secret. Open new session in scratch project and prompt "candidate", "permission" (deny then allow), "wait" then cancel; check actual updates and stop reason. Fixture does not edit workspace or invoke commands. Menu instructions are version-dependent; if unsupported, run headless wire lab instead.

Semantic exercise: create two Java classes with same method name, one overloaded; rename only target symbol with IntelliJ refactoring and preview. Compare actual usage list, Git diff, compile/test before and after; check unrelated class and overload remain unchanged. Reuse [javac semantic lab](../fleet/05-JAVA-LSP.md), not a claim of IntelliJ runtime execution.

Debugger: in local test JVM reproduce a bad value; use logpoint or non-mutating inspection, compare with adding println and rebuilding; capture only sanitized evidence. If version offers ij-debugger skill, install it for selected agent in scratch project, review SKILL.md and exposed MCP tools before granting; use debugger status and inspect known synthetic variable only. Do not expose production processes, invoke side-effecting expressions or publish locals with PII. IDE/DAP/MCP and actual tool skill integration are manual-only. No measured 105-vs-2 result.

## AI-S46 — version-specific debugger walkthrough

[JetBrains IntelliJ IDEA agentic debugging (2026.3 help)](https://www.jetbrains.com/help/idea/agentic-debugging.html). Debugger MCP tools documented for IDEA 2026.1.3+, router mode for 2026.2+; verify edition, Debugger MCP Toolset and AI Assistant availability and exact tool schema. Do not copy stage settings blindly. In a disposable project using the [fixed debugger fixture](lab/debugger/README.md):

1. Run the independent no-debug tests first. Establish the duplicate-offer symptom and the expected unique keyboard/headphones result.
2. Review enabled MCP tools and ij-debugger skill in the installed IDE. Shared MCP can list debugger operations; router-only exposes execute_tool plus skill discovery. Expose only required read/observe/owned-session operations; if the host cannot enforce the distinction, perform the exercise manually rather than give agent access.
3. Start only the fixed local fixture run configuration. Inspect known synthetic price scale using ordinary breakpoints or safe IDE logpoints. Do not use expression evaluation to change state, arbitrary attach, HotSwap or production data. An IDE logpoint can execute code and change timing even when Suspend is disabled.
4. Inspect the library method stack and dependent breakpoint behavior; correlate the actual thread and request, not just a global enable flag. The independent JDI fixture uses a thread-filtered one-shot breakpoint; async propagation requires another contract.
5. Stop the owned session, remove only the breakpoints created for it, preserve human-owned breakpoints and verify no source edits. Apply the minimal repair under separate review and run ordinary regression tests.

This is a manual IDE exercise, not executed vendor/tool conformance. The local headless lab runs without IntelliJ, model keys or Maven. If IDE controls are unavailable or unsafe, use that lab.

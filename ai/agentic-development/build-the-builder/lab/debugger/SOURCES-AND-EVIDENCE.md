# AI-S46 — sources and evidence

[Anton Arhipov — Teaching a New Dog Old Tricks: Give the Agent a Debugger](https://www.youtube.com/watch?v=rk22mStXsGU) · [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/23533/teaching-a-new-dog-old-tricks-give-the-agent-a-debugger). Exact supplied auto-generated SRT reopened 2026-12-10: 55,372 characters/bytes, 889 cues, 00:00:03.274–34:50.838. Captions misrecognize IDEA, logpoint, BigDecimal, MCP and ij-debugger. Approximate time ranges.

| Time | Conference observation | Placement |
| --- | --- | --- |
| 01:07–03:40 | Runtime capabilities, breakpoints, state modification, HotSwap and API/protocol | BBA-11 |
| 03:48–07:10 | Stream chain visualizer, unique in-stock positive offers, duplicate keyboard | BBA-11 |
| 07:12–12:06 | Skill discovery, execute_tool, breakpoint creation/removal and runtime trace | BBA-11/15 |
| 12:10–16:47 | Method breakpoints, interface implementations, reflective and generated calls | BBA-11 |
| 16:49–20:14 | Runtime evidence and reflective root cause; debugger-first skill | BBA-11/CAH-05 |
| 20:24–23:00 | Evaluate-and-log mutates singleton cache in demonstration | BBA-11; prohibited in our read-only lab |
| 23:00–26:19 | Logpoint-first, library code, bundled skill and MCP exposure | BBA-11/15 |
| 26:25–29:47 | Dependent breakpoint after step4 in converging paths | BBA-11 |
| 30:13–34:28 | Compound contains/add race, repeat-until-failure, logpoints perturb timing, thread-only suspension | BBA-11; independent barrier fixture |
| 34:28–34:50 | Closing | — |

The exact original demonstration repository and fix were not available. The lab is independently authored. The source supports duplicate keyboard offers and a reported BigDecimal issue; our exact scale values, cents-normalization policy and separate library are teaching fixtures. The speaker reports the agent fixed the stream bug; no independent code/test inspection of that demo. His first repeated concurrency run did not fail before he stopped it; adding logpoints later reproduced the issue. Do not infer the few milliseconds mentioned are measured overhead, or assert a probability of failure. The dependent breakpoint in the talk is non-suspending activation; our JDI thread-filtered version intentionally suspends the arming thread to prevent a race while installing the second breakpoint.

Independent official documentation: [JDK25 JDI module](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.jdi/module-summary.html), [LaunchingConnector](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.jdi/com/sun/jdi/connect/LaunchingConnector.html), [EventRequest](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.jdi/com/sun/jdi/request/EventRequest.html), [StackFrame](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.jdi/com/sun/jdi/StackFrame.html), [BigDecimal](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/math/BigDecimal.html), [IntelliJ 2026.3 agentic debugging](https://www.jetbrains.com/help/idea/agentic-debugging.html), [logpoints](https://www.jetbrains.com/help/idea/logpoints.html), [Stream debugger](https://www.jetbrains.com/help/idea/analyze-java-stream-operations.html). OpenJDK 25 GA [launcher](https://github.com/openjdk/jdk/blob/jdk-25-ga/src/jdk.jdi/share/classes/com/sun/tools/jdi/SunCommandLineLauncher.java) and [socket transport](https://github.com/openjdk/jdk/blob/jdk-25-ga/src/jdk.jdi/share/classes/com/sun/tools/jdi/SocketTransportService.java) inspected for default launch listener behavior. These are version-specific source facts, not claims about every JVM.

No original IDE or agent run, no model inference, no vendor skill copied, no production debug. Actual local JDI/child-process evidence on JDK21, JDK25 CI to verify. Security checks are a narrow host-owned fixture, not remote authentication or full sandbox. No Spring/Hibernate/Oracle/PostgreSQL runtime.

# AGW-06 · Context Graph → deterministic Java workflow compiler

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 24:00–38:20. Лекторът показва ad hoc Java generator от business exposure graph. Няма достъпен потвърден source code на demo framework. Нашият compiler е авторска, ограничена реализация.

```mermaid
flowchart TD
  G["Versioned graph"] --> V["Validate typed nodes, required sources, dependencies"]
  V --> T["Stable topological sort"]
  T --> C["Canonical graph + Java source"]
  C --> R["Compare reviewed manifest and source"]
  R --> J["JDK JavaCompiler"]
  J --> P["Program calls trusted runtime in fixed order"]
```

[WorkflowSpec](lab/src/main/java/bg/hristomanov/education/governed/WorkflowSpec.java): finite Source enum, allowed capability/system/owner, validated identifiers, exact skill metadata; required four dimensions, at most one step per source, reject duplicates/missing dependency/cycle. Kahn topological sort със stable lexical tie-break, O(V+E) graph handling и priority-queue/sorting overhead. Graph canonical representation includes tenant/workflow/revision/owner, dependencies, source contract, skill name/version/owner/digest. Input order няма значение. SHA-256 graph digest и source digest решават различни проблеми: промяна на skill или owner може да остави същите Java statements, но трябва да промени graph digest.

[WorkflowCompiler](lab/src/main/java/bg/hristomanov/education/governed/WorkflowCompiler.java) генерира само `session.step("validated-id")`; не вгражда произволен source, prompt, SQL или tool body. Реално компилира canonical source чрез JDK JavaCompiler с -proc:none и фиксиран classpath към runtime classes, в temp dir; зарежда клас и изпълнява Program. Не зарежда подадени от потребител JAR/class файлове, нито компилира непроверен текст. Classloader не е security sandbox; гаранцията идва от narrow generator + trusted runtime. Dynamic compilation е proof в lab; за production compile once в CI, подписан immutable artifact, проверено deployment identity. Source digest не доказва bit-identical bytecode между JDK версии.

[Reviewed source](lab/src/test/resources/reviewed-exposure-v1.java.txt), [release manifest](lab/src/test/resources/reviewed-release-v1.properties), [6 compiler tests](lab/src/test/java/bg/hristomanov/education/governed/WorkflowCompilerTest.java): same graph shuffled → exact same artifact; invalid graph/injected identifier reject; added fifth step changes artifact; skill revision changes graph digest even with same source; tampered source rejected even with recomputed source hash.

За algorithm fundamentals виж [Graph Algorithms](../../../java/algorithms/07-graph-algorithms/README.md); за съществуващ execution planner [AA-03](../03-PLANNER-SUPERVISOR.md) и [AA-04](../04-GOAP-P2P-BLACKBOARD.md). Compiler избира approved path ahead of execution; не е runtime LLM supervisor.

## Source-verified generator

<!-- education-snippet: lab/src/main/java/bg/hristomanov/education/governed/WorkflowCompiler.java#emit-workflow -->
```java
public Artifact generate(Graph graph) {
    List<Step> ordered = order(graph);
    StringBuilder java = new StringBuilder("""
            package bg.hristomanov.education.governed.generated;

            import bg.hristomanov.education.governed.GovernedRuntime;

            public final class ExposureProgram implements GovernedRuntime.Program {
                @Override public void run(GovernedRuntime.RunSession session) {
            """);
    for (Step step : ordered) {
        // Step identifiers have already been validated; no free-form code is emitted.
        java.append("        session.step(\"").append(step.id()).append("\");\n");
    }
    java.append("    }\n}\n");
    String source = java.toString();
    return new Artifact(VERSION, sha256(canonical(graph)), source, sha256(source));
}
```

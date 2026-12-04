# SA-HARNESS-02 · Advisors, ordering и recursive loops

**Лекция 27:33–28:40, 01:28–01:33.** Четири примитива: context, generation, advisors и tools/recursion. Advisor е composition boundary around call; по-малък order се изпълнява по-рано в request посока, а response се връща в обратен ред. Recursive advisor трябва да копира оставащата верига, а не да consume-ва същия cursor или да извиква отново целия ChatClient.

```mermaid
sequenceDiagram
    participant A as Outer advisor
    participant B as Recursive advisor
    participant C as Inner advisor
    participant M as Model
    A->>B: request
    loop bounded attempts
        B->>C: copy(this).nextCall
        C->>M: call
        M-->>C: response
        C-->>B: response
    end
    B-->>A: final response
```

[Реален trace test](lab/src/test/java/bg/hristomanov/education/harness/AdvisorLoopTest.java) създава advisors в разбъркан ред и проверява exact event sequence. При външен loop 2 и вътрешен loop 3 се случват 6 model calls, външната authorization логика остава веднъж. Това е и предупреждение: два вложени bounded loops могат да надхвърлят общия budget. Задай end-to-end deadline, max calls и stop reasons, независимо от локалните лимити. Проверка, която трябва да важи за всеки tool, се поставя на tool execution boundary, не само преди outer loop.

**Практика:** промени местоположението на trace advisor и предвиди броя invocations; не променяй очакванията само за да стане тестът зелен. Streaming и asynchronous advisors имат свои contracts; тези fixtures са синхронни.

[Tagged Spring AI 2.1 source](https://github.com/spring-projects/spring-ai/tree/v2.1.0/spring-ai-client-chat), [Advisors reference](https://docs.spring.io/spring-ai/reference/api/advisors.html).

## Source-verified recursive call

<!-- education-snippet: lab/src/test/java/bg/hristomanov/education/harness/AdvisorLoopTest.java#recursive-copy -->
```java
@Override public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
    trace.add(name + ":enter");
    ChatClientResponse result = null;
    for (int i = 0; i < rounds; i++) {
        result = chain.copy(this).nextCall(request);
    }
    return java.util.Objects.requireNonNull(result);
}
```

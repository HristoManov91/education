# Google ADK Java 1.16.0

Real `InMemoryRunner`, SequentialAgent, ParallelAgent, LoopAgent, PlannerAgent + actual GoalOrientedPlanner (DFS/A* and FailStop). Deterministic BaseAgent fixtures emit stateDelta events; check stored session state, distinct users, overlap latch, bounded loop, goal route and missing output. No LlmAgent or provider call, no ADK Dev UI or durable session backend. Planner is fresh per goal/run; not a production concurrent shared planner. [Tagged upstream](https://github.com/google/adk-java/tree/v1.16.0). Run `mvn -B test`.

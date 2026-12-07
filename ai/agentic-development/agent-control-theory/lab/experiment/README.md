# Actual Experiment 0.9.0 local invocation adapter

`mvn -B test`. Uses released experiment-core AgentInvoker, InvocationResult and InvocationContext with an independently authored deterministic adapter, no provider dependency instantiated by our test. Distinguish transport completion, failed invocation and independent requirement gate; mock success is not a real inference. Current main snapshot requires newer unreleased dependencies, not used here. Agent Client actual adapter and Agent Bench engine remain source-only.

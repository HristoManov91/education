package edu.embeddedai;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * Local caller deadline using an owned virtual thread. Interruption is a request,
 * not evidence of remote termination. The outer workflow holds the quota lease
 * on uncertainty. Use only a trusted, bounded adapter; never arbitrary code.
 */
public final class TimedModelPort implements EmbeddedWorkflow.ModelPort {
    private final EmbeddedWorkflow.ModelPort delegate;
    private final Duration timeout;
    public TimedModelPort(EmbeddedWorkflow.ModelPort delegate, Duration timeout) {
        this.delegate = Objects.requireNonNull(delegate);
        this.timeout = Objects.requireNonNull(timeout);
        if (timeout.compareTo(Duration.ofMillis(1)) < 0 || timeout.compareTo(Duration.ofSeconds(30)) > 0)
            throw new IllegalArgumentException("timeout");
    }
    @Override public EmbeddedWorkflow.Reply parse(EmbeddedWorkflow.Model model,
                                                 EmbeddedWorkflow.ModelInput input) throws Exception {
        var task = new FutureTask<>(() -> delegate.parse(model, input));
        Thread.ofVirtual().name("embedded-ai-model").start(task);
        try {
            return task.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException | InterruptedException e) {
            task.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            // Do not turn an unexpected adapter error into a proven no-effect failure.
            throw new IllegalStateException("unknown adapter outcome", e);
        }
    }
}

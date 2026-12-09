package edu.xp.ownership;

import org.junit.jupiter.api.Test;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class AsyncReviewTest {
    static CompletableFuture<String> intercepted(AtomicInteger effects) {
        effects.incrementAndGet();
        return CompletableFuture.completedFuture("intercepted");
    }
    static void sameFailure(Throwable expected, CompletableFuture<?> stage) {
        assertTrue(stage.isCompletedExceptionally());
        CompletionException ex=assertThrows(CompletionException.class,stage::join);
        assertSame(expected,ex.getCause());
    }
    @Test void pendingGuardDefersActionAndNormalCompletionRunsOnce() {
        CompletableFuture<String> guard=new CompletableFuture<>();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> result=guard.thenCompose(value->intercepted(effects));
        assertEquals(0,effects.get());
        assertFalse(result.isDone());
        assertTrue(guard.complete("approved"));
        assertEquals("intercepted",result.join());
        assertEquals(1,effects.get());
        assertFalse(guard.complete("another"));
        assertEquals(1,effects.get());
    }
    @Test void failedGuardRefutesClaimThatDependentActionRecoversFailure() {
        CompletableFuture<String> guard=new CompletableFuture<>();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> result=guard.thenCompose(value->intercepted(effects));
        IllegalStateException denied=new IllegalStateException("guard denied");
        guard.completeExceptionally(denied);
        sameFailure(denied,result);
        assertEquals(0,effects.get(),"guard rejection must have no downstream effect");
    }
    @Test void alreadyFailedGuardDoesNotInvokeDependentAction() {
        CompletableFuture<String> guard=new CompletableFuture<>();
        IllegalArgumentException denied=new IllegalArgumentException("denied");
        guard.completeExceptionally(denied);
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> result=guard.thenCompose(value->intercepted(effects));
        sameFailure(denied,result);assertEquals(0,effects.get());
    }
    @Test void normalGuardDoesNotHideFailureFromReturnedStage() {
        CompletableFuture<String> downstream=new CompletableFuture<>();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> result=CompletableFuture.completedFuture("approved").thenCompose(value->{
            effects.incrementAndGet();return downstream;
        });
        assertEquals(1,effects.get());assertFalse(result.isDone());
        IllegalStateException failure=new IllegalStateException("downstream");
        downstream.completeExceptionally(failure);
        sameFailure(failure,result);
    }
    static class ManualExecutor implements Executor {
        final Queue<Runnable> jobs=new ArrayDeque<>();
        @Override public void execute(Runnable job){jobs.add(job);}
        void runOne(){assertFalse(jobs.isEmpty());jobs.remove().run();}
    }
    @Test void asyncComposeUsesControlledExecutorOnlyAfterNormalCompletion() {
        ManualExecutor executor=new ManualExecutor();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> guard=new CompletableFuture<>();
        CompletableFuture<String> result=guard.thenComposeAsync(value->intercepted(effects),executor);
        assertEquals(0,executor.jobs.size());assertEquals(0,effects.get());
        guard.complete("approved");
        assertEquals(1,executor.jobs.size());assertEquals(0,effects.get());
        executor.runOne();
        assertEquals("intercepted",result.join());assertEquals(1,effects.get());
        CompletableFuture<String> rejected=new CompletableFuture<>();
        CompletableFuture<String> failure=rejected.thenComposeAsync(value->intercepted(effects),executor);
        IllegalStateException denied=new IllegalStateException("denied");
        rejected.completeExceptionally(denied);
        sameFailure(denied,failure);
        assertEquals(0,executor.jobs.size());assertEquals(1,effects.get());
    }
    @Test void handleSeesBothOutcomesAndCanReplaceFailure() {
        AtomicInteger observed=new AtomicInteger();
        CompletableFuture<String> good=CompletableFuture.completedFuture("original");
        assertEquals("original!",good.handle((value,error)->{
            assertNull(error);observed.incrementAndGet();return value+"!";
        }).join());
        CompletableFuture<String> bad=new CompletableFuture<>();
        IllegalStateException denied=new IllegalStateException("denied");
        CompletableFuture<String> recovered=bad.handle((value,error)->{
            assertNull(value);assertSame(denied,error);observed.incrementAndGet();return "fallback";
        });
        bad.completeExceptionally(denied);
        assertEquals("fallback",recovered.join());assertEquals(2,observed.get());
        sameFailure(denied,bad);
    }
    @Test void exceptionallyOnlyRunsOnFailureAndDoesNotMutateOriginal() {
        AtomicInteger recovery=new AtomicInteger();
        CompletableFuture<String> good=CompletableFuture.completedFuture("ok");
        assertEquals("ok",good.exceptionally(error->{recovery.incrementAndGet();return "fallback";}).join());
        assertEquals(0,recovery.get());
        CompletableFuture<String> bad=new CompletableFuture<>();
        IllegalStateException denied=new IllegalStateException("denied");
        CompletableFuture<String> recovered=bad.exceptionally(error->{
            assertSame(denied,error);recovery.incrementAndGet();return "fallback";
        });
        bad.completeExceptionally(denied);
        assertEquals("fallback",recovered.join());assertEquals(1,recovery.get());
        sameFailure(denied,bad);
    }
    @Test void whenCompleteObservesWithoutRecoveringOriginalFailure() {
        AtomicReference<Throwable> observed=new AtomicReference<>();
        CompletableFuture<String> bad=new CompletableFuture<>();
        CompletableFuture<String> after=bad.whenComplete((value,error)->{
            assertNull(value);observed.set(error);
        });
        IllegalStateException denied=new IllegalStateException("denied");
        bad.completeExceptionally(denied);
        assertSame(denied,observed.get());sameFailure(denied,after);
        AtomicReference<String> success=new AtomicReference<>();
        assertEquals("ok",CompletableFuture.completedFuture("ok").whenComplete((value,error)->{
            assertNull(error);success.set(value);
        }).join());assertEquals("ok",success.get());
    }
    @Test void throwingObserverFailsNormalStageButOriginalFailureTakesPrecedence() {
        IllegalArgumentException observer=new IllegalArgumentException("observer failed");
        CompletableFuture<String> after=CompletableFuture.completedFuture("ok").whenComplete((v,e)->{throw observer;});
        sameFailure(observer,after);
        IllegalStateException original=new IllegalStateException("original");
        CompletableFuture<String> bad=new CompletableFuture<>();
        CompletableFuture<String> observed=bad.whenComplete((v,e)->{throw observer;});
        bad.completeExceptionally(original);
        sameFailure(original,observed); // do not depend on version-specific suppressed-exception details
    }
    @Test void recoveringBeforeComposeActuallyViolatesFailClosedContract() {
        CompletableFuture<String> guard=new CompletableFuture<>();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> wrong=guard.exceptionally(error->"fallback")
            .thenCompose(value->intercepted(effects));
        guard.completeExceptionally(new IllegalStateException("denied"));
        assertEquals("intercepted",wrong.join());assertEquals(1,effects.get());
        assertThrows(AssertionError.class,()->assertEquals(0,effects.get(),"independent zero-effect contract"));
    }
    @Test void eagerInvocationStartsEffectEvenThoughDependentResultStillFails() {
        CompletableFuture<String> guard=new CompletableFuture<>();
        AtomicInteger effects=new AtomicInteger();
        CompletableFuture<String> alreadyStarted=intercepted(effects);
        CompletableFuture<String> result=guard.thenCompose(value->alreadyStarted);
        assertEquals(1,effects.get());
        IllegalStateException denied=new IllegalStateException("denied");
        guard.completeExceptionally(denied);
        sameFailure(denied,result);assertEquals(1,effects.get());
        assertEquals("intercepted",alreadyStarted.join());
    }
}

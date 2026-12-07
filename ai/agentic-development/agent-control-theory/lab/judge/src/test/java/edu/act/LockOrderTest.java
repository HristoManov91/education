package edu.act;

import io.github.markpollack.judge.result.Judgment;
import io.github.markpollack.judge.result.JudgmentStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;

class LockOrderTest {
    static List<Integer> acquire(int requestedA, int requestedB, boolean canonical) {
        if (requestedA == requestedB) throw new IllegalArgumentException("distinct IDs required");
        var locks = Map.of(requestedA, new ReentrantLock(), requestedB, new ReentrantLock());
        int first = canonical ? Math.min(requestedA, requestedB) : requestedA;
        int second = canonical ? Math.max(requestedA, requestedB) : requestedB;
        List<Integer> observed = new ArrayList<>();
        locks.get(first).lock();
        try {
            observed.add(first);
            locks.get(second).lock();
            try {
                observed.add(second);
            } finally { locks.get(second).unlock(); }
        } finally { locks.get(first).unlock(); }
        return List.copyOf(observed);
    }

    static Judgment assess(List<Integer> observed) {
        if (observed.size() != 2) return Judgment.abstain("missing acquisition evidence");
        return observed.get(0) < observed.get(1) ? Judgment.pass("actual acquisition " + observed)
                : Judgment.fail("LOCK-01 actual acquisition " + observed);
    }

    @Test void canonicalOrderFromEitherInput() {
        assertEquals(List.of(1,2), acquire(1,2,true));
        assertEquals(List.of(1,2), acquire(2,1,true));
        assertEquals(JudgmentStatus.PASS, assess(acquire(2,1,true)).status());
        assertEquals(JudgmentStatus.FAIL, assess(acquire(2,1,false)).status());
        assertEquals(JudgmentStatus.ABSTAIN, assess(List.of(1)).status());
    }

    static boolean secondLockAcquired(ReentrantLock first, ReentrantLock second,
            CyclicBarrier firstHeld, CyclicBarrier attemptsDone) throws Exception {
        first.lockInterruptibly();
        try {
            firstHeld.await(5, TimeUnit.SECONDS);
            boolean acquired = second.tryLock(150, TimeUnit.MILLISECONDS);
            try {
                // Both first locks remain held until both attempted the second.
                attemptsDone.await(5, TimeUnit.SECONDS);
                return acquired;
            } finally { if (acquired) second.unlock(); }
        } finally { first.unlock(); }
    }

    @Test void oppositeOrderCreatesControlledCircularContentionWithoutHanging() throws Exception {
        var a = new ReentrantLock();
        var b = new ReentrantLock();
        var firstHeld = new CyclicBarrier(2);
        var attemptsDone = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> secondLockAcquired(a,b,firstHeld,attemptsDone));
            var two = pool.submit(() -> secondLockAcquired(b,a,firstHeld,attemptsDone));
            assertFalse(one.get(12,TimeUnit.SECONDS));
            assertFalse(two.get(12,TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));
        }
        assertFalse(a.isLocked());
        assertFalse(b.isLocked());
    }

    @Test void canonicalConcurrentTransfersCompleteWithSharedLocks() throws Exception {
        var a = new ReentrantLock();
        var b = new ReentrantLock();
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        Callable<List<Integer>> transfer = () -> {
            start.await(5,TimeUnit.SECONDS);
            a.lockInterruptibly();
            try {
                b.lockInterruptibly();
                try { return List.of(1,2); }
                finally { b.unlock(); }
            } finally { a.unlock(); }
        };
        try {
            var one = pool.submit(transfer);
            var two = pool.submit(transfer);
            start.countDown();
            assertEquals(List.of(1,2),one.get(5,TimeUnit.SECONDS));
            assertEquals(List.of(1,2),two.get(5,TimeUnit.SECONDS));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS)); }
    }
}

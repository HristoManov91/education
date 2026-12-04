package bg.hristomanov.education.ai.budget;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import static bg.hristomanov.education.ai.budget.BudgetLedger.*;
import static bg.hristomanov.education.ai.budget.ModelRoutingGateway.*;
import static org.junit.jupiter.api.Assertions.*;

class CacheTokenPriceTest {
    private static final CacheTokenPrice WARM = new CacheTokenPrice(5_000_000, 500_000, 6_000_000, 30_000_000);
    private static final CacheTokenPrice CHEAP = new CacheTokenPrice(2_500_000, 250_000, 3_000_000, 15_000_000);
    private static final TokenPrice.Usage CAP = new TokenPrice.Usage(100_000, 2_000);
    private static final Subject SUBJECT = new Subject("alice", "backend", "billing");
    private static final Scope USER = new Scope(Kind.USER, "alice");
    private static final Scope TEAM = new Scope(Kind.TEAM, "backend");
    private static final Scope PROJECT = new Scope(Kind.PROJECT, "billing");

    @Test void normalizedBucketsChargeExactlyOnceAndRoundUp() {
        assertEquals(110_000L, WARM.quote(new CacheTokenPrice.Usage(0, 100_000, 0, 2_000)));
        assertEquals(280_000L, CHEAP.quote(new CacheTokenPrice.Usage(100_000, 0, 0, 2_000)));
        assertEquals(150L, WARM.quote(new CacheTokenPrice.Usage(10, 20, 10, 1)));
        assertEquals(1L, new CacheTokenPrice(1, 1, 1, 1).quote(new CacheTokenPrice.Usage(1, 1, 1, 1)));
    }

    @Test void overflowAndNegativeAmountsFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> new CacheTokenPrice(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheTokenPrice.Usage(0, -1, 0, 0));
        assertThrows(ArithmeticException.class, () -> new CacheTokenPrice(Long.MAX_VALUE, 0, 0, 0)
                .quote(new CacheTokenPrice.Usage(Long.MAX_VALUE, 0, 0, 0)));
    }

    @Test void cacheHintExpiresAtExactBoundaryAndIsBoundToEndpointScopePrefix() {
        Instant expiry = Instant.parse("2026-01-01T12:00:00Z");
        CacheTokenPrice.Key key = new CacheTokenPrice.Key("a", "team", "v1");
        Optional<CacheTokenPrice.Hint> hint = Optional.of(new CacheTokenPrice.Hint(key, expiry, 90_000));
        assertEquals(new CacheTokenPrice.Usage(10_000, 90_000, 0, 2_000),
                CacheTokenPrice.estimate(key, expiry.minusSeconds(1), CAP, hint));
        for (CacheTokenPrice.Key changed : List.of(new CacheTokenPrice.Key("b", "team", "v1"),
                new CacheTokenPrice.Key("a", "other", "v1"), new CacheTokenPrice.Key("a", "team", "v2"))) {
            assertEquals(0, CacheTokenPrice.estimate(changed, expiry.minusSeconds(1), CAP, hint).read());
        }
        assertEquals(0, CacheTokenPrice.estimate(key, expiry, CAP, hint).read());
    }

    @Test void worstCaseIncludesCacheWriteRateNotJustFreshInput() {
        assertEquals(660_000L, WARM.worstCase(CAP));
        assertEquals(330_000L, CHEAP.worstCase(CAP));
        assertThrows(IllegalArgumentException.class, () -> new CacheTokenPrice.Plan(WARM,
                new CacheTokenPrice.Usage(100_000, 1, 0, 2_000)).expectedCost(CAP));
    }

    @Test void cachedModelCanBeCheaperButAdmissionHoldsWorstCase() {
        BudgetLedger ledger = ledger(700_000);
        ModelRoutingGateway gateway = gateway(ledger);
        Admission admission = gateway.admitCacheAware(task("one", Classification.INTERNAL), plans()).orElseThrow();
        assertEquals("warm", admission.model().endpoint());
        assertEquals(660_000L, admission.reservedMicros());
        assertTrue(ledger.markDispatched(admission.reservationId()));
        ledger.settle(admission.reservationId(), 110_000L);
        assertEquals(java.math.BigInteger.valueOf(110_000), ledger.balance(TEAM).spent());
    }

    @Test void insufficientWorstCaseHoldUsesOnlyEligibleAffordableAlternative() {
        BudgetLedger ledger = ledger(400_000);
        Admission admission = gateway(ledger).admitCacheAware(task("one", Classification.INTERNAL), plans()).orElseThrow();
        assertEquals("cheap", admission.model().endpoint());
        assertEquals(330_000L, admission.reservedMicros());
    }

    @Test void restrictedTasksAndMissingPlansDoNotBypassExistingPolicy() {
        ModelRoutingGateway gateway = gateway(ledger(700_000));
        assertTrue(gateway.admitCacheAware(task("one", Classification.RESTRICTED), plans()).isEmpty());
        assertTrue(gateway.admitCacheAware(task("two", Classification.INTERNAL), Map.of()).isEmpty());
    }

    @Test void unresolvedAttemptAndSharedRetryLimitApplyAcrossBothAdmissionMethods() {
        BudgetLedger ledger = ledger(1_000_000);
        ModelRoutingGateway gateway = gateway(ledger);
        Task task = task("one", Classification.INTERNAL);
        Admission first = gateway.admitCacheAware(task, plans()).orElseThrow();
        assertThrows(IllegalStateException.class, () -> gateway.admit(task));
        ledger.releaseBeforeDispatch(first.reservationId());
        Admission second = gateway.admitCacheAware(task, plans()).orElseThrow();
        ledger.releaseBeforeDispatch(second.reservationId());
        assertTrue(gateway.admit(task).isEmpty());
    }

    private BudgetLedger ledger(long amount) {
        return new BudgetLedger(Map.of(USER, amount, TEAM, amount, PROJECT, amount), Set.of("finance"));
    }
    private ModelRoutingGateway gateway(BudgetLedger ledger) {
        return new ModelRoutingGateway(ledger, List.of(
                new Model("warm", "p", Region.EU, true, Set.of(Complexity.SIMPLE), new TokenPrice(5_000_000, 30_000_000)),
                new Model("cheap", "q", Region.EU, true, Set.of(Complexity.SIMPLE), new TokenPrice(2_500_000, 15_000_000))),
                Set.of("warm", "cheap"), 2);
    }
    private Task task(String id, Classification classification) {
        return new Task(id, SUBJECT, Complexity.SIMPLE, classification, CAP);
    }
    private Map<String, CacheTokenPrice.Plan> plans() {
        return Map.of("warm", new CacheTokenPrice.Plan(WARM, new CacheTokenPrice.Usage(0, 100_000, 0, 2_000)),
                "cheap", new CacheTokenPrice.Plan(CHEAP, new CacheTokenPrice.Usage(100_000, 0, 0, 2_000)));
    }
}

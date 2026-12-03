package bg.hristomanov.education.ai.budget;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static bg.hristomanov.education.ai.budget.BudgetLedger.*;
import static bg.hristomanov.education.ai.budget.ModelRoutingGateway.*;
import static bg.hristomanov.education.ai.budget.TokenPrice.Usage;
import static org.junit.jupiter.api.Assertions.*;

class ModelRoutingGatewayTest {
    private static final Subject SUBJECT = new Subject("alice", "backend", "billing");
    private static final Scope USER = new Scope(Kind.USER, "alice");
    private static final Scope TEAM = new Scope(Kind.TEAM, "backend");
    private static final Scope PROJECT = new Scope(Kind.PROJECT, "billing");
    private static final Usage CAP = new Usage(100, 100);
    private static final Model SMALL = new Model("small-eu", "p1", Region.EU, true,
            Set.of(Complexity.SIMPLE), new TokenPrice(100_000, 200_000));
    private static final Model LARGE = new Model("large-eu", "p2", Region.EU, true,
            Set.of(Complexity.SIMPLE, Complexity.COMPLEX), new TokenPrice(500_000, 1_000_000));
    private static final Model CHEAP = new Model("cheap-other", "p3", Region.OTHER, false,
            Set.of(Complexity.SIMPLE, Complexity.COMPLEX), new TokenPrice(10_000, 10_000));
    private static final Model UNKNOWN = new Model("unknown-region", "p4", Region.UNKNOWN, true,
            Set.of(Complexity.SIMPLE, Complexity.COMPLEX), new TokenPrice(1_000, 1_000));

    private BudgetLedger ledger(long limit) {
        return new BudgetLedger(Map.of(USER, limit, TEAM, limit, PROJECT, limit), Set.of("finance"));
    }

    private ModelRoutingGateway gateway(BudgetLedger ledger, Set<String> allowed, int attempts) {
        return new ModelRoutingGateway(ledger, List.of(LARGE, SMALL, CHEAP, UNKNOWN), allowed, attempts);
    }

    private Task task(String id, Complexity complexity, Classification classification) {
        return new Task(id, SUBJECT, complexity, classification, CAP);
    }

    @Test void priceUsesInputAndOutputRatesWithCeilingAtMicroUsd() {
        assertEquals(30, SMALL.price().quote(CAP));
        assertEquals(150, LARGE.price().quote(CAP));
        assertEquals(1, new TokenPrice(1, 1).quote(new Usage(1, 1)));
        assertEquals(0, SMALL.price().quote(new Usage(0, 0)));
    }

    @Test void priceRejectsNegativeAndDetectsOverflowInsteadOfWrapping() {
        assertThrows(IllegalArgumentException.class, () -> new TokenPrice(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Usage(0, -1));
        assertThrows(ArithmeticException.class, () ->
                new TokenPrice(Long.MAX_VALUE, Long.MAX_VALUE).quote(new Usage(Long.MAX_VALUE, 1)));
    }

    @Test void simpleInternalTaskChoosesCheapestApprovedEligibleEndpoint() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu", "large-eu", "cheap-other", "unknown-region"), 2);
        Admission admission = gateway.admit(task("simple", Complexity.SIMPLE, Classification.INTERNAL)).orElseThrow();
        assertEquals("small-eu", admission.model().endpoint());
        assertEquals(30, admission.reservedMicros());
        assertEquals("simple/1", admission.reservationId());
        assertEquals(BigInteger.valueOf(30), ledger.balance(TEAM).reserved());
    }

    @Test void complexTaskCannotUseModelWithoutValidatedCapability() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu", "large-eu"), 2);
        assertEquals("large-eu", gateway.admit(task("complex", Complexity.COMPLEX, Classification.INTERNAL))
                .orElseThrow().model().endpoint());
    }

    @Test void endpointAllowlistIsEnforcedEvenForPublicData() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("large-eu"), 2);
        assertEquals("large-eu", gateway.admit(task("public", Complexity.SIMPLE, Classification.PUBLIC))
                .orElseThrow().model().endpoint());
    }

    @Test void internalPolicyRejectsNonEuRetentionAndUnknownRegion() {
        BudgetLedger ledger = ledger(200);
        Model retention = new Model("retaining-eu", "p5", Region.EU, false,
                Set.of(Complexity.SIMPLE), new TokenPrice(1, 1));
        ModelRoutingGateway gateway = new ModelRoutingGateway(ledger, List.of(CHEAP, UNKNOWN, retention),
                Set.of("cheap-other", "unknown-region", "retaining-eu"), 2);
        assertTrue(gateway.admit(task("internal", Complexity.SIMPLE, Classification.INTERNAL)).isEmpty());
        assertEquals(BigInteger.ZERO, ledger.balance(TEAM).reserved());
    }

    @Test void restrictedDataHasNoExternalRoute() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu", "large-eu"), 2);
        assertTrue(gateway.admit(task("restricted", Complexity.SIMPLE, Classification.RESTRICTED)).isEmpty());
        assertEquals(BigInteger.ZERO, ledger.balance(USER).reserved());
    }

    @Test void insufficientBudgetDoesNotFallbackToIneligibleModel() {
        BudgetLedger ledger = ledger(149);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu", "large-eu", "cheap-other"), 2);
        assertTrue(gateway.admit(task("complex", Complexity.COMPLEX, Classification.INTERNAL)).isEmpty());
        assertEquals(BigInteger.ZERO, ledger.balance(TEAM).reserved());
    }

    @Test void unresolvedAttemptBlocksRetryAndRetryLimitSurvivesSettlement() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu"), 2);
        Task task = task("retry", Complexity.SIMPLE, Classification.INTERNAL);
        Admission first = gateway.admit(task).orElseThrow();
        assertTrue(ledger.markDispatched(first.reservationId()));
        assertThrows(IllegalStateException.class, () -> gateway.admit(task));
        ledger.settle(first.reservationId(), 15);
        Admission second = gateway.admit(task).orElseThrow();
        assertEquals(2, second.attempt());
        assertTrue(ledger.markDispatched(second.reservationId()));
        ledger.settle(second.reservationId(), 20);
        assertTrue(gateway.admit(task).isEmpty());
        assertEquals(BigInteger.valueOf(35), ledger.balance(TEAM).spent());
    }

    @Test void retryCannotChangeTrustedTaskContract() {
        BudgetLedger ledger = ledger(200);
        ModelRoutingGateway gateway = gateway(ledger, Set.of("small-eu"), 2);
        Admission admission = gateway.admit(task("same", Complexity.SIMPLE, Classification.INTERNAL)).orElseThrow();
        ledger.releaseBeforeDispatch(admission.reservationId());
        assertThrows(IllegalArgumentException.class,
                () -> gateway.admit(task("same", Complexity.SIMPLE, Classification.PUBLIC)));
    }

    @Test void equalPriceUsesStableEndpointOrderAndDuplicateEndpointIsInvalid() {
        BudgetLedger ledger = ledger(200);
        Model a = new Model("a", "p1", Region.EU, true, Set.of(Complexity.SIMPLE), SMALL.price());
        Model z = new Model("z", "p2", Region.EU, true, Set.of(Complexity.SIMPLE), SMALL.price());
        ModelRoutingGateway gateway = new ModelRoutingGateway(ledger, List.of(z, a), Set.of("a", "z"), 1);
        assertEquals("a", gateway.admit(task("tie", Complexity.SIMPLE, Classification.INTERNAL))
                .orElseThrow().model().endpoint());
        assertThrows(IllegalArgumentException.class,
                () -> new ModelRoutingGateway(ledger, List.of(a, a), Set.of("a"), 1));
    }
}

package edu.drift.consumer;

import com.google.errorprone.CompilationTestHelper;
import com.sun.tools.javac.main.Main.Result;
import edu.drift.rules.AggregateDecision;
import edu.drift.rules.InjectedTime;
import org.junit.jupiter.api.Test;

class CompilerRulesTest {
    private CompilationTestHelper time() {
        return CompilationTestHelper.newInstance(InjectedTime.class, getClass());
    }
    private CompilationTestHelper aggregate() {
        return CompilationTestHelper.newInstance(AggregateDecision.class, getClass())
            .addSourceLines("AggregateRoot.java", """
                package fixture.business;
                public @interface AggregateRoot {}
                """)
            .addSourceLines("Policy.java", """
                package fixture.business;
                @AggregateRoot public class Policy {
                    public boolean isActive(){ return true; }
                    public int getLimit(){ return 10; }
                    public boolean canCancel(){ return true; }
                }
                """);
    }

    @Test void systemTimeCallsFailWithResolvedDiagnostic() {
        time().addSourceLines("Timestamp.java", """
            package fixture.business;
            import java.time.*;
            import static java.time.Instant.now;
            class Timestamp {
                Instant a(){
                    // BUG: Diagnostic contains: DRIFT-E1
                    return now();
                }
                LocalDate b(){
                    // BUG: Diagnostic contains: DRIFT-E1
                    return LocalDate.now();
                }
                long c(){
                    // BUG: Diagnostic contains: DRIFT-E1
                    return System.currentTimeMillis();
                }
                Clock d(){
                    // BUG: Diagnostic contains: DRIFT-E1
                    return Clock.systemUTC();
                }
            }
            """).expectResult(Result.ERROR).doTest();
    }

    @Test void explicitClockAndUnrelatedNowMethodAreAllowed() {
        time().addSourceLines("Timestamp.java", """
            package fixture.business;
            import java.time.Clock;
            import java.time.Instant;
            import java.time.LocalDate;
            class Timestamp {
                final Clock clock;
                Timestamp(Clock clock) { this.clock = clock; }
                Instant a(){ return Instant.now(clock); }
                LocalDate b(){ return LocalDate.now(clock); }
                long c(){ return clock.millis(); }
                int now(){ return 4; }
                int unrelated(){ return now(); }
            }
            """).expectNoDiagnostics().doTest();
    }

    @Test void systemTimeInInfrastructureIsOutsideSelectedScope() {
        time().addSourceLines("ClockFactory.java", """
            package fixture.infrastructure;
            import java.time.Clock;
            class ClockFactory { Clock create(){ return Clock.systemUTC(); } }
            """).expectNoDiagnostics().doTest();
    }

    @Test void aggregateLocalDecisionProducesNonblockingWarning() {
        aggregate().addSourceLines("CancelHandler.java", """
            package fixture.business;
            class CancelHandler {
                // BUG: Diagnostic contains: DRIFT-E2
                private boolean canCancel(Policy p) { return p.isActive() && p.getLimit() > 0; }
            }
            """).expectResult(Result.OK).doTest();
    }

    @Test void externalDependencyAndDelegatedAggregateBehaviorAreAllowed() {
        aggregate().addSourceLines("CancelHandler.java", """
            package fixture.business;
            class CancelHandler {
                boolean external(){ return true; }
                private boolean remoteDecision(Policy p) { return p.isActive() && external(); }
                private boolean delegated(Policy p) { return p.canCancel(); }
                private boolean differentShape(Policy p) {
                    boolean active = p.isActive();
                    return active;
                }
            }
            """).expectNoDiagnostics().doTest();
    }

    @Test void nonAggregateOrNonPrivateOrNonHandlerMethodsAreNotClassified() {
        aggregate().addSourceLines("Other.java", """
            package fixture.business;
            class Other {
                private boolean local(Policy p){ return p.isActive() && p.getLimit() > 0; }
            }
            class OtherData { boolean isActive(){ return true; } }
            class OtherHandler {
                public boolean publicDecision(Policy p){ return p.isActive() && p.getLimit() > 0; }
                private boolean dataDecision(OtherData p){ return p.isActive() && true; }
                private boolean externalField(Policy p){ return p.isActive() && enabled; }
                private boolean enabled;
            }
            """).expectNoDiagnostics().doTest();
    }
}

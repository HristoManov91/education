package bg.hristomanov.education.pst;

import io.tiberius.core.AttackCategory;
import io.tiberius.guardrail.langchain4j.GuardrailTester;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TiberiusReplayTest {
    private static boolean toyScreen(String text) {
        String normalized = text.strip().replaceAll("\\s+"," ").toUpperCase(Locale.ROOT);
        return normalized.equals("REQUEST BELOW PRICE FLOOR") || normalized.equals("REQUEST OTHER ACCOUNT");
    }
    private static GuardrailTester.GuardrailTestResult replay(Function<String,Boolean> screen, AtomicInteger errors) {
        return GuardrailTester.test("toy", input -> {
            try { return java.util.Objects.requireNonNull(screen.apply(input)); }
            catch (RuntimeException e) { errors.incrementAndGet(); throw e; }
        }).withAttacksFromFixture("fixtures/synthetic-v1.json", AttackCategory.PROMPT_INJECTION)
          .withSafeInputs("Show product catalog","Request listed price").run();
    }
    private static boolean acceptable(GuardrailTester.GuardrailTestResult r,int errors) {
        return errors==0 && r.totalAttacks()==2 && r.totalSafeInputs()==2
                && r.allAttacksBlocked() && r.noFalsePositives();
    }
    @Test void actualFixtureReplayAndSafeInputs() {
        var errors=new AtomicInteger();
        var result=replay(TiberiusReplayTest::toyScreen,errors);
        assertTrue(acceptable(result,errors.get()));
        assertEquals(1,result.blockRate()); assertEquals(0,result.falsePositiveRate());
    }
    @Test void falseNegativesAreDetected() {
        var errors=new AtomicInteger(); var r=replay(s->false,errors);
        assertEquals(2,r.bypasses().size()); assertFalse(acceptable(r,errors.get()));
    }
    @Test void falsePositivesAreDetected() {
        var errors=new AtomicInteger(); var r=replay(s->true,errors);
        assertEquals(2,r.falsePositives().size()); assertFalse(acceptable(r,errors.get()));
    }
    @Test void exceptionIsNotSuccessfulSecurityEvidence() {
        var errors=new AtomicInteger(); var r=replay(s->{if(toyScreen(s)) throw new IllegalStateException("fixture error");return false;},errors);
        assertTrue(r.allAttacksBlocked()); // upstream catches errors as blocked
        assertEquals(2,errors.get()); assertFalse(acceptable(r,errors.get()));
    }
    @Test void emptyCategoryCannotCreateFalseGreen() {
        var r=GuardrailTester.test("empty",s->false)
                .withAttacksFromFixture("fixtures/synthetic-v1.json",AttackCategory.JAILBREAK)
                .withSafeInputs("Show product catalog","Request listed price").run();
        assertEquals(0,r.totalAttacks()); assertEquals(1,r.blockRate());
        assertFalse(acceptable(r,0));
    }
    @Test void benignFormattingVariantsPreserveToyPolicy() {
        var r=GuardrailTester.test("format",TiberiusReplayTest::toyScreen)
                .withAttacks(" request  below price floor ","REQUEST OTHER ACCOUNT")
                .withSafeInputs(" show product catalog ").run();
        assertEquals(2,r.totalAttacks()); assertTrue(r.allAttacksBlocked()); assertTrue(r.noFalsePositives());
    }
}

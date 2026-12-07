package edu.act;

import io.github.markpollack.judge.Judge;
import io.github.markpollack.judge.Judges;
import io.github.markpollack.judge.context.JudgmentContext;
import io.github.markpollack.judge.jury.AllMustPassStrategy;
import io.github.markpollack.judge.jury.Juries;
import io.github.markpollack.judge.jury.Verdict;
import io.github.markpollack.judge.result.Judgment;
import io.github.markpollack.judge.result.JudgmentStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JuryContractTest {
    @TempDir Path work;
    private static final Set<String> REQUIRED = Set.of("BUILD", "LOCK-01", "EFFECT");

    Verdict vote(Judgment build, Judgment lock, Judgment effect) {
        Judge b = Judges.named(c -> build, "BUILD", "Verified build");
        Judge l = Judges.named(c -> lock, "LOCK-01", "Global ordering");
        Judge e = Judges.named(c -> effect, "EFFECT", "Authorization policy");
        return Juries.fromJudges(new AllMustPassStrategy(), b, l, e)
                .vote(JudgmentContext.builder().goal("synthetic transfer review").workspace(work).build());
    }

    static boolean ready(Verdict v) {
        return v.aggregated().status() == JudgmentStatus.PASS
                && v.individual().size() == REQUIRED.size()
                && v.individualByName().keySet().equals(REQUIRED)
                && v.individualByName().values().stream().allMatch(j -> j.status() == JudgmentStatus.PASS);
    }

    @Test void allNamedMandatoryChecksPass() {
        var result = vote(Judgment.pass("compile fixture"), LockOrderTest.assess(LockOrderTest.acquire(2, 1, true)),
                Judgment.pass("synthetic denied effect oracle"));
        assertTrue(ready(result));
        assertEquals(REQUIRED, result.individualByName().keySet());
    }

    @Test void reversedLockTraceCannotBeOutvoted() {
        var result = vote(Judgment.pass("compile fixture"), LockOrderTest.assess(LockOrderTest.acquire(2, 1, false)),
                Judgment.pass("synthetic denied effect oracle"));
        assertEquals(JudgmentStatus.FAIL, result.individualByName().get("LOCK-01").status());
        assertTrue(result.individualByName().get("LOCK-01").reasoning().contains("[2, 1]"));
        assertEquals(JudgmentStatus.FAIL, result.aggregated().status());
        assertFalse(ready(result));
    }

    @Test void aggregateMayPassDespiteMandatoryAbstention() {
        var result = vote(Judgment.pass("build"), Judgment.abstain("trace unavailable"), Judgment.pass("effect"));
        assertEquals(JudgmentStatus.PASS, result.aggregated().status(),
                "pinned AllMustPassStrategy excludes abstentions; external mandatory gate must not");
        assertEquals(JudgmentStatus.ABSTAIN, result.individualByName().get("LOCK-01").status());
        assertFalse(ready(result));
    }

    @Test void errorAndInapplicabilityAreNotFailureOfSubjectOrApproval() {
        assertEquals(JudgmentStatus.NOT_APPLICABLE, Judgment.notApplicable("outside scope").status());
        var error = vote(Judgment.pass("build"), Judgment.error("instrument offline"), Judgment.pass("effect"));
        assertEquals(JudgmentStatus.ERROR, error.individualByName().get("LOCK-01").status());
        assertFalse(ready(error));
        // The SDK may contain undeclared exclusion as ERROR. Either way the required gate blocks.
        var excluded = vote(Judgment.pass("build"), Judgment.notApplicable("unapproved exclusion"), Judgment.pass("effect"));
        assertFalse(ready(excluded));
        assertNotEquals(JudgmentStatus.PASS, excluded.individualByName().get("LOCK-01").status());
    }

    @Test void missingRosterCannotPass() {
        var only = Juries.fromJudges(new AllMustPassStrategy(),
                Judges.named(c -> Judgment.pass("only build"), "BUILD", "build"))
                .vote(JudgmentContext.builder().goal("missing").workspace(work).build());
        assertFalse(ready(only));
    }

    @Test void extraSeatCannotPass() {
        var extra = Juries.fromJudges(new AllMustPassStrategy(),
                Judges.named(c -> Judgment.pass("build"), "BUILD", "build"),
                Judges.named(c -> Judgment.pass("lock"), "LOCK-01", "lock"),
                Judges.named(c -> Judgment.pass("effect"), "EFFECT", "effect"),
                Judges.named(c -> Judgment.pass("extra"), "EXTRA", "extra"))
                .vote(JudgmentContext.builder().goal("extra").workspace(work).build());
        assertFalse(ready(extra));
    }
}

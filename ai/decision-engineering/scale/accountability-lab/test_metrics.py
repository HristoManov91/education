from dataclasses import replace
from fractions import Fraction
import unittest

from metrics import (Attempt, CompletedTask, InvalidMetrics, Outcome, PlannedTask,
                     ReviewDay, compare, pilot_decision, review_flow, summarize)
from run_pilot import BASELINE, DAYS, ROSTER, VARIANT, attempt, task


class MetricsTest(unittest.TestCase):
    def test_matched_example_counts_all_tasks_attempts_and_costs(self):
        base, ai = compare(ROSTER, BASELINE, VARIANT, 6000)
        self.assertEqual((3, 0, 0), (base.accepted, base.rejected, base.abandoned))
        self.assertEqual((2, 0, 1), (ai.accepted, ai.rejected, ai.abandoned))
        self.assertEqual(4, ai.attempts)
        self.assertEqual(2, ai.unsuccessful_attempts)
        self.assertEqual((55, 145, 110), (ai.implementation_minutes, ai.review_minutes, ai.rework_minutes))
        self.assertEqual(310, ai.labor_minutes)
        self.assertEqual(550, ai.elapsed_minutes_sum)
        self.assertEqual(600, ai.direct_cents)
        self.assertEqual(27000, base.total_cents)
        self.assertEqual(31600, ai.total_cents)
        self.assertEqual(9000, base.cents_per_accepted)
        self.assertEqual(15800, ai.cents_per_accepted)
        self.assertEqual(9150, ai.unsuccessful_task_cents)
        self.assertEqual(Fraction(2, 3), ai.accepted_fraction)

    def test_missing_duplicate_and_extra_tasks_cannot_improve_metrics(self):
        for results in (VARIANT[:-1], VARIANT + (VARIANT[0],),
                        VARIANT[:-1] + (task(PlannedTask("D", "extra", "other"),
                                             [attempt("D", 1, 0, 0)], 1),)):
            with self.assertRaisesRegex(InvalidMetrics, "task result"):
                summarize(ROSTER, results, 6000)

    def test_changed_task_units_or_criteria_denied(self):
        for changed in (replace(ROSTER[0], comparable_unit="easier"),
                        replace(ROSTER[0], criterion="weaker")):
            variant = (replace(VARIANT[0], task=changed),) + VARIANT[1:]
            with self.assertRaisesRegex(InvalidMetrics, "unit or acceptance"):
                compare(ROSTER, BASELINE, variant, 6000)

    def test_duplicate_attempt_cannot_be_double_counted(self):
        second = replace(VARIANT[1], attempts=(replace(VARIANT[1].attempts[0], id="ai-A"),
                                             VARIANT[1].attempts[1]))
        with self.assertRaisesRegex(InvalidMetrics, "duplicate attempt"):
            summarize(ROSTER, (VARIANT[0], second, VARIANT[2]), 6000)

    def test_zero_accepted_undefined_unit_cost_but_keeps_all_spend(self):
        failed = tuple(task(p, [attempt("failed-" + p.id, 15, 10, 5, 50, 0, Outcome.REJECTED)],
                            60, Outcome.REJECTED) for p in ROSTER)
        result = summarize(ROSTER, failed, 6000)
        self.assertEqual(9150, result.total_cents)
        self.assertEqual(9150, result.unsuccessful_task_cents)
        self.assertIsNone(result.cents_per_accepted)
        self.assertEqual(0, result.accepted_fraction)

    def test_acceptance_needs_independent_evidence_and_terminal_consistency(self):
        with self.assertRaisesRegex(InvalidMetrics, "independent evidence"):
            replace(BASELINE[0], independent_acceptance=False)
        with self.assertRaisesRegex(InvalidMetrics, "terminal"):
            replace(BASELINE[0], outcome=Outcome.REJECTED)
        with self.assertRaisesRegex(InvalidMetrics, "terminal"):
            replace(BASELINE[0], attempts=(BASELINE[0].attempts[0], BASELINE[0].attempts[0]))
        with self.assertRaisesRegex(InvalidMetrics, "attempts"):
            replace(BASELINE[0], attempts=())

    def test_negative_or_ambiguous_units_rejected_exact_fractional_cost(self):
        for invalid in (-1, 0.1, True):
            with self.assertRaises(InvalidMetrics):
                replace(BASELINE[0].attempts[0], review_minutes=invalid)
            with self.assertRaises(InvalidMetrics):
                summarize(ROSTER, BASELINE, invalid)
        sample = task(ROSTER[0], [attempt("fraction", 1, 0, 0)], 2)
        result = summarize(ROSTER[:1], (sample,), 100)
        self.assertEqual(Fraction(5, 3), result.total_cents)
        self.assertEqual(Fraction(5, 3), result.cents_per_accepted)

    def test_quality_acceptance_cost_and_human_review_are_distinct(self):
        base, ai = compare(ROSTER, BASELINE, VARIANT, 6000)
        self.assertEqual("STOP_QUALITY", pilot_decision(base, ai, max_escaped_defects=0))
        self.assertEqual("HOLD_ACCEPTANCE", pilot_decision(base, ai, max_escaped_defects=1))
        costly = replace(base, total_cents=base.total_cents + 1)
        self.assertEqual("HOLD_COST", pilot_decision(base, costly, max_escaped_defects=0))
        self.assertEqual("ELIGIBLE_FOR_HUMAN_PILOT_REVIEW",
                         pilot_decision(base, base, max_escaped_defects=0))
        zero = replace(base, accepted=0)
        self.assertEqual("HOLD_INSUFFICIENT_OUTCOMES",
                         pilot_decision(zero, zero, max_escaped_defects=0))

    def test_backlog_conservation_and_observed_review_load(self):
        days = review_flow((), DAYS)
        self.assertEqual([2, 3], [d["closing"] for d in days])
        self.assertEqual([("B", "C"), ("C", "D", "E")], [d["pending_ids"] for d in days])
        for day in days:
            self.assertEqual(day["opening"] + day["arrivals"] - day["completed"], day["closing"])
            self.assertEqual(Fraction(1), day["load"])

    def test_unseen_completion_duplicate_arrival_and_capacity_overrun_denied(self):
        with self.assertRaisesRegex(InvalidMetrics, "not pending"):
            review_flow((), (ReviewDay({"A"}, {"B"}, 60, 30, 0),))
        with self.assertRaisesRegex(InvalidMetrics, "already recorded"):
            review_flow((), DAYS + (ReviewDay({"A"}, set(), 60, 0, 0),))
        with self.assertRaisesRegex(InvalidMetrics, "capacity"):
            ReviewDay({"A"}, set(), -1, 0, 0)
        with self.assertRaisesRegex(InvalidMetrics, "exceeds"):
            ReviewDay({"A"}, set(), 60, 50, 20)
        with self.assertRaisesRegex(InvalidMetrics, "duplicate"):
            ReviewDay(("A", "A"), (), 60, 0, 0)

    def test_zero_capacity_is_not_zero_load_and_backlog_is_retained(self):
        result = review_flow(("old",), (ReviewDay({"new"}, set(), 0, 0, 0),))[0]
        self.assertIsNone(result["load"])
        self.assertEqual(("new", "old"), result["pending_ids"])


if __name__ == "__main__":
    unittest.main()

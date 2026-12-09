"""Worked deterministic example: faster generation, worse delivery."""
from fractions import Fraction

from metrics import (Attempt, CompletedTask, Outcome, PlannedTask, ReviewDay,
                     compare, pilot_decision, review_flow)

ROSTER = (
    PlannedTask("A", "small comparable change", "independent criterion A"),
    PlannedTask("B", "small comparable change", "independent criterion B"),
    PlannedTask("C", "small comparable change", "independent criterion C"),
)

def attempt(id, impl, review, rework, provider=0, infra=0, outcome=Outcome.ACCEPTED):
    return Attempt(id, impl, review, rework, provider, infra, outcome)


def task(plan, attempts, elapsed, outcome=Outcome.ACCEPTED, defects=0):
    return CompletedTask(plan, tuple(attempts), elapsed, outcome,
                         outcome == Outcome.ACCEPTED, defects)


BASELINE = tuple(task(p, [attempt("base-" + p.id, 60, 20, 10)], 120) for p in ROSTER)
VARIANT = (
    task(ROSTER[0], [attempt("ai-A", 15, 40, 35, 100, 50)], 150),
    task(ROSTER[1], [attempt("ai-B1", 10, 30, 25, 100, 50, Outcome.REJECTED),
                     attempt("ai-B2", 10, 35, 20, 100, 50)], 220, defects=1),
    task(ROSTER[2], [attempt("ai-C", 20, 40, 30, 100, 50, Outcome.ABANDONED)],
         180, Outcome.ABANDONED),
)
DAYS = (
    ReviewDay({"A", "B", "C"}, {"A"}, 120, 80, 40),
    ReviewDay({"D", "E"}, {"B"}, 120, 90, 30),
)


def main():
    baseline, variant = compare(ROSTER, BASELINE, VARIANT, 6000)
    # Independent worked oracle: 270 labor minutes * 100 cents/minute;
    # variant 310 minutes plus 4 x 150 cents.
    assert baseline.implementation_minutes == 180
    assert variant.implementation_minutes == 55
    assert baseline.total_cents == 27000 and baseline.cents_per_accepted == 9000
    assert variant.total_cents == 31600 and variant.cents_per_accepted == 15800
    assert variant.unsuccessful_task_cents == 9150
    assert variant.accepted_fraction == Fraction(2, 3)
    assert pilot_decision(baseline, variant, max_escaped_defects=0) == "STOP_QUALITY"
    flow = review_flow((), DAYS)
    assert [day["closing"] for day in flow] == [2, 3]
    assert all(day["load"] == 1 for day in flow)
    for name, result in (("baseline", baseline), ("variant", variant)):
        print(f"{name}: accepted={result.accepted}/{result.planned}; "
              f"implementation={result.implementation_minutes} min; "
              f"review={result.review_minutes}; rework={result.rework_minutes}; "
              f"cost={float(result.total_cents / 100):.2f}; "
              f"cost/accepted={float(result.cents_per_accepted / 100):.2f}; "
              f"escaped defects={result.escaped_defects}")
    print("review backlog:", [day["closing"] for day in flow])
    print("SYNTHETIC_PILOT_CONTRACTS_PASS; STOP_QUALITY; no measured AI uplift")


if __name__ == "__main__":
    main()

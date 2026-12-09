"""Synthetic matched-task accounting; no causal productivity estimator.

All time quantities are integer minutes. Labor is person-time; elapsed time
may overlap across tasks and must not be used to calculate staffing cost.
Provider and infrastructure costs are integer cents, labor is exact Fraction.
"""
from dataclasses import dataclass
from enum import Enum
from fractions import Fraction


class InvalidMetrics(ValueError):
    pass


def require(ok, reason):
    if not ok:
        raise InvalidMetrics(reason)


def nonnegative_int(value):
    return type(value) is int and value >= 0


class Outcome(str, Enum):
    ACCEPTED = "ACCEPTED"
    REJECTED = "REJECTED"
    ABANDONED = "ABANDONED"


@dataclass(frozen=True)
class PlannedTask:
    id: str
    comparable_unit: str
    criterion: str

    def __post_init__(self):
        require(all(isinstance(x, str) and x.strip() for x in
                    (self.id, self.comparable_unit, self.criterion)), "task identity required")


@dataclass(frozen=True)
class Attempt:
    id: str
    implementation_minutes: int
    review_minutes: int
    rework_minutes: int
    provider_cents: int
    infra_cents: int
    outcome: Outcome

    def __post_init__(self):
        require(isinstance(self.id, str) and self.id.strip(), "attempt identity required")
        require(all(nonnegative_int(x) for x in (self.implementation_minutes,
                    self.review_minutes, self.rework_minutes, self.provider_cents,
                    self.infra_cents)), "invalid attempt amounts")
        require(isinstance(self.outcome, Outcome), "invalid attempt outcome")

    @property
    def labor_minutes(self):
        return self.implementation_minutes + self.review_minutes + self.rework_minutes

    @property
    def direct_cents(self):
        return self.provider_cents + self.infra_cents


@dataclass(frozen=True)
class CompletedTask:
    task: PlannedTask
    attempts: tuple
    elapsed_minutes: int
    outcome: Outcome
    independent_acceptance: bool
    escaped_defects: int = 0

    def __post_init__(self):
        object.__setattr__(self, "attempts", tuple(self.attempts))
        require(isinstance(self.task, PlannedTask), "task must match frozen roster")
        require(nonnegative_int(self.elapsed_minutes) and nonnegative_int(self.escaped_defects),
                "invalid elapsed time or defect count")
        require(isinstance(self.outcome, Outcome) and type(self.independent_acceptance) is bool,
                "explicit outcome and acceptance required")
        require(bool(self.attempts) and all(isinstance(a, Attempt) for a in self.attempts),
                "all task attempts must be recorded")
        require(self.attempts[-1].outcome == self.outcome
                and all(a.outcome != Outcome.ACCEPTED for a in self.attempts[:-1]),
                "inconsistent terminal outcome")
        require((self.outcome == Outcome.ACCEPTED) == self.independent_acceptance,
                "accepted task needs independent evidence")
        require(self.outcome == Outcome.ACCEPTED or self.escaped_defects == 0,
                "escaped defects belong to accepted work")


@dataclass(frozen=True)
class Summary:
    planned: int
    accepted: int
    rejected: int
    abandoned: int
    attempts: int
    unsuccessful_attempts: int
    implementation_minutes: int
    review_minutes: int
    rework_minutes: int
    elapsed_minutes_sum: int
    direct_cents: int
    total_cents: Fraction
    unsuccessful_task_cents: Fraction
    escaped_defects: int

    @property
    def accepted_fraction(self):
        return Fraction(self.accepted, self.planned)

    @property
    def labor_minutes(self):
        return self.implementation_minutes + self.review_minutes + self.rework_minutes

    @property
    def cents_per_accepted(self):
        return self.total_cents / self.accepted if self.accepted else None


def roster_map(roster):
    roster = tuple(roster)
    require(bool(roster) and all(isinstance(x, PlannedTask) for x in roster),
            "nonempty frozen task roster required")
    result = {x.id: x for x in roster}
    require(len(result) == len(roster), "duplicate planned task")
    return result


def summarize(roster, tasks, hourly_labor_cents):
    expected = roster_map(roster)
    tasks = tuple(tasks)
    require(nonnegative_int(hourly_labor_cents), "invalid labor rate")
    require(all(isinstance(t, CompletedTask) for t in tasks), "invalid task result")
    observed = {t.task.id: t for t in tasks}
    require(len(observed) == len(tasks) and set(observed) == set(expected),
            "missing/duplicate/extra task result")
    require(all(t.task == expected[t.task.id] for t in tasks),
            "task unit or acceptance criterion changed")
    attempts = [a for t in tasks for a in t.attempts]
    require(len({a.id for a in attempts}) == len(attempts), "duplicate attempt identity")

    def cost(items):
        return sum((Fraction(a.labor_minutes * hourly_labor_cents, 60) + a.direct_cents
                    for a in items), Fraction(0))

    accepted = sum(t.outcome == Outcome.ACCEPTED for t in tasks)
    rejected = sum(t.outcome == Outcome.REJECTED for t in tasks)
    abandoned = sum(t.outcome == Outcome.ABANDONED for t in tasks)
    return Summary(
        len(expected), accepted, rejected, abandoned, len(attempts),
        sum(a.outcome != Outcome.ACCEPTED for a in attempts),
        sum(a.implementation_minutes for a in attempts),
        sum(a.review_minutes for a in attempts),
        sum(a.rework_minutes for a in attempts),
        sum(t.elapsed_minutes for t in tasks),
        sum(a.direct_cents for a in attempts), cost(attempts),
        cost(a for t in tasks if t.outcome != Outcome.ACCEPTED for a in t.attempts),
        sum(t.escaped_defects for t in tasks),
    )


def compare(roster, baseline, variant, hourly_labor_cents):
    # Both arms are evaluated against the same predeclared task and criterion roster.
    roster = tuple(roster)
    return (summarize(roster, baseline, hourly_labor_cents),
            summarize(roster, variant, hourly_labor_cents))


def pilot_decision(baseline, variant, *, max_escaped_defects):
    """Illustrative conservative decision; not a statistical acceptance test."""
    require(nonnegative_int(max_escaped_defects), "invalid quality threshold")
    if variant.escaped_defects > max_escaped_defects:
        return "STOP_QUALITY"
    if variant.accepted_fraction < baseline.accepted_fraction:
        return "HOLD_ACCEPTANCE"
    if baseline.cents_per_accepted is None or variant.cents_per_accepted is None:
        return "HOLD_INSUFFICIENT_OUTCOMES"
    if variant.cents_per_accepted > baseline.cents_per_accepted:
        return "HOLD_COST"
    return "ELIGIBLE_FOR_HUMAN_PILOT_REVIEW"


@dataclass(frozen=True)
class ReviewDay:
    # Each set is a task-ID roster, not the number of generated PRs.
    arrivals: frozenset
    completed: frozenset
    capacity_minutes: int
    review_minutes: int
    rework_minutes: int

    def __post_init__(self):
        for name in ("arrivals", "completed"):
            original = tuple(getattr(self, name))
            require(all(isinstance(x, str) and x.strip() for x in original)
                    and len(original) == len(set(original)), "invalid or duplicate day task")
            object.__setattr__(self, name, frozenset(original))
        require(all(nonnegative_int(x) for x in (self.capacity_minutes,
                    self.review_minutes, self.rework_minutes)), "invalid review capacity")
        require(self.review_minutes + self.rework_minutes <= self.capacity_minutes,
                "reported reviewer work exceeds available person-time")


def review_flow(initial, days):
    initial = tuple(initial)
    require(all(isinstance(x, str) and x.strip() for x in initial)
            and len(initial) == len(set(initial)), "invalid initial backlog")
    pending = set(initial)
    seen = set(initial)
    result = []
    for day in days:
        require(isinstance(day, ReviewDay), "invalid day")
        require(not seen & day.arrivals, "task arrival already recorded")
        start = len(pending)
        pending.update(day.arrivals)
        seen.update(day.arrivals)
        require(day.completed <= pending, "completed work was not pending")
        pending.difference_update(day.completed)
        used = day.review_minutes + day.rework_minutes
        result.append({
            "opening": start,
            "arrivals": len(day.arrivals),
            "completed": len(day.completed),
            "closing": len(pending),
            "pending_ids": tuple(sorted(pending)),
            "capacity_minutes": day.capacity_minutes,
            "used_minutes": used,
            "load": Fraction(used, day.capacity_minutes) if day.capacity_minutes else None,
        })
    return result

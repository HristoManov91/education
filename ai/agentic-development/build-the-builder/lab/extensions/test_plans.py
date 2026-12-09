from dataclasses import replace
import unittest
from catalog import Rejected
from plans import Worker, admit_plan

GRANT = frozenset({"api", "ui", "contract"})
PLAN = (
    Worker("lead", None, (), GRANT, {"contract"}, set()),
    Worker("backend", "lead", (), {"api", "contract"}, {"contract"}, {"api"}),
    Worker("frontend", "lead", ("backend",), {"ui", "contract"}, {"contract"}, {"ui"}),
)


class PlanTest(unittest.TestCase):
    def admit(self, plan=PLAN, **changes):
        return admit_plan(plan, **({"max_workers": 3, "max_depth": 2, "approved": GRANT} | changes))

    def test_valid_dynamic_plan_is_bounded_and_scope_isolated(self):
        self.assertEqual(("backend", "frontend", "lead"), self.admit())
        self.assertEqual(frozenset({"contract"}), PLAN[1].context)
        self.assertEqual(frozenset({"api"}), PLAN[1].writes)

    def test_worker_count_depth_and_duplicate_identity_denied(self):
        for change in ({"max_workers": 2}, {"max_depth": 1}):
            with self.assertRaises(Rejected):
                self.admit(**change)
        with self.assertRaisesRegex(Rejected, "duplicate"):
            self.admit((PLAN[0], PLAN[1], PLAN[1]))

    def test_cycles_and_unknown_references_denied(self):
        for plan in ((replace(PLAN[0], parent="frontend"), *PLAN[1:]),
                     (PLAN[0], replace(PLAN[1], dependencies=("frontend",)), PLAN[2]),
                     (PLAN[0], replace(PLAN[1], dependencies=("unknown",)), PLAN[2])):
            with self.assertRaises(Rejected):
                self.admit(plan)

    def test_delegation_cannot_expand_parent_or_global_grant(self):
        lead = replace(PLAN[0], grants={"contract", "ui"})
        with self.assertRaisesRegex(Rejected, "escalates"):
            self.admit((lead, *PLAN[1:]))
        with self.assertRaisesRegex(Rejected, "outside approved"):
            self.admit(approved={"contract", "api"})
        with self.assertRaisesRegex(Rejected, "outside grant"):
            replace(PLAN[1], context={"ui"})

    def test_write_overlap_rejected_even_when_dependencies_exist(self):
        child = replace(PLAN[2], grants=GRANT, writes={"api"})
        with self.assertRaisesRegex(Rejected, "overlapping"):
            self.admit((PLAN[0], PLAN[1], child))


if __name__ == "__main__":
    unittest.main()

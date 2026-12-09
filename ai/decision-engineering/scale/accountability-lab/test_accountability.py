"""Synthetic trusted decisions, real Git revision/paths, no external actions."""
from dataclasses import replace
from pathlib import Path
import tempfile
import unittest

from accountability import (
    Action, Actor, Authorization, Check, Denied, Evidence, Execution, Facts,
    Review, ReviewKind, Risk, Task, admit, authorize, classify,
    eligible_for_integration, git, revision, sha256,
)


class AccountabilityTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory(prefix="education-ownership-")
        self.addCleanup(folder.cleanup)
        self.repo = Path(folder.name)
        git(self.repo, "init", "-qb", "main", "--template=")
        git(self.repo, "config", "user.name", "Synthetic fixture")
        git(self.repo, "config", "user.email", "fixture@example.invalid")
        git(self.repo, "config", "commit.gpgsign", "false")
        (self.repo / "lesson.txt").write_text("baseline\n")
        (self.repo / "oracle.txt").write_text("independent protected fixture\n")
        self.base = self.commit("baseline")
        (self.repo / "lesson.txt").write_text("reviewed teaching change\n")
        self.head = self.commit("candidate")
        self.task = self.make_task(Facts(True, business_logic=True))

    def commit(self, message):
        git(self.repo, "add", "-A")
        git(self.repo, "commit", "-qm", message)
        return revision(self.repo)

    def make_task(self, facts):
        return Task("fixture-42", sha256(b"approved requirement"), "policy-v1", facts,
                    self.base, frozenset({"lesson.txt"}), frozenset({"scope", "behavior"}),
                    "engineer", "peer", "owner", "specialist", 500)

    def receipts(self, task=None, actor=Actor.AGENT, head=None):
        task = task or self.task
        head = head or self.head
        authorization = authorize(task, task.owner)
        execution = Execution(task.fingerprint, head, actor,
                              "fixture-runtime-v1" if actor == Actor.AGENT else "human",
                              "fixture-model-v1" if actor == Actor.AGENT else "human-only", 100)
        # Independent local fixture oracle (not a generated test or real remote CI signature).
        check_scope = git(self.repo, "show", head + ":oracle.txt") == b"independent protected fixture\n"
        check_behavior = git(self.repo, "show", head + ":lesson.txt") == b"reviewed teaching change\n"
        evidence = Evidence(task.fingerprint, head, "fixture-run-1",
                            (Check("scope", "PASS" if check_scope else "FAIL", True),
                             Check("behavior", "PASS" if check_behavior else "FAIL", True)),
                            "trusted-fixture-ci")
        roles = [(ReviewKind.SELF, task.engineer)]
        if task.risk in (Risk.YELLOW, Risk.RED):
            roles.append((ReviewKind.PEER, task.reviewer))
        if task.risk == Risk.RED:
            roles.append((ReviewKind.SPECIALIST, task.specialist))
        roles.append((ReviewKind.OWNER, task.owner))
        reviews = tuple(Review(task.fingerprint, head, person, Actor.HUMAN, kind, i + 1, True)
                        for i, (kind, person) in enumerate(roles))
        return dict(task=task, authorization=authorization, execution=execution,
                    evidence=evidence, reviews=reviews, requester=task.owner)

    def gate(self, **args):
        return eligible_for_integration(self.repo, **args)

    def test_risk_facts_are_external_and_high_impact_dominates(self):
        self.assertEqual(Risk.GREEN, classify(Facts(True)))
        for flag in ("business_logic", "public_contract", "dependency", "persistence"):
            self.assertEqual(Risk.YELLOW, classify(Facts(True, **{flag: True})))
        for flag in ("sensitive_data", "security", "money", "production_write", "irreversible"):
            self.assertEqual(Risk.RED, classify(Facts(True, business_logic=True, **{flag: True})))
        self.assertEqual(Risk.UNKNOWN, classify(Facts(False)))
        with self.assertRaises(Denied):
            Facts(True, security="unknown")

    def test_unknown_or_wrong_owner_cannot_authorize(self):
        with self.assertRaisesRegex(Denied, "unclassified"):
            authorize(self.make_task(Facts(False)), "owner")
        with self.assertRaisesRegex(Denied, "owner"):
            authorize(self.task, "agent")

    def test_execution_tiers_and_separate_integration(self):
        for facts in (Facts(True), Facts(True, business_logic=True), Facts(True, security=True)):
            task = self.make_task(facts)
            auth = authorize(task, "owner")
            self.assertTrue(admit(task, auth, Actor.AGENT, Action.PLAN))
            self.assertTrue(admit(task, auth, Actor.HUMAN, Action.EDIT))
            for action in (Action.EDIT, Action.VERIFY):
                if task.risk == Risk.RED:
                    with self.assertRaisesRegex(Denied, "planning only"):
                        admit(task, auth, Actor.AGENT, action)
                else:
                    self.assertTrue(admit(task, auth, Actor.AGENT, action))
            for actor in Actor:
                with self.assertRaisesRegex(Denied, "integration"):
                    admit(task, auth, actor, Action.INTEGRATE)

    def test_no_risk_downgrade_and_changed_contract_invalidates_authorization(self):
        auth = authorize(self.task, "owner")
        for changed in (replace(self.task, facts=Facts(True, security=True)),
                        replace(self.task, policy_revision="policy-v2"),
                        replace(self.task, spec_digest=sha256(b"new spec")),
                        replace(self.task, budget_cents=1000)):
            with self.assertRaisesRegex(Denied, "stale"):
                admit(changed, auth, Actor.AGENT, Action.PLAN)
        with self.assertRaisesRegex(Denied, "stale"):
            admit(self.task, replace(auth, risk=Risk.GREEN), Actor.AGENT, Action.EDIT)

    def test_budget_limit_cannot_be_raised_by_agent(self):
        auth = authorize(self.task, "owner")
        self.assertTrue(admit(self.task, auth, Actor.AGENT, Action.EDIT, quoted_cents=500))
        for cost in (501, -1, True):
            with self.assertRaisesRegex(Denied, "cap"):
                admit(self.task, auth, Actor.AGENT, Action.EDIT, quoted_cents=cost)

    def test_green_yellow_and_red_human_exact_candidate_positive(self):
        for facts in (Facts(True), Facts(True, business_logic=True), Facts(True, money=True)):
            task = self.make_task(facts)
            actor = Actor.HUMAN if task.risk == Risk.RED else Actor.AGENT
            self.assertEqual("ELIGIBLE_FOR_INTEGRATION_REVIEW", self.gate(**self.receipts(task, actor)))

    def test_red_agent_implementation_denied_even_with_all_green_receipts(self):
        task = self.make_task(Facts(True, security=True))
        with self.assertRaisesRegex(Denied, "human implemented"):
            self.gate(**self.receipts(task))

    def test_provenance_missing_model_wrong_contract_or_overspend(self):
        for updates in (dict(model=""), dict(runtime=""), dict(fingerprint="other"), dict(spent_cents=501)):
            args = self.receipts()
            args["execution"] = replace(args["execution"], **updates)
            with self.assertRaises(Denied):
                self.gate(**args)
        args = self.receipts(actor=Actor.HUMAN)
        args["execution"] = replace(args["execution"], model="fixture-model-v1")
        with self.assertRaisesRegex(Denied, "human-only"):
            self.gate(**args)

    def test_actual_protected_path_change_rejected_even_with_claimed_green_checks(self):
        git(self.repo, "reset", "--hard", self.base)
        (self.repo / "lesson.txt").write_text("reviewed teaching change\n")
        (self.repo / "oracle.txt").write_text("tampered\n")
        head = self.commit("out of scope")
        args = self.receipts(head=head)
        args["evidence"] = replace(args["evidence"], checks=(Check("scope", "PASS", True),
                                                           Check("behavior", "PASS", True)))
        with self.assertRaisesRegex(Denied, "changed-path"):
            self.gate(**args)

    def test_new_commit_and_dirty_candidate_invalidate_evidence(self):
        args = self.receipts()
        (self.repo / "lesson.txt").write_text("dirty\n")
        with self.assertRaisesRegex(Denied, "dirty"):
            self.gate(**args)
        self.commit("new head")
        with self.assertRaisesRegex(Denied, "stale candidate"):
            self.gate(**args)

    def test_evidence_missing_failed_skipped_or_nonindependent_is_not_green(self):
        for checks in ((Check("scope", "PASS", True),),
                       (Check("scope", "PASS", True), Check("scope", "PASS", True)),
                       (Check("scope", "PASS", True), Check("behavior", "SKIPPED", True)),
                       (Check("scope", "PASS", True), Check("behavior", "FAIL", True)),
                       (Check("scope", "PASS", True), Check("behavior", "PASS", False))):
            args = self.receipts()
            args["evidence"] = replace(args["evidence"], checks=checks)
            with self.assertRaises(Denied):
                self.gate(**args)

    def test_stale_evidence_or_untrusted_issuer_denied(self):
        for updates in (dict(head=self.base), dict(fingerprint="old"), dict(issuer="agent"), dict(run_id="")):
            args = self.receipts()
            args["evidence"] = replace(args["evidence"], **updates)
            with self.assertRaisesRegex(Denied, "evidence"):
                self.gate(**args)

    def test_required_human_reviews_no_missing_or_self_approval(self):
        for mutation in ("missing", "agent", "self", "denied", "stale"):
            args = self.receipts()
            reviews = list(args["reviews"])
            if mutation == "missing":
                del reviews[1]
            elif mutation == "agent":
                reviews[1] = replace(reviews[1], actor=Actor.AGENT)
            elif mutation == "self":
                reviews[1] = replace(reviews[1], person=self.task.engineer)
            elif mutation == "denied":
                reviews[1] = replace(reviews[1], approved=False)
            else:
                reviews[1] = replace(reviews[1], head=self.base)
            args["reviews"] = tuple(reviews)
            with self.assertRaises(Denied):
                self.gate(**args)

    def test_review_order_and_owner_gate(self):
        args = self.receipts()
        with self.assertRaisesRegex(Denied, "owner"):
            self.gate(**(args | {"requester": "agent"}))
        for idx, seq in ((0, 4), (1, 4), (1, 1)):
            reviews = list(args["reviews"])
            reviews[idx] = replace(reviews[idx], sequence=seq)
            with self.assertRaises(Denied):
                self.gate(**(args | {"reviews": tuple(reviews)}))

    def test_red_requires_specialist_and_distinct_human_roles(self):
        args = self.receipts(self.make_task(Facts(True, irreversible=True)), Actor.HUMAN)
        args["reviews"] = tuple(r for r in args["reviews"] if r.kind != ReviewKind.SPECIALIST)
        with self.assertRaisesRegex(Denied, "review absent"):
            self.gate(**args)
        with self.assertRaisesRegex(Denied, "distinct"):
            replace(self.task, reviewer=self.task.engineer)


if __name__ == "__main__":
    unittest.main()

import unittest
from test_workflow import WorkflowTest
expected={"test_questions_and_scope_block_research","test_independent_approval_and_exact_plan","test_changed_adr_invalidates_research",
"test_git_rejects_protected_change_and_dirty_candidate","test_attempt_budget_and_non_descendant_rejected",
"test_prototype_missing_or_wrong_evidence_cannot_promote","test_sync_both_resources_and_exact_replay",
"test_partial_sync_recovers_without_repeating_story_write","test_lost_response_after_commit_uses_same_operation",
"test_external_conflict_after_story_write_not_done","test_replay_key_collision_and_wrong_body_rejected",
"test_changed_adr_or_candidate_prevents_sync"}
suite=unittest.defaultTestLoader.loadTestsFromTestCase(WorkflowTest)
assert {x._testMethodName for x in suite}==expected
r=unittest.TextTestRunner(verbosity=2).run(suite)
assert r.wasSuccessful() and r.testsRun==len(expected) and not r.skipped
print("RHE_WORKFLOW_12_NAMED_TESTS_PASS")

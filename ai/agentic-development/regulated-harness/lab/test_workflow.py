import tempfile,unittest
from pathlib import Path
from dataclasses import replace
from local_docs import serve
from workflow import *

DECISIONS={"duplicate":"exact no-op/conflict reject","missing-account":"reject","amount":"positive integer cents","tenant":"trusted scope","version":"1 only"}
PATH="src/main/Account.java"

class WorkflowTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.repo=Path(self.temp.name);git(self.repo,"init","-q")
        git(self.repo,"config","user.name","Fixture");git(self.repo,"config","user.email","fixture@example.invalid")
        self.commit(PATH,"baseline")
        self.server=serve();self.state,url=self.server.__enter__();self.addCleanup(self.server.__exit__,None,None,None)
        self.client=DocsClient(url)
        self.ledger=AttemptLedger()
    def commit(self,path,body):
        f=self.repo/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(body)
        git(self.repo,"add","--",path);git(self.repo,"commit","-qm","fixture change")
    def plan(self):return research(self.repo,self.client,"fixture-builder",[PATH],DECISIONS)
    def prepared(self):
        p=self.plan();a=approve(p,"fixture-reviewer");self.commit(PATH,"candidate")
        sha=candidate(self.repo,self.client,p,a,self.ledger,1)
        return p,a,sha,Evidence(p.fingerprint,sha,"fixture-reviewer",REQUIRED_TESTS,True,True,"PRODUCTION")
    def test_questions_and_scope_block_research(self):
        for d,qs,paths in [({},(),[PATH]),(DECISIONS,("retention",),[PATH]),(DECISIONS,(),["src/test/Expected.java"])]:
            with self.assertRaises(ValueError):research(self.repo,self.client,"fixture-builder",paths,d,qs)
    def test_independent_approval_and_exact_plan(self):
        p=self.plan()
        with self.assertRaises(ValueError):approve(p,"fixture-builder")
        a=approve(p,"fixture-reviewer")
        self.commit(PATH,"candidate")
        with self.assertRaises(ValueError):candidate(self.repo,self.client,replace(p,attempts=1),a,self.ledger,1)
    def test_changed_adr_invalidates_research(self):
        p=self.plan();a=approve(p,"fixture-reviewer");self.commit(PATH,"candidate")
        self.state.change("ADR",{"new":"rule"})
        with self.assertRaisesRegex(ValueError,"stale ADR"):candidate(self.repo,self.client,p,a,self.ledger,1)
    def test_git_rejects_protected_change_and_dirty_candidate(self):
        p=self.plan();a=approve(p,"fixture-reviewer")
        self.commit(PATH,"candidate");(self.repo/"untracked").write_text("dirty")
        with self.assertRaisesRegex(ValueError,"dirty"):candidate(self.repo,self.client,p,a,self.ledger,1)
        (self.repo/"untracked").unlink()
        self.commit("src/test/Expected.java","weakened")
        with self.assertRaisesRegex(ValueError,"out-of-scope"):candidate(self.repo,self.client,p,a,self.ledger,2)
    def test_attempt_budget_and_non_descendant_rejected(self):
        p,a,sha,e=self.prepared()
        with self.assertRaisesRegex(ValueError,"budget"):candidate(self.repo,self.client,p,a,self.ledger,3)
        git(self.repo,"checkout","--detach",p.base);git(self.repo,"checkout","--orphan","unrelated")
        git(self.repo,"commit","--allow-empty","-qm","unrelated root")
        with self.assertRaisesRegex(ValueError,"not descendant"):candidate(self.repo,self.client,p,a,self.ledger,2)
    def test_prototype_missing_or_wrong_evidence_cannot_promote(self):
        p,a,sha,e=self.prepared()
        for bad in [replace(e,track="DISCOVERY"),replace(e,passed=False),replace(e,negative_control=False),replace(e,tests=("contract",)),replace(e,candidate=p.base),replace(e,reviewer=p.builder)]:
            with self.assertRaises(ValueError):promotion(p,a,sha,bad,self.ledger)
        self.assertEqual("ELIGIBLE_FOR_SYNC",promotion(p,a,sha,e,self.ledger))
    def test_sync_both_resources_and_exact_replay(self):
        p,a,sha,e=self.prepared()
        for _ in range(2):self.assertEqual("SYNCED_FOR_INDEPENDENT_RELEASE_REVIEW",sync(self.repo,self.client,p,a,sha,e,self.ledger))
        self.assertEqual({"ADR":0,"STORY":1,"DIAGRAM":1},self.state.writes)
        for n in ("STORY","DIAGRAM"):self.assertEqual(sha,self.client.read(n).content["candidate"])
    def test_partial_sync_recovers_without_repeating_story_write(self):
        p,a,sha,e=self.prepared();self.state.fail_once.add("DIAGRAM")
        self.assertEqual("PARTIAL_OR_UNKNOWN",sync(self.repo,self.client,p,a,sha,e,self.ledger))
        self.assertEqual(1,self.state.writes["STORY"]);self.assertEqual(0,self.state.writes["DIAGRAM"])
        self.assertEqual("SYNCED_FOR_INDEPENDENT_RELEASE_REVIEW",sync(self.repo,self.client,p,a,sha,e,self.ledger))
        self.assertEqual(1,self.state.writes["STORY"]);self.assertEqual(1,self.state.writes["DIAGRAM"])
    def test_lost_response_after_commit_uses_same_operation(self):
        p,a,sha,e=self.prepared();self.state.lose_once.add("STORY")
        self.assertEqual("PARTIAL_OR_UNKNOWN",sync(self.repo,self.client,p,a,sha,e,self.ledger));self.assertEqual(1,self.state.writes["STORY"])
        self.assertEqual("SYNCED_FOR_INDEPENDENT_RELEASE_REVIEW",sync(self.repo,self.client,p,a,sha,e,self.ledger))
        self.assertEqual(1,self.state.writes["STORY"])
    def test_external_conflict_after_story_write_not_done(self):
        p,a,sha,e=self.prepared();self.state.change("DIAGRAM",{"owner":"different revision"})
        self.assertEqual("PARTIAL_CONFLICT",sync(self.repo,self.client,p,a,sha,e,self.ledger))
        self.assertEqual(1,self.state.writes["STORY"]);self.assertEqual({"owner":"different revision"},self.client.read("DIAGRAM").content)
    def test_replay_key_collision_and_wrong_body_rejected(self):
        d=self.client.read("STORY");self.client.write("STORY",{"a":1},d.etag,"key")
        with self.assertRaises(Conflict):self.client.write("STORY",{"a":2},d.etag,"key")
        self.assertEqual(1,self.state.writes["STORY"])
    def test_changed_adr_or_candidate_prevents_sync(self):
        p,a,sha,e=self.prepared();self.state.change("ADR",{"new":True})
        self.assertEqual("CONFLICT",sync(self.repo,self.client,p,a,sha,e,self.ledger));self.assertEqual(0,self.state.writes["STORY"])
        self.commit(PATH,"new candidate")
        with self.assertRaisesRegex(ValueError,"candidate changed"):sync(self.repo,self.client,p,a,sha,e,self.ledger)
    def evidence_for(self,p,sha):
        return Evidence(p.fingerprint,sha,"fixture-reviewer",REQUIRED_TESTS,True,True,"PRODUCTION")

    def test_attempt_replay_gap_and_exhaustion_rejected(self):
        p=self.plan();a=approve(p,"fixture-reviewer");self.commit(PATH,"first")
        with self.assertRaisesRegex(ValueError,"replay or gap"):
            candidate(self.repo,self.client,p,a,self.ledger,2)
        first=candidate(self.repo,self.client,p,a,self.ledger,1)
        with self.assertRaisesRegex(ValueError,"replay or gap"):
            candidate(self.repo,self.client,p,a,self.ledger,1)
        self.commit(PATH,"second")
        second=candidate(self.repo,self.client,p,a,self.ledger,2)
        self.assertNotEqual(first,second)
        with self.assertRaisesRegex(ValueError,"replay or gap"):
            candidate(self.repo,self.client,p,a,self.ledger,2)
        with self.assertRaisesRegex(ValueError,"attempt budget"):
            candidate(self.repo,self.client,p,a,self.ledger,3)
        with self.assertRaisesRegex(ValueError,"not admitted"):
            promotion(p,a,first,self.evidence_for(p,first),self.ledger)
        self.assertEqual("ELIGIBLE_FOR_SYNC",promotion(p,a,second,self.evidence_for(p,second),self.ledger))

    def test_failed_attempt_consumes_budget_and_revokes_admission(self):
        p,a,sha,e=self.prepared()
        (self.repo/"dirty").write_text("untracked")
        with self.assertRaisesRegex(ValueError,"dirty candidate"):
            candidate(self.repo,self.client,p,a,self.ledger,2)
        (self.repo/"dirty").unlink()
        with self.assertRaisesRegex(ValueError,"replay or gap"):
            candidate(self.repo,self.client,p,a,self.ledger,2)
        with self.assertRaisesRegex(ValueError,"attempt budget"):
            candidate(self.repo,self.client,p,a,self.ledger,3)
        with self.assertRaisesRegex(ValueError,"not admitted"):
            sync(self.repo,self.client,p,a,sha,e,self.ledger)
        self.assertEqual({"ADR":0,"STORY":0,"DIAGRAM":0},self.state.writes)

    def test_sync_requires_actual_admission_even_with_matching_evidence(self):
        p=self.plan();a=approve(p,"fixture-reviewer");self.commit(PATH,"candidate")
        sha=head(self.repo);e=self.evidence_for(p,sha)
        with self.assertRaisesRegex(ValueError,"not admitted"):
            promotion(p,a,None,self.evidence_for(p,None),self.ledger)
        with self.assertRaisesRegex(ValueError,"not admitted"):
            promotion(p,a,sha,e,self.ledger)
        with self.assertRaisesRegex(ValueError,"not admitted"):
            sync(self.repo,self.client,p,a,sha,e,self.ledger)
        self.assertEqual({"ADR":0,"STORY":0,"DIAGRAM":0},self.state.writes)
        self.assertEqual(sha,candidate(self.repo,self.client,p,a,self.ledger,1))
        self.assertEqual("SYNCED_FOR_INDEPENDENT_RELEASE_REVIEW",
                         sync(self.repo,self.client,p,a,sha,e,self.ledger))

    def test_sync_revalidates_baseline_empty_and_protected_diff(self):
        p=self.plan();a=approve(p,"fixture-reviewer")
        with self.assertRaisesRegex(ValueError,"no implementation"):
            sync(self.repo,self.client,p,a,p.base,self.evidence_for(p,p.base),self.ledger)
        git(self.repo,"commit","--allow-empty","-qm","empty")
        sha=head(self.repo)
        with self.assertRaisesRegex(ValueError,"empty candidate diff"):
            sync(self.repo,self.client,p,a,sha,self.evidence_for(p,sha),self.ledger)
        with self.assertRaisesRegex(ValueError,"empty candidate diff"):
            candidate(self.repo,self.client,p,a,self.ledger,1)
        self.commit("src/test/Expected.java","unauthorized")
        sha=head(self.repo)
        with self.assertRaisesRegex(ValueError,"out-of-scope"):
            sync(self.repo,self.client,p,a,sha,self.evidence_for(p,sha),self.ledger)
        self.assertEqual({"ADR":0,"STORY":0,"DIAGRAM":0},self.state.writes)

    def test_sync_rejects_dirty_and_non_descendant(self):
        p,a,sha,e=self.prepared()
        (self.repo/"dirty").write_text("untracked")
        with self.assertRaisesRegex(ValueError,"dirty candidate"):
            sync(self.repo,self.client,p,a,sha,e,self.ledger)
        (self.repo/"dirty").unlink()
        git(self.repo,"checkout","--detach",p.base);git(self.repo,"checkout","--orphan","unrelated")
        git(self.repo,"commit","--allow-empty","-qm","unrelated root")
        unrelated=head(self.repo)
        with self.assertRaisesRegex(ValueError,"not descendant"):
            sync(self.repo,self.client,p,a,unrelated,self.evidence_for(p,unrelated),self.ledger)
        self.assertEqual({"ADR":0,"STORY":0,"DIAGRAM":0},self.state.writes)

if __name__=="__main__":unittest.main()

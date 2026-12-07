import copy,json,shutil,tempfile,unittest
from pathlib import Path
from trace import ROOT,parse_spec,snapshot,coverage
from governance import TaskApproval,authorize,acceptance_ok

class SensorTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.root=Path(self.temp.name)
        shutil.copytree(ROOT/"spec",self.root/"spec")
        self.addCleanup(self.temp.cleanup)
    def mutate(self,path,old,new):
        f=self.root/"spec"/path;v=f.read_text();self.assertIn(old,v);f.write_text(v.replace(old,new,1))
    def test_valid_real_spec_and_both_process_paths(self):
        u,t,p=parse_spec(self.root);self.assertEqual(3,len(u));self.assertEqual(2,len(t));self.assertEqual(["UC-001","UC-002","UC-003","UC-001"],t["TC-001"]["uses"])
    def test_requirement_mirror_drift(self):
        self.mutate("requirements.md","FR-001 | UC-001","FR-001 | UC-002")
        with self.assertRaisesRegex(ValueError,"mirror"):parse_spec(self.root)
    def test_unknown_scoped_business_rule(self):
        self.mutate("use_cases/UC-002-book.md","UC-001 BR-002","UC-001 BR-999")
        with self.assertRaisesRegex(ValueError,"citation"):parse_spec(self.root)
    def test_duplicate_local_rule(self):
        self.mutate("use_cases/UC-001-search.md","### BR-003:","### BR-002:")
        with self.assertRaisesRegex(ValueError,"duplicate"):parse_spec(self.root)
    def test_missing_or_changed_process_path(self):
        self.mutate("test_cases/TC-001-reservation.md","search, book, cancel, search_again","search, book, cancel")
        with self.assertRaisesRegex(ValueError,"unknown journey path"):parse_spec(self.root)
    def test_unreachable_and_cyclic_bpmn_rejected(self):
        self.mutate("processes/BP-001-reservation.bpmn",'targetRef="complete"','targetRef="search"')
        with self.assertRaises(ValueError):parse_spec(self.root)
    def test_blocking_question_blocks_planned_release(self):
        self.mutate("open_questions.md","LEGACY-CUTOVER","UC-002")
        with self.assertRaisesRegex(ValueError,"blocking open question"):parse_spec(self.root)
    def mapping(self):
        u,t,p=parse_spec(self.root);m=[]
        for uid,c in u.items():
            for i,s in enumerate(c["scenarios"]):
                m.append({"kind":"UC","className":uid,"method":"case"+str(i),"id":uid,"scenario":s,
                          "rules":c["own"]+c["refs"] if i==0 else [],"path":[],"useCases":[]})
        for tid,c in t.items():
            m.append({"kind":"TC","className":tid,"method":"journey","id":tid,"scenario":"","rules":[],"path":c["path"],"useCases":c["uses"]})
        return u,t,p,m,{(x["className"],x["method"]) for x in m}
    def test_unexecuted_mapping_and_missing_scenario_cannot_pass(self):
        u,t,p,m,passed=self.mapping()
        self.assertEqual([13,13],coverage(u,t,p,m,passed,"fixture")["scenarioCoverage"])
        with self.assertRaisesRegex(ValueError,"not executed"):coverage(u,t,p,m,passed-{(m[0]["className"],m[0]["method"])},"fixture")
        with self.assertRaisesRegex(ValueError,"scenario coverage"):coverage(u,t,p,m[1:],passed,"fixture")
    def test_renamed_rule_and_duplicate_mapping_are_not_coverage(self):
        u,t,p,m,passed=self.mapping();wrong=copy.deepcopy(m);wrong[0]["rules"]=["UC-001 BR-999"]
        with self.assertRaisesRegex(ValueError,"unknown or unrelated rule"):coverage(u,t,p,wrong,passed,"fixture")
        with self.assertRaisesRegex(ValueError,"duplicate mapping"):coverage(u,t,p,m+[m[0]],passed,"fixture")
    def test_done_requires_independent_matching_snapshot(self):
        u,t,p,m,passed=self.mapping();u["UC-001"]["status"]="Done"
        digest="a"*64
        with self.assertRaisesRegex(ValueError,"Done without"):coverage(u,t,p,m,passed,digest)
        acceptance={"snapshot":"b"*64,"reviewer":"fixture-business-owner","decision":"ACCEPT","scope":sorted(p["useCases"])}
        with self.assertRaisesRegex(ValueError,"Done without"):coverage(u,t,p,m,passed,digest,acceptance)
        acceptance["snapshot"]=digest
        self.assertTrue(acceptance_ok(acceptance,digest,p["useCases"]))
        self.assertIn("FIXTURE RECORD VALIDATED",coverage(u,t,p,m,passed,digest,acceptance)["businessAcceptance"])
    def test_protected_scope_snapshot_and_bounded_fix_rounds(self):
        sha="a"*64;path="src/main/java/Allowed.java";a=TaskApproval(sha,(path,))
        self.assertEqual("ELIGIBLE_FOR_INDEPENDENT_REVIEW",authorize(a,sha,[path],2))
        for paths,head,attempt in [(["spec/use_cases/UC-001-search.md"],sha,1),(["src/test/java/Test.java"],sha,1),
            ([path],"b"*64,1),([path],sha,3),(["src/main/java/Other.java"],sha,1),([path,path],sha,1),
            (["src/main/java/../test/Bad.java"],sha,1)]:
            with self.assertRaises(ValueError):authorize(a,head,paths,attempt)
    def test_snapshot_changes_on_spec_edit(self):
        for name in ("pom.xml","inventory.json"):(self.root/name).write_text("fixture")
        before=snapshot(self.root);self.mutate("vision.md","synthetic","revised")
        self.assertNotEqual(before,snapshot(self.root))
if __name__=="__main__":unittest.main()

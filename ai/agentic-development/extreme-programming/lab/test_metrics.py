import os
from pathlib import Path
import tempfile
import unittest
import subprocess
from metrics import churn,knowledge,CAPABILITIES

class MetricsTest(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup)
        self.repo=Path(tmp.name)
        self.git("init","-q");self.git("config","user.name","XP");self.git("config","user.email","xp@example.invalid")
    def git(self,*args,env=None):
        return subprocess.check_output(["git","-C",str(self.repo),*args],env=env).decode().strip()
    def commit(self,day,changes):
        for p,v in changes.items(): (self.repo/p).write_text(v)
        self.git("add",".")
        date=str(1700000000+day*86400)+" +0000"
        self.git("commit","-qm","fixture",env=dict(os.environ,GIT_AUTHOR_DATE=date,GIT_COMMITTER_DATE=date))
        return self.git("rev-parse","HEAD")
    def test_exact_history_and_inclusive_window(self):
        self.commit(0,{"A":"first"})
        self.commit(14,{"A":"second","B":"first"})
        head=self.commit(29,{"A":"third"})
        self.commit(30,{"B":"future"})
        (self.repo/"A").write_text("dirty")
        r=churn(self.repo,head)
        self.assertEqual((r["recent"],r["total"]),(1,4))
        self.assertEqual(r["rate"],.25)
    def test_reject_ref_and_time_reversal(self):
        self.commit(5,{"A":"a"})
        head=self.commit(1,{"A":"b"})
        with self.assertRaisesRegex(ValueError,"exact"):churn(self.repo,"HEAD")
        with self.assertRaisesRegex(ValueError,"time-reversed"):churn(self.repo,head)
    def test_merge_history_rejected(self):
        base=self.commit(0,{"A":"a"})
        self.git("checkout","-qb","side")
        self.commit(1,{"B":"b"})
        self.git("checkout","-qb","mainline",base)
        self.commit(2,{"C":"c"})
        self.git("merge","--no-ff","--no-edit","side")
        with self.assertRaisesRegex(ValueError,"nonlinear"):churn(self.repo,self.git("rev-parse","HEAD"))
    def test_knowledge_and_unknown(self):
        k=knowledge(["Orders","Billing"],{"A":{"Orders":CAPABILITIES,"Billing":CAPABILITIES},
                    "B":{"Orders":CAPABILITIES},"C":{"Billing":{"explain"}}})
        self.assertEqual(k["coverage"],{"Orders":2,"Billing":1})
        self.assertEqual(k["minimum"],1)
        self.assertEqual(knowledge(["Orders","Billing"],{"A":{"Orders":CAPABILITIES}})["uncovered"],["Billing"])
        with self.assertRaisesRegex(ValueError,"empty"):knowledge(["Orders"],{})
        with self.assertRaisesRegex(ValueError,"unknown"):knowledge(["Orders"],{"A":{"Orders":{"invented"}}})
if __name__=="__main__":unittest.main()

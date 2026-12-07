import unittest

from control import trajectory, calibration, label_map, experiment, demo_experiment


def event(run,ordinal,state):
    return {"run":run,"ordinal":ordinal,"state":state}


class AnalysisTests(unittest.TestCase):
    def test_empirical_rows_and_no_cross_run_edge(self):
        rows=[event("a",0,"EXPLORE"),event("a",1,"EXPLORE"),event("a",2,"WRITE"),
              event("b",0,"EXPLORE"),event("b",1,"WRITE")]
        result=trajectory(rows)
        self.assertEqual(result["counts"]["EXPLORE"],{"EXPLORE":1,"WRITE":2})
        self.assertAlmostEqual(result["probabilities"]["EXPLORE"]["WRITE"],2/3)
        self.assertEqual(result["counts"]["WRITE"],{"END":2})
        self.assertIsNone(result["probabilities"]["END"])
        self.assertIsNone(result["probabilities"]["BUILD"])

    def test_refuse_missing_duplicate_unknown_and_empty(self):
        for rows,reason in [([],"empty"),([event("a",1,"READ")],"out-of-order"),
                ([event("a",0,"READ"),event("a",0,"READ")],"duplicate"),
                ([event("a",0,"UNRECOGNIZED")],"unknown")]:
            with self.subTest(reason=reason), self.assertRaisesRegex(ValueError,reason):
                trajectory(rows)

    def test_calibration_false_accept_and_exclusion(self):
        gold={"a":"FAIL","b":"FAIL","c":"PASS","d":"NOT_APPLICABLE","e":"PASS"}
        pred={"a":"PASS","b":"FAIL","c":"ABSTAIN","d":"NOT_APPLICABLE","e":"NOT_APPLICABLE"}
        report=calibration(gold,pred)
        self.assertEqual(report["false_accept_rate"],.5)
        self.assertEqual(report["invalid_exclusions"],1)
        self.assertEqual(report["unknown_predictions"],1)

    def test_no_negative_denominator_and_missing_labels(self):
        self.assertIsNone(calibration({"a":"PASS"},{"a":"ERROR"})["false_accept_rate"])
        with self.assertRaisesRegex(ValueError,"roster"):
            calibration({"a":"PASS"},{})
        with self.assertRaisesRegex(ValueError,"duplicate"):
            label_map([("a","PASS"),("a","FAIL")])

    def setUp(self):
        self.roster={"a":"behavior","b":"architecture"}
        self.config={"prompt":"old","model":"fixture","oracle":"v1"}
        self.new={**self.config,"prompt":"new"}
        self.base=[{"item":"a","status":"PASS","cost":"0.50"},{"item":"b","status":"PASS","cost":"0.50"}]

    def test_positive_fixture_cost_and_gate(self):
        result=demo_experiment()
        self.assertEqual(result["candidate"]["total_cost"],"0.75")
        self.assertEqual(result["candidate"]["cost_per_verified_success"],"0.25")
        self.assertEqual(result["decision"],"READY_FOR_REVIEW")

    def test_paired_regression_even_if_cheaper(self):
        candidate=[{"item":"a","status":"PASS","cost":"0.01"},{"item":"b","status":"FAIL","cost":"0.01"}]
        r=experiment(self.config,self.new,self.roster,self.base,candidate,1)
        self.assertEqual(r["regressions"],["b"])
        self.assertEqual(r["slices"]["architecture"],{"before":1,"after":0})
        self.assertEqual(r["candidate"]["cost_per_verified_success"],"0.02")
        self.assertEqual(r["decision"],"BLOCKED")

    def test_unknown_cost_or_zero_success_never_zero_ratio(self):
        candidate=[{"item":"a","status":"PASS","cost":None},{"item":"b","status":"PASS","cost":"0.10"}]
        r=experiment(self.config,self.new,self.roster,self.base,candidate,1)
        self.assertIsNone(r["candidate"]["cost_per_verified_success"])
        self.assertIn("unknown cost",r["reasons"])
        none=[{**x,"status":"ABSTAIN"} for x in self.base]
        r=experiment(self.config,self.new,self.roster,self.base,none,1)
        self.assertIsNone(r["candidate"]["cost_per_verified_success"])
        self.assertIn("zero verified successes",r["reasons"])

    def test_frozen_oracle_cannot_be_intervention(self):
        with self.assertRaisesRegex(ValueError,"frozen evaluation"):
            experiment(self.config,{**self.config,"oracle":"weakened"},self.roster,self.base,self.base,1)

    def test_budget_and_roster_and_one_factor(self):
        self.assertIn("budget exceeded",experiment(self.config,self.new,self.roster,self.base,self.base,.5)["reasons"])
        with self.assertRaisesRegex(ValueError,"one intervention"):
            experiment(self.config,{**self.new,"model":"other"},self.roster,self.base,self.base,1)
        with self.assertRaisesRegex(ValueError,"incomplete"):
            experiment(self.config,self.new,self.roster,self.base,self.base[:1],1)
        with self.assertRaisesRegex(ValueError,"duplicate"):
            experiment(self.config,self.new,self.roster,self.base,self.base+[self.base[0]],1)


if __name__=="__main__":
    unittest.main()

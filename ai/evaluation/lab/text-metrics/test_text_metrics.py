import unittest
from text_metrics import grams,overlap,lcs,plain_bleu,fixed_pairs,pairs

class MetricOracleTest(unittest.TestCase):
    def test_clipped_repetitions(self):
        p,r,f=overlap("fire fire damage".split(),"fire fire fire".split(),1)
        self.assertAlmostEqual(2/3,p); self.assertAlmostEqual(2/3,r); self.assertAlmostEqual(2/3,f)
    def test_empty_and_lcs(self):
        self.assertEqual((0,0,0),overlap([],["x"],1))
        self.assertEqual(2,lcs(["a","b","c"],["a","c","b"]))
    def test_bleu_oracle_control(self):
        s="the demo policy covers fire damage".split()
        self.assertAlmostEqual(100,plain_bleu(s,s))
        with self.assertRaises(ValueError):plain_bleu(s,["different"])
    def test_exact_fixture_roster(self):
        rows=pairs()
        self.assertEqual(20,len(rows))
        self.assertEqual(6,sum(x["id"].startswith("baseline:") for x in rows))
        self.assertEqual(6,sum(x["id"].startswith("candidate:") for x in rows))

if __name__=="__main__":unittest.main()

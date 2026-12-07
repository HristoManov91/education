import unittest
from algorithms import exact,recall,KDTree,HyperplaneLSH,ToyGraph,experiment,cosine_distance

class IndexTests(unittest.TestCase):
    def test_kd_exact_ties_and_pruning(self):
        points={0:(0.,0.),1:(1.,0.),2:(-1.,0.),3:(10.,0.),4:(0.,2.)}
        t=KDTree(points)
        for q in [(0.,0.),(.1,0.),(9.,0.)]:
            for k in (1,3,9):self.assertEqual(t.query(q,k)[0],exact(points,q,k))
        self.assertEqual(t.query((0.,0.),3)[0],[0,1,2])
    def test_lsh_empty_bucket_without_fallback(self):
        l=HyperplaneLSH({0:(1.,0.)},tables=2,bits=3,seed=8)
        self.assertEqual(l.query((1.,0.),1),([0],1))
        self.assertEqual(l.query((-1.,0.),1),([],0))
        self.assertEqual(recall([0],[]),0)
    def test_graph_budget_and_full_exploration(self):
        points={i:(float(i),float(i%3)) for i in range(30)}
        t=ToyGraph(points)
        self.assertEqual(t.query((12.,0.),5,30)[0],exact(points,(12.,0.),5))
        found,stats=t.query((12.,0.),5,2)
        self.assertEqual(stats["expanded"],2);self.assertLessEqual(len(found),2)
        self.assertEqual(len(set(found)),len(found))
    def test_negative_controls(self):
        with self.assertRaisesRegex(ValueError,"zero norm"):cosine_distance([0,0],[1,0])
        with self.assertRaisesRegex(ValueError,"duplicate"):recall([1],[1,1])
        self.assertIsNone(recall([],[]))
        with self.assertRaisesRegex(ValueError,"invalid points"):exact({1:(1,2)},(1,),1)
    def test_seeded_corpus(self):
        r=experiment();self.assertEqual(len(r["queries"]),8)
        for q in r["queries"]:
            self.assertTrue(0<=q["toy_recall"]<=1 and 0<=q["lsh_recall"]<=1)

if __name__=="__main__":unittest.main()

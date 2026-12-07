import unittest
from overlap_audit import blocks,compare,MIN_WORDS

PARAGRAPH=("An independent evaluator must compare the exact candidate artifact against the reviewed requirement "
           "and preserve the result with its source revision before any proposed release can proceed to human approval. "
           "A passing self report cannot replace evidence of actual execution.")
class OverlapTests(unittest.TestCase):
    def test_exact_cross_file_with_link_normalization(self):
        r=compare([("a.md",PARAGRAPH),("b.md",PARAGRAPH.replace("human approval","[human approval](https://example.invalid/review)"))])
        self.assertEqual(r["exact_pairs"],1)
        self.assertEqual(r["candidates"][0]["a"],{"path":"a.md","line_start":1,"line_end":1})
    def test_near_match_and_distinct_text(self):
        changed=PARAGRAPH.replace("proposed release","candidate release")
        unrelated=" ".join("different"+str(i) for i in range(MIN_WORDS+5))
        r=compare([("a.md",PARAGRAPH),("b.md",changed),("c.md",unrelated)])
        self.assertEqual((r["exact_pairs"],r["near_pairs"]),(0,1))
        self.assertEqual(r["candidates"][0]["kind"],"near")
    def test_ignore_code_and_exercise_and_short_text(self):
        text="# Heading\n\n"+chr(96)*3+"\n"+PARAGRAPH+"\n"+chr(96)*3+"\n\n**Exercise:** "+PARAGRAPH+"\n\nshort"
        self.assertEqual(list(blocks(text)),[])
    def test_same_file_is_not_cross_file_duplicate(self):
        r=compare([("a.md",PARAGRAPH+"\n\n"+PARAGRAPH)])
        self.assertEqual(r["prose_blocks"],2)
        self.assertEqual(r["candidates"],[])
    def test_stable_order_and_line_ranges(self):
        a=("a.md","# Title\n\n"+PARAGRAPH+"\n\nshort")
        b=("b.md",PARAGRAPH)
        self.assertEqual(compare([a,b]),compare([b,a]))
        self.assertEqual(compare([a,b])["candidates"][0]["a"]["line_start"],3)
if __name__=="__main__":unittest.main()

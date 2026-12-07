import copy
import json
import unittest
from verify import HERE,validate,render
class CurriculumTests(unittest.TestCase):
    def setUp(self):self.cat=json.loads((HERE/"catalog.json").read_text())
    def test_real_catalog_and_views(self):
        r=validate(self.cat)
        self.assertGreaterEqual(r["tracks"],19);self.assertGreaterEqual(r["modules"],29);self.assertGreaterEqual(r["sources"],33)
        for n,v in render(self.cat).items():self.assertEqual((HERE/n).read_text(),v)
    def test_duplicate_concept(self):
        self.cat["concepts"].append(copy.deepcopy(self.cat["concepts"][0]))
        with self.assertRaisesRegex(ValueError,"duplicate concept"):validate(self.cat)
    def test_missing_module(self):
        self.cat["modules"].pop()
        with self.assertRaisesRegex(ValueError,"module inventory mismatch"):validate(self.cat)
    def test_missing_chapter(self):
        self.cat["modules"][0]["chapters"].pop()
        with self.assertRaisesRegex(ValueError,"chapter inventory mismatch"):validate(self.cat)
    def test_missing_source(self):
        self.cat["sources"].pop()
        with self.assertRaisesRegex(ValueError,"source coverage mismatch"):validate(self.cat)
    def test_missing_owner(self):
        next(c for c in self.cat["concepts"] if c["track"]=="T02")["owner"]=None
        with self.assertRaisesRegex(ValueError,"missing owner"):validate(self.cat)
    def test_missing_path(self):
        self.cat["concepts"][0]["owner"]="ai/does-not-exist.md"
        with self.assertRaisesRegex(ValueError,"missing path"):validate(self.cat)
    def test_cycle(self):
        self.cat["tracks"][0]["prerequisites"]=["T02"]
        with self.assertRaisesRegex(ValueError,"prerequisite cycle"):validate(self.cat)
    def test_owner_repeated(self):
        c=self.cat["concepts"][0];c["extensions"].append({"path":c["owner"],"note":"duplicate"})
        with self.assertRaisesRegex(ValueError,"owner repeated"):validate(self.cat)
if __name__=="__main__":unittest.main()

import shutil
import tempfile
import unittest
from pathlib import Path
from legacy_inventory import inventory
from parser_guard import real_parser,weak_parser,independent_contract

HERE=Path(__file__).resolve().parent
class LegacyTest(unittest.TestCase):
    def test_literal_dependencies_have_source_locations(self):
        report=inventory(HERE/"legacy/batch")
        self.assertEqual([],report["unknown"])
        self.assertEqual({("main.cob","CALL","rule.cob"),("rule.cob","COPY","limits.cpy"),
                          ("job.jcl","EXEC","main.cob")},
                         {(x["source"],x["kind"],x["target"]) for x in report["edges"]})
        self.assertTrue(all(x["line"]>0 for x in report["edges"]))
    def test_missing_and_dynamic_dependencies_not_guessed(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)/"batch";shutil.copytree(HERE/"legacy/batch",root)
            (root/"limits.cpy").unlink()
            (root/"rule.cob").unlink()
            with (root/"main.cob").open("a") as f:f.write("\ncall DYNAMIC-NAME\n")
            report=inventory(root)
            self.assertEqual({"missing-target","dynamic-call"},
                {x.get("reason",x["kind"]) for x in report["unknown"]})
            self.assertEqual({"CLAIMRULE","DYNAMIC-NAME"},
                {x["symbol"].strip('"') for x in report["unknown"]})
    def test_missing_copybook_and_duplicate_program_are_distinct(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)/"batch";shutil.copytree(HERE/"legacy/batch",root)
            (root/"limits.cpy").unlink()
            self.assertEqual("COPY",inventory(root)["unknown"][0]["kind"])
            shutil.copyfile(root/"main.cob",root/"duplicate.cob")
            with self.assertRaises(ValueError):inventory(root)
    def test_weak_count_green_but_independent_oracle_rejects(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/"testmacrosds.csv";path.write_text("id,cents\nonly,1\n")
            self.assertEqual(10,len(weak_parser(path))) # false green
            self.assertEqual(["CONTENT","RENAME","CHANGED_CONTENT","MALFORMED"],
                             independent_contract(weak_parser,Path(d)))
    def test_real_parser_reads_content_not_filename(self):
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual([],independent_contract(real_parser,Path(d)))
if __name__=="__main__":unittest.main()

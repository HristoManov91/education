import json
import tempfile
import unittest
from pathlib import Path
from migration_graph import inventory,waves,ready

class MigrationGraphTest(unittest.TestCase):
    def test_dependency_first_and_no_early_consumer(self):
        graph={"shared":[],"claims-app":["shared"],"audit-app":["shared"]}
        self.assertEqual([["shared"],["audit-app","claims-app"]],waves(graph))
        self.assertFalse(ready(graph,"claims-app",[]))
        self.assertTrue(ready(graph,"claims-app",["shared"]))
    def test_missing_and_cycle_are_blockers(self):
        for graph in ({"a":["missing"]},{"a":["b"],"b":["a"]}):
            with self.assertRaises(ValueError): waves(graph)
    def test_resolved_tree_scope_and_versions(self):
        shared={"groupId":"edu.migration","artifactId":"shared","version":"1","scope":"compile","children":[{"groupId":"jakarta.persistence","artifactId":"jakarta.persistence-api","version":"2.2.3","scope":"compile"}]}
        consumer={"groupId":"edu.migration","artifactId":"app","version":"1","children":[shared]}
        with tempfile.TemporaryDirectory() as d:
            paths=[]
            for name,obj in [("app",consumer),("shared",shared)]:
                p=Path(d)/f"{name}.json";p.write_text(json.dumps(obj));paths.append(p)
            report=inventory(paths,["app","shared"])
            self.assertEqual(["shared"],report["app"]["requires"])
            self.assertIn(["jakarta.persistence","jakarta.persistence-api","2.2.3","compile"],report["app"]["artifacts"])
            with self.assertRaises(ValueError):inventory(paths,["app"])
if __name__=="__main__":unittest.main()

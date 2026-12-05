import unittest
from pathlib import Path
from diagram_check import edges_from_drawio, topology_diff

class DiagramTest(unittest.TestCase):
    def setUp(self):
        self.xml = Path("fixtures/architecture.drawio").read_text()
        self.expected = {("order","notification"),("order","order-db")}

    def test_exact_topology(self):
        self.assertEqual({"missing": [], "unexpected": []},
                         topology_diff(edges_from_drawio(self.xml), self.expected))

    def test_layout_does_not_change_topology(self):
        self.assertEqual(self.expected, edges_from_drawio(self.xml.replace('x="220"', 'x="400"')))

    def test_reversed_dependency_is_drift(self):
        actual = edges_from_drawio(self.xml.replace('source="order" target="order-db"', 'source="notification" target="order-db"'))
        self.assertEqual({"missing": [("order","order-db")], "unexpected": [("notification","order-db")]}, topology_diff(actual, self.expected))

    def test_dangling_edge(self):
        with self.assertRaisesRegex(ValueError, "dangling"):
            edges_from_drawio(self.xml.replace('target="order-db"', 'target="unknown"'))

    def test_compressed_rejected(self):
        with self.assertRaisesRegex(ValueError, "uncompressed"):
            edges_from_drawio("<mxfile><diagram>compressed</diagram></mxfile>")

    def test_duplicate_cell_rejected(self):
        with self.assertRaisesRegex(ValueError, "duplicate"):
            edges_from_drawio(self.xml.replace('id="e2"', 'id="e1"'))

if __name__ == "__main__":
    unittest.main()

import tempfile
from pathlib import Path
import unittest

from doc_gate import scan, regressions

FENCE = chr(96) * 3

class DocumentationGateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.paths = set()

    def write(self, name, content=""):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
        self.paths.add(name)

    def check(self):
        return scan(self.root, self.paths)

    def snippets(self, code="return 42;", source=None, marker=None):
        self.write("src/Example.java", source if source is not None else
                   "// tag::answer[]\n    return 42;\n// end::answer[]\n")
        directive = marker or "<!-- education-snippet: ../src/Example.java#answer -->"
        self.write("docs/README.md", directive + "\n" + FENCE + "java\n" +
                   code + "\n" + FENCE + "\n")

    def test_existing_relative_file_directory_and_encoded_space(self):
        self.write("src/File.java")
        self.write("src/space name.txt")
        self.write("docs/README.md",
                   "[code](../src/File.java) [dir](../src/) [space](../src/space%20name.txt)")
        self.assertEqual(self.check(), ([], 0))

    def test_missing_target_and_case_mismatch(self):
        self.write("src/File.java")
        self.write("README.md", "[wrong](src/file.java) [missing](none.md)")
        issues, _ = self.check()
        self.assertEqual({i.subject for i in issues}, {"src/file.java", "none.md"})

    def test_external_and_fragment_only_are_out_of_scope(self):
        self.write("README.md", "[remote](https://example.invalid/x) [anchor](#not-checked)")
        self.assertEqual(self.check(), ([], 0))

    def test_file_fragment_path_checked(self):
        self.write("README.md", "[anchor](missing.md#section)")
        self.assertEqual(self.check()[0][0].subject, "missing.md")

    def test_escape_from_root_denied(self):
        self.write("README.md", "[outside](../../secret)")
        self.assertEqual(self.check()[0][0].kind, "link")

    def test_fenced_and_inline_examples_are_not_live_links(self):
        self.write("README.md", FENCE + "markdown\n[demo](missing.md)\n" +
                   "<!-- education-snippet: bogus#x -->\n" + FENCE +
                   "\n" + chr(96) + "[demo](missing.md)" + chr(96))
        self.assertEqual(self.check(), ([], 0))

    def test_deleted_target_breaks_unchanged_document(self):
        self.write("README.md", "[target](target.txt)")
        self.write("target.txt")
        baseline, _ = self.check()
        (self.root / "target.txt").unlink()
        self.paths.remove("target.txt")
        issues, _ = self.check()
        self.assertEqual(len(regressions(issues, baseline)), 1)

    def test_baseline_link_debt_does_not_hide_new_regression(self):
        self.write("README.md", "[old](legacy.md)")
        baseline, _ = self.check()
        self.write("README.md", "[old](legacy.md) [new](new.md)")
        issues, _ = self.check()
        self.assertEqual([i.subject for i in regressions(issues, baseline)], ["new.md"])

    def test_matching_tagged_snippet(self):
        self.snippets()
        self.assertEqual(self.check(), ([], 1))

    def test_drift_rejected_even_if_baseline_had_drift(self):
        self.snippets(code="return 43;")
        issues, count = self.check()
        self.assertEqual(count, 1)
        self.assertEqual(issues[0].kind, "snippet")
        self.assertEqual(regressions(issues, issues), issues)

    def test_source_edit_breaks_unchanged_snippet(self):
        self.snippets()
        self.write("src/Example.java", "// tag::answer[]\nreturn 99;\n// end::answer[]")
        self.assertEqual(self.check()[0][0].message, "snippet differs from tagged Java source")

    def test_missing_or_duplicate_tags_rejected(self):
        for source in ("return 42;", "// tag::answer[]\n// tag::answer[]\nreturn 42;\n// end::answer[]"):
            self.snippets(source=source)
            self.assertIn("tag pair", self.check()[0][0].message)

    def test_missing_source_and_untracked_source_rejected(self):
        self.snippets()
        self.paths.remove("src/Example.java")
        self.assertIn("untracked", self.check()[0][0].message)

    def test_malformed_directive_rejected(self):
        self.snippets(marker="<!-- education-snippet: invalid -->")
        self.assertEqual(self.check()[0][0].message, "malformed snippet marker")

    def test_marker_requires_java_fence(self):
        self.write("docs/README.md", "<!-- education-snippet: ../src/Example.java#answer -->\nplain text")
        self.assertIn("fenced java", self.check()[0][0].message)

    def test_unclosed_snippet_fence_rejected(self):
        self.write("docs/README.md", "<!-- education-snippet: ../src/Example.java#answer -->\n" +
                   FENCE + "java\nreturn 42;\n")
        self.assertIn("not closed", self.check()[0][0].message)

if __name__ == "__main__":
    unittest.main()

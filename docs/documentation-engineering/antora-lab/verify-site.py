"""Check both generated versions, navigation, canonical contract and exact Java region."""
from html.parser import HTMLParser
from pathlib import Path
import sys
import textwrap

class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.code_depth = 0
        self.in_main = False
        self.code = []
        self.hrefs = []
        self.main_hrefs = []
        self.text = []

    def handle_starttag(self, tag, attrs):
        if tag == "main":
            self.in_main = True
        if tag == "code" and self.in_main:
            self.code_depth += 1
        if tag == "a":
            href = dict(attrs).get("href")
            if href:
                self.hrefs.append(href)
                if self.in_main:
                    self.main_hrefs.append(href)

    def handle_endtag(self, tag):
        if tag == "main":
            self.in_main = False
        if tag == "code" and self.in_main:
            self.code_depth -= 1

    def handle_data(self, data):
        if self.in_main:
            self.text.append(data)
        if self.code_depth:
            self.code.append(data)

def parse(path):
    parser = Page()
    parser.feed(path.read_text(encoding="utf-8"))
    return parser

def normalize(text):
    return textwrap.dedent(text).strip()

site = Path(sys.argv[1])
source = Path(sys.argv[2]).read_text(encoding="utf-8")
expected = normalize(source.split("// tag::export-route[]\n", 1)[1].split("// end::export-route[]", 1)[0])
for version, other in (("1.0", "2.0"), ("2.0", "1.0")):
    directory = site / "education-export" / version
    index = parse(directory / "index.html")
    reference = parse(directory / "policy-reference.html")
    assert any(href.endswith("policy-reference.html") for href in index.main_hrefs), version
    assert any(href.endswith("index.html") or href in ("./", ".") for href in reference.main_hrefs), version
    assert normalize("".join(reference.code)) == expected, f"Snippet mismatch in {version}"
    assert all(rule in "".join(reference.text) for rule in ("EXP-01", "EXP-02", "EXP-03")), version
    assert any(href.endswith(f"/{other}/policy-reference.html") for href in reference.hrefs), version
    print(f"PASS {version}: pages, xrefs, canonical contract, cross-version link and exact tagged source")

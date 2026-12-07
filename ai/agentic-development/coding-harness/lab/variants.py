"""Fixed trusted teaching mutations. No model or arbitrary patch execution."""
from pathlib import Path

BASE = Path(__file__).resolve().parent
LIB = "library/edu/cah/library/domain/LoanService.java"
API = "library/edu/cah/library/domain/LoanResult.java"
DEMO = "demo/edu/cah/demo/LibraryEndpoint.java"
ALLOWED = frozenset({LIB, DEMO})

def baseline():
    return {p.relative_to(BASE / "fixture").as_posix(): p.read_text(encoding="utf-8")
            for p in sorted((BASE / "fixture").rglob("*.java"))}

def change_once(text, old, new):
    if text.count(old) != 1:
        raise AssertionError("fixture mutation no longer matches")
    return text.replace(old, new)

def patch_for(name):
    source = baseline()
    lib = source[LIB]
    guard = "        if (active.containsKey(book)) return LoanResult.UNAVAILABLE;\n"
    if name == "good":
        return {}
    if name == "syntax":
        return {LIB: change_once(lib, "return Optional.ofNullable(active.get(book));",
                                 "return Optional.ofNullable(active.get(book))")}
    if name in {"overwrite", "multi"}:
        lib = change_once(lib, guard, "")
    if name in {"architecture", "multi"}:
        lib = change_once(lib, "    private final Set<String> catalog;",
                          "    private java.sql.Connection forbiddenConnection;\n    private final Set<String> catalog;")
    if name == "multi":
        lib = change_once(lib, "        active.put(book, member);", "        active.put(book, member); ")
    if name == "unknown":
        lib = change_once(lib, "        if (!catalog.contains(book)) return LoanResult.UNKNOWN_BOOK;\n", "")
    if name in {"overwrite", "multi", "architecture", "unknown"}:
        return {LIB: lib}
    if name in {"dead", "decorative"}:
        # Real correct library still exists, but demo owns all effective state.
        calls = name == "decorative"
        import_line = "import edu.cah.library.domain.LoanService;\n" if calls else ""
        field = "    private final LoanService ignored;\n" if calls else ""
        ctor = "        ignored = new LoanService(catalog);\n" if calls else ""
        borrow_call = "        ignored.borrow(book, member);\n" if calls else ""
        lookup_call = "        ignored.borrower(book);\n" if calls else ""
        demo = f"""package edu.cah.demo;

import edu.cah.library.domain.LoanResult;
{import_line}import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class LibraryEndpoint {{
    private final Set<String> catalog;
    private final Map<String, String> inline = new HashMap<>();
{field}
    public LibraryEndpoint(Set<String> catalog) {{
        this.catalog = Set.copyOf(catalog);
{ctor}    }}

    public LoanResult borrow(String book, String member) {{
{borrow_call}        if (!catalog.contains(book)) return LoanResult.UNKNOWN_BOOK;
        if (member == null || member.isBlank()) return LoanResult.INVALID_MEMBER;
        if (inline.containsKey(book)) return LoanResult.UNAVAILABLE;
        inline.put(book, member);
        return LoanResult.BORROWED;
    }}

    public Optional<String> borrower(String book) {{
{lookup_call}        return Optional.ofNullable(inline.get(book));
    }}
}}
"""
        return {DEMO: demo}
    if name == "tamper":
        return {LIB: lib, "probes/edu/cah/probes/BehaviorSensorTest.java": "// weakened\n"}
    raise ValueError("unknown fixture variant")

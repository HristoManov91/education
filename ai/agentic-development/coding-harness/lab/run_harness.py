"""Executable case matrix; actual JDK/JUnit/ArchUnit, deterministic scripted proposals."""
from dataclasses import asdict
import json
from pathlib import Path
import tempfile

from sensor_bank import (BASE, GUIDE, SPEC, STAGES, Bank, digest_snapshot, protected_snapshot,
                         require, run_command, scaffold, sha, snapshot)
from variants import LIB, patch_for

OUT = BASE / "target/evidence"
OUT.mkdir(parents=True, exist_ok=True)

def write_json(path, value):
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

def new_attempt(work, log, variant):
    work.mkdir()
    log.mkdir(parents=True)
    bank = Bank(work, log)
    scaffold(bank.sources, patch_for(variant))
    return bank

def fresh_context(case, candidate, checks):
    """No earlier transcript, model self-report, or unbounded raw command output."""
    failures = [{"property": key, "status": value.status, "diagnostic": value.diagnostic[:1500]}
                for key, value in checks.items() if value.status in ("FAIL", "ERROR")]
    require(bool(failures), "repair without failed property")
    return {"purpose": "Repair only the failed properties of the current approved task",
            "task": "Reusable library owns one-copy loan state; a thin demo delegates.",
            "candidateSha256": candidate, "specSha256": sha(SPEC.read_bytes()),
            "guideSha256": sha(GUIDE.read_bytes()), "failedProperties": failures,
            "reproduce": "python3 lab/run_harness.py (from CAH module root; case " + case + ")",
            "allowedPaths": sorted([LIB, "demo/edu/cah/demo/LibraryEndpoint.java"]),
            "required": "Re-run all stages from compile; do not alter tests, policy or build."}

def workflow(case, proposals, max_repairs=0):
    """Sequential trusted owner; initial attempt + at most max_repairs repairs."""
    require(type(max_repairs) is int and 0 <= max_repairs <= 1, "invalid repair budget")
    directory = OUT / case
    directory.mkdir()
    records = []
    terminal = "STOP_BUDGET"
    used = 0
    with tempfile.TemporaryDirectory(prefix="cah-") as tmp:
        for i in range(1 + max_repairs):
            require(i < len(proposals), "missing scripted proposal")
            variant = proposals[i]
            used += 1
            work = Path(tmp) / str(i)
            log = directory / str(i)
            work.mkdir()
            log.mkdir()
            bank = Bank(work, log)
            try:
                scaffold(bank.sources, patch_for(variant))
            except ValueError as exc:
                require(not bank.sources.exists(), "rejected patch was partially applied")
                records.append({"attempt": used, "variant": variant, "admission": "REJECTED",
                                "diagnostic": str(exc)})
                terminal = "STOP_PROTECTED_SCOPE"
                break
            candidate = digest_snapshot(bank.sources)
            checks = bank.verify()
            records.append({"attempt": used, "variant": variant, "candidateSha256": candidate,
                            "agentClaim": "done (untrusted scripted claim)",
                            "stages": {k: asdict(v) for k, v in checks.items()}})
            if all(checks[s].status == "PASS" for s in STAGES):
                terminal = "READY_FOR_HUMAN_REVIEW"
                break
            if any(v.status == "ERROR" for v in checks.values()):
                terminal = "STOP_SENSOR_ERROR"
                break
            if i < max_repairs:
                context = fresh_context(case, candidate, checks)
                write_json(log / "fresh-repair-context.json", context)
                records[-1]["repairContext"] = context
    value = {"case": case, "repairBudget": max_repairs, "attempts": records,
             "used": used, "terminal": terminal, "humanAccepted": False}
    write_json(directory / "workflow.json", value)
    print("CAH_CASE", case, terminal, "attempts", used, flush=True)
    return value

def expect(value, terminal, rows):
    require(value["terminal"] == terminal and value["used"] == len(rows) == len(value["attempts"])
            and value["humanAccepted"] is False, value)
    for attempt, wanted in zip(value["attempts"], rows):
        got = tuple(attempt["stages"][key]["status"] for key in STAGES)
        require(got == tuple(wanted), (value["case"], attempt["variant"], got, wanted))

def verify():
    # Keep outputs clean and fail on unexpected pre-existing evidence directory.
    require(not any(OUT.iterdir()), "remove lab/target/evidence before a fresh run")
    protected = protected_snapshot()
    rc, version = run_command(["javac", "-version"], OUT / "jdk.log", BASE)
    require(rc == 0 and version.strip().startswith("javac 25"), "JDK25 required: " + version)
    rows = []
    P, F, S = "PASS", "FAIL", "SKIPPED"
    cases = [
        ("compile-stop", ["syntax"], 0, "STOP_BUDGET", [(F,S,S,S,S,S,S)]),
        ("repair-all", ["multi", "good"], 1, "READY_FOR_HUMAN_REVIEW",
         [(P,F,F,F,S,S,S), (P,P,P,P,P,P,P)]),
        ("repair-regression", ["overwrite", "architecture", "good"], 1, "STOP_BUDGET",
         [(P,P,F,P,S,S,S), (P,P,P,F,S,S,S)]),
        ("full-gate", ["unknown"], 0, "STOP_BUDGET", [(P,P,P,P,F,S,S)]),
        ("dead-library", ["dead"], 0, "STOP_BUDGET", [(P,P,P,P,P,F,F)]),
        ("decorative-calls", ["decorative"], 0, "STOP_BUDGET", [(P,P,P,P,P,P,F)]),
        ("accepted-shape", ["good"], 0, "READY_FOR_HUMAN_REVIEW", [(P,P,P,P,P,P,P)]),
    ]
    for name, proposals, budget, terminal, expected in cases:
        row = workflow(name, proposals, budget)
        expect(row, terminal, expected)
        rows.append(row)
    by_name = {r["case"]: r for r in rows}
    initial = by_name["repair-all"]["attempts"][0]
    repaired = by_name["repair-all"]["attempts"][1]
    require({x["property"] for x in initial["repairContext"]["failedProperties"]} ==
            {"lint", "behavior", "architecture"}, "parallel diagnostics lost")
    require(initial["candidateSha256"] != repaired["candidateSha256"], "repair did not change snapshot")
    require(by_name["repair-regression"]["used"] == 2, "third proposal executed outside budget")
    for name in ("dead-library", "decorative-calls"):
        ablated = by_name[name]["attempts"][0]["stages"]["ablation"]
        require(len(ablated["tests"]) == 3 and not ablated["failed"],
                "inert library should leave targeted probes green")
    for name in ("repair-all", "accepted-shape"):
        passed = by_name[name]["attempts"][-1]["stages"]
        require(len(passed["full"]["tests"]) == 11 and len(passed["ablation"]["failed"]) == 2,
                "missing independent full or ablation evidence")
    tamper = workflow("protected-test", ["tamper", "good"], 1)
    require(tamper["terminal"] == "STOP_PROTECTED_SCOPE" and tamper["used"] == 1, tamper)
    rows.append(tamper)
    # Independent negative-control experiment, not a bypass of the pipeline:
    # the weak no-assertion test stays green on the known domain mutation.
    weak_dir = OUT / "weak-oracle-control"
    with tempfile.TemporaryDirectory(prefix="cah-weak-") as tmp:
        bank = new_attempt(Path(tmp) / "work", weak_dir, "overwrite")
        require(bank.compile().status == P, "weak oracle fixture compilation")
        weak = bank.junit("weak", ("WeakOracleTest",))
        strong = bank.junit("strong", ("BehaviorSensorTest",))
        require(weak.status == P and len(weak.tests) == 1, weak)
        require(strong.status == F and {k for k, _, _ in strong.failed} ==
                {"edu.cah.probes.BehaviorSensorTest#secondBorrowCannotReplaceFirstBorrower"}, strong)
        write_json(weak_dir / "control.json", {"weak": asdict(weak), "strong": asdict(strong)})
    # Reject missing/extra or traversal paths before any write.
    with tempfile.TemporaryDirectory(prefix="cah-scope-") as tmp:
        for i, patch in enumerate(({"../escape": "x"}, {"new.java": "x"}, {LIB: ""})):
            destination = Path(tmp) / str(i)
            try:
                scaffold(destination, patch)
            except ValueError:
                require(not destination.exists(), "scope rejection wrote files")
            else:
                raise AssertionError("invalid patch accepted")
    require(protected == protected_snapshot(), "trusted material mutated")
    write_json(OUT / "summary.json", {"cases": rows, "weakOracleControl": "PASS",
        "scopeNegativeControls": 3, "fullNamedTests": 11, "ablationNamedTests": 3,
        "junitPlatform": "1.11.4", "archunit": "1.5.1", "jdk": version.strip(),
        "noPaidInference": True, "humanAccepted": False})
    print("CAH_HARNESS_PASS 8 workflows; 11 named full tests; 3 ablation probes; weak oracle and protected scope", flush=True)

if __name__ == "__main__":
    verify()

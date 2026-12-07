"""Real Groma and Git experiment; all input source is synthetic."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

from map_delta import compare, read_world

LAB = Path(__file__).resolve().parent
PREFIX = "src/main/java/edu/dsf/"
POLICY = PREFIX + "AccessPolicy.java"
SUBMISSION = PREFIX + "SubmissionController.java"
REPORT = PREFIX + "ReportController.java"
CURATED = "Reviewed canonical submission authorization; verify runtime separately."
SCANNER = "@groma/scanner-java@0.2.3"


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--groma", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args()
    cli = str(args.groma.resolve(strict=True))
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="dsf-map-") as directory:
        root = Path(directory)
        repo = root / "repo"
        shutil.copytree(LAB / "fixture", repo)
        home = root / "home"
        home.mkdir()
        env = dict(os.environ, HOME=str(home), XDG_CACHE_HOME=str(home / "cache"),
                   XDG_CONFIG_HOME=str(home / "config"), XDG_DATA_HOME=str(home / "data"),
                   CI="true", NO_COLOR="1")
        # No production token, arbitrary repository, or global installation.
        for key in ("GITHUB_TOKEN", "GH_TOKEN", "NODE_AUTH_TOKEN", "NPM_TOKEN"):
            env.pop(key, None)

        def run(name, *cmd, expected=0, environment=None):
            p = subprocess.run(cmd, cwd=repo, env=environment or env, text=True,
                               stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=360)
            (out / (name + ".log")).write_text(p.stdout)
            require(p.returncode == expected, f"{name}: expected {expected}, got {p.returncode}\n{p.stdout[-3000:]}")
            return p.stdout

        def git(name, *cmd):
            return run(name, "git", *cmd).strip()

        def scan_world():
            sources = {p.relative_to(repo).as_posix() for p in (repo / "src/main/java").rglob("*.java")}
            documents = {p.relative_to(repo).as_posix(): p.read_text() for p in (repo / "groma").rglob("*.md")}
            return read_world(documents, sources)

        def commit(label):
            git(label + "-add", "add", ".")
            git(label + "-commit", "commit", "-qm", label)
            return git(label + "-sha", "rev-parse", "HEAD")

        (repo / ".gitignore").write_text("target/\n.groma-state/\n.groma.lock\n")
        git("init", "init", "-q")
        git("name", "config", "user.name", "DSF lab")
        git("email", "config", "user.email", "dsf@example.invalid")
        # Bootstrap the documented v0.8.0 profile, avoiding an interactive setup wizard.
        bundle = repo / "groma"
        bundle.mkdir()
        (bundle / "index.md").write_text('---\nokf_version: "0.2"\n---\n\n# Contents\n\n- [project.md](<project.md>)\n')
        (bundle / "project.md").write_text("---\ntype: Groma Project\ntitle: DSF submission fixture\ngroma:\n  profile: architecture\n---\n\nSynthetic application source only.\n")
        config = bundle / "config.json"
        config.write_text(json.dumps({"scanners": [], "automaticUpdates": False, "useGitignore": True,
                                      "webHost": "127.0.0.1"}, indent=2))
        version = run("groma-version", cli, "--version").strip()
        run("install-scanner", cli, "plugin", "add", SCANNER)
        settings = json.loads(config.read_text())
        require(settings.get("automaticUpdates") is False, "scanner updates must be disabled")
        require(any(s.get("source") == SCANNER and s.get("id") == "java" for s in settings["scanners"]),
                "exact Java scanner not selected")
        run("plugins", cli, "plugin", "list")
        run("base-scan", cli, "scan")
        first = scan_world()
        require(set(first["owners"]) == {PREFIX + "Application.java", POLICY, SUBMISSION}, "initial source coverage")
        owner = first["owners"][POLICY]
        run("curate", cli, "edit", owner, "--description", CURATED)
        run("rescan", cli, "scan")
        second = scan_world()
        require(second["owners"] == first["owners"], "stable source ownership lost")
        require(second["descriptions"].get(owner) == CURATED, "curated description lost")
        run("baseline-compile", "mvn", "-B", "--no-transfer-progress", "compile")
        run("baseline-lint", cli, "lint")
        base = commit("baseline")

        shutil.copyfile(LAB / "candidate/ReportController.java", repo / REPORT)
        source = repo / SUBMISSION
        source.write_text(source.read_text().replace('"submissions" : "denied"', '"submission-list" : "denied"'))
        run("candidate-compile", "mvn", "-B", "--no-transfer-progress", "compile")
        run("candidate-scan", cli, "scan")
        third = scan_world()
        require(set(third["owners"]) == set(first["owners"]) | {REPORT}, "candidate source coverage")
        require(third["owners"][POLICY] == owner and third["descriptions"].get(owner) == CURATED,
                "unchanged policy owner or curation lost")
        finding = run("candidate-lint", cli, "lint", expected=1)
        require("AccessPolicy.java" in finding and "ReportController.java" in finding,
                "lint failure must identify both clone sources")
        head = commit("candidate")
        report = compare(repo, base, head)
        require(report["added_sources"] == [REPORT], "unexpected added source delta")
        require(report["changed_sources"] == [SUBMISSION], "unexpected changed source delta")
        require(not report["removed_sources"], "unexpected removed source")
        run("export", cli, "export", str(out / "comparison"), "--from", base, "--revision", head)
        index = out / "comparison/index.html"
        require(index.is_file() and index.stat().st_size > 0, "missing static comparison")
        require(len(list((out / "comparison").rglob("*"))) > 2, "empty comparison output")
        report.update({"groma_version_output": version, "scanner": SCANNER,
                       "curated_owner": owner, "duplicate_sources": [POLICY, REPORT],
                       "baseline_lint_exit": 0, "candidate_lint_exit": 1})
        (out / "report.json").write_text(json.dumps(report, indent=2, sort_keys=True))
        # Persist only synthetic source and map for independent replay.
        run("git-bundle", "git", "bundle", "create", str(out / "fixture.bundle"), "--all")
        print(json.dumps(report, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()

"""Real temporary Git worktrees and Maven local-repository collision proof.
No existing repo, global Maven cache, remote Git, processes or releases are changed.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile


def run(cwd, *args, failure=None):
    result = subprocess.run(args, cwd=cwd, text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, timeout=180, check=False,
                            env={**os.environ, "GIT_CONFIG_NOSYSTEM": "1",
                                 "GIT_CONFIG_GLOBAL": os.devnull, "LC_ALL": "C"})
    if failure is None:
        if result.returncode:
            raise RuntimeError(f"{args}: {result.stdout}")
    elif result.returncode == 0 or failure not in result.stdout:
        raise RuntimeError(f"Expected {failure!r}: {args}: {result.stdout}")
    return result.stdout.strip()


def write(path, content):
    path.write_text(content, encoding="utf-8")


def commit(repo, message):
    run(repo, "git", "add", ".")
    run(repo, "git", "commit", "-m", message)


def initialize(root):
    repo = root / "repo"
    repo.mkdir()
    run(repo, "git", "init", "-b", "main")
    run(repo, "git", "config", "user.email", "lab@example.invalid")
    run(repo, "git", "config", "user.name", "Education fixture")
    run(repo, "git", "config", "commit.gpgsign", "false")
    for name in ("api.txt", "ui.txt", "contract.txt"):
        write(repo / name, "original\n")
    commit(repo, "baseline")
    return repo


def git_proof(root):
    repo = initialize(root)
    a, b = root / "a", root / "b"
    run(repo, "git", "worktree", "add", "-b", "agent-a", str(a), "main")
    run(repo, "git", "worktree", "add", "-b", "agent-b", str(b), "main")
    write(a / "api.txt", "backend\n")
    if (b / "api.txt").read_text() != "original\n":
        raise RuntimeError("Worktrees not isolated")
    write(b / "ui.txt", "frontend\n")
    commit(a, "backend")
    commit(b, "frontend")
    run(repo, "git", "merge", "--no-ff", "--no-edit", "agent-a")
    run(repo, "git", "merge", "--no-ff", "--no-edit", "agent-b")
    if [(repo / p).read_text() for p in ("api.txt", "ui.txt")] != ["backend\n", "frontend\n"]:
        raise RuntimeError("Independent changes not preserved")
    print("PASS independent Git worktrees and merge")
    # Two distinct branches now edit the same line from the same merged base.
    run(a, "git", "merge", "--no-edit", "main")
    run(b, "git", "merge", "--no-edit", "main")
    write(a / "contract.txt", "rule A\n")
    write(b / "contract.txt", "rule B\n")
    commit(a, "rule A")
    commit(b, "rule B")
    run(repo, "git", "merge", "--no-ff", "--no-edit", "agent-a")
    run(repo, "git", "merge", "--no-ff", "--no-edit", "agent-b", failure="CONFLICT")
    if "contract.txt" not in run(repo, "git", "ls-files", "-u"):
        raise RuntimeError("Wrong conflict evidence")
    run(repo, "git", "merge", "--abort")
    if (repo / "contract.txt").read_text() != "rule A\n":
        raise RuntimeError("Abort did not preserve integrated contract")
    print("PASS shared-file conflict and scoped merge abort")
    return a, b


def maven_proof(root, a, b):
    # Identical local GAV, different jar bytes: install-file is the real Maven operation.
    for tree, marker in ((a, "A"), (b, "B")):
        write(tree / "marker.txt", marker)
        run(tree, "jar", "--create", "--file", "fixture.jar", "marker.txt")
    def install(tree, repository):
        run(tree, "mvn", "-B", "--no-transfer-progress", "-Dstyle.color=never",
            f"-Dmaven.repo.local={repository}",
            "org.apache.maven.plugins:maven-install-plugin:3.1.4:install-file",
            f"-Dfile={tree / 'fixture.jar'}", "-DgroupId=education.fixture",
            "-DartifactId=shared", "-Dversion=1.0-SNAPSHOT", "-Dpackaging=jar", "-DgeneratePom=true")
        return repository / "education/fixture/shared/1.0-SNAPSHOT/shared-1.0-SNAPSHOT.jar"
    shared = root / "shared-m2"
    artifact = install(a, shared)
    if artifact.read_bytes() != (a / "fixture.jar").read_bytes():
        raise RuntimeError("First installation missing")
    install(b, shared)
    if artifact.read_bytes() != (b / "fixture.jar").read_bytes():
        raise RuntimeError("Expected last installation in shared repository")
    print("PASS shared local GAV overwritten by second build")
    left = install(a, root / "a-m2")
    right = install(b, root / "b-m2")
    if left.read_bytes() != (a / "fixture.jar").read_bytes() or right.read_bytes() != (b / "fixture.jar").read_bytes():
        raise RuntimeError("Isolated Maven artifacts corrupted")
    if left.read_bytes() == right.read_bytes():
        raise RuntimeError("Fixtures did not differ")
    print("PASS isolated Maven repositories preserve both artifacts")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--git-only", action="store_true", help="skip Maven; only real Git proof")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="education-worktrees-") as directory:
        root = Path(directory)
        a, b = git_proof(root)
        if not args.git_only:
            maven_proof(root, a, b)
    print("WORKTREE CONTROLS PASSED")


if __name__ == "__main__":
    main()

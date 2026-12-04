"""Offline local annotated-tag integrity exercise; never pushes, signs or publishes."""
import subprocess
from pathlib import Path
import tempfile
import os


def git(repo, *args):
    result = subprocess.run(["git", *args], cwd=repo, text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, timeout=10,
                            env={**os.environ, "GIT_CONFIG_NOSYSTEM": "1",
                                 "GIT_CONFIG_GLOBAL": os.devnull}, check=True)
    return result.stdout.strip()


def verify(repo, tag, approved_commit, approved_tag_object, ci_commit):
    """IDs must be retained from independently approved evidence, not re-read after failure."""
    if ci_commit != approved_commit:
        raise ValueError("Stale CI")
    if git(repo, "cat-file", "-t", f"refs/tags/{tag}") != "tag":
        raise ValueError("Not annotated")
    if git(repo, "rev-parse", f"refs/tags/{tag}") != approved_tag_object:
        raise ValueError("Moved or recreated tag")
    if git(repo, "rev-parse", f"refs/tags/{tag}^{{commit}}") != approved_commit:
        raise ValueError("Tag does not identify approved commit")


def require_rejection(repo, reason, *args):
    try:
        verify(repo, *args)
    except ValueError as exc:
        if str(exc) != reason:
            raise
    else:
        raise RuntimeError("Expected rejection: " + reason)


def main():
    with tempfile.TemporaryDirectory(prefix="education-release-") as directory:
        repo = Path(directory)
        git(repo, "init", "-b", "main")
        git(repo, "config", "user.email", "lab@example.invalid")
        git(repo, "config", "user.name", "Education fixture")
        git(repo, "config", "commit.gpgsign", "false")
        git(repo, "config", "tag.gpgSign", "false")
        (repo / "app.txt").write_text("approved\n")
        git(repo, "add", "app.txt")
        git(repo, "commit", "-m", "approved release")
        approved = git(repo, "rev-parse", "HEAD")
        git(repo, "tag", "-a", "v1.0.0", "-m", "release")
        tag_object = git(repo, "rev-parse", "refs/tags/v1.0.0")
        verify(repo, "v1.0.0", approved, tag_object, approved)
        print("PASS approved annotated tag and exact CI")
        (repo / "app.txt").write_text("changed\n")
        git(repo, "commit", "-am", "another change")
        newer = git(repo, "rev-parse", "HEAD")
        require_rejection(repo, "Stale CI", "v1.0.0", approved, tag_object, newer)
        git(repo, "tag", "lightweight")
        require_rejection(repo, "Not annotated", "lightweight", newer, newer, newer)
        # Negative control ONLY in disposable repo; never retag an actual release.
        git(repo, "tag", "-f", "-a", "v1.0.0", "-m", "moved", newer)
        require_rejection(repo, "Moved or recreated tag", "v1.0.0", approved, tag_object, approved)
        new_object = git(repo, "rev-parse", "refs/tags/v1.0.0")
        require_rejection(repo, "Tag does not identify approved commit", "v1.0.0", approved, new_object, approved)
        print("PASS stale CI, lightweight tag, moved tag and wrong commit controls")


if __name__ == "__main__":
    main()

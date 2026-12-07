"""Narrow deterministic candidate policy, not an agent or authorization service."""
from dataclasses import dataclass
from pathlib import PurePosixPath
import re

@dataclass(frozen=True)
class TaskApproval:
    snapshot: str
    scope: tuple[str, ...]
    max_attempts: int = 2

def authorize(approval, snapshot, paths, attempt):
    if not re.fullmatch(r"[a-f0-9]{64}",approval.snapshot) or snapshot!=approval.snapshot:
        raise ValueError("unapproved snapshot")
    if type(attempt) is not int or not 1<=attempt<=approval.max_attempts<=2:
        raise ValueError("fix budget")
    if not paths or len(paths)!=len(set(paths)):
        raise ValueError("empty or duplicate change")
    for path in paths:
        p=PurePosixPath(path)
        if p.is_absolute() or ".." in p.parts or "\\" in path or str(p)!=path:
            raise ValueError("invalid path")
        if not path.startswith(("src/main/java/","src/main/resources/db/migration/")):
            raise ValueError("protected artifact")
        if path not in approval.scope:
            raise ValueError("outside approved scope")
    return "ELIGIBLE_FOR_INDEPENDENT_REVIEW"

def acceptance_ok(acceptance,snapshot,scope):
    # Trusted fixture record only, no signature or actual human authentication.
    return (isinstance(snapshot,str) and re.fullmatch(r"[a-f0-9]{64}",snapshot) is not None
            and isinstance(acceptance,dict)
            and acceptance.get("snapshot")==snapshot
            and acceptance.get("reviewer")=="fixture-business-owner"
            and acceptance.get("decision")=="ACCEPT"
            and acceptance.get("scope")==sorted(scope))

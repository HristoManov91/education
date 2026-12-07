"""Independent scope admission from approved Git objects; never mutates a repository."""
import json
import re
import subprocess


def require(ok,message):
    if not ok:
        raise ValueError(message)


def git(repo,*args):
    return subprocess.check_output(["git","-C",str(repo),*args],stderr=subprocess.PIPE)


def exact(repo,sha):
    require(isinstance(sha,str) and re.fullmatch(r"[a-f0-9]{40}",sha),"exact commit SHA required")
    try:
        actual=git(repo,"rev-parse","--verify",sha+"^{commit}").decode().strip()
    except subprocess.CalledProcessError as exc:
        raise ValueError("commit not found") from exc
    require(actual==sha,"not exact commit")


def verify(steward,approved,target,target_identity,base,head):
    exact(steward,approved)
    exact(target,base)
    exact(target,head)
    try:
        policy=json.loads(git(steward,"show",approved+":binding.json"))
    except (subprocess.CalledProcessError,ValueError) as exc:
        raise ValueError("missing or invalid approved binding") from exc
    require(isinstance(policy,dict) and set(policy)=={"target","base","allowed_paths"},"invalid binding fields")
    require(policy["target"]==target_identity,"wrong target identity")
    require(policy["base"]==base,"stale base binding")
    allowed=policy["allowed_paths"]
    require(isinstance(allowed,list) and bool(allowed) and all(isinstance(p,str) and p
            and not p.startswith("/") and not any(s in {"",".",".."} for s in p.split("/"))
            for p in allowed),"invalid allowed paths")
    require(len(set(allowed))==len(allowed),"duplicate allowed path")
    require(base!=head and subprocess.run(["git","-C",str(target),"merge-base","--is-ancestor",base,head],
                                           capture_output=True).returncode==0,"distinct ancestor base required")
    changed=sorted(p for p in git(target,"diff","--no-renames","--name-only","-z",base,head).decode().split("\0") if p)
    require(bool(changed),"empty candidate delta")
    outside=sorted(set(changed)-set(allowed))
    require(not outside,"outside approved scope: "+", ".join(outside))
    return {"steward_revision":approved,"target":target_identity,"base":base,"head":head,
            "changed_paths":changed,"decision":"SCOPE_ELIGIBLE_NOT_APPROVED"}

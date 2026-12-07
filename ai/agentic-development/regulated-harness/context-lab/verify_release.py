"""Verify downloaded pinned official RTK OSS assets before use; no network or installation."""
from pathlib import Path
import hashlib, re, sys, tarfile
LIST_SHA="d64c824f3afc7d0bcf357dab5dfb55703ec6a53b4b556358d96cea0044504e8d"
ASSET="rtk-oss-x86_64-unknown-linux-gnu.tar.gz"
folder=Path(sys.argv[1]).resolve();checks=(folder/"checksums.txt").read_bytes()
assert hashlib.sha256(checks).hexdigest()==LIST_SHA,"unexpected official checksum list"
rows=[line.strip().split() for line in checks.decode().splitlines()]
expected=[x[0] for x in rows if len(x)==2 and x[1].lstrip("*")==ASSET and re.fullmatch(r"[a-f0-9]{64}",x[0])]
assert len(expected)==1,"missing archive digest"
archive=folder/ASSET
assert hashlib.sha256(archive.read_bytes()).hexdigest()==expected[0],"archive digest mismatch"
with tarfile.open(archive,mode="r:gz") as t:
    matches=[m for m in t.getmembers() if m.isfile() and Path(m.name).name=="rtk"]
    assert len(matches)==1 and matches[0].size<30*1024*1024,"unexpected archive"
    binary=t.extractfile(matches[0]).read()
path=folder/"rtk";path.write_bytes(binary);path.chmod(0o700)
print("RHE_RTK_PIN_VERIFIED",expected[0])

"""Verify the exact official RTK OSS RPM before extracting its one executable.

No package install or RPM scriptlet execution. Run in isolated runner workspace.
"""
from pathlib import Path
import hashlib, sys, rpmfile
ASSET="rtk-oss-1.3.0-1.x86_64.rpm"
EXPECTED="c6c5f0e26c01dd8fa4c7cb679e915cf6b4930a6fb279226fb7b1ef393e112e0c"
folder=Path(sys.argv[1]).resolve();archive=folder/ASSET
assert hashlib.sha256(archive.read_bytes()).hexdigest()==EXPECTED,"official RPM checksum mismatch"
with rpmfile.open(str(archive)) as rpm:
    members=[m for m in rpm.getmembers() if m.name.lstrip("./")== "usr/bin/rtk"]
    assert len(members)==1 and members[0].size<30*1024*1024,"unexpected RPM member"
    stream=rpm.extractfile(members[0])
    binary=stream.read()
    assert binary.startswith(b"\x7fELF") and len(binary)==members[0].size,"invalid binary"
path=folder/"rtk";path.write_bytes(binary);path.chmod(0o700)
print("RHE_RTK_PIN_VERIFIED",EXPECTED)

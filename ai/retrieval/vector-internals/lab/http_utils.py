"""Loopback-only helpers. Do not point at production."""
import json
import time
from urllib.request import Request,urlopen
from urllib.error import HTTPError,URLError

def request(port,path,body=None,method=None,expected=(200,201)):
    assert port in (19200,18080) and path.startswith("/") and not path.startswith("//")
    req=Request(f"http://127.0.0.1:{port}"+path,
                data=None if body is None else json.dumps(body,allow_nan=False).encode(),
                method=method or ("GET" if body is None else "POST"),
                headers={"Content-Type":"application/json"})
    try:
        with urlopen(req,timeout=30) as resp:
            code=resp.status;raw=resp.read()
    except HTTPError as exc:
        code=exc.code;raw=exc.read()
    assert code in expected,(path,code,raw[:2000])
    return json.loads(raw) if raw else {}

def wait_ready(port,path,seconds=180):
    # Explicit bounded service startup wait in CI, not a user-facing background promise.
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        try:return request(port,path)
        except (URLError,TimeoutError,ConnectionError,AssertionError):time.sleep(2)
    raise RuntimeError(f"service not ready on {port}")

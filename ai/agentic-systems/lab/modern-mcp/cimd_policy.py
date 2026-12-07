"""Deterministic policy fixture, NOT an OAuth AS or a DNS/HTTP fetcher."""
import base64
import hashlib
import ipaddress
from urllib.parse import urlsplit

def require(ok, message):
    if not ok:
        raise ValueError(message)

def choose_registration(pre_registered, cimd, dcr):
    return "registered" if pre_registered else "cimd" if cimd else "dcr" if dcr else "manual"

def verify_document(client_id, fetched_url, document, redirect, resolved_ips, status=200, content_type="application/json"):
    u = urlsplit(client_id)
    require(u.scheme == "https" and u.hostname == "clients.example.test" and u.port in (None, 443)
            and u.username is None and u.password is None and not u.fragment and u.path.startswith("/"),
            "unapproved metadata URL")
    require(fetched_url == client_id and status == 200 and content_type.split(";")[0].strip() == "application/json",
            "redirect or wrong response")
    require(bool(resolved_ips) and all(ipaddress.ip_address(x).is_global for x in resolved_ips),
            "unapproved address")
    require(document.get("client_id") == client_id, "metadata identity mismatch")
    require(redirect in document.get("redirect_uris", []) and redirect == "http://127.0.0.1:8085/callback",
            "redirect not registered")
    return document

def verify_callback(issuer, advertised_iss, response, expected_state):
    require(response.get("state") == expected_state, "state mismatch")
    if advertised_iss or "iss" in response:
        require(response.get("iss") == issuer, "issuer mismatch or missing")
    require(not response.get("error") and bool(response.get("code")), "not a successful code response")
    return response["code"]

def challenge(verifier):
    return base64.urlsafe_b64encode(hashlib.sha256(verifier.encode("ascii")).digest()).rstrip(b"=").decode()

def verify_exchange(record, verifier, resource):
    require(not record["used"], "code already consumed")
    require(challenge(verifier) == record["challenge"], "PKCE mismatch")
    require(resource == record["resource"], "resource mismatch")
    record["used"] = True

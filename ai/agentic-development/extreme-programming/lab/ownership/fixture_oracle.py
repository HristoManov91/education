"""Trusted synthetic business oracle, external to candidate Git repository."""
import json
from pathlib import Path
import sys


def equal(expected, actual):
    if expected != actual:
        raise AssertionError(f"expected {expected!r}, observed {actual!r}")


def raises(exception, call):
    try:
        call()
    except exception:
        return
    raise AssertionError("expected rejection: " + exception.__name__)


def checks(phase, root):
    # This imports only fixed teaching fixtures written by run_ownership.py.
    # Do NOT use it to execute arbitrary agent-generated or untrusted code.
    sys.path.insert(0, str(root))
    from order import Order
    roster = [
        ("valid_order", lambda: equal(("widget", 2), (Order("widget", 2).name, Order("widget", 2).quantity))),
        ("invalid_name", lambda: raises(ValueError, lambda: Order("", 1))),
        ("invalid_quantity", lambda: raises(ValueError, lambda: Order("widget", 0))),
    ]
    if phase in ("P2", "P3"):
        from pricing import fee
        roster += [
            ("below_threshold", lambda: equal(100, fee(999))),
            ("exact_free_threshold", lambda: equal(0, fee(1000))),
            ("above_threshold", lambda: equal(0, fee(1001))),
            ("negative_subtotal", lambda: raises(ValueError, lambda: fee(-1))),
        ]
    if phase == "P3":
        from service import quote
        roster += [
            ("paid_quote", lambda: equal(900, quote(Order("widget", 2), 400))),
            ("free_quote", lambda: equal(1000, quote(Order("widget", 2), 500))),
            ("invalid_price", lambda: raises(ValueError, lambda: quote(Order("widget", 1), -1))),
        ]
    return roster


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("P1", "P2", "P3"):
        raise SystemExit("phase and fixture directory required")
    results = []
    for name, check in checks(sys.argv[1], Path(sys.argv[2])):
        try:
            check()
            results.append({"name": name, "passed": True, "detail": ""})
        except AssertionError as error:
            results.append({"name": name, "passed": False, "detail": str(error)})
    # Import errors, unexpected exceptions and subprocess errors are infrastructure
    # failures, not recognized negative-control successes.
    print(json.dumps(results, sort_keys=True))
    raise SystemExit(0 if all(row["passed"] for row in results) else 1)

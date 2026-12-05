"""Turn actual IT-exported spans into deterministic structural sequence views."""
import json
import sys
from pathlib import Path
from evidence import assess

if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: runtime_report.py expected-checkout-head")
    directory = Path("otel/target/aog-runtime")
    policy = {"head": sys.argv[1], "allowed_edges": [["order","notification"]],
              "required_edges": [["order","notification"]], "query_budget": 0,
              "requirements": {}, "protected_paths": []}
    for name, expected in [("allowed", []), ("forbidden", ["forbidden-edge:notification->order-db","query-budget"])]:
        bundle = json.loads((directory / (name + ".json")).read_text())
        result = assess(bundle, policy)
        assert sorted(result["blockers"]) == sorted(expected), result
        (directory / (name + ".puml")).write_text(result["diagram"])
        (directory / (name + "-report.json")).write_text(json.dumps(result, indent=2, sort_keys=True))
        print(name, result["blockers"])

"""Independent offline control analysis. No model calls, no measured billing."""
import argparse
import csv
from collections import Counter
from decimal import Decimal
import json
from pathlib import Path

STATES = ("EXPLORE", "READ", "WRITE", "BUILD", "VERIFY", "REPAIR", "END")
STATUS = {"PASS", "FAIL", "ABSTAIN", "NOT_APPLICABLE", "ERROR"}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def trajectory(rows):
    runs = {}
    seen = set()
    for row in rows:
        run, ordinal, state = row["run"], int(row["ordinal"]), row["state"]
        require(bool(run) and state in STATES[:-1], "unknown/terminal input state")
        require((run, ordinal) not in seen, "duplicate ordinal")
        seen.add((run, ordinal))
        path = runs.setdefault(run, [])
        require(ordinal == len(path), "missing or out-of-order ordinal")
        path.append(state)
    require(bool(runs), "empty journal")
    counts = {state: Counter() for state in STATES}
    by_run = {}
    for run, states in runs.items():
        edges = list(zip(states, states[1:] + ["END"]))
        for a,b in edges:
            counts[a][b] += 1
        by_run[run] = {"calls":len(states),"self_transitions":sum(a==b for a,b in edges),
                       "build_to_repair":sum(a=="BUILD" and b=="REPAIR" for a,b in edges)}
    probabilities = {}
    for state, row in counts.items():
        total = sum(row.values())
        probabilities[state] = {other: row[other]/total for other in STATES} if total else None
    return {"runs":by_run,"counts":{k:dict(v) for k,v in counts.items()},"probabilities":probabilities}


def calibration(gold, predictions):
    require(bool(gold) and set(gold)==set(predictions),"exact label roster required")
    require(all(v in STATUS for v in [*gold.values(),*predictions.values()]),"unknown status")
    counts=Counter((gold[i],predictions[i]) for i in gold)
    negatives=sum(v=="FAIL" for v in gold.values())
    false_accepts=counts["FAIL","PASS"]
    return {"confusion":{f"{a}->{b}":n for (a,b),n in sorted(counts.items())},
            "negative_count":negatives,"false_accepts":false_accepts,
            "false_accept_rate":false_accepts/negatives if negatives else None,
            "unknown_predictions":sum(x in {"ABSTAIN","ERROR"} for x in predictions.values()),
            "invalid_exclusions":sum(predictions[i]=="NOT_APPLICABLE" and gold[i]!="NOT_APPLICABLE" for i in gold)}


def label_map(rows):
    output={}
    for k,v in rows:
        require(k not in output,"duplicate label")
        output[k]=v
    return output


def metrics(rows):
    successes=sum(r["status"]=="PASS" for r in rows.values())
    known=all(r["cost"] is not None for r in rows.values())
    costs=[Decimal(str(r["cost"])) for r in rows.values() if r["cost"] is not None]
    require(all(x.is_finite() and x>=0 for x in costs),"invalid cost")
    total=sum(costs,Decimal(0)) if known else None
    return {"attempts":len(rows),"verified_successes":successes,
            "cost_known":known,"total_cost":str(total) if total is not None else None,
            "cost_per_verified_success":str(total/successes) if total is not None and successes else None}


def experiment(baseline_config,candidate_config,roster,baseline_rows,candidate_rows,budget):
    require(bool(roster),"empty roster")
    require(set(baseline_config)==set(candidate_config),"configuration shape changed")
    changed=[k for k in baseline_config if baseline_config[k]!=candidate_config[k]]
    require(len(changed)==1,"one intervention factor required")
    require(changed[0] in {"prompt","model","knowledge","tool","workflow","hook","harness"}, "frozen evaluation identity or unsupported intervention")
    def index(rows):
        result={}
        for r in rows:
            key=r["item"]
            require(key in roster and key not in result,"unexpected or duplicate trial")
            require(r["status"] in STATUS,"unknown status")
            result[key]=r
        require(set(result)==set(roster),"incomplete paired roster")
        return result
    b,c=index(baseline_rows),index(candidate_rows)
    before,after=metrics(b),metrics(c)
    regressions=sorted(k for k in roster if b[k]["status"]=="PASS" and c[k]["status"]!="PASS")
    slices={s:{"before":sum(b[k]["status"]=="PASS" for k in roster if roster[k]==s),
               "after":sum(c[k]["status"]=="PASS" for k in roster if roster[k]==s)}
            for s in sorted(set(roster.values()))}
    reasons=[]
    if any(r["status"]!="PASS" for r in c.values()): reasons.append("mandatory criterion not established")
    if regressions: reasons.append("paired regression")
    if any(s["after"]<s["before"] for s in slices.values()): reasons.append("slice regression")
    if not after["cost_known"]: reasons.append("unknown cost")
    elif Decimal(after["total_cost"])>Decimal(str(budget)): reasons.append("budget exceeded")
    if not after["verified_successes"]: reasons.append("zero verified successes")
    return {"changed_factor":changed[0],"baseline":before,"candidate":after,
            "regressions":regressions,"slices":slices,"decision":"BLOCKED" if reasons else "READY_FOR_REVIEW",
            "reasons":reasons,"cost_origin":"synthetic fixture, not provider billing"}


def demo_experiment():
    roster={"small":"behavior","large":"behavior","lock":"architecture"}
    config={"model":"fixture","prompt":"original","dataset":"frozen-v1","oracle":"v1"}
    base=[{"item":i,"status":"PASS","cost":"0.40"} for i in roster]
    candidate=[{"item":i,"status":"PASS","cost":"0.25"} for i in roster]
    return experiment(config,{**config,"prompt":"refined"},roster,base,candidate,"1.00")


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--journal",type=Path,required=True)
    parser.add_argument("--out",type=Path,required=True)
    args=parser.parse_args()
    with args.journal.open(newline="") as stream:
        report=trajectory(list(csv.DictReader(stream,delimiter="\t")))
    require(set(report["runs"])=={"control","variant"},"unexpected SDK run roster")
    require(report["runs"]["control"]=={"calls":7,"self_transitions":1,"build_to_repair":1},"control trajectory mismatch")
    require(report["runs"]["variant"]=={"calls":5,"self_transitions":0,"build_to_repair":0},"variant trajectory mismatch")
    require(report["counts"]["VERIFY"]=={"END":2},"run boundaries lost")
    require(report["counts"]["END"]=={} and report["probabilities"]["END"] is None,"invented terminal edge")
    report["experiment"]=demo_experiment()
    require(report["experiment"]["decision"]=="READY_FOR_REVIEW","expected fixture readiness")
    args.out.parent.mkdir(parents=True,exist_ok=True)
    args.out.write_text(json.dumps(report,indent=2,sort_keys=True))
    print(json.dumps(report,indent=2,sort_keys=True))


if __name__=="__main__":
    main()

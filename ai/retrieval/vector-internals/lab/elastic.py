"""Actual ES retrieval with synthetic embeddings and a deterministic grounded renderer."""
import argparse
import json
import math
from pathlib import Path
from uuid import uuid4
from algorithms import cosine_distance,recall
from http_utils import request,wait_ready

PORT=19200
SOURCE_FIELDS=("tenant","policy","text")
SCORE_TOLERANCE=1e-5

def api(path,body=None,method=None,expected=(200,201)):
    return request(PORT,path,body,method,expected)

def unit(vector):
    """Client-side normalization, independent of ES near-unit tolerance."""
    if len(vector)!=3 or not all(math.isfinite(x) for x in vector):
        raise ValueError("expected three finite coordinates")
    norm=math.hypot(*vector)
    if norm==0 or not math.isfinite(norm):
        raise ValueError("invalid vector norm")
    return [x/norm for x in vector]

def metadata(doc):
    return {field:doc[field] for field in SOURCE_FIELDS}

def assert_score(hit,expected,kind):
    actual=hit["_score"]
    assert math.isclose(actual,expected,rel_tol=0,abs_tol=SCORE_TOLERANCE),{
        "kind":kind,"id":hit["_id"],"expected":expected,"actual":actual,
        "delta":actual-expected,"absolute_tolerance":SCORE_TOLERANCE}

def run():
    info=wait_ready(PORT,"/")
    assert info["version"]["number"]=="8.19.26",info
    name="vdb-fixture-"+uuid4().hex[:12]
    api("/"+name,{"settings":{"number_of_shards":1,"number_of_replicas":0},
        "mappings":{"properties":{"tenant":{"type":"keyword"},"policy":{"type":"keyword"},
        "text":{"type":"text"},"embedding":{"type":"dense_vector","dims":3,"index":True,
        "similarity":"cosine","index_options":{"type":"hnsw","m":16,"ef_construction":100}}}}},method="PUT")
    documents={
        "returns":{"tenant":"a","policy":"returns","text":"Returns within 15 days for unopened items.","embedding":[1,0,0]},
        "shipping":{"tenant":"a","policy":"shipping","text":"Collect orders at the shop.","embedding":[.8,.6,0]},
        "hours":{"tenant":"a","policy":"hours","text":"Open on weekdays.","embedding":[.2,.98,0]},
        "private":{"tenant":"b","policy":"returns","text":"Private unrelated policy.","embedding":[1,.001,0]},
    }
    # Keep original coordinates for the independent mathematical oracle.
    # ES 8.19.26 may skip normalization of almost-unit vectors. Normalize
    # documents AND query at our boundary, not the oracle or tolerance.
    probe_vector=documents["hours"]["embedding"]
    assert 0<abs(sum(x*x for x in probe_vector)-1)<.001
    indexed={i:{**doc,"embedding":unit(doc["embedding"])} for i,doc in documents.items()}
    for doc in indexed.values():
        assert math.isclose(math.hypot(*doc["embedding"]),1,rel_tol=0,abs_tol=1e-12)
    try:
        for i,doc in indexed.items():api(f"/{name}/_doc/{i}",doc,method="PUT")
        # A separate, non-authorized raw probe observes the version-specific
        # near-unit behavior; it never enters the main retrieval acceptance set.
        api(f"/{name}/_doc/precision-probe",{"tenant":"precision-probe","policy":"diagnostic",
            "text":"Raw nearly-unit vector.","embedding":probe_vector},method="PUT")
        refreshed=api(f"/{name}/_refresh",method="POST")
        assert refreshed["_shards"]["failed"]==0,refreshed
        bad=api(f"/{name}/_doc/bad",{"tenant":"a","embedding":[1,2]},method="PUT",expected=(400,))
        assert "dimension" in json.dumps(bad).lower(),bad

        allowed={i:d for i,d in documents.items() if d["tenant"]=="a"}
        k=3
        def search(body):
            result=api(f"/{name}/_search",{"_source":list(SOURCE_FIELDS),**body})
            assert not result["timed_out"] and result["_shards"]["failed"]==0,result
            return result["hits"]["hits"]
        def exact(query,tenant="a"):
            return search({"size":k,"query":{"script_score":{"query":{"term":{"tenant":tenant}},"script":{
                "source":"cosineSimilarity(params.q, 'embedding') + 1.0","params":{"q":unit(query)}}}}})
        def knn(query,similarity=None,tenant="a"):
            options={"field":"embedding","query_vector":unit(query),"k":k,"num_candidates":20,
                     "filter":{"term":{"tenant":tenant}}}
            if similarity is not None:options["similarity"]=similarity
            return search({"size":k,"knn":options})
        ids=lambda rows:[x["_id"] for x in rows]

        def checked(q):
            expected=sorted(allowed,key=lambda i:(cosine_distance(q,allowed[i]["embedding"]),i))[:k]
            ex=exact(q);ann=knn(q)
            # Print observed scores before assertions so a future failure retains evidence.
            print(json.dumps({"query":q,"expected":expected,
                "exact":[(h["_id"],h["_score"]) for h in ex],
                "knn":[(h["_id"],h["_score"]) for h in ann]}),flush=True)
            assert ids(ex)==expected and ids(ann)==expected,(expected,ids(ex),ids(ann))
            for hits,kind in ((ex,"exact"),(ann,"knn")):
                for hit in hits:
                    doc=allowed[hit["_id"]]
                    distance=cosine_distance(q,doc["embedding"])
                    expected_score=2-distance if kind=="exact" else 1-distance/2
                    assert_score(hit,expected_score,kind)
                    assert hit["_source"]==metadata(doc),hit
            return {"expected_ids":expected,"exact_ids":ids(ex),"knn_ids":ids(ann),
                    "recall":recall(expected,ids(ann)),"exact_scores":[h["_score"] for h in ex],
                    "knn_scores":[h["_score"] for h in ann]}

        main=checked([1,0,0])
        scaled=checked([3,0,0])
        assert scaled==main,(main,scaled)
        near_unit=checked(probe_vector)

        # Record raw engine behavior separately, not as the application's strict
        # score contract. The pinned mapper treats squared norms within .001
        # of one as unit. No assertion that this discrepancy must always occur.
        raw_ex=exact([1,0,0],tenant="precision-probe")
        raw_ann=knn([1,0,0],tenant="precision-probe")
        assert ids(raw_ex)==ids(raw_ann)==["precision-probe"],(raw_ex,raw_ann)
        d=cosine_distance([1,0,0],probe_vector)
        raw_probe={"original_vector":probe_vector,"squared_norm":sum(x*x for x in probe_vector),
                   "exact_math":2-d,"exact_observed":raw_ex[0]["_score"],
                   "knn_math":1-d/2,"knn_observed":raw_ann[0]["_score"]}
        raw_probe["exact_delta"]=raw_probe["exact_observed"]-raw_probe["exact_math"]
        raw_probe["knn_delta"]=raw_probe["knn_observed"]-raw_probe["knn_math"]
        print(json.dumps({"raw_precision_probe":raw_probe}),flush=True)
        assert all(math.isfinite(raw_probe[k]) for k in ("exact_delta","knn_delta")),raw_probe

        def render(hits):
            if not hits:return None
            first=hits[0]
            if first["_id"]!="returns" or first["_source"]!=metadata(documents["returns"]):return None
            if 2*first["_score"]-1<.95:return None
            return first["_source"]["text"]
        answer=render(knn([1,0,0],.95))
        assert answer=="Returns within 15 days for unopened items."
        none=knn([-1,0,0],.95)
        assert not none and render(none) is None
        return {"version":info["version"]["number"],**main,"scaled_query":scaled,"near_unit_query":near_unit,
                "raw_precision_probe":raw_probe,"score_absolute_tolerance":SCORE_TOLERANCE,
                "rendered_policy":answer,"abstain":True,"wrong_dimension_rejected":True,
                "note":"synthetic vectors, explicit client normalization, no LLM or verified graph traversal"}
    finally:api("/"+name,method="DELETE")

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    r=run();a.out.parent.mkdir(parents=True,exist_ok=True);a.out.write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))

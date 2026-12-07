"""Actual ES retrieval with synthetic embeddings and a deterministic grounded renderer."""
import argparse
import json
import math
from pathlib import Path
from uuid import uuid4
from algorithms import cosine_distance,recall
from http_utils import request,wait_ready

PORT=19200
def api(path,body=None,method=None,expected=(200,201)):
    return request(PORT,path,body,method,expected)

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
    try:
        for i,doc in documents.items():api(f"/{name}/_doc/{i}",doc,method="PUT")
        # Elasticsearch Refresh API accepts no request body.
        refreshed=api(f"/{name}/_refresh",method="POST")
        assert refreshed["_shards"]["failed"]==0,refreshed
        api(f"/{name}/_doc/bad",{"tenant":"a","embedding":[1,2]},method="PUT",expected=(400,))
        allowed={i:d for i,d in documents.items() if d["tenant"]=="a"}
        q=[1,0,0];k=3
        expected=sorted(allowed,key=lambda i:(cosine_distance(q,allowed[i]["embedding"]),i))[:k]
        filt={"term":{"tenant":"a"}}
        def exact(query):
            body={"size":k,"query":{"script_score":{"query":filt,"script":{
                "source":"cosineSimilarity(params.q, 'embedding') + 1.0","params":{"q":query}}}}}
            return api(f"/{name}/_search",body)["hits"]["hits"]
        def knn(query,similarity=None):
            options={"field":"embedding","query_vector":query,"k":k,"num_candidates":20,"filter":filt}
            if similarity is not None:options["similarity"]=similarity
            return api(f"/{name}/_search",{"size":k,"knn":options})["hits"]["hits"]
        ex=exact(q);ann=knn(q)
        ids=lambda rows:[x["_id"] for x in rows]
        assert ids(ex)==expected and ids(ann)==expected,(expected,ids(ex),ids(ann))
        for hit in ex:
            assert math.isclose(hit["_score"],2-cosine_distance(q,allowed[hit["_id"]]["embedding"]),abs_tol=1e-5)
        for hit in ann:
            assert math.isclose(hit["_score"],1-cosine_distance(q,allowed[hit["_id"]]["embedding"])/2,abs_tol=1e-5)
            assert hit["_source"]["tenant"]=="a"
        def render(hits):
            if not hits:return None
            first=hits[0]
            if first["_id"]!="returns" or first["_source"]!=documents["returns"]:return None
            if 2*first["_score"]-1<.95:return None
            return first["_source"]["text"]
        answer=render(knn(q,.95))
        assert answer=="Returns within 15 days for unopened items."
        none=knn([-1,0,0],.95)
        assert not none and render(none) is None
        return {"version":info["version"]["number"],"exact_ids":ids(ex),"knn_ids":ids(ann),
                "recall":recall(expected,ids(ann)),"exact_scores":[h["_score"] for h in ex],
                "knn_scores":[h["_score"] for h in ann],"rendered_policy":answer,
                "abstain":True,"wrong_dimension_rejected":True,"note":"synthetic vectors, no LLM or verified graph traversal"}
    finally:api("/"+name,method="DELETE")

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    r=run();a.out.parent.mkdir(parents=True,exist_ok=True);a.out.write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))

"""Actual small local Word2Vec training; no promise of semantic quality."""
import argparse
import json
import math
from pathlib import Path
import numpy as np
import gensim
from gensim.models import Word2Vec
from algorithms import cosine_distance


def run():
    corpus=[s.split() for s in [
        "king monarch palace crown royal", "queen monarch palace crown royal",
        "man person adult family", "woman person adult family",
        "king man royal ruler", "queen woman royal ruler",
        "triangle geometry angle shape", "square geometry angle shape",
        "algebra equation number math", "geometry triangle math shape",
        "comic book store reader", "novel book story reader"]]*60
    model=Word2Vec(corpus,vector_size=24,window=3,min_count=1,workers=1,seed=19,sg=1,epochs=40)
    wv=model.wv;words=sorted(wv.key_to_index)
    assert all(wv[w].shape==(24,) and np.isfinite(wv[w]).all() for w in words)
    try:wv["not_in_corpus"]
    except KeyError:pass
    else:raise AssertionError("OOV should not have vector")
    q=wv["king"].astype(float)
    expected=sorted((w for w in words if w!="king"),key=lambda w:(cosine_distance(q,wv[w]),w))[:5]
    actual=wv.most_similar("king",topn=5)
    assert [w for w,_ in actual]==expected,(expected,actual)
    # Gensim most_similar normalizes each contributing word first.
    learned=wv.most_similar(positive=["king","woman"],negative=["man"],topn=5)
    v=wv.get_vector("king",norm=True)+wv.get_vector("woman",norm=True)-wv.get_vector("man",norm=True)
    reference=sorted((w for w in words if w not in {"king","woman","man"}),key=lambda w:(cosine_distance(v,wv[w]),w))[:5]
    assert [w for w,_ in learned]==reference,(reference,learned)
    fixture={"king":(1.,1.),"man":(0.,1.),"woman":(0.,-1.),"queen":(1.,-1.),"other":(-1.,0.)}
    target=tuple(a-b+c for a,b,c in zip(fixture["king"],fixture["man"],fixture["woman"],strict=True))
    assert target==fixture["queen"]
    assert cosine_distance(target,fixture["queen"])<1e-12
    return {"gensim":gensim.__version__,"numpy":np.__version__,"dimension":24,"vocab":len(words),
            "nearest_king":[[w,float(s)] for w,s in actual],
            "learned_analogy":[[w,float(s)] for w,s in learned],
            "constructed_analogy":target,"note":"tiny synthetic corpus; no semantic quality assertion"}

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    r=run();a.out.parent.mkdir(parents=True,exist_ok=True);a.out.write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))

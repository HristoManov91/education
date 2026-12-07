"""Independent exact oracle and educational index snapshots; not production HNSW."""
import argparse
import heapq
import json
import math
import random
from pathlib import Path


def require(ok, message):
    if not ok:
        raise ValueError(message)


def validate(points, q, k):
    require(k > 0 and bool(q) and all(math.isfinite(x) for x in q), "invalid query/k")
    require(all(len(p)==len(q) and all(math.isfinite(x) for x in p) for p in points.values()), "invalid points")


def l2(a,b):
    return sum((x-y)**2 for x,y in zip(a,b,strict=True))


def cosine_distance(a,b):
    den=math.sqrt(sum(x*x for x in a))*math.sqrt(sum(y*y for y in b))
    require(den>0,"zero norm")
    return 1-max(-1,min(1,sum(x*y for x,y in zip(a,b,strict=True))/den))


def exact(points,q,k,metric=l2):
    validate(points,q,k)
    return sorted(points,key=lambda i:(metric(points[i],q),i))[:k]


def recall(expected,actual):
    require(len(set(expected))==len(expected) and len(set(actual))==len(actual),"duplicate result")
    return len(set(expected)&set(actual))/len(expected) if expected else None


class KDTree:
    def __init__(self,points):
        self.points={i:tuple(p) for i,p in points.items()}
        if points: validate(self.points,next(iter(self.points.values())),1)
        def build(ids,depth):
            if not ids:return None
            axis=depth%len(next(iter(self.points.values())))
            ids=sorted(ids,key=lambda i:(self.points[i][axis],i));m=len(ids)//2
            return (ids[m],axis,build(ids[:m],depth+1),build(ids[m+1:],depth+1))
        self.root=build(list(points),0)

    def query(self,q,k):
        validate(self.points,q,k)
        heap=[];visits=0
        def search(node):
            nonlocal visits
            if node is None:return
            ident,axis,left,right=node;p=self.points[ident];visits+=1
            # IDs are integers. Negative (distance, ID) makes worst candidate the heap root.
            item=(-l2(p,q),-ident)
            if len(heap)<k:heapq.heappush(heap,item)
            elif item>heap[0]:heapq.heapreplace(heap,item)
            delta=q[axis]-p[axis]
            near,far=(left,right) if delta<=0 else (right,left)
            search(near)
            if len(heap)<k or delta*delta<=-heap[0][0]:search(far)
        search(self.root)
        return sorted((-i for _,i in heap),key=lambda i:(l2(self.points[i],q),i)),visits


class HyperplaneLSH:
    def __init__(self,points,tables=4,bits=6,seed=7):
        require(bool(points) and tables>0 and bits>0,"invalid index")
        self.points={i:tuple(p) for i,p in points.items()}
        d=len(next(iter(self.points.values())))
        validate(self.points,next(iter(self.points.values())),1)
        for p in self.points.values():cosine_distance(p,p)
        rng=random.Random(seed)
        self.planes=[[tuple(rng.gauss(0,1) for _ in range(d)) for _ in range(bits)] for _ in range(tables)]
        self.buckets=[]
        for planes in self.planes:
            table={}
            for i,p in self.points.items():table.setdefault(self.key(p,planes),[]).append(i)
            self.buckets.append(table)
    @staticmethod
    def key(p,planes):
        return tuple(sum(x*y for x,y in zip(p,h,strict=True))>=0 for h in planes)
    def query(self,q,k):
        validate(self.points,q,k);cosine_distance(q,q)
        candidates=set()
        for planes,buckets in zip(self.planes,self.buckets,strict=True):
            candidates.update(buckets.get(self.key(q,planes),[]))
        return sorted(candidates,key=lambda i:(cosine_distance(self.points[i],q),i))[:k],len(candidates)


class ToyGraph:
    """Static nested layers, nearest neighbors + ring. Deliberately not HNSW."""
    def __init__(self,points,degree=4):
        require(bool(points) and degree>0,"invalid graph")
        self.points={i:tuple(p) for i,p in points.items()}
        validate(self.points,next(iter(self.points.values())),1)
        ids=sorted(points);self.layers=[]
        while True:
            graph={}
            for n,i in enumerate(ids):
                near=sorted((j for j in ids if j!=i),key=lambda j:(l2(self.points[i],self.points[j]),j))[:degree]
                if len(ids)>1:near += [ids[(n-1)%len(ids)],ids[(n+1)%len(ids)]]
                graph[i]=set(near)
            self.layers.append(graph)
            if len(ids)<=3:break
            ids=ids[::3]
    def query(self,q,k,budget):
        validate(self.points,q,k);require(budget>0,"invalid budget")
        current=min(self.layers[-1])
        order=lambda i:(l2(self.points[i],q),i)
        upper=0
        for layer in reversed(self.layers[1:]):
            while True:
                upper+=1
                best=min({current}|layer[current],key=order)
                if best==current:break
                current=best
        seen={current};expanded=[];frontier=[(order(current),current)]
        while frontier and len(expanded)<budget:
            _,i=heapq.heappop(frontier);expanded.append(i)
            for j in self.layers[0][i]:
                if j not in seen:
                    seen.add(j);heapq.heappush(frontier,(order(j),j))
        # Budget bounds expanded nodes, not all distance calculations or upper-layer visits.
        return sorted(expanded,key=order)[:k],{"expanded":len(expanded),"scored":len(seen),"upper_steps":upper}


def experiment():
    rng=random.Random(23)
    points={i:tuple(rng.uniform(-1,1) for _ in range(8)) for i in range(160)}
    kd=KDTree(points);lsh=HyperplaneLSH(points);graph=ToyGraph(points)
    reports=[]
    for _ in range(8):
        q=tuple(rng.uniform(-1,1) for _ in range(8));k=5
        e=exact(points,q,k);c=exact(points,q,k,cosine_distance)
        kr,visits=kd.query(q,k);lr,count=lsh.query(q,k);gr,effort=graph.query(q,k,12)
        full,full_effort=graph.query(q,k,len(points))
        require(kr==e and full==e and full_effort["expanded"]==len(points),"exact parity")
        require(effort["expanded"]<=12,"expansion budget")
        reports.append({"exact_l2":e,"kd_visits":visits,"exact_cosine":c,"lsh_ids":lr,
                        "lsh_candidates":count,"lsh_recall":recall(c,lr),"toy_ids":gr,
                        "toy_effort":effort,"toy_recall":recall(e,gr)})
    return {"size":len(points),"dimensions":8,"queries":reports,"note":"synthetic; toy graph is not HNSW; no timing"}


if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    r=experiment();a.out.parent.mkdir(parents=True,exist_ok=True);a.out.write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))

"""Real local image features + Weaviate BYOV. Only synthetic non-person images."""
import argparse
import hashlib
import json
import math
from pathlib import Path
from uuid import uuid4,uuid5,NAMESPACE_URL
from urllib.parse import urlparse
import torch
import torchvision
from PIL import Image,ImageDraw
from torch import nn
from torchvision.models import mobilenet_v3_small,MobileNet_V3_Small_Weights
from algorithms import cosine_distance,recall
from http_utils import request,wait_ready

PORT=18080
def api(path,body=None,method=None,expected=(200,201)):
    return request(PORT,path,body,method,expected)

def picture(shape,color,shift=0):
    im=Image.new("RGB",(256,256),(245,245,245));draw=ImageDraw.Draw(im)
    box=(50+shift,50,206+shift,206)
    if shape=="circle":draw.ellipse(box,fill=color)
    elif shape=="square":draw.rectangle(box,fill=color)
    else:draw.polygon([(128+shift,35),(35+shift,215),(220+shift,215)],fill=color)
    return im

def run(out):
    out.mkdir(parents=True,exist_ok=True)
    meta=wait_ready(PORT,"/v1/meta")
    assert meta["version"]=="1.41.0",meta
    torch.set_num_threads(2)
    weights=MobileNet_V3_Small_Weights.IMAGENET1K_V1
    model=mobilenet_v3_small(weights=None)
    model.load_state_dict(weights.get_state_dict(progress=False,check_hash=True))
    model.classifier=nn.Identity();model.eval()
    transform=weights.transforms()
    def embed(im):
        with torch.inference_mode():
            v=model(transform(im).unsqueeze(0))[0]
            v=torch.nn.functional.normalize(v,dim=0)
        values=v.tolist()
        assert len(values)==576 and all(math.isfinite(x) for x in values)
        assert math.isclose(sum(x*x for x in values),1,abs_tol=1e-5)
        return values
    ims={"red-circle":picture("circle","red"),"blue-square":picture("square","blue"),
         "green-triangle":picture("triangle","green"),"yellow-circle":picture("circle","gold"),
         "private-circle":picture("circle","red")}
    vectors={key:embed(im) for key,im in ims.items()}
    for key,im in ims.items():im.save(out/(key+".png"))
    assert max(abs(a-b) for a,b in zip(vectors["red-circle"],embed(ims["red-circle"])))<1e-6
    name="VdbFixture"+uuid4().hex[:12]
    schema={"class":name,"vectorizer":"none","vectorIndexType":"hnsw",
            "vectorIndexConfig":{"distance":"cosine","ef":64,"flatSearchCutoff":0},
            "properties":[{"name":"label","dataType":["text"],"tokenization":"field"},
                          {"name":"tenant","dataType":["text"],"tokenization":"field"}]}
    api("/v1/schema",schema)
    try:
        for key,v in vectors.items():
            ident=str(uuid5(NAMESPACE_URL,name+key))
            api("/v1/objects",{"class":name,"id":ident,
                "properties":{"label":key,"tenant":"b" if key.startswith("private") else "a"},"vector":v})
        allowed={i:v for i,v in vectors.items() if not i.startswith("private")}
        def search(q,k=3,distance=None):
            near="vector:"+json.dumps(q,allow_nan=False)
            if distance is not None:near+=",distance:"+str(distance)
            query="{Get{"+name+"(nearVector:{"+near+"},where:{path:[\"tenant\"],operator:Equal,valueText:\"a\"},limit:"+str(k)+"){label tenant _additional{id distance}}}}"
            result=api("/v1/graphql",{"query":query})
            assert not result.get("errors"),result
            return result["data"]["Get"][name]
        def checked(q):
            expected=sorted(allowed,key=lambda i:(cosine_distance(q,allowed[i]),i))[:3]
            rows=search(q);actual=[r["label"] for r in rows]
            assert actual==expected,(expected,actual)
            assert all(r["tenant"]=="a" for r in rows)
            for row in rows:
                assert math.isclose(row["_additional"]["distance"],cosine_distance(q,allowed[row["label"]]),abs_tol=2e-5)
            return {"expected":expected,"actual":actual,"recall":recall(expected,actual),
                    "distances":[r["_additional"]["distance"] for r in rows]}
        same=checked(vectors["red-circle"])
        assert same["actual"][0]=="red-circle" and abs(same["distances"][0])<2e-5
        shifted=picture("circle","red",shift=12);shifted.save(out/"query-shifted.png")
        changed=checked(embed(shifted))
        opposite=[-x for x in vectors["red-circle"]]
        assert min(cosine_distance(opposite,v) for v in allowed.values())>0.01
        assert search(opposite,distance=.01)==[]
        weight_path=Path(torch.hub.get_dir())/"checkpoints"/Path(urlparse(weights.url).path).name
        digest=hashlib.sha256(weight_path.read_bytes()).hexdigest()
        return {"weaviate":meta["version"],"torch":torch.__version__,"torchvision":torchvision.__version__,
                "model":"MobileNet_V3_Small_Weights.IMAGENET1K_V1 pooled features","weights_url":weights.url,
                "weights_sha256":digest,"dimension":576,"same_image":same,"transformed_image":changed,
                "threshold_abstention":True,"note":"synthetic objects, no semantic benchmark or CLIP"}
    finally:api("/v1/schema/"+name,method="DELETE",expected=(200,204))

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    r=run(a.out);(a.out/"report.json").write_text(json.dumps(r,indent=2));print(json.dumps(r,indent=2))

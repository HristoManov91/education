"""Actual lexical and contextual metrics. No LLM judge, provider API or truth oracle."""
import argparse
from collections import Counter
import hashlib
from importlib.metadata import version
import json
import math
import os
from pathlib import Path
import re

HERE = Path(__file__).resolve().parent
FIXTURES = HERE.parent / "src/test/resources/product-v1"
MODEL = "distilbert/distilbert-base-uncased"
REVISION = "12040accade4e8a0f71eabdb258fecc2e7e948be"
WEIGHTS_SHA256 = "5e3f1108e3cb34ee048634875d8482665b65ac713291a7e32396fb18f6ff0063"
LAYER = 5
ALLOW = ["config.json", "model.safetensors", "tokenizer.json", "tokenizer_config.json", "vocab.txt"]

def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def close(got, expected, tolerance=1e-6):
    if not math.isclose(got, expected, abs_tol=tolerance, rel_tol=0):
        raise AssertionError((got, expected))

def words(text):
    return re.findall(r"[a-z0-9]+", text.lower())

def grams(tokens, n):
    return Counter(tuple(tokens[i:i+n]) for i in range(len(tokens)-n+1))

def overlap(reference, candidate, n):
    a, b = grams(reference, n), grams(candidate, n)
    hits = sum((a & b).values())
    p = hits / sum(b.values()) if b else 0
    r = hits / sum(a.values()) if a else 0
    return p, r, 2*p*r/(p+r) if p+r else 0

def lcs(a, b):
    row = [0] * (len(b)+1)
    for x in a:
        nxt = [0]
        for j,y in enumerate(b,1):
            nxt.append(row[j-1]+1 if x==y else max(row[j],nxt[-1]))
        row = nxt
    return row[-1]

def plain_bleu(reference, candidate):
    """Independent BLEU-4 oracle for a controlled whitespace-only example.
    All four clipped n-gram precisions must be strictly positive (no smoothing needed).
    """
    precisions = [overlap(reference,candidate,n)[0] for n in range(1,5)]
    if not all(p>0 for p in precisions):
        raise ValueError("oracle requires positive n-gram precisions")
    bp = math.exp(min(0,1-len(reference)/len(candidate)))
    return 100*bp*math.exp(sum(math.log(x) for x in precisions)/4)

def fixed_pairs():
    reference = "the demo policy covers fire damage when the loss is reported within thirty days"
    return [
        {"id":"identity","reference":reference,"candidate":reference,"fixture_truth":"supported"},
        {"id":"negation","reference":reference,"candidate":"the demo policy never covers fire damage when the loss is reported within thirty days","fixture_truth":"contradicted"},
        {"id":"paraphrase","reference":reference,"candidate":"Losses from flames qualify under this example plan if notified within a month.","fixture_truth":"illustrative paraphrase; month is not an exact 30-day guarantee"},
        {"id":"unrelated","reference":reference,"candidate":"An orchestra played a beautiful melody during the festival.","fixture_truth":"irrelevant"},
        {"id":"number","reference":"The DEMO water-damage deductible is 200 demo credits per incident.","candidate":"The DEMO water-damage deductible is 2000 demo credits per incident.","fixture_truth":"contradicted"},
        {"id":"missing-condition","reference":reference,"candidate":"the demo policy covers fire damage","fixture_truth":"incomplete"},
        {"id":"empty","reference":reference,"candidate":"","fixture_truth":"incomplete"},
        {"id":"precise-paraphrase","reference":reference,"candidate":"Notify the insurer no later than day 30 after a fire loss to qualify for this fictional coverage.","fixture_truth":"supported"},
    ]

def pairs():
    gold=json.loads((FIXTURES/"golden.json").read_text())
    replay=json.loads((FIXTURES/"replay.json").read_text())
    assert gold["schema"]==replay["schema"]==1
    result=fixed_pairs()
    for arm in ("baseline","candidate"):
        lookup={x["caseId"]:x for x in replay[arm]}
        assert len(lookup)==len(replay[arm])==len(gold["cases"])
        for c in gold["cases"]:
            if c["accepted"]:
                result.append({"id":arm+":"+c["id"],"reference":c["reference"],"candidate":lookup[c["id"]]["answer"],"fixture_truth":"see separate product rubric; similarity is not a verdict"})
    assert len({p["id"] for p in result})==len(result)
    return result

def download_model(target):
    from huggingface_hub import snapshot_download
    target.mkdir(parents=True,exist_ok=True)
    path=Path(snapshot_download(repo_id=MODEL,revision=REVISION,allow_patterns=ALLOW,local_dir=str(target)))
    assert sha(path/"model.safetensors")==WEIGHTS_SHA256, "model weight identity mismatch"
    assert not list(path.glob("*.bin")), "unexpected pickle model weight"
    return path

def compute(model_path, output):
    # No model network resolution after the pinned artifact download.
    os.environ["HF_HUB_OFFLINE"]="1"
    os.environ["TRANSFORMERS_OFFLINE"]="1"
    import torch
    from bert_score import BERTScorer
    from sacrebleu.metrics import BLEU
    from rouge_score.rouge_scorer import RougeScorer
    from transformers import AutoTokenizer,AutoModel

    assert sha(model_path/"model.safetensors")==WEIGHTS_SHA256
    assert not list(model_path.glob("*.bin"))
    torch.set_num_threads(2)
    torch.manual_seed(0)
    tokenizer=AutoTokenizer.from_pretrained(str(model_path),local_files_only=True,use_fast=False,trust_remote_code=False)
    rows=pairs()
    for row in rows:
        for text in (row["reference"],row["candidate"]):
            if len(tokenizer.encode(text,add_special_tokens=True,truncation=False))>512:
                raise ValueError("overlength text: no silent truncation")
    scorer=BERTScorer(model_type=str(model_path),num_layers=LAYER,idf=False,
                      rescale_with_baseline=False,use_fast_tokenizer=False,device="cpu",batch_size=8,nthreads=1)
    refs=[r["reference"] for r in rows]; hyps=[r["candidate"] for r in rows]
    # Empty candidate is outside our ordinary semantic metric contract; report the
    # library's explicit empty result separately rather than silently treating it as success.
    p,r,f=scorer.score(hyps,refs)
    bleu=BLEU(tokenize="13a",effective_order=True,smooth_method="exp")
    rouge=RougeScorer(["rouge1","rouge2","rougeL"],use_stemmer=False)
    for i,row in enumerate(rows):
        ref,hyp=row["reference"],row["candidate"]
        row["sentence_bleu_0_100"]=bleu.sentence_score(hyp,[ref]).score
        scores=rouge.score(ref,hyp)
        row["rouge"]={name:{"precision":s.precision,"recall":s.recall,"f1":s.fmeasure} for name,s in scores.items()}
        row["bertscore"]={"precision":float(p[i]),"recall":float(r[i]),"f1":float(f[i])}
        assert all(math.isfinite(v) for v in row["bertscore"].values())
        for n in (1,2):
            expected=overlap(words(ref),words(hyp),n)
            for key,score in zip(("precision","recall","f1"),expected):
                close(row["rouge"][f"rouge{n}"][key],score)
        a,b=words(ref),words(hyp)
        common=lcs(a,b)
        pl=common/len(b) if b else 0;rl=common/len(a) if a else 0
        for key,value in zip(("precision","recall","f1"),(pl,rl,2*pl*rl/(pl+rl) if pl+rl else 0)):
            close(row["rouge"]["rougeL"][key],value)
    by={x["id"]:x for x in rows}
    close(by["identity"]["sentence_bleu_0_100"],100)
    close(by["identity"]["rouge"]["rougeL"]["f1"],1)
    close(by["identity"]["bertscore"]["f1"],1,2e-5)
    close(by["empty"]["sentence_bleu_0_100"],0)
    close(by["empty"]["bertscore"]["f1"],0)
    n=by["negation"]
    close(n["sentence_bleu_0_100"],plain_bleu(n["reference"].split(),n["candidate"].split()))
    # A wrong answer outranks a supported paraphrase lexically; this is a counterexample,
    # not a universal ranking theorem or a threshold tuned to this dataset.
    assert n["sentence_bleu_0_100"]>by["precise-paraphrase"]["sentence_bleu_0_100"]
    assert n["rouge"]["rougeL"]["f1"]>by["precise-paraphrase"]["rouge"]["rougeL"]["f1"]
    # Independent contextual oracle on one unpadded pair using the real hidden layer.
    # BERTScore v0.3.13 zero-weights CLS/SEP in aggregation but they remain possible
    # counterparts in the greedy similarity maximum. No IDF or baseline rescaling here.
    model=AutoModel.from_pretrained(str(model_path),local_files_only=True,trust_remote_code=False,use_safetensors=True).eval()
    def embedding(text):
        ids=tokenizer(text,return_tensors="pt")
        with torch.no_grad():
            hidden=model(**ids,output_hidden_states=True).hidden_states[LAYER][0]
        return torch.nn.functional.normalize(hidden,dim=-1)
    hyp=embedding(n["candidate"]);ref=embedding(n["reference"])
    matrix=hyp@ref.T
    pp=float(matrix.max(dim=1).values[1:-1].mean())
    rr=float(matrix.max(dim=0).values[1:-1].mean())
    ff=2*pp*rr/(pp+rr)
    for key,value in (("precision",pp),("recall",rr),("f1",ff)):
        close(n["bertscore"][key],value,5e-5)
    corpus_bleu=BLEU(tokenize="13a",effective_order=False,smooth_method="exp")
    corpora={}
    for arm in ("baseline","candidate"):
        selected=[x for x in rows if x["id"].startswith(arm+":")]
        corpora[arm]=corpus_bleu.corpus_score([x["candidate"] for x in selected],[[x["reference"] for x in selected]]).score
    report={"model":MODEL,"revision":REVISION,"model_sha256":WEIGHTS_SHA256,
            "model_files":{name:sha(model_path/name) for name in ALLOW if (model_path/name).is_file()},
            "versions":{name:version(name) for name in ("torch","transformers","bert-score","sacrebleu","rouge-score","huggingface-hub")},
            "layer":LAYER,"idf":False,"rescale_with_baseline":False,"device":"cpu",
            "sentence_bleu_signature":str(bleu.get_signature()),"corpus_bleu_signature":str(corpus_bleu.get_signature()),
            "corpus_bleu":corpora,"rows":rows,"independent_bert_negation":{"precision":pp,"recall":rr,"f1":ff},
            "interpretation":"Synthetic English examples. Actual similarity metrics, no calibrated semantic judge, truth score or production result."}
    output.parent.mkdir(parents=True,exist_ok=True)
    output.write_text(json.dumps(report,indent=2,allow_nan=False)+"\n")
    for row in rows:
        print("TEXT_METRIC",row["id"],json.dumps({"BLEU":row["sentence_bleu_0_100"],"ROUGE-L":row["rouge"]["rougeL"]["f1"],"BERTScore":row["bertscore"]["f1"]}))
    print("AI_S35_TEXT_METRICS_PASS",json.dumps({"pairs":len(rows),"model_sha256":WEIGHTS_SHA256,"corpus_bleu":corpora}))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model-dir",type=Path,required=True)
    parser.add_argument("--out",type=Path,required=True)
    parser.add_argument("--download",action="store_true")
    args=parser.parse_args()
    model=download_model(args.model_dir) if args.download else args.model_dir
    compute(model,args.out)

if __name__=="__main__":
    main()

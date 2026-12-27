#!/usr/bin/env python3
"""Zero-shot accuracy of candidate teacher models on the 82 labelled test faces, and the licences of the models
as their model cards state them. Usage: teacher_eval.py PHOTOS_DIR"""
import json, sys, urllib.request
import numpy as np, torch

def vec(out):
    """get_*_features returns a tensor in older transformers and an output object in newer ones."""
    return out if torch.is_tensor(out) else (getattr(out, "pooler_output", None) if getattr(out, "pooler_output", None) is not None else out[0])
from transformers import AutoModel, AutoProcessor
sys.path.insert(0, __import__("os").path.dirname(__file__))
from common import ATTRS, BINARY, PROMPTS, face_crop, facial_from, read_labels

for repo in ["google/siglip-base-patch16-224", "google/siglip2-base-patch16-224", "google/siglip-so400m-patch14-384",
             "litert-community/MediaPipe-ImageEmbedder-MobileNet-V3-Small", "litert-community/MediaPipe-ImageEmbedder-MobileNet-V3-Large"]:
    try:
        info = json.load(urllib.request.urlopen(f"https://huggingface.co/api/models/{repo}", timeout=30))
        print("LICENCE", repo, (info.get("cardData") or {}).get("license"), [t for t in info.get("tags", []) if t.startswith("license")])
    except Exception as e:
        print("LICENCE", repo, "lookup failed", e)

photos = sys.argv[1]
rows = read_labels("likeness/labels.tsv")
crops = {}
for r in rows:
    c = face_crop(f"{photos}/{r['id']}.jpg")
    if c is not None:
        crops[r["id"]] = c
print("crops", len(crops), "of", len(rows))

for name in sys.argv[2:] or ["google/siglip-so400m-patch14-384"]:
    model = AutoModel.from_pretrained(name).eval()
    proc = AutoProcessor.from_pretrained(name)
    with torch.no_grad():
        text = {a: vec(model.get_text_features(**proc(text=p, padding="max_length", return_tensors="pt"))) for a, p in PROMPTS.items()}
        text.update({"bin_" + a: vec(model.get_text_features(**proc(text=p, padding="max_length", return_tensors="pt"))) for a, p in BINARY.items()})
        text = {a: t / t.norm(dim=-1, keepdim=True) for a, t in text.items()}
        ids = list(crops)
        feats = []
        for i in range(0, len(ids), 16):
            px = proc(images=[crops[k] for k in ids[i:i + 16]], return_tensors="pt")
            f = vec(model.get_image_features(**px))
            feats.append(f / f.norm(dim=-1, keepdim=True))
        feats = torch.cat(feats)
    right, total = {}, {}
    for j, k in enumerate(ids):
        row = next(r for r in rows if r["id"] == k)
        for a, classes in ATTRS.items():
            want = row.get(a, "?")
            if want in ("?", "-") or (a == "facial_colour" and row["facial"] in ("none", "?")) or (a == "hair" and row["bald"] == "y"):
                continue
            got = classes[int((feats[j] @ text[a].T).argmax())]
            if a == "facial":
                pb = [float(torch.softmax((feats[j] @ text["bin_" + q].T) * 30, -1)[1]) for q in ("beard", "moustache", "stubble")]
                got2 = facial_from(*pb)
                total["facial2"] = total.get("facial2", 0) + 1
                right["facial2"] = right.get("facial2", 0) + (got2 == want)
            total[a] = total.get(a, 0) + 1
            right[a] = right.get(a, 0) + (got == want)
    s = sum(v for k, v in right.items() if k != "facial2"); t = sum(v for k, v in total.items() if k != "facial2")
    print("TEACHER", name, " ".join(f"{a}={right.get(a,0)}/{total[a]}" for a in total), f"all={s}/{t}={100*s/t:.0f}%")

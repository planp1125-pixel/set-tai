#!/usr/bin/env python3
"""Recognition check: for each drawn character, can an image model (Google SigLIP, Apache 2.0) pick out the
person's own photo? Reports the share found among 4 (own + 3 others, fixed draw) and among all test faces.
A face-shape change ships only if these go up. Usage: recognition.py CHARS_DIR CROPS_DIR"""
import glob, os, random, sys
import torch
from PIL import Image
from transformers import AutoModel, AutoProcessor

chars_dir, crops_dir = sys.argv[1], sys.argv[2]
def readable(path):
    try:
        Image.open(path).verify(); return True
    except Exception:
        return False

ids = sorted(os.path.basename(f)[:-4] for f in glob.glob(f"{chars_dir}/*.png")
             if readable(f) and readable(f"{crops_dir}/{os.path.basename(f)[:-4]}_crop.png"))
if len(ids) < 8:
    print("RECOGNITION too few", len(ids)); sys.exit(0)
name = "google/siglip-so400m-patch14-384"
model = AutoModel.from_pretrained(name).eval(); proc = AutoProcessor.from_pretrained(name)

def vec(out):
    return out if torch.is_tensor(out) else (out.pooler_output if getattr(out, "pooler_output", None) is not None else out[0])

def embed(paths):
    out = []
    for i in range(0, len(paths), 16):
        imgs = [Image.open(p).convert("RGB") for p in paths[i:i + 16]]
        with torch.no_grad():
            f = vec(model.get_image_features(**proc(images=imgs, return_tensors="pt")))
        out.append(f / f.norm(dim=-1, keepdim=True))
    return torch.cat(out)

C = embed([f"{chars_dir}/{i}.png" for i in ids])
P = embed([f"{crops_dir}/{i}_crop.png" for i in ids])
S = C @ P.T
rng = random.Random(7)
four = top1 = 0
ranks = []
for k, i in enumerate(ids):
    others = rng.sample([j for j in range(len(ids)) if j != k], 3)
    four += all(S[k, k] > S[k, j] for j in others)
    order = torch.argsort(S[k], descending=True).tolist()
    ranks.append(order.index(k) + 1)
    top1 += order[0] == k
n = len(ids)
print(f"RECOGNITION among 4: {four}/{n} = {100 * four / n:.0f}% (chance 25%) · among all {n}: {top1}/{n} · median rank {sorted(ranks)[n // 2]}")
print("::notice title=Recognition::" + f"among 4 {100 * four / n:.0f}% · top-1 of {n} {top1} · median rank {sorted(ranks)[n // 2]}")

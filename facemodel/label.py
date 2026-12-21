#!/usr/bin/env python3
"""Teacher labels (Google SigLIP so400m, Apache 2.0) for every crop in a folder: probabilities per attribute.
Usage: label.py CROPS_DIR OUT_JSON [SHARD NSHARDS]
With SHARD/NSHARDS it labels only every NSHARDS-th unlabelled photo, so several runners can share the work."""
import glob, json, os, sys
import torch
from PIL import Image
from transformers import AutoModel, AutoProcessor
sys.path.insert(0, os.path.dirname(__file__))
from common import BINARY, PROMPTS, face_crop

NAME = "google/siglip-so400m-patch14-384"

def vec(out):
    return out if torch.is_tensor(out) else (out.pooler_output if getattr(out, "pooler_output", None) is not None else out[0])

def teacher():
    model = AutoModel.from_pretrained(NAME).eval()
    proc = AutoProcessor.from_pretrained(NAME)
    with torch.no_grad():
        qs = dict(PROMPTS)
        qs.update({"bin_" + k: v for k, v in BINARY.items()})
        text = {a: vec(model.get_text_features(**proc(text=p, padding="max_length", return_tensors="pt"))) for a, p in qs.items()}
        text = {a: t / t.norm(dim=-1, keepdim=True) for a, t in text.items()}
    def run(images):
        with torch.no_grad():
            f = vec(model.get_image_features(**proc(images=images, return_tensors="pt")))
            f = f / f.norm(dim=-1, keepdim=True)
            return [{a: torch.softmax((f[i] @ t.T) * 30, -1).tolist() for a, t in text.items()} for i in range(len(images))]
    return run

if __name__ == "__main__":
    folder, out = sys.argv[1], sys.argv[2]
    files = sorted(f for f in glob.glob(os.path.join(folder, "*.jpg")) if os.path.basename(f)[0] in "tf")
    run = teacher()
    labels = json.load(open(out)) if os.path.exists(out) else {}   # label only photos added since the last run
    files = [f for f in files if os.path.basename(f) not in labels]
    if len(sys.argv) > 4:
        shard, shards = int(sys.argv[3]), int(sys.argv[4])
        files = files[shard::shards]
        labels = {}   # a shard writes only its own labels; the train job merges them
    print("to label", len(files), "already", len(labels), flush=True)
    for i in range(0, len(files), 16):
        batch = [(f, c) for f in files[i:i + 16] if (c := face_crop(f)) is not None]
        if not batch:
            continue
        for (f, _), probs in zip(batch, run([c for _, c in batch])):
            labels[os.path.basename(f)] = probs
        if i % 160 == 0:
            print("labelled", i, "of", len(files), flush=True)
            json.dump(labels, open(out, "w"))   # keep what is done if the step runs out of time
    json.dump(labels, open(out, "w"))
    print("labelled", len(labels))

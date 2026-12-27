#!/usr/bin/env python3
"""Face-model embeddings on the computer for <id>_face.png crops (used when the emulator cannot run the embedder).
Usage: embed.py MODEL DIR"""
import glob, os, sys
import mediapipe as mp
from mediapipe.tasks import python as mpt
from mediapipe.tasks.python import vision

model, folder = sys.argv[1], sys.argv[2]
e = vision.ImageEmbedder.create_from_options(vision.ImageEmbedderOptions(
    base_options=mpt.BaseOptions(model_asset_path=model), l2_normalize=True, quantize=False))
n = 0
for path in sorted(glob.glob(os.path.join(folder, "*_face.png"))):
    try:
        v = e.embed(mp.Image.create_from_file(path)).embeddings[0].embedding
    except Exception as ex:  # noqa
        print("skip", path, ex); continue
    open(os.path.join(folder, os.path.basename(path)[:-len("_face.png")] + ".emb"), "w").write(",".join(f"{x:.6f}" for x in v))
    n += 1
print("embedded", n)

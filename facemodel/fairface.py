#!/usr/bin/env python3
"""Adds FairFace photos (CC BY 4.0, Kärkkäinen & Joo, 2021; images from the YFCC-100M Flickr set) to the
training folder, with FairFace's own gender and age labels. Usage: fairface.py OUT_DIR COUNT"""
import io, json, os, sys, urllib.request
from huggingface_hub import HfApi, hf_hub_download
import pyarrow.parquet as pq
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from common import face_crop

REPO = "HuggingFaceM4/FairFace"
out, count = sys.argv[1], int(sys.argv[2])
info = json.load(urllib.request.urlopen(f"https://huggingface.co/api/datasets/{REPO}", timeout=30))
print("LICENCE", REPO, (info.get("cardData") or {}).get("license"))
meta_path = os.path.join(out, "fairface.json")
meta = json.load(open(meta_path)) if os.path.exists(meta_path) else []
if len(meta) >= count:
    print("fairface already", len(meta)); sys.exit(0)
files = sorted(f for f in HfApi().list_repo_files(REPO, repo_type="dataset") if f.startswith("1.25/train") and f.endswith(".parquet"))
print("parquet", files[:3])
AGES = ["0-2", "3-9", "10-19", "20-29", "30-39", "40-49", "50-59", "60-69", "more than 70"]
for f in files:
    table = pq.read_table(hf_hub_download(REPO, f, repo_type="dataset"))
    cols = table.column_names
    for row in table.to_pylist():
        if len(meta) >= count:
            break
        age = row["age"]; gender = row["gender"]
        if age in (0, 1, 2):   # children: the Studio draws them differently, keep the set to teens and adults
            continue
        img = Image.open(io.BytesIO(row["image"]["bytes"])).convert("RGB")
        n = len(meta)
        name = f"f{n:05d}.jpg"
        img.save(os.path.join(out, name), quality=92)
        if face_crop(os.path.join(out, name)) is None:
            os.remove(os.path.join(out, name)); continue
        meta.append({"file": name, "age": AGES[age] if isinstance(age, int) else age, "gender": gender})
    if len(meta) >= count:
        break
json.dump(meta, open(meta_path, "w"))
print("fairface", len(meta))

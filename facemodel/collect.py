#!/usr/bin/env python3
"""Collects openly licensed portrait photos from Wikimedia Commons for training (public domain, CC0, CC BY only:
no share-alike, no non-commercial), skipping the 82 test photos, and keeps photos that show a face.
Usage: collect.py OUT_DIR MAX"""
import json, os, sys, time, urllib.parse, urllib.request
sys.path.insert(0, os.path.dirname(__file__))
from common import UA, face_crop, read_labels

API = "https://commons.wikimedia.org/w/api.php"
CATS = {
    "Portrait photographs of men at bust length": 900, "Portrait photographs of women at bust length": 700,
    "Portrait photographs of men at shoulder length": 300, "Portrait photographs of women at shoulder length": 300,
    "Portrait photographs of bearded men": 300, "Bald men": 250, "Men with moustaches": 250,
    "Portrait photographs of men of India": 250, "Portrait photographs of women of India": 250,
    "Black and white portrait photographs of men": 300, "Black and white portrait photographs of women": 200,
    "Portrait photographs of men wearing eyeglasses": 200, "Portrait photographs of women wearing eyeglasses": 150,
    "Men wearing sunglasses": 150, "Women wearing sunglasses": 100, "Elderly men": 200, "Elderly women": 150,
    "People with curly hair": 200, "Blond men": 100, "Blond women": 150, "Red-haired people": 150,
    "Portrait photographs of men by year": 0,
}
out, limit = sys.argv[1], int(sys.argv[2])
budget = float(sys.argv[3]) * 60 if len(sys.argv) > 3 else 1e9   # minutes: stop cleanly and keep what we have
start = time.time()
os.makedirs(out, exist_ok=True)
skip = {r["title"] for r in read_labels("likeness/labels.tsv")}

def get(params):
    url = API + "?" + urllib.parse.urlencode(dict(params, format="json", formatversion="2"))
    for a in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return json.load(r)
        except Exception as e:  # noqa
            time.sleep(4 * (a + 1))
    return {}

def fetch(url):
    for a in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except Exception as e:  # noqa
            time.sleep(5 * (a + 1))
    return None

def licence_ok(lic):
    l = lic.lower()
    if "nc" in l.split() or "-nc" in l or "nd" in l.split() or "-nd" in l or "sa" in l.split() or "-sa" in l:
        return False
    return l.startswith(("public domain", "pd", "cc0", "cc by ", "cc-by")) or l in ("cc by", "cc0 1.0")

meta_path = os.path.join(out, "meta.json")
meta = json.load(open(meta_path)) if os.path.exists(meta_path) else []   # resume an earlier, cut-short collection
seen = set(skip) | {m["title"] for m in meta}
done_cats = {}
for m in meta:
    done_cats[m["cat"]] = done_cats.get(m["cat"], 0) + 1
for cat, want in CATS.items():
    if want == 0 or len(meta) >= limit:
        continue
    got, cont = done_cats.get(cat, 0), None
    while got < want and len(meta) < limit and time.time() - start < budget:
        params = {"action": "query", "generator": "categorymembers", "gcmtitle": "Category:" + cat, "gcmtype": "file",
                  "gcmlimit": "50", "prop": "imageinfo", "iiprop": "url|size|extmetadata",
                  "iiextmetadatafilter": "LicenseShortName|Artist", "iiurlwidth": "500"}
        if cont:
            params["gcmcontinue"] = cont
        data = get(params)
        pages = data.get("query", {}).get("pages", [])
        for p in pages:
            info = (p.get("imageinfo") or [{}])[0]
            lic = ((info.get("extmetadata") or {}).get("LicenseShortName") or {}).get("value", "")
            if p["title"] in seen or not licence_ok(lic) or not info.get("thumburl"):
                continue
            if not p["title"].lower().endswith((".jpg", ".jpeg", ".png")) or info.get("width", 0) < 300:
                continue
            seen.add(p["title"])
            body = fetch(info["thumburl"])
            time.sleep(0.8)
            if not body:
                continue
            path = os.path.join(out, "raw.jpg")
            open(path, "wb").write(body)
            try:
                crop = face_crop(path)
            except Exception:
                crop = None
            if crop is None:
                continue
            n = len(meta)
            os.replace(path, os.path.join(out, f"t{n:05d}.jpg"))  # keep the photo; crops are made when used
            artist = ((info.get("extmetadata") or {}).get("Artist") or {}).get("value", "")
            meta.append({"file": f"t{n:05d}.jpg", "title": p["title"], "licence": lic, "artist": artist[:200], "cat": cat})
            got += 1
        cont = data.get("continue", {}).get("gcmcontinue")
        json.dump(meta, open(meta_path, "w"), indent=0)
        print(cat, got, len(meta), flush=True)
        if not cont:
            break
json.dump(meta, open(meta_path, "w"), indent=0)
open(os.path.join(out, "collect.done"), "w").write(str(len(meta)))
print("collected", len(meta))

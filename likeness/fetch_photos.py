#!/usr/bin/env python3
"""Downloads the labelled test photos (likeness/labels.tsv) from Wikimedia Commons at 960 px into a folder.
Usage: fetch_photos.py OUT_DIR"""
import json, os, sys, time, urllib.parse, urllib.request

UA = {"User-Agent": "LikenessTestFetcher/1.0"}
API = "https://commons.wikimedia.org/w/api.php"
here = os.path.dirname(os.path.abspath(__file__))
out = sys.argv[1]
os.makedirs(out, exist_ok=True)
rows = [l.rstrip("\n").split("\t") for l in open(os.path.join(here, "labels.tsv"))][1:]
need = [(r[0], r[1]) for r in rows if not os.path.exists(os.path.join(out, r[0] + ".jpg"))]

def fetch(url, tries=6):
    for a in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except Exception as e:  # noqa
            print("retry", a, url[:90], e, flush=True)
            time.sleep(5 * (a + 1))
    return None

urls = {}
for i in range(0, len(need), 40):
    chunk = need[i:i + 40]
    q = urllib.parse.urlencode({"action": "query", "titles": "|".join(t for _, t in chunk), "prop": "imageinfo",
                                "iiprop": "url", "iiurlwidth": "960", "format": "json", "formatversion": "2"})
    data = json.loads(fetch(API + "?" + q) or b"{}")
    norm = {n["to"]: n["from"] for n in data.get("query", {}).get("normalized", [])}
    for p in data.get("query", {}).get("pages", []):
        info = (p.get("imageinfo") or [{}])[0]
        urls[norm.get(p["title"], p["title"])] = info.get("thumburl") or info.get("url")
    time.sleep(1)

got = 0
for pid, title in need:
    url = urls.get(title)
    if not url:
        print("no url", pid, title); continue
    body = fetch(url)
    if body:
        open(os.path.join(out, pid + ".jpg"), "wb").write(body); got += 1
    time.sleep(1.5)
print("downloaded", got, "of", len(need), "missing; total rows", len(rows))

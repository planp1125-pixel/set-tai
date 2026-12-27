#!/usr/bin/env python3
"""Lists openly licensed portrait photos on Wikimedia Commons, downloads small copies and builds numbered
contact sheets, so the test photos can be chosen and labelled by eye. Only licences that allow commercial
use are kept (public domain, CC0, CC BY, CC BY-SA)."""
import json, os, sys, time, urllib.parse, urllib.request

UA = {"User-Agent": "LikenessTestFetcher/1.0"}
API = "https://commons.wikimedia.org/w/api.php"
OK = ("public domain", "cc0", "cc by ", "cc by-sa ", "cc-by", "pd")
CATS = sys.argv[1:] or [
    "Portrait photographs of men at shoulder length",
    "Portrait photographs of women at shoulder length",
    "Portrait photographs of bearded men",
    "Portrait photographs of bald men",
    "Bald men",
    "Men with moustaches",
    "Portrait photographs of men wearing eyeglasses",
    "Men with grey hair",
    "Portrait photographs of men of India",
    "Portrait photographs of women of India",
]

def get(params):
    params = dict(params, format="json", formatversion="2")
    url = API + "?" + urllib.parse.urlencode(params)
    for attempt in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return json.load(r)
        except Exception as e:  # noqa
            time.sleep(2 + attempt * 3)
    return {}

out = []
for cat in CATS:
    data = get({"action": "query", "generator": "categorymembers", "gcmtitle": "Category:" + cat,
                "gcmtype": "file", "gcmlimit": "80", "prop": "imageinfo", "iiprop": "url|size|extmetadata",
                "iiextmetadatafilter": "LicenseShortName|Artist", "iiurlwidth": "700"})
    pages = data.get("query", {}).get("pages", [])
    kept = 0
    for p in pages:
        info = (p.get("imageinfo") or [{}])[0]
        lic = (info.get("extmetadata", {}).get("LicenseShortName", {}) or {}).get("value", "")
        w, h = info.get("width", 0), info.get("height", 0)
        if not lic or not any(lic.lower().startswith(k) or k in lic.lower() for k in OK):
            continue
        if "nc" in lic.lower() or "nd" in lic.lower().split():
            continue
        if w < 400 or h < 400 or w > h * 1.25:  # headshots: portrait or square-ish
            continue
        if not p["title"].lower().endswith((".jpg", ".jpeg", ".png")):
            continue
        kept += 1
        out.append({"cat": cat, "title": p["title"], "licence": lic, "thumb": info.get("thumburl"),
                    "artist": (info.get("extmetadata", {}).get("Artist", {}) or {}).get("value", "")[:200]})
    print(f"{cat}: {len(pages)} files, {kept} kept", flush=True)
    time.sleep(1)

os.makedirs("cand", exist_ok=True)
seen = set(); final = []
for c in out:
    if c["title"] in seen or not c["thumb"]:
        continue
    seen.add(c["title"])
    i = len(final) + 1
    path = f"cand/{i:03d}.jpg"
    try:
        req = urllib.request.Request(c["thumb"], headers=UA)
        with urllib.request.urlopen(req, timeout=60) as r, open(path, "wb") as f:
            f.write(r.read())
        c["n"] = i
        final.append(c)
    except Exception as e:  # noqa
        print("skip", c["title"], e)
    time.sleep(0.3)
    if len(final) >= 240:
        break
with open("cand/candidates.json", "w") as f:
    json.dump(final, f, indent=1)
print("downloaded", len(final))

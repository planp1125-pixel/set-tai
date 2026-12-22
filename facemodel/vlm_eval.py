#!/usr/bin/env python3
"""How well a small open vision-language model (VLM) answers the face questions on the 82 labelled test faces,
to pick a better labeller than SigLIP for facial hair and hair colour. Prints the model card licence first.
Usage: vlm_eval.py PHOTOS_DIR MODEL [LIMIT]"""
import json, os, re, sys, time, urllib.request
import torch
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from common import ATTRS, face_crop, read_labels

QUESTION = """Look closely at this person's face and answer each line with one word from the options.
hair colour (black, brown, blond, red, grey, white):
bald on top (yes, no):
curly hair (yes, no):
facial hair (none, stubble, moustache, beard):
facial hair colour (dark, grey, none):
glasses (none, glasses, sunglasses):
over 60 years old (yes, no):
gender (man, woman):
Reply with the same 8 lines, each ending with your one-word answer."""

FIELDS = {"hair colour": ("hair", {w: w for w in ATTRS["hair"]} | {"gray": "grey", "blonde": "blond", "silver": "grey"}),
          "bald on top": ("bald", {"yes": "y", "no": "n"}),
          "curly hair": ("curly", {"yes": "y", "no": "n"}),
          "facial hair colour": ("facial_colour", {"dark": "dark", "grey": "grey", "gray": "grey", "white": "grey", "none": "dark"}),
          "facial hair": ("facial", {"none": "none", "stubble": "stubble", "moustache": "moustache", "mustache": "moustache", "beard": "beard"}),
          "glasses": ("glasses", {"none": "none", "glasses": "glasses", "sunglasses": "sun", "no": "none"}),
          "over 60 years old": ("senior", {"yes": "y", "no": "n"}),
          "gender": ("female", {"man": "n", "male": "n", "woman": "y", "female": "y"})}

ORDER = ["hair colour", "bald on top", "curly hair", "facial hair", "facial hair colour", "glasses", "over 60 years old", "gender"]

def parse(text):
    items = [w.strip(" .") for w in text.lower().replace("\n", ",").split(",") if w.strip(" .")]
    if len(items) == len(ORDER) and all(":" not in w for w in items):   # a bare list of answers, in order
        out = {}
        for key, w in zip(ORDER, items):
            attr, words = FIELDS[key]
            if w.split()[-1] in words:
                out[attr] = words[w.split()[-1]]
        return out
    out = {}
    for line in text.lower().splitlines():
        for key in sorted(FIELDS, key=len, reverse=True):   # "facial hair colour" before "facial hair"
            if line.strip().startswith(key):
                attr, words = FIELDS[key]
                tail = line.split(")")[-1] if ")" in line else line[len(key):]
                for w in re.findall(r"[a-z]+", tail)[::-1]:
                    if w in words:
                        out.setdefault(attr, words[w]); break
                break
    return out

if __name__ == "__main__":
    photos, name = sys.argv[1], sys.argv[2]
    limit = int(sys.argv[3]) if len(sys.argv) > 3 else 999
    try:
        info = json.load(urllib.request.urlopen(f"https://huggingface.co/api/models/{name}", timeout=30))
        print("LICENCE", name, (info.get("cardData") or {}).get("license"), flush=True)
    except Exception as e:
        print("LICENCE", name, "lookup failed", e)
    from transformers import AutoModelForImageTextToText, AutoProcessor
    torch.set_num_threads(os.cpu_count())
    proc = AutoProcessor.from_pretrained(name)
    model = AutoModelForImageTextToText.from_pretrained(name, torch_dtype=torch.float32).eval()
    rows = read_labels("likeness/labels.tsv")[:limit]
    right, total, t0, n = {}, {}, time.time(), 0
    for r in rows:
        crop = face_crop(f"{photos}/{r['id']}.jpg", size=448)
        if crop is None:
            continue
        msgs = [{"role": "user", "content": [{"type": "image"}, {"type": "text", "text": QUESTION}]}]
        prompt = proc.apply_chat_template(msgs, add_generation_prompt=True)
        inputs = proc(text=prompt, images=[crop], return_tensors="pt")
        with torch.no_grad():
            ids = model.generate(**inputs, max_new_tokens=90, do_sample=False)
        text = proc.batch_decode(ids[:, inputs["input_ids"].shape[1]:], skip_special_tokens=True)[0]
        got = parse(text)
        n += 1
        if n <= 3:
            print("SAMPLE", r["id"], repr(text), got, flush=True)
        if got.get("female") == "y" or got.get("facial") in (None, "none"):
            got.setdefault("facial", "none")
        for a in ATTRS:
            want = r.get(a, "?")
            if want in ("?", "-") or (a == "facial_colour" and r["facial"] in ("none", "?")) or (a == "hair" and r["bald"] == "y"):
                continue
            total[a] = total.get(a, 0) + 1
            right[a] = right.get(a, 0) + (got.get(a) == want)
        print("ROW", r["id"], got, repr(text), flush=True)
    s, t = sum(right.values()), sum(total.values())
    print("VLM", name, f"{(time.time() - t0) / max(n, 1):.1f}s/photo",
          " ".join(f"{a}={right.get(a, 0)}/{total[a]}" for a in total), f"all={s}/{t}={100 * s / max(t, 1):.0f}%")

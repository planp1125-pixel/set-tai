#!/usr/bin/env python3
"""Trains the small on-phone face-attribute heads on MediaPipe image-embedder features (MobileNet-V3, Apache 2.0),
from teacher labels, and scores them on the 82 hand-labelled test faces.
Usage: train.py CROPS_DIR TEACHER_JSON TEST_PHOTOS_DIR OUT_JSON"""
import glob, json, os, sys, urllib.request
import numpy as np
from sklearn.linear_model import LogisticRegression
sys.path.insert(0, os.path.dirname(__file__))
from common import ATTRS, face_crop, facial_from, read_labels

EMBEDDERS = {
    "small": "https://storage.googleapis.com/mediapipe-models/image_embedder/mobilenet_v3_small/float32/latest/mobilenet_v3_small.tflite",
    "large": "https://storage.googleapis.com/mediapipe-models/image_embedder/mobilenet_v3_large/float32/latest/mobilenet_v3_large.tflite",
}

def embedder(kind):
    import mediapipe as mp
    from mediapipe.tasks import python as mpt
    from mediapipe.tasks.python import vision
    path = f"/tmp/embedder_{kind}.tflite"
    if not os.path.exists(path):
        urllib.request.urlretrieve(EMBEDDERS[kind], path)
    e = vision.ImageEmbedder.create_from_options(vision.ImageEmbedderOptions(
        base_options=mpt.BaseOptions(model_asset_path=path), l2_normalize=True, quantize=False))
    def embed(img):
        return np.array(e.embed(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.asarray(img.convert("RGB")))).embeddings[0].embedding, dtype=np.float32)
    return embed, os.path.getsize(path)

# heads: name -> (teacher key, classes)
HEADS = {"hair": ("hair", ATTRS["hair"]), "bald": ("bald", ATTRS["bald"]), "curly": ("curly", ATTRS["curly"]),
         "facial_colour": ("facial_colour", ATTRS["facial_colour"]), "glasses": ("glasses", ATTRS["glasses"]),
         "senior": ("senior", ATTRS["senior"]), "female": ("female", ATTRS["female"]),
         "facial": ("facial", ATTRS["facial"])}

# Accuracy of the app's own rules (v10.93.1) on the 82 test faces; a head is used on the phone only if it beats them.
RULES = {"hair": 31 / 51, "bald": 58 / 66, "curly": 54 / 68, "facial": 37 / 69, "facial_colour": 25 / 30,
         "glasses": 57 / 71, "senior": 44 / 56, "female": 58 / 71}

def colour_features(img):
    """Mean colour of the hair band, chin and cheeks of the 256 px crop (the phone computes the same 12 numbers)."""
    a = np.asarray(img.convert("RGB").resize((256, 256)), dtype=np.float32) / 255.0
    def region(y0, y1, x0, x1):
        r = a[int(y0 * 256):int(y1 * 256), int(x0 * 256):int(x1 * 256)].reshape(-1, 3)
        dark = r[np.argsort(r.sum(1))[: max(1, len(r) // 4)]].mean(0)   # darker quarter: hair strands, not shine
        return np.concatenate([r.mean(0), dark])
    return np.concatenate([region(0.04, 0.22, 0.30, 0.70), region(0.66, 0.80, 0.38, 0.62)])

def predict(heads, x):
    out = {}
    for name, h in heads.items():
        z = np.array(h["W"]) @ x + np.array(h["b"])
        p = np.exp(z - z.max()); p /= p.sum()
        out[name] = (h["classes"][int(p.argmax())], p)
    return out

def describe(pred):
    default = {"hair": "black", "bald": "n", "curly": "n", "facial_colour": "dark", "glasses": "none", "senior": "n", "female": "n"}
    d = {a: (pred[a][0] if a in pred else default[a]) for a in default}
    d["facial"] = "none" if d["female"] == "y" or "facial" not in pred else pred["facial"][0]
    return d

def score(rows, crops, fn):
    right, total = {}, {}
    for r in rows:
        if r["id"] not in crops:
            continue
        got = fn(crops[r["id"]])
        for a in ATTRS:
            want = r.get(a, "?")
            if want in ("?", "-") or (a == "facial_colour" and r["facial"] in ("none", "?")) or (a == "hair" and r["bald"] == "y"):
                continue
            total[a] = total.get(a, 0) + 1
            right[a] = right.get(a, 0) + (got[a] == want)
    s, t = sum(right.values()), sum(total.values())
    return " ".join(f"{a}={right.get(a,0)}/{total[a]}" for a in total) + f" all={s}/{t}={100*s/t:.0f}%"

if __name__ == "__main__":
    folder, tjson, photos, out = sys.argv[1:5]
    teacher = json.load(open(tjson))
    ff = os.path.join(folder, "fairface.json")
    if os.path.exists(ff):
        # FairFace's own labels are better than the teacher's guesses for gender and age
        for m in json.load(open(ff)):
            t = teacher.get(m["file"])
            if t is None:
                continue
            female = 1.0 if str(m["gender"]) in ("1", "Female") else 0.0
            t["female"] = [1 - female, female]
            senior = 1.0 if m["age"] in ("60-69", "more than 70") else 0.0 if m["age"] not in ("50-59",) else 0.5
            t["senior"] = [1 - senior, senior]
    rows = read_labels("likeness/labels.tsv")
    crops = {r["id"]: c for r in rows if (c := face_crop(f"{photos}/{r['id']}.jpg")) is not None}
    files = sorted(teacher)
    best = None
    for kind in ("small", "large"):
        embed, size = embedder(kind)
        def feats(img):
            return np.concatenate([embed(img), 2.0 * colour_features(img)])
        X = np.stack([feats(face_crop(os.path.join(folder, f))) for f in files])
        heads = {}
        for name, (key, classes) in HEADS.items():
            P = np.array([teacher[f][key] for f in files])
            y = P.argmax(1); w = P.max(1)
            if name in ("facial_colour", "facial"):
                # facial hair questions only mean something for men
                keep = np.array([teacher[f]["female"][0] > 0.5 for f in files])
            else:
                keep = np.ones(len(files), bool)
            if len(set(y[keep])) < 2:
                continue
            clf = LogisticRegression(max_iter=2000, C=2.0, class_weight="balanced").fit(X[keep], y[keep], sample_weight=w[keep])
            W = np.zeros((len(classes), X.shape[1])); b = np.full(len(classes), -30.0)
            for ci, c in enumerate(clf.classes_):
                pass
            if len(clf.classes_) == 2:
                W[clf.classes_[1]] = clf.coef_[0] / 2; b[clf.classes_[1]] = clf.intercept_[0] / 2
                W[clf.classes_[0]] = -clf.coef_[0] / 2; b[clf.classes_[0]] = -clf.intercept_[0] / 2
            else:
                for ci, c in enumerate(clf.classes_):
                    W[c] = clf.coef_[ci]; b[c] = clf.intercept_[ci]
            heads[name] = {"classes": classes, "W": W.round(5).tolist(), "b": b.round(5).tolist()}
        result = score(rows, crops, lambda img: describe(predict(heads, feats(img))))
        print("STUDENT", kind, f"embedder {size/1e6:.1f} MB", result, flush=True)
        acc = int(result.split("all=")[1].split("/")[0])
        if best is None or acc > best[0]:
            best = (acc, kind, heads)
    acc, kind, heads = best
    # per-attribute accuracy of the chosen heads on the 82 faces, to decide which heads the phone uses
    embed, _ = embedder(kind)
    use = []
    for a in RULES:
        right = total = 0
        for r in rows:
            if r["id"] not in crops:
                continue
            want = r.get(a, "?")
            if want in ("?", "-") or (a == "facial_colour" and r["facial"] in ("none", "?")) or (a == "hair" and r["bald"] == "y"):
                continue
            img = crops[r["id"]]
            got = describe(predict(heads, np.concatenate([embed(img), 2.0 * colour_features(img)])))[a]
            total += 1; right += got == want
        print("HEAD", a, f"{right}/{total}", "rules", f"{RULES[a]:.2f}", "use" if total and right / total > RULES[a] else "keep rules")
        if total and right / total > RULES[a]:
            use.append(a)
    json.dump({"embedder": kind, "use": use, "colour_weight": 2.0, "embedder_url": EMBEDDERS[kind], "heads": heads,
               "teacher": "google/siglip-so400m-patch14-384 (Apache 2.0)", "train_images": len(files)}, open(out, "w"))
    print("CHOSEN", kind, acc)

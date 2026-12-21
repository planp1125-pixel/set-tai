"""Shared helpers for the face-attribute model: face crops like the app's Studio crop, attribute prompts."""
import os, urllib.request
import numpy as np
from PIL import Image

UA = {"User-Agent": "LikenessTestFetcher/1.0"}
DET_URL = "https://storage.googleapis.com/mediapipe-models/face_detector/blaze_face_short_range/float16/latest/blaze_face_short_range.tflite"

ATTRS = {
    "hair": ["black", "brown", "blond", "red", "grey", "white"],
    "bald": ["n", "y"],
    "curly": ["n", "y"],
    "facial": ["none", "stubble", "moustache", "beard"],
    "facial_colour": ["dark", "grey"],
    "glasses": ["none", "glasses", "sun"],
    "senior": ["n", "y"],
    "female": ["n", "y"],
}
PROMPTS = {
    "hair": [f"a photo of a person with {c} hair" for c in ["black", "brown", "blond", "red", "grey", "white"]],
    "bald": ["a photo of a man with a full head of hair", "a photo of a bald man"],
    "curly": ["a photo of a person with straight hair", "a photo of a person with curly hair"],
    "facial": ["a photo of a clean-shaven man", "a photo of a man with stubble",
               "a photo of a man with a moustache and no beard", "a photo of a man with a beard"],
    "facial_colour": ["a photo of a man with a dark beard", "a photo of a man with a grey or white beard"],
    "glasses": ["a photo of a person without glasses", "a photo of a person wearing eyeglasses",
                "a photo of a person wearing sunglasses"],
    "senior": ["a photo of a young or middle-aged adult", "a photo of an elderly person over sixty"],
    "female": ["a photo of a man", "a photo of a woman"],
}

# Yes/no questions combined into one answer: more reliable than one four-way question for facial hair.
BINARY = {
    "beard": ["a photo of a man with a clean-shaven chin", "a photo of a man with a beard on his chin"],
    "moustache": ["a photo of a man with no moustache", "a photo of a man with a moustache"],
    "stubble": ["a photo of a man with smooth clean-shaven skin", "a photo of a man with stubble"],
    "hair_grey": ["a photo of a person with dark hair", "a photo of a person with grey or white hair"],
}

def facial_from(p_beard, p_moustache, p_stubble):
    if p_beard > 0.5:
        return "beard"
    if p_moustache > 0.5:
        return "moustache"
    if p_stubble > 0.5:
        return "stubble"
    return "none"

_detector = None

def detector():
    global _detector
    if _detector is None:
        import mediapipe as mp
        from mediapipe.tasks import python as mpt
        from mediapipe.tasks.python import vision
        path = "/tmp/blaze_face_short_range.tflite"
        if not os.path.exists(path):
            urllib.request.urlretrieve(DET_URL, path)
        _detector = vision.FaceDetector.create_from_options(vision.FaceDetectorOptions(
            base_options=mpt.BaseOptions(model_asset_path=path), min_detection_confidence=0.5))
    return _detector

def face_crop(path, size=256):
    """Largest face, square crop from the eyes (4.2 eye distances wide, centred a little below the eyes), so the
    phone (ML Kit eyes) and this script (BlazeFace eyes) cut the same region with hair and chin included."""
    import mediapipe as mp
    img = Image.open(path).convert("RGB") if isinstance(path, str) else path.convert("RGB")
    res = detector().detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.asarray(img)))
    if not res.detections:
        return None
    d = max(res.detections, key=lambda d: d.bounding_box.width * d.bounding_box.height)
    if len(d.keypoints) < 2:
        return None
    w, h = img.size
    (ax, ay), (bx, by) = [(k.x * w, k.y * h) for k in d.keypoints[:2]]
    return eye_crop(img, ax, ay, bx, by, size)

def eye_crop(img, ax, ay, bx, by, size=256):
    eye = ((ax - bx) ** 2 + (ay - by) ** 2) ** 0.5
    if eye < 12:
        return None
    cx, cy = (ax + bx) / 2, (ay + by) / 2 + 0.35 * eye
    side = 4.2 * eye
    box = (int(cx - side / 2), int(cy - side / 2), int(cx + side / 2), int(cy + side / 2))
    return img.crop(box).resize((size, size), Image.BICUBIC)

def read_labels(path):
    rows = [l.rstrip("\n").split("\t") for l in open(path)]
    head = rows[0]
    return [dict(zip(head, r)) for r in rows[1:] if r and r[0]]

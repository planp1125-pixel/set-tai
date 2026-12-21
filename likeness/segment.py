#!/usr/bin/env python3
"""Runs MediaPipe's multi-class selfie segmenter (the model the app ships) on each <id>_crop.png in a folder
and writes the category mask as raw bytes, one label per pixel, to <id>.mask. Usage: segment.py MODEL DIR"""
import glob, os, sys
import mediapipe as mp
from mediapipe.tasks import python as mp_tasks
from mediapipe.tasks.python import vision

model, folder = sys.argv[1], sys.argv[2]
options = vision.ImageSegmenterOptions(
    base_options=mp_tasks.BaseOptions(model_asset_path=model),
    running_mode=vision.RunningMode.IMAGE, output_category_mask=True, output_confidence_masks=False)
done = 0
with vision.ImageSegmenter.create_from_options(options) as segmenter:
    for path in sorted(glob.glob(os.path.join(folder, "*_crop.png"))):
        try:
            image = mp.Image.create_from_file(path)
        except Exception as e:  # a photo with no face has no crop (the file holds run-as's error text)
            print("skip", path, e)
            continue
        mask = segmenter.segment(image).category_mask.numpy_view()
        pid = os.path.basename(path)[:-len("_crop.png")]
        with open(os.path.join(folder, pid + ".mask"), "wb") as f:
            f.write(mask.astype("uint8").tobytes())
        done += 1
print("segmented", done)

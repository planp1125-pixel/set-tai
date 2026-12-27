# Look-alike Engine plan (for Codex)

Goal: from ONE photo, offline, the FIRST automatic character looks like the person (target 80/100),
stays as cute as our other characters, still blinks/talks/smiles, and can be sent to friends.

Decision rule for everything below: **trace the person's real shapes, then draw them in our cute style.**
No photo pixels are kept in the character. Only shape numbers are saved.

---

## 0. What already exists (branch feature/friend-visits, v10.61.2)

- `app/.../character/StudioFaceDetector.kt` — ML Kit face points + contours (FACE 36 pts, eyes 16 each,
  brows 5+5 each, lips, nose). `traceHair()`, `beardZones()`, `regionColour()`.
- `app/.../character/StudioSegmenter.kt` — MediaPipe multi-class selfie model → `PersonParts`
  (0 background, 1 hair, 2 body skin, 3 face skin, 4 clothes, 5 others). Model downloaded by CI into assets.
  NOTE: the model labels a BEARD as face skin. Beard = face-skin pixels clearly darker than the upper cheeks.
- `app/.../character/PhotoCompanionAnalyzer.kt` — builds `CustomCompanionSpec` from the photo.
- `shared/.../character/CustomCompanion.kt` — spec + JSON (`toJson`/`fromJson`), `HairTrace`, `HairStyle.TRACED`.
- `shared/.../rig/ChibiHumanRenderer.kt` — draws the human character (head ≈ x −26..26, top ≈ −71, chin ≈ −7,
  eye line ≈ −38, brows ≈ −47, mouth ≈ −17.5). `drawTracedHair`, `drawMouth` (REST_SMILE 0.45), beard code.

## 1. New data: `LookShapes` (shared module)

```kotlin
data class LookShapes(
    val version: Int = 1,
    val hair: List<ShapePath> = emptyList(),      // front hair mass(es)
    val hairBack: List<ShapePath> = emptyList(),  // hair behind the head (long hair)
    val beard: List<ShapePath> = emptyList(),     // moustache, goatee, beard pieces
    val faceOutline: ShapePath? = null,           // jaw + cheeks + forehead line
    val browL: ShapePath? = null, val browR: ShapePath? = null,
    val eyeL: ShapePath? = null, val eyeR: ShapePath? = null,   // eyelid outline (open eye)
    val upperLip: ShapePath? = null, val lowerLip: ShapePath? = null,
    val nose: ShapePath? = null,                  // nose tip + wings line only
    val shade: List<ShadeShape> = emptyList(),    // 1–3 soft skin-shade shapes
)
data class ShapePath(val points: List<Float>)     // x,y pairs, closed, in FACE UNITS (see §2), max 48 points
data class ShadeShape(val path: ShapePath, val level: Int) // level 1 = light shade, 2 = deeper
```
- Saved in the spec as one compact string field `lookShapes` (e.g. points rounded to 2 decimals, `;` between
  shapes). Keep total < 4 KB so it travels to friends inside the appearance recipe.
- Old characters without it keep working exactly as today.

## 2. Face units (the key to making shapes fit the rig)

Every traced point is converted from photo pixels to FACE UNITS before saving:
- origin = midpoint between the two eye centres
- 1 unit = distance between the eye centres
- rotate so the eye line is horizontal (undo head tilt)
In the renderer, face units map to rig coordinates with ONE transform:
`rigX = u * EYE_GAP`, `rigY = EYE_LINE + v * EYE_GAP` (EYE_GAP ≈ 19, EYE_LINE ≈ −38 — measure from current eye positions).
Cute adjustment is applied at draw time, not in the data (see §5), so we can tune the style without re-tracing.

## 3. Tracing pipeline (app module, new file `character/LookTracer.kt`)

Input: photo bitmap, ML Kit `Face`, `PersonParts`. Output: `LookShapes`.

1. **Masks (bitmaps of 0/1, at most 512 px wide):**
   - hair = label 1, connected to the head (flood fill from pixels just above the face contour top; drop islands).
   - face = label 3 inside/near the ML Kit FACE contour.
   - beard = face pixels below the nose with luminance < 0.72 × median upper-cheek luminance,
     OR label 1/5 inside the lower face. Close small holes (morphology close, radius ≈ 2 px).
   - shade = face pixels by luminance: level 1 < 0.86 × cheek median, level 2 < 0.74 (excluding beard, eyes, brows, lips).
2. **Clean:** remove blobs smaller than 1.5% of face area; fill holes; light blur + re-threshold to round corners.
3. **Outline:** marching squares → closed contour per blob (keep the biggest 1–3 per mask).
4. **Simplify:** Douglas–Peucker (tolerance ≈ 1.2% of face width) → then resample to ≤ 48 points.
5. **Smooth:** Chaikin 2 iterations (rounded, cartoon-like curves).
6. **Features from ML Kit contours directly (no masks):** eyes (16 pts each), brows (top+bottom → closed shape),
   upper/lower lip, nose bottom. Smooth with Catmull-Rom.
7. **Convert all to face units (§2).**
8. **Fallbacks:** if MediaPipe is missing → hair/beard from today's `HairTrace`/`beardZones`; if ML Kit finds no face →
   manual path (§7).

## 4. Drawing (shared, `ChibiHumanRenderer`)

New method `drawLookShapes(...)` used when `spec.lookShapes` is present:
- Order: hairBack → head skin (faceOutline filled) → shade shapes → ears → nose → beard → mouth (lips) →
  eyes → brows → front hair.
- Fill colours from the spec (skin, hair). Shade = skin darkened 10% (level 1) / 20% (level 2), alpha soft.
- Outline: 1.6–2.0 px dark warm brown, round joins. Beard edges slightly feathered (2 px soft stroke).

## 5. Cute style rules (applied at draw time, tunable constants in one object `LookStyle`)

- Head: keep traced face outline but widen cheeks 6%, shorten chin 8% (chibi proportion), scale head to rig size.
- Eyes: traced eyelid shape scaled ×1.3 around each eye centre; iris = dark brown circle 70% of eye height;
  2 white shine dots. Keep the real lid shape (heavy lids stay heavy).
- Brows: traced shape, thickness ×1.15, ends rounded.
- Mouth: traced lip shapes, plus REST_SMILE (corners up). Talking/expressions move the lower lip & corners (§6).
- Nose: only the tip+wings line, 85% size.
- Hair/beard: traced shapes, edges smoothed more (Chaikin 3), small inner shine arcs on hair.
- Exaggeration: the 3 features most different from an average face (by the measured ratios) get +15%.

## 6. Animation (must keep working)

- Blink: squash each eye shape vertically to 8% around its centre line (same as today's blink timing).
- Talk: lower lip + chin beard move down by `mouthOpen * 3.5 units`; draw a dark mouth inside.
- Smile/sad/angry: move lip corners ±; brows rotate ±8° for angry/sad.
- Head tilt / look direction: shift features by `lookX` like today.
- GoldenTraceTest must still pass: do NOT add Random calls to the frame loop.

## 7. Manual fallback (no model / no face found)

- Screen: the photo with a crop circle; user taps LEFT EYE, RIGHT EYE, MOUTH (3 taps).
- From the taps build face units (§2) and run the same tracer with colour-only masks (today's colour method).
- Same preview + save flow.

## 8. Studio screen changes

- After the photo: side-by-side preview at the same scale (photo | character), both upright and aligned on the eyes.
- Buttons: "Looks good" (save) · "Adjust" (Looks picker: hair/beard/eyes/brows variants of the traced shapes:
  thinner/thicker, shorter/longer) · "Use a different photo".
- The 68-point editor moves under "Advanced".

## 9. Optional "Photo-toon" mode (LATER, only if we decide yes)

- A filtered version of the real photo (flat colours + outlines), shown ONLY on the owner's own phone.
- Never sent to friends (friends get the traced character). Off by default.

## 10. Tests

Unit (Robolectric / JVM):
- marching squares on a synthetic circle mask → ~circle; Douglas–Peucker keeps corners; Chaikin keeps closed shape.
- face-unit conversion: a rotated synthetic face comes out level.
- `LookShapes` encode/decode round trip; size < 4 KB for a busy face.
- renderer draws with and without lookShapes (pixel test: hair pixels present above the head; beard pixels present).
- GoldenTraceTest unchanged.
Device (manual, airplane mode, fresh install): create from photo → blink, talk, smile, save, reopen, send to friend.

## 11. Acceptance (definition of done)

- The owner's two test photos (serious + smiling): first automatic result scored ≥ 80/100 by the owner.
- Friend test: 5 friends see 5 characters, 4 of 5 pick the right person.
- Works fully offline. Old characters unchanged. versionCode up each build. One build at a time.

## 12. Build order (one build each)

1. `LookShapes` data + face units + tracer for hair/beard/face outline + drawing (§1–4). Tests.
2. Eyes, brows, lips, nose from ML Kit contours + cute rules + animation (§5–6). Tests.
3. Shade shapes + style tuning with the owner's screenshots.
4. Studio preview flow + Looks adjust + manual fallback (§7–8). Airplane-mode test.
5. (Optional) Photo-toon, only if the owner says yes.

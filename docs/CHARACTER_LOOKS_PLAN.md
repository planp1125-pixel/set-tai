# Character Looks plan (photo → cute look-alike)

Goal: the first automatic result looks about 70–80% like you, stays as cute as our other characters,
and anything off is fixed with 1–2 taps. Normal users never move mesh points.

## Method (same idea as Bitmoji selfie mode)
1. Detect: phone face scanner finds face points and colours (already works well).
2. Measure, then sort each feature into a group (e.g. jaw wide vs narrow). Do not stretch drawings to points.
3. Pick the closest hand-designed part for each feature.
4. Draw only designed parts (procedural code, our cute style).
5. You can change any part in the Looks picker; each option is previewed on your own character.

## Rows and parts
| Row | Options | How the photo picks it |
|---|---|---|
| Face shape | round, oval, square, long, heart | jaw width, cheek width, face length, chin shape |
| Skin tone | 12 swatches, light → deep | median cheek/forehead colour, shine and shadow removed |
| Hair (men) | buzz, short crop, short sides + swept top, quiff, spiky, short curly, medium wavy, slick back, middle part, receding, bald, long tied | top volume, fringe, side length, curl texture, parting side |
| Hair (women) | long straight, long wavy, bob, pixie, side fringe, ponytail, bun, braids, pigtails, curly puff | same |
| Hair colour | 8 swatches | darker half of hair pixels |
| Eyebrows | thin, medium, thick straight, thick arched, bushy, soft | brow thickness and angle |
| Eyes | almond, round, soft heavy-lid, narrow, big cute, sleepy | eye height/width, tilt |
| Nose | small, button, medium, wide, long | nose width and length |
| Mouth | thin, medium, full, wide, small | lip height and width |
| Beard | none, stubble, moustache, moustache + light goatee, goatee + stubble, short boxed, full, handlebar, chin strap | darkness in 5 zones: upper lip, chin, jaw sides, cheeks, neck |
| Glasses | none, round, square, thin metal, sunglasses | frame edges around the eyes (auto later) |

## Screen
- Studio gets a "Looks" tab: big character on top, row tabs below, a grid of small previews of your head.
- The photo's choice in each row is marked "✨ From your photo". Undo stays.
- The 68-point editor moves under "Advanced".

## Rules
- Procedural drawing only. No photo pixels in the character.
- Old characters still load. New choices are small ids, so they travel to friends.
- GoldenTraceTest unchanged. versionCode up every build. One build at a time.

## Builds
- A: Looks picker + auto choice for the parts we already have + 12 skin swatches + face shape + 5-zone beard check. Point editor under Advanced.
- B1: hair library (12 men + 10 women).
- B2: brows, eyes, nose, mouth, beards, glasses.
- C: tune auto choices with 5–10 test photos (different hair, skin, beard; shared with permission).

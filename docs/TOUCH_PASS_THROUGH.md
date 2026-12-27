# How Set-Tai shares the screen with other apps

![How Set-Tai shares the screen](images/touch-pass-through.png)

Set-Tai's character floats over other apps, but it is built not to get in the way of normal phone use.

1. **Standing still (most of the time).** Only the character's body takes touches (green strips, up to 8, shaped
   like the body). Taps anywhere else, even right beside its head or between its legs, go to the app underneath.
   The character is drawn at 80% opacity in this mode; that is Android's own rule for letting touches pass
   through an overlay (Android 12+).
2. **After a tap.** The chat, mic and friends buttons sit beside the legs, each with its own small touch spot.
   Everything else still goes to the app underneath.
3. **Walking, flying, powers.** While it moves, the touch area is Android's rectangular window around it
   (red), for a moment only. About 0.6 s after it stops, it is back to body-only touch.

Why not body-shaped all the time: Android windows are rectangles, and a Play Store app can only let touches
pass through a window that is untouchable and at most 80% solid. Set-Tai therefore uses small invisible
touch windows on the body. Moving those windows many times a second during fast motion would cost battery
and smoothness, so fast motion uses the rectangle briefly. (Possible later step: move the body spots during
slow walking too.)

Picture source: `images/touch_diagram.py` draws `images/touch-pass-through.svg`
(render: `rsvg-convert -w 2580 touch-pass-through.svg -o touch-pass-through.png`).

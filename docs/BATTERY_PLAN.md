# Battery plan (future work, to discuss)

Status: plan only. Nothing here is built yet. Written 18 Dec 2026 from Codex's review and Claude's notes.
Battery drain has not been measured on a phone yet; measure first (step 0) before quoting numbers.

## Where the battery goes today

| When | What uses battery |
|---|---|
| Character on screen | Drawing the character. Calm idle already drops to ~15 fps and resting behind the edge stops drawing. Walking, dancing and powers use more frames. |
| Screen off, companion service running | Drawing stops, but friend visits are checked about every 5 seconds, and each check downloads the full home + chat data even when nothing is new. **Biggest waste.** |
| Companion off, app closed | A background job checks every ~15 minutes (Android may run it later). Fine. |

## Plan, in order

### 0. Measure first
- Use Android battery stats (`adb shell dumpsys batterystats`, or Settings > Battery usage) for three cases:
  companion on (screen on), companion on (screen locked 1 hour), companion off.
- Compare with the in-app Energy readout (Touch, motion & battery), which only estimates CPU.

### 1. Quick win (about 1 hour)
- Screen off: check for visits every 1–2 minutes instead of every 5 seconds. Screen on: keep it fast.
- Server answers "nothing new" with a tiny reply (a "since" cursor / ETag), instead of the full home + chat data.
- Expected: removes most of the background drain. Notifications while locked arrive up to ~1–2 minutes later.

### 2. Real fix: push (medium job)
- Firebase Cloud Messaging: the Cloudflare Worker sends a push when a visit arrives; the phone fetches only then.
- Needs: a Firebase project, the Firebase library in the app, the Worker signing FCM requests (service account secret
  stored as a Worker secret, never in the repo).
- Keep a slow fallback check (e.g. every 15 minutes) for phones without Google Play services.
- Play Data safety: declare the push token (normal for chat apps).
- No database move needed.

### 2b. Visit-only overlay (do together with step 2)
- Today the friend-visit overlay lives inside the companion service, so a friend's character only pops up as an
  overlay when your own companion is running. With the companion off you only get a normal notification (~15 min).
- Decision (18 Dec 2026): floating visits must depend only on the **overlay permission** + the **"Floating visits"**
  setting, not on your own character being on screen.
- How: when a visit arrives (push from step 2) and the companion is off, the app opens just the friend's overlay
  for that visit (same animation and delivery rules: lock screen waits for unlock, ask-first gifts, quiet hours),
  then closes it. No own character is shown. While a video or game is full screen the visitor always waits.
- Android 12+ limits background starts; a high-priority push lets the app start it at once. Without push, the
  slow fallback check shows the visit late or as a notification only.
- No overlay permission: notification only, as today.

### 3. Animation (already good, small extras)
- Keep adaptive frame rate. Optionally: lower fps while the resting touch-through mode is on, and pause drawing
  fully during long rests (> 2 minutes without interaction) until touched or an event happens.

## Open questions for the discussion
- Is a 1–2 minute delay for visits while the phone is locked acceptable for step 1?
- Firebase now, or after the Play Store testing round?
- ~~Visit-only overlay during full screen?~~ Decided 18 Dec 2026: the visitor **always waits** while a video or
  game is full screen (same as today), then plays when the full-screen app closes.

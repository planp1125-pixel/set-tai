# Set-Tai: handover notes (for the next developer / AI)

Updated for **v10.55 (versionCode 143)**, 26 Nov 2026. Owner: Manikandan Gopalakrishnan (COMBO MEALS). He tests on a Motorola Edge 70 Fusion.


## v10.114 Zoe, the spray-paint artist

- `character/Zoe.kt` (id `zoe`, aliases spray girl / spray artist / graffiti girl / street artist / painter), `rig/ZoeRenderer.kt` (+ `ZoePeek`), `brain/ZoePowers.kt`, `rig/ZoeFx.kt`. Look: backwards teal cap, dark bob with a pink streak, purple dotted bandana (pulled up as a mask while she sprays), yellow striped tee, paint-splashed denim dungaree shorts, hip pouch with two cans, striped socks, red high-tops. Wardrobe cap / bandana / pouch. `SPRAY_DRAW_SCALE` 0.8.
- Pose slots `sp*` (spCan, spHue, spShake, spSpray, spMask, spFace, spPeek, spKneel, spShades, spJet); Pose MAX 192 -> 224 (193 slots were in use after v10.113).
- Powers (CHARGE): `sprayheart` signature (10 s: shake, a heart with a name, thumbs up, the can sputters, she peeks into the nozzle, PSSHT pink face, wipe, giggle), `propose` (13 s: red heart, "Will you / be mine?", two boxes both YES, she kneels and blushes), `spraytag` (8 s, words in bubble letters with a crown), `spraymeme` (9 s, smiley in shades + caption, her shades on).
- `ZoeFx.wall` paints a painting as spray strokes (halo, core, speckles, drips; text swept on with outline + gradient), `ZoeFx.beam` = mist from her hand to the paint point, `ZoeFx.power` is what ScreenFx calls in CHARGE (`ScreenFx.paintText` = the name / words / caption; "" = YOU / HELLO! / U ROCK!). The paintings are drawn behind the visitor in VisitPowerShow. Particles skip them.
- Proposal `VisitKind.PROPOSE_SPRAY_HEART` (wire `propose_spray_heart`, any character): VisitGiftEffects draws the proposal painting. worker.mjs has its label (shows after a deploy; the worker accepts unknown kinds by pattern).
- Signatures: intro = a door sprays itself on the wall and opens, she steps out, it closes and fades (SigFx DOOR_IN / DOOR_SHUT); exit = she sprays a door round herself, steps in, it closes and fades (DOOR_PAINT / DOOR_LEAVE). Swipe = `SwipeTravel.Style.SPRAY_JET` (her can sprays backwards and slides her along).
- Not yet: a text box so the sender can type the name / words (a Superpower visit only carries the power id; needs a payload field and a worker change).
- Desktop `d5/ZoePreviewTest` (registration, pink face, paintings draw, window fit).

## v10.113 Minmini's night-light heart

- `rig/FireflyFx.nightHeart()` (shared): deep night-light dim, 96 red fireflies swarm, then gather into a big heart that beats, then scatter. `heart()` (the green-gold firefly proposal) now calls the same `heartOf()` with its old values.
- Proposal `VisitKind.PROPOSE_NIGHT_HEART` (wire `propose_night_heart`, any character): `VisitGiftEffects.drawProposal` draws `nightHeart` (no petals). worker.mjs has its label (the worker already accepts unknown kinds by pattern; the label shows after a deploy).
- Minmini power `NightHeartPower` "nightheart" (CHARGE 6.5 s): ScreenFx draws `nightHeart`; sendable as a Superpower visit (drawn behind the visitor).
- Desktop `d5/NightHeartPreviewTest` writes `power-nightheart-preview.png`.

## v10.51 Human pace

- `shared/.../speech/SpeechPacer.kt`: `SpeechPacer` (feed / step(dt) / mouth() / gate / skip; pure, no Random), `Spoken.gesture()` / `Spoken.body()` / `Spoken.plain()`, `TalkGesture`.
- MonkeyView: `onReply(partial)` with `AppSettings.humanPace` (default on) feeds the pacer; `stepPacer()` (frame loop, after `stepBeats`) shows words and, when finished, runs the normal done path (`paceJustEnded` stops a second mouth flap). `applyTalkingBody()` after blinking: mouth, gesture, side step (`drawPose.bodyX`, the box never moves), nod. Bubble tap while pacing = `pacer.skip()`.
- ChatHub: `Persona.systemPrompt(spoken = humanPace)`; streamed text through `Spoken.plain`; `voicePaced` + `speakSentences()` → `Voice.speakPart()` (QUEUE_ADD per sentence, `heardTo` from `onRangeStart`); MonkeyView gates the pacer on `heardTo`, gives up after 5 s idle.
- v10.51.1: `Friendship.describe(xp)` → its own line in ChatHub `bondNote()` (level, heart %, next unlocks).
- v10.51.2: `ChatVoiceCard` (section "chat") holds the chat & voice switches; the Settings tab lists "Chat & Voice" and "Buddy & Moments".
- Tests that check the whole reply at once set `ChatHub.settings.humanPace = false` in `view()`.

## v10.105 New character: Natya the classical dancer girl

- `character/Natya.kt` (id `natya`: "dancer" was already Echo's alias, so it is NOT her id; aliases natya / dancer girl / bharatanatyam / nartaki), `rig/NatyaRenderer.kt` (+ `NatyaPeek`), `brain/NatyaPowers.kt`: `NatyaShowPower` "natyashow" signature (CHARGE: spotlight on, palms together; POSE: the routine at 1.2x, then the bow), `GhungrooStompPower` "ghungroo" (stamps two a second, bells jingle, Tha Ka Dhi Mi pop up), `NatyaTwirlPower` "natyatwirl".
- Look: chibi (headScale 1.2), centre parting, flower bun (wardrobe `bun`), forehead jewel + sun/moon discs (`chutti`), kajal wing, bindi, peacock-teal silk with a coral drape, gold belt, coral pleated fan between the knees, red alta, ghungroo bells (`ghungroo`). `DANCER_DRAW_SCALE` 0.84 (fit checked in `d5/NatyaPreviewTest.sheFitsTheWindow`).
- Legs: two-bone IK in hips space (`solveLegs`): ankles planted at `ANKLE_Y - bodyY`, knees open outward, so the half-sitting stance (aramandi) is just bodyY > 0. legSwing = foot out to the side, legLift = lift. Hands are drawn upright in hips space as mudras.
- Slots: dvClone / dvPortal = left / right mudra (0 relaxed, 1 pataka, 2 alapadma, 3 anjali), dvSmoke = ghungroo jingle, surfSpray = syllable, dvSpell = spotlight + notes, dvAura = twirl sparkles. Natya.adapt sets them all every frame.
- Dance: `Natya.ROUTINE` = eight keys (wrist targets solved with arm IK, mudras, stance depth, head, eyes), 1.05 s each with a 0.36 s smooth blend; DANCE replaces the shared dance's hops (bodyY is set, not added). WAVE = the namaskaram bow (`Natya.bow`). Idle: hands softly together, a tiny practice bow every 12 s.
- MonkeyView: `musicTick()` (every 2.5 s from the frame loop: `AudioManager.isMusicActive` and idle/walking, not while she talks) plays DANCE for one loop; `helloBow()` (service `ACTION_HELLO`, sent by `SettaiDesignActivity.onResume`) and the end of an entrance play the bow. Nobody else reacts.
- Registered in CharacterRegistry, CharacterNames, PairProtocol, Population, TouchFeel, CharacterProfiles, CharacterHumor, ThinkingWords, Personality, Landings, SwipeTravel (RUN), sling game; Rust `lines/natya.tsv`.
- v10.105.1 signature power `FilmiStarPower` "filmistar": CHARGE 6.4 s = `Natya.starSwitch` (spin + flash, costume flips to the western party outfit at `SWAP_IN` 0.085, nine-move `WESTERN` routine at 0.52 s a key with hip sway and bounce, spin + flash back at `SWAP_OUT` 0.915), then a POSE bow. Slots: dvFire = outfit (>= 0.5 western: hot pink sequin dress, flared ruffle skirt, white boots, high ponytail, silver hoops), hmHatTip = flash burst. Full screen `rig/NatyaFx.stage` (stage beams from the top edge, star confetti, white flash at both swaps) via ScreenFx CHARGE; Particles skip it.
- v10.105.2: the star switch is 10 s (`STAR_SECS`): western party moves, then shades on at `SHADES_ON` (dvFire = 2 draws pink cat-eye sunglasses) and the `POP` routine (side glides with toe steps, a toe stand, snap robot pops via `Key.snap`, a double spin; boots point down when the feet are off the floor). New powers: `MirrorClonesPower` "mirrorclones" (PowerPhase.CLONES: MonkeyView.drawClones draws two copies + a small one, all in sync; snap flashes) and `RainDancePower` "raindance" (CHARGE: `NatyaFx.rain` cloud, rain, splashes, rainbow; flowers on the floor from Pose.surfSpray = 2 + count). Beat matching: `overlay/MusicBeat` (Visualizer on session 0, waveform loudness peaks -> tempo; RECORD_AUDIO + MODIFY_AUDIO_SETTINGS) writes `Natya.Beat`; `Natya.musicDance` picks the wild moves at one per beat for >= 118 bpm, else the classical routine at the song's pace.
- v10.105.3: `SilkPopPower` "silkpop" (POSE 6.2 s, `Natya.silkPop`): in her classical silk, shades on (Pose.dvFire = -1 draws the shades without the western outfit), then `SILK_POP` (glides, toe stand, leans, robot pops, double spin, freeze held), spotlight and notes. Classical feet point down too when off the floor.
- v10.105.4: her hello is the guru vanakkam (`Natya.vanakkam`, `VANAKKAM_SECS` 5.4): anjali at the chest, arms open in aramandi with two stamps, Bhumi pranam (hands to the floor, arms stretched via Pose.armStretch), fingertips to the eyes (NatyaRenderer.handsOverFace redraws forearms/hands over the face), anjali to the guru with a head bow, two stamps, rest. Plays when WAVE is asked for `VANAKKAM_SECS` (new `AnimContext.stateSecs`, set by MoodController.enter); shorter waves keep the quick bow. `MonkeyView.helloBowNow` (app open / entrance) asks for the full length. Also `VisitPowerShow` now draws Pose.clones (mirror clones and dodge trails) in visits and their Replay.

## v10.106 Signature intros and exits (every character)
- `brain/Signatures.kt`: `SignatureShow` (a Superpower, ids `sig_in_<char>` / `sig_out_<char>`, never in a menu or random) built from `SigStep` legs. A leg borrows another power's pose + screen effect (`source`, progress `k0..k1`) or draws a new move (`SigPose`, `rig/SignaturePoses.kt`) with an optional effect (`SigFx`, `rig/SignatureFx.kt`, hooked first in ScreenFx.draw for `sig_` ids via `ScreenFx.sigFx`). `SigFade` fades the body in/out (AnimContext.sigFade, applied in Character.fill; own moves start from the body's IDLE look).
- MonkeyView: `curPower` (the leg's source) feeds emitter, Skye's sky show and ScreenFx; stepPower sets AnimContext.sig/sigK/sigFade and power/powerK per leg. Intro on start-up (heroEntrance tries `signatureIntro()` first) and after a character switch (`sigPending`, played within 60 s once visible). Exit on Quit (beginExit) and on notification Stop (`stopWithExit`, service ACTION_STOP). In a call: closes straight away. Powers Off / battery saver / full-screen: old hero drop + wave, and a wave-and-puff exit. Custom companions keep the old behaviour.
- Tests: desktop SignatureShowTest. Preview GIFs: /mnt/project-files/new-characters/signatures/.
- v10.106.1: EdgePeek `peekSize` scales the edge-hidden head to the standard size (Puff 0.6, Gajju 0.5, Skye 1.3; others 1). The start-up drop (fallback when the signature intro can't play) now ends in Natya's guru vanakkam (finishArc -> helloBowNow); in 10.105.4 start-up never called it, so she arrived with the plain drop.
- v10.106.2: GajjuRenderer.drawTail now concats rig.hips (the tail was drawn in raw canvas space, a stray curve at the top-left of his window / the Characters card).

## v10.108.0 Friend rituals: streak reminders + good-morning visit
- The server already counts streaks (pair_days: both send a TEXT message the same UTC day; streak_ends_at while today isn't done). No server change.
- `visits/FriendRitualRules.kt` (pure, tested in FriendRitualRulesTest): StreakRules (evening reminder once per ending, 2+ day streaks, 9 AM-11 PM, 6 PM on unless < 4 h left; milestones 7/30/100/365) and GoodMorningRules (6:00-8:00 AM choices, once a day, skipped if > 3 h late, stable text + UUID nonce per day).
- `visits/FriendRituals.kt`: onHome() after every VisitClient.syncChats (notifications, channel "Friend streaks"); good-morning plans in prefs "friend_rituals", sent by `GoodMorningJob` (JobScheduler 41905, persisted, network). Forgotten on unfriend / block.
- UI: chat screen 🌅 button next to 🎁 Surprises opens GoodMorningDialog (`visits/GoodMorningSetup.kt`).

## v10.100 New characters: Pei Kutti the friendly ghost and Minmini the firefly

- `character/PeiKutti.kt` (id `ghost`, aliases pei kutti / little ghost / boo), `rig/PeiKuttiRenderer.kt` (+ `PeiKuttiPeek`), `brain/PeiKuttiPowers.kt`: `GhostBooPower` "peiboo" signature (CHARGE: the screen's lights flicker and go dark, then POSE: BOO! + giggle), `EdgeDriftPower` "edgedrift" (FLY to one edge fading, TELEPORT to the other, FLY back in; the leg is told apart by state time), `SeeThroughPower`. Big round head (outline open at the neck), narrow neck, sheet torso flaring to a five-scallop wavy hem (no legs), flap arms drawn behind the sheet, blush, pink bow (wardrobe `bow`). Idle: goes see-through on her own now and then (`PeiKutti.seeThrough(t)`). Slots: dvSpell = BOO pop, dvAura = shimmer.
- `character/Minmini.kt` (id `firefly`, aliases minmini / firefly / glow bug), `rig/MinminiRenderer.kt` (+ `MinminiPeek`), `brain/MinminiPowers.kt`: `NightSwarmPower` "nightswarm" signature (CHARGE: night-light dim + firefly swarm all over the screen, deeper/bigger in dark mode), `GlowHeartPower` "glowheart" (lights gather into a heart that floats away; a friend sees it via the Superpower visit), `LampFlashPower`. `p.size *= 0.84` (tiny). `MinminiRenderer.night` = dark mode, set by MonkeyView and VisitPowerShow: brighter lamp + 3 firefly friends (wardrobe `friends`). Her lamp and glow are red. Slots: dvAura = lamp, dvFire = wing speed, dvSpell = heart, dvClone = flash.
- `ScreenFx.draw(..., powerId, dark)`: CHARGE with "peiboo" = `flicker()`, with "nightswarm" = `swarm()`. MonkeyView passes `flight.power?.id` + `darkMode()`; VisitPowerShow draws these two behind the body. Particles skips CHARGE sparks / TELEPORT smoke for them.
- Registered in CharacterRegistry, CharacterNames, PairProtocol, Population, TouchFeel, CharacterProfiles, CharacterHumor, ThinkingWords, Personality, Landings, sling game; Rust `lines/ghost.tsv`, `lines/firefly.tsv`.
- Desktop `d5/GhostFireflyPreviewTest` writes `power-ghost-preview.png` and `power-firefly-preview.png`.

## v10.55 New character: Meenu the mermaid

- `character/Mermaid.kt` (id `mermaid`, aliases meenu / kadal kanni / jalpari), `rig/MermaidRenderer.kt` (+ `MermaidPeek`), `brain/MermaidPowers.kt` (`BubbleShowPower` signature, `TailSplashPower`, `PearlGlowPower`; POSE plans, no cooldowns).
- The tail is drawn on the rig legs: average `legL/RSwing` = bend, `legL/RLift` = curl. Pose slots: `dvSpell` = bubble-show progress, `surfSpray` = splash, `dvAura` = pearl glow.
- Swimming is visual only, in the renderer: it reads `anim.velocityX/Y`, leans the whole body into the swim (canvas save in `drawBehind`, restore in `drawFront`), beats the tail harder, streams the hair, and draws rising bubbles in screen space (trail when fast). No frame-loop Random.
- Registered in every per-id list: CharacterRegistry, PairProtocol, Population, TouchFeel, CharacterProfiles.MERMAID, CharacterHumor, ThinkingWords, Personality, Landings, sling game; Rust `lines/mermaid.tsv`.
- Desktop `d5/MermaidPreviewTest` writes `power-mermaid-preview.png` (attached to the test build).

## v10.54.2

- `ModelStore.CATALOG`: Gemma 3 1B = `gemma3-1b-it-int4.litertlm`, new Gemma 3 270M = `gemma3-270m-it-q8.litertlm` (both gated). `PromptBudget.KNOWN_CTX` gives their context sizes.
- `ChatHub.send()`: no Rust replies; `instant` reaction when any brain is on.

## v10.54.1 Pairing discovery

- `PairHub`: UDP 47821 ("SETTAI1 WHO" / "SETTAI1 HERE <name> <port>") beside NSD (`startBeacon`, `startUdpSearch`, `udpFound`), TCP 47822 for the inviter (falls back to any port), `joinAddress()`, `myAddresses()`, multicast lock while active.

## v10.54 Trained offline brain + bubble replies

- `mind/settai-train` (generator `gen.rs`, seeds `mind/data/seed_*.tsv`, model `mind/settai-mind/model/intent.bin`), per-character `lines/<id>.tsv` in `reply.rs` `CHARACTER_LINES`. Model below 0.45 confidence → rules.
- `ChatHub.send()`: Give Brain off → `rustReply()` (after LocalChat), act via `reactFromRust()`; ChatGPT on → instant act while loading. `ChatHub.debugRust` stands in for the library in tests.
- `RustMind` refuses to load inside a Robolectric sandbox unless `-Dsettai.mind.robolectric=true`.
- `ChatHub.chatGptOffered()` / `CHATGPT_APPROVED` / `AppSettings.devChatGpt` (About › version × 7) gate the ChatGPT option in `BrainActivity` for the Play build.

## v10.53 Offline Rust brain (Plan A R1)

- `mind/` Cargo workspace, crate `settai-mind` (cdylib + rlib): `understand.rs` (rules → Intent/Mood/act/gesture), `reply.rs` (lines from `lines/general.tsv`, per-character files via `CHARACTER_LINES`), `jni_api.rs` (JNI for `com.combo.monkeycompanion.mind.RustMind`). `cargo test` covers languages, every intent has lines, no repeats, speed.
- Kotlin `app/.../mind/RustMind.kt`: loads `settai_mind` (or `-Dsettai.mind.lib=<path>` in tests), `understand()`, `respond()`, `benchMicros()`; returns null when the library is missing.
- CI builds the .so (not committed; `app/src/main/jniLibs/` is git-ignored). Settings › Chat & Voice has a tester.
- R2: trained intent model (hashed char 1-4 grams + words, logistic regression, int8, `settai-mind/model/intent.bin`, 0.34 MB, held-out 98%); rules decide when the model is below 45% sure or the file is missing. Per-character lines in `settai-mind/lines/<id>.tsv` for all 13 characters. Retrain: `cd mind && cargo run --release -p settai-train && cargo test --release` (data: `mind/data/`, generator: `settai-train/src/gen.rs`).
- R1b wired into `ChatHub`: when Give Brain is off, regular local chat uses the Rust reply (after existing phone/local handlers); ChatGPT chat uses the Rust reading to trigger a quick body action while its answer loads. The Settings tester note now describes this behavior.

## v10.52 Tilt, Play-safe

- `MonkeyView.tiltTick()`: smoothed gravity `tgx/tgy`, ownership lasts until upright + on the floor, `bounce()` per wall (`tiltWall/tiltWallN`, rest 0.45 → 0.18 → 0), buzz per `AppSettings.tiltBuzz` (0/1/2). `MotionSensor` registers without batching.
- `Distribution.screenCapture` (false in Play, set in `ChatHub.init`) + `CAPTURE_ITEMS` hide Smash / selfie snap; `app/src/play/AndroidManifest.xml` removes SmashActivity, SmashCaptureService, SelfieShotActivity and FOREGROUND_SERVICE_MEDIA_PROJECTION.
- `ChatHub.spoke()` no longer requires the VOICE group.
- v10.52.1 pairing: `PairProtocol.knownCharacter()` uses `CharacterRegistry.byId` (was 4 ids); `PairHub.myService` filters self from NSD results; `PairActivity.myName` = model + persisted `pair_tag`.
- Settings tab: "Personality & Memory" → section `personality`, "Habits & Extras" → `habits`.

## Desktop (D1, v10.50.3)

- `desktop/` (Swing/Java2D, `android.*` shims) reuses `shared/`. CI jobs `desktop-linux` (runs `:desktop:test`, then `packaging/build-deb.sh`) and `desktop-windows` (cross-built on Linux: mingw launcher + jlink'd Windows Temurin + NSIS) now run on main after `android` and upload to `ci-<run>`.
- D2 (v10.50.4): Stage has `character` (cfg key `character`, default devil), `setCharacter()`, `character.fill(..., wear)`, `character.peek` on the tab; climbing gated to the monkey (`climbs`). Bubble: `showBubble(quote=, history=)`, `pastChats()`, `onWheel()`, drag-to-scroll. Menus: Character submenu (popup + tray). Test `desktop/src/test/kotlin/d2/AllCharactersTest`.
- D3 (v10.50.5): Compose Multiplatform 1.12.2 (`org.jetbrains.compose`, linux_x64 in the fat jar, windows_x64 in `windowsLibs`). `ui/HomeWindow` (ComposeWindow opened from Swing), `ChatGptLogin` (desktop port of ChatGptAuth; tokens in `<config>/chatgpt.json`, 0600), `cfg.brain = "chatgpt"` in DesktopChat.
- D4 (v10.50.7): Stage `usePower()` / `beginPower` / `stepPower` / `endPower` mirror MonkeyView (PowerFlight, Particles, PowerEmitter, ScreenFx); full-screen window while `powerOn || particles.active`; double-click = power, click shows 💬; DesktopChat `act()` FLY rule + `toolFly` like ChatHub.
- v10.50.10: desktop faint 💬 (`fabOn()` / `drawFab` / `fabHit`, cfg `chat.button`), added to `hitRegions()`.
- Version = app `versionName` (gradle reads `app/build.gradle.kts`; scripts grep it). Visible name Set-Tai; internal ids/paths still `settai` / `Settai` so upgrades replace in place.

## v10.50 Live listening

- v10.50.2: `AppSettings.voicePopup` (default off) → MonkeyView `listenWithPopup()` opens `GoogleVoiceActivity` (result via `GoogleVoiceActivity.onResult`), voice chat continues with the popup. `<queries>` has RECOGNIZE_SPEECH.

- v10.50.1: `MonkeyView.PAST_MAX` = 100 faded messages; CloudBubble caches the past layouts (`pastKey`) and draws only visible ones. `showListening()` updates the bubble in place (`listenShown`). `Voice.peak` / `lastError` / `missDetail()` / `quietHint()`; `ui/GoogleVoiceActivity` (RecognizerIntent popup) behind the `voice_google` chip.

- `Voice.googleService()` (RecognitionService query, needs the existing `<queries>` entry) preferred online, `startDefault` fallback; `Voice.phase` ("ready"/"hearing") and `engineName`. Language switch extras only for on-device.
- MonkeyView `showListening()` refreshed every 0.15 s while listening (words + meter + phase); `LISTEN_PROMPT`. The thinking bubble carries the user's message as its quote.

## v10.49 Bubble memory, voice chat, fly always

- `CloudBubble.setText(history=, maxViewH=)`: faded past chats + a clipped, scrollable text window (`scrollBy`, `scrollable`, `inText`). Without history it behaves exactly as before.
- MonkeyView `pastChats()`, `showBubble(history=)`; chat replies are one bubble (no `pages`); drag on the bubble text scrolls (`bubbleScroll*`).
- Voice chat: `voiceChat` / `listenAgainLater()` (Voice.`whenQuiet` waits for TTS), `Voice.AUTO_SEND_MS` auto-stop after a pause, regular recogniser when online.
- ChatHub `act()`: a user FLY request (incl. bare "power", `ActionParser.requestedByUser`) replaces the AI's move; the do_action FLY tool call is deferred (`toolFly`) so `plainFly` is known.

## v10.48 Websites and 📎

- `powers/WebLinks` (normalize/known/host) + capability `open_website` (COMMS) + `PhoneCommands.website()` (runs before the 140-char cut). `open_app` falls back to `WebLinks.known` when no app is installed.
- `ai/Attachment` (IMAGE / PDF / TEXT) and `Brain.chat(..., attachments, onText)` + `supportsAttachments` (only ChatGptBrain: input_image / input_file / text appended). `ChatHub.attach()` / `attachment` / `canAttach()` / `Listener.onAttachment`; a message with an attachment skips phone commands and canned replies.
- `ui/AttachActivity`: invisible; PickVisualMedia (photo) or OpenDocument (doc), reads the one file right away, then reopens the floating chat (`EXTRA_REOPEN`). The floating chat closes while the picker is open (it sits above every app).

## v10.47 Chat feel

- v10.47.1: `ChatHub.testBrain` (tests only) replaces the real brain. `pasteClip()` in MonkeyOverlayService backs long-press paste. ChatPanelView `fitAboveKeyboard` caps the floating panel height.

- `MonkeyView.chatting()` (chat open, thinking, ChatHub.busy, or within `CHAT_QUIET_MS` = 2 min of the last chat message) blocks every non-INFO `speak`.
- Reply bubbles carry the user's last message as a quote (`CloudBubble.setText(quote=)`); tapping a quoted bubble opens the chat.
- `speech/ThinkingWords` (own Random, never the frame loop's). `Superpowers.plainFly` / `isPlainFly` turn a plain "fly" into `flyAround()`.
- `Persona.systemPrompt(longReplies=)`: friend length for every brain except the Set-Tai Cloud (GatewayBrain).

## v10.46 Give a brain + Sign in with ChatGPT

- `ui/BrainActivity` (+ `BrainStageView` background) opened from the Home `BrainCard` and the "Give a brain" tile.
  `ChatHub.brainChoice()/chooseBrain()` switch between CHATGPT / CLOUD / OWN_KEY / OFFLINE / NONE.
- `ai/ChatGptAuth` = OpenAI "Sign in with ChatGPT" plan usage (docs: developers.openai.com/siwc/token-sharing-open-source):
  dynamic_agent_client registration, PKCE, loopback http://127.0.0.1:<port>/auth/callback, tokens encrypted with
  SecureStore (never logged/committed). `shared/ai/ChatGptBrain` = Responses API (store false, stream true,
  instructions = persona, function tools). Only ChatGPT Plus/Pro can use plan usage. Claude subscriptions are NOT
  allowed in third-party apps (Anthropic, Feb 2026) - do not add a "Sign in with Claude".
- The owner is the only user for now. For the public Play app OpenAI must approve it first (interest form), otherwise
  hide the ChatGPT card. Untested on Android at the time of writing.

## v10.40 Slingshot game (build 1 of 3)

- Rules: `shared/engine/game/SlingGame` (width units, feet positions, own Random). View: `overlay/SlingGameView`
  (full-screen touchable overlay, draws stone + target via `Character.newRenderer()` like ScriptStageRenderer).
  Hub: `overlay/SlingGameHub` (start/finish, ACTION_SMASH_HIDE/SHOW to hide + pause companions, today's best in prefs
  `sling_game`). Entry: LongPressMenu `g_games` item `sling_game`, Home tile + Explore row.
- v10.41 (build 2) is done: hold-and-pull + 3-2-1 start (MonkeyView.SLING_HOLD_MS / SLING_COUNT_MS, setting
  `slingGame`), 60 s + 3 s per hit, levels, escapes with a warning (SlingGame.Trick, SlingGameHub.trickFor), effects.
- v10.42–v10.44: real two-body knock (SlingGame.knock), carrom bounces by pull power (SOFT 1 / MEDIUM 2 / HARD 3, the
  splat is the last fall), combos, the clock pauses from a knock until the stone is home, saved levels with stars
  (8/15/25; SlingGameHub.finishRound; level 1 = one target no escapes, 2–3 = two targets + escapes, 4+ = three).
- v10.45 done: flying styles from level 3 (SlingGameView.Fly, looks only); from level 4 four smaller targets and the
  stone AUTO-throws its power at its first bounce (SlingGame.firePower/powerKnock; the owner rejected tap-to-fire:
  too fast to tap and it must need no teaching). Ideas not built: battered costumes, friendship points, daily challenge.
- (superseded plan) v10.45 was first going to be: each character's own flying style (looks) and an EARNED special power shot
  (3 hits in a row) from level 3: Tutty teleport hit, Bolt mid-air boost, Zoom pierces, Skye burst, Gajju slam, Rollie
  edge skate. The owner wants the game to be the app's front door ("a slingshot game with your own character").
- Older plan: build 3 = battered costumes for all,
  friendship points, daily challenge, special power shot. The owner's bigger question (the app's purpose / daily hook)
  is open; he will watch his daughter play this build.

## v10.39.5 Describe a show

- `engine/script/ShowWriter`: rules sheet (system prompt) + `compile(answer)` (story lines -> timed script; also checks a
  full script) + `fallback(description)` (closest ShowTemplates story with the named characters).
  `ChatHub.writeShow()` runs it on any real brain with one retry. GatewayBrain sends `task: "show"`; the worker
  (cloudflare/settai-brain) has the show mode in source and tests but MUST BE REDEPLOYED by the owner.

## v10.39.4 Play only

- The owner ships ONLY the Play build (Google Play). CI builds/publishes `assemblePlayRelease` only; `play` is the
  default flavor; `full` exists only for `testFullDebugUnitTest`. Do not re-enable the screen agent for release.

## v10.39.3 Play build

- `play` flavor = no screen agent. `brain/Distribution.screenAgent` (set in ChatHub.init from BuildConfig.FLAVOR) hides
  the menu item, chat chips, CapGroup.SCREEN switches/cards, the Accessibility permission row, and forces
  `AppSettings.groupEnabled(SCREEN)` false so no brain gets the tools. CI attaches both APKs to every ci-N release.

## v10.39.2 names and cloud saver

- Display names: devil = Tutty (the app's heart, first character on new installs), armour = Bolt, rocketgirl = Skye,
  superboy = Zoom, mask = Masko, surfer = Wavy, skater = Rollie, hollowman = Echo, monkey = Pogo; Billa, Chittu, Gajju,
  Angel unchanged. Ids and Kotlin object names (KuttiSatan, ArmourAnna, Superboy…) are unchanged on purpose. Shared lines
  use "Pogo" as the placeholder that `SimpleVoice.polish` swaps for the current name. The app name is "Set-Tai".
- Settings-type screens say "your character" (file-private `nm`/`NM`); the overlay, chat hints and the character's own
  lines use the current name.
- Set-Tai Cloud: `ChatHub.autoAiAllowed()` gates every automatic AI line (MonkeyView.aiVoiceOn, quips, Mind comments).
  On the cloud it is false unless `AppSettings.cloudAutoLines`; user chats always go through. The worker allows 40
  requests per anonymous id per UTC day and counts failed attempts too.

## v10.39 current handoff (Material 3 app screens)

- Every app screen is Jetpack Compose Material 3: new home `ui/SettaiDesignActivity` (launcher, Bring-back shortcut,
  `ACTION_BRING_BACK` lives here), Character Studio, Diary (one page + ⚙ sheet), Settings (one Brain list),
  Give Brain (Compose on ComponentActivity callers), Shows, Powers choice, Skills, Capabilities, Memory, Routines,
  Reports, Wardrobe, Two phones, Ring, Care tools (`ui/CareToolsActivity`), wallpaper picker, spots editor panel.
- Shared kit: `ui/SettaiM3.kt` (SettaiScreen / SCard / SSwitch / SRadio / SChoice / SField…). Settings live in
  SharedPreferences, so every screen passes its change counter as `SettaiScreen(rev = r)`; `SCard` keys its
  content on `LocalSettingsRev` so values redraw after a change (Compose strong skipping would skip the card).
- Studio: `draft` is Compose state (`draftState`); pinned live preview (AndroidView of StudioLiveStageView);
  6 tabs; Undo stack, Discard all, Cancel in the full-screen face editor; opens the character from the
  `character` extra; editing never changes the main character (only Save & use).
- Settings apply instantly: `MonkeyOverlayService` listens to `monkey_settings` and calls
  `MonkeyView.applySettingsNow()` (re-reads cached settings, never wakes a resting loop); character / wardrobe
  changes also re-sync the crew.
- Powers: `MonkeyView.ownPower()` picks from the view's own `PowerPrefs.enabled(character)` (one Random call on
  the random path, like `Superpowers.choose`). Settings › Superpowers = Off / Sometimes / Often (`Superpowers.OFTEN`).
- Fresh install starts Solo (`MindHub.neighbourMode` / `WorldStore.decodeJson` blank = SOLO; old saves keep DUO).
- Removed: old `MainActivity` and `MenuSettingsActivity` (nothing opened them). Floating chat panel and the
  overlay drawing stay View-based on purpose.
- Known flaky tests: `RealOverlayPathTest.swipeDownMovesTheRealWindowAlongACurve` (hover settle) and
  `RestAndScreenTest.autoRestHidesAndStopsTheFrameLoop` (Random stream); both pass on re-run.

## v10.38 current handoff

- `ArmorScatter` now owns 14 loose bodies including a helmet attached to `rig.head` at `HEAD_CY`. Detached poses capture screen-space centers; initial velocities use the existing distinct rig-scaled scatter strengths. Physics is deterministic: gravity 1800*rig.scale px/s², <=1/120 s substeps, damped wall/top response, floor restitution 0.30 and at most two contacts before settling flat. No accelerometer inputs or Random. The envelope conservatively reserves the ballistic horizontal range/apex and the full visual floor, plus the existing live-body docking room.
- Phases: 1 ballistic (continues immediately past the old 0.4 s apex), 2 all pieces resting on floor, 3 magnetic return. A 0.18 s ground rest starts only when he too is settled on the floor and impact/marble/flight/fall/actions have ended. 0.8 s staggered return targets live bones; helmet docks last. `MonkeyView` supplies the real feet-floor plane `ground()+boxH-groundPad`, not the body's top-coordinate `ground()`, and gates his settled state separately from piece settling.
- `ArmourRenderer` reuses `HumanRenderer.humanHead` with his existing skin/shade/hair while shed, retains his moustache, and omits attached helmet/visor. Loose helmet is a hollow procedural gunmetal/saffron shell and visor, not another skin face. Suited rendering is unchanged. All loose metal still draws after the body squash/rotation restore. Custom Ironboy remains excluded.
- Full unit suite: **612 passed, 0 failed/errors/skipped**, including **11 new V1038** and **13/13 GoldenTrace**; no flakes in the full run. Test coverage: `v1038/V1038Test`; V1037 hover/hold/13-piece assumptions updated. No v10.37 tilt-ownership code changed, no swipe path changes, no unrelated features.

## v10.37 handoff

- `rig/ArmorScatter.kt` owns 13 deterministic independent screen-space plates (no RNG). Each captures its mapped bone center on the first hit, scatters with rig-scaled distinct translations/spins over 0.4 s (screen-edge reflection/clamping), waits until impact/marble is over PLUS 0.6 s, then docks to live bone targets staggered over 0.8 s. Width/height interpolate on return if his rig scale changed. Redundant active triggers are ignored.
- `MonkeyView.marbleBounce` triggers once per marble sequence (`armorMarbleShedAttempted`, reset in `startMarble`). `impactHit` still triggers comic impacts. `stepArmorShed` runs once in the frame loop, outside power/attention physics ownership, without changing RNG call order. `ArmourRenderer.shed` suppresses his attached torso/limb armour and draws inner clothes; helmet stays on. Detached metal draws AFTER the body canvas restore.
- All overlay `placeWindow` calls share `placeWindowWithArmorEnvelope`: stable launch envelope unioned with normal geometry plus moving-body docking margin, screen-clamped; shifts ox/oy and bubble/card offsets but never mx/my. No hover getter or slingshot physics changes.
- `canTiltPhysics` now requires `arc == null`. The later clarification adds settled-boundary acquisition (`restingOnScreenEdge`) and explicit airborne/action exclusions (fall, edge crash, tween, active climb, charge trip). `tiltOwnsRoll` only continues a roll originally acquired at a boundary; exclusions clear ownership/velocity. A fully planted idle wall grip counts as settled. Free-air hover is never acquired. Preserve the arc paths/styles, swipeTrip/rocket exclusions, and excluded-state velocity reset. Tests explicitly disable autonomous roam so the pre-existing random flight edge-crash gag cannot contaminate user-swipe assertions.
- Full unit run: **601 passed, 0 failed/skipped**, including **20 V1037** and **13/13 GoldenTrace**. No flakes in the final run. Tests: `v1037/V1037Test`; V1036 mid-air pickup assertions updated for the owner's settled-boundary-only clarification. No Ironboy/custom shed, helmet-off, Shows editing, look-at-user, export, or quota features.

## v10.36 handoff

- `MonkeyView.tiltTick` now does its own 2D integration (`tiltVx`/`tiltVy`, using `MotionDetector.gravX()/gravY()`), with no `beginFall` on side tilt and no `my = ground()` pin. The edges bounce with `TouchFeel.marbleRestitution`. Level (<18°) clears the state and calls `beginFall` if the character is mid-air. `drag_tick` uses `tiltTickAcc` (frame time) and fires only when the character moved more than 0.5 px. Armour shed: `MonkeyView.startArmorShed` is called from `impactHit` and `startMarble`. `stepArmorShed` runs at the top of `stepPhysics` (phase 1 = off in 0.18 s, 2 = hold until the marble or impact ends plus 0.6 s, 3 = home in 0.45 s, then feelSharpHit) and drives `ArmourRenderer.shed`. The renderer draws the inner body, then the plates translated and rotated outward. The helmet stays on. Custom Ironboy companions use other renderers, so they don't shed yet. Tests: `v1036/V1036Test`.

## v10.35 handoff

- `MonkeyView.hoverOn` now includes `!marbleOn`. Before this, startMarble set `freeSurf` (spot -2), so hoverers counted as hovering mid-marble, and Anna's `usesHoverJets` jet-pad window resize made her vanish. Covered by `v1035/V1035Test`. Shows tap-to-edit and the bundled-script editor are not started.

## v10.34 handoff

- Baseline v10.33 `881c1b1`. Menu key `story` (g_show, label "🎭 Shows") now opens `ui/ShowsActivity` (falls back to playing the bundled default).
- `overlay/UserShows.kt`: store in `filesDir/user-shows/<slug>.show`, `validate` = parse + cast ids exist, `fetch` (https only, GitHub blob→raw, 200 KB cap, user-initiated). `ScriptShowHub.startResult(ctx, asset=…|text=…)` returns null or a line-numbered message; `start`/`startText` wrap it. The stage window uses the application context.
- Tests: `v1034/V1034Test`. No changes to engines, double-tap, swipe travel or Touch Feel.

## v10.33 handoff

- Baseline v10.32 `681401f`. `Expressions` adds `scream` (eye 1.8, mouth 1.2, brow -14, browY -6, smile -0.3, sweat 0.5, shake 3).
- `DevilRenderer` (Satan + Angel) used to clamp the drawn eye height at 1.15 and the mouth at 1.0, so fear, shocked and scream all drew the same eyes. Now the eyes grow only above 1.5 (up to 1.8) and the mouth only above 1.0 (up to 1.2). Values ≤ shocked render exactly as before. The monkey renderer already allows mouth 1.2. The chibi renderer caps the mouth at 1.0.
- `satan_vs_angel.show`: `at 16.4: both face scream for 1`; later beats +1 s (end 22.6). V1032 timings updated; new `v1033/V1033Test`.

## v10.32 handoff

- Baseline **v10.31 (69)** `ca8680c`. The full engine guide and script format are in [docs/LIBRARIES-AND-SHOWS.md](docs/LIBRARIES-AND-SHOWS.md).
- New shared engines: `engine/expression/Expressions.kt`, `engine/movement/Movement.kt`, `engine/props/Props.kt`, `engine/stagefx/StageFx.kt`, `engine/script/{ShowScript,ScriptPlayer,ScriptStageRenderer}.kt`. The Action Library has 7 actions. `Character.vanishStyle` (Devil RED_SMOKE, Angel WHITE_SMOKE, default POOF).
- App: `overlay/ScriptShowHub.kt` + `ScriptStageView.kt` (full-screen stage, same window flags as ShowStageView, tap = stop). `MonkeyView.startScriptShow()`; menu item `story` in `g_show` (V1013Test updated). `MonkeyView.onDraw` skips while a script show runs.
- Scripts: `app/src/main/assets/shows/satan_vs_angel.show`. No frame-loop RNG anywhere (the crack shape uses its own seeded java.util.Random). Engines contain no character-id strings (a test greps for them).
- Tests: `v1032/V1032Test` (parse, errors, hover/enter, fireball-near vanish + whole scene, Gajju/Billa + dosa pan, walker vs flier, shared pose, render sheet `app/build/test-out/v1032-satan-vs-angel.png`).

## v10.31 handoff

- Baseline **v10.30 (68)** `242f27b`. Everything from the v10.30 notes below still applies.
- **Libraries / shows / characters guide: [docs/LIBRARIES-AND-SHOWS.md](docs/LIBRARIES-AND-SHOWS.md)**. Read it before adding actions, characters or show scripts.
- **Mic:** `MonkeyView.speak()` drops lines while `listenTap || Voice.listening` (the Listening bubble can't be covered). `Voice` maps `ERROR_CLIENT` → `NO_MATCH` (it was `CANCELLED` = a silent close). It delivers once per session, has a tap-to-send fallback (`SEND_TIMEOUT_MS` 2.5 s, sends the last partial), and a `testEngine` seam for JVM tests. `Voice.listenHook` lets `MonkeyOverlayService` switch its FGS type to specialUse|microphone while listening (manifest + `FOREGROUND_SERVICE_MICROPHONE`, wrapped in runCatching). The tap-to-send gesture is swallowed (`listenSendSwallow`). The partial bubble keeps "Listening… tap me to send".
- **Action Library:** `shared/.../engine/action/ActionLibrary.kt`, `ListenEar` (`listen_ear`) applied in the pose post-pass by `micK`. No RNG.
- **Icon:** `overlay/CharacterIcon.kt` renders the current character (cached per id) as `IconCompat` small icon for every notification builder (vector `ic_stat_monkey` is only a fallback). `CharacterRegistry.onSelect` → service re-posts its notification. `sleepyPortrait` is per character now.
- Tests: `v1031/V1031Test` (listen prompt, partials, tap-to-send, fallback, chatter guard, ear pose on 4 bodies, library reuse, icon follows character).

## v10.30 handoff (supersedes older behaviour notes below)

- Baseline is **v10.29 (67)** at `1ff85ff` / tag `v10.29`. Do not revert Cloud default, dual FABs,
  Explain-more chip, worker 30–40 / detail 560, GatewayBrain 560, flickThrow=false, unique swipe
  travel, hide-on-edge, sulking, GoldenTrace RNG order, or power cooldowns.
- **Sharper wall hit:** `impactHit` and marble bounces call `Feel.playSharpHit` (logs `wall_hit`).
  Cancels in-flight vibration first so sling `sling_snap` cannot smear over contact. Prefers
  `VibrationEffect` composition CLICK+THUD (or HEAVY_CLICK), else EFFECT_HEAVY_CLICK, else a
  8–18ms waveform from `TouchFeel.wallHit`. Soft landings still use `feelThud` / `thump`.
  Touch feel OFF → system `LONG_PRESS`. Heartbeat / purr / tickle / sling notches unchanged.
- **Marble bounce:** slingshot with tension `< TouchFeel.MARBLE_MAX_TENSION` (0.72) enters
  `marbleOn` flight: gravity, restitution by weight, sharp bounce click, brief squash, settle
  after ~5 bounces or low speed. Side bounces never hide and never start swipe-travel / splat.
  Full-power slingshot still ImpactPlay SPLAT/THWACK/PANCAKE. Rocket Girl (`ridesProp`) keeps
  rocket fly. Debug: `debugMarbleBounce`, `debugMarbleBounces`, `debugMarbleSide`.
- **Pinch-and-pop:** 2nd pointer on the body starts pinch (cancels menu/sling/drag-throw). Squash
  from pointer distance; release → elastic overshoot + `pop` buzz + short character line (no
  banana jokes unless `monkey`). Debug: `debugPinch`, `debugPinchSx/Sy`.
- **Onboarding:** `Onboarding.Gesture.SLING` / `PINCH` added after HOLD. Skip chip unchanged.
  Only fresh installs (`onbDone` false); upgraders who already finished the 3-step demo are not
  re-shown (no separate `onbToysDone` one-shot).
- **Phone tilt:** `MotionDetector.tiltDeg()` + continuous `StageHost.tiltTick`. Slide ~32–45°,
  fall ~80–90° (weight-scaled) or upside-down-in-hand; table face-down stays sleep-mask.
  Discrete TILT_LEFT/RIGHT no longer one-shot `slideToEdge`. Debug: `debugTiltFeed`,
  `debugTiltSliding`.
- Files: `TouchFeel.kt`, `Feel.kt`, `MonkeyView.kt`, `Onboarding.kt`, `Motion.kt`, `Stage.kt`.
  Tests: `V1030FeelTest`, V1013/V10131 onboarding, MotionTest helpers. Tag `v10.30` is new
  (never move `v10.28` / `v10.29`). BUILD_PLAY_BUNDLE off.
- Full Android unit suite: **546 passed** (0 failed), including 13 GoldenTrace + 12 V1030.
  Official APK `settai-v10.30.apk` (15,276,442 bytes, 10.30 / 68, same debug signing cert as v10.29).

## v10.29 handoff (kept for Cloud / FAB / Explain-more context)


- Baseline is **v10.28 (66)** plus the test-only RealOverlayPathTest hover wait on main.
  Touch Feel, flickThrow=false, GoldenTrace, swipe paths and power cooldowns stay untouched.
- **Set-Tai Cloud is ON by default** for fresh prefs (`aiBrainEnabled=true`, `brainType=ONLINE`,
  `useOwnApiKey=false`). Stored OFF / NONE / offline / own-key always win. Give Brain OFF still
  writes `brain=NONE`. `GatewayBrain.kt` display trim is 560 code points (worker still caps
  usual replies at 200 and detail replies at 560). Anonymous `cloudUserId()` unchanged.
- **Dual FABs:** faint 💬 left + 🎤 right of the character (same idle alpha 0.18). Mic tap enables
  Voice if needed then `startListen` (Allow-mic chip when permission is missing). `fabSpeak` pref
  kept unused. Heart stays above the head.
- **"Explain more" chip** (`QuickChip.EXPLAIN_MORE`) after a successful GatewayBrain chat reply;
  sends exact phrase `Please explain that more fully` (must stay in sync with `worker.js`).
  Not shown on the long follow-up, resting/quota fallbacks, or offline/own-key replies.
- Worker **settai-brain**: https://settai-brain.settai-companion.workers.dev/health
  (`POST /v1/chat` for Android). Maintenance source/config/tests/README in
  `cloudflare/settai-brain/`. **Change model ONLY at `MODEL` in worker.js**, then
  deploy. It is `gemini-3.5-flash-lite`, minimal thinking, no sampling parameters.
  Google key is ONLY the Cloudflare GEMINI_API_KEY secret; never in repo/APK.
- Quota: 40 attempts per anonymous ID per **UTC** day, including background AI.
  SHA-256 hash + day/count mirrored in KV `settai-brain-quota`; SQLite-backed
  Quota DO reservations prevent KV eventual-consistency/concurrent overrun.
  Usual replies ~30-40 words / 200 chars; detail ask ("Please explain that more fully") ~90 words / 560 chars. No chat logs. Failed upstream attempts count. KV errors fail closed. Anonymous
  IDs are not authentication; resets/new IDs can evade per-install fair-use.
- **Live deployment:** health HTTP 200. GEMINI_API_KEY was set in the Cloudflare dashboard;
  live chat returns Gemini replies. Model stays `gemini-3.5-flash-lite` (change only at MODEL
  in worker.js). Worker length rules for v10.29 are already deployed; do not revert them.
- Voice bug causes: RANDOM overrides did not cover IDLE/BORED; MindLines' default
  branch still said "banana break" for every newer body; ProactiveLines shared
  monkey jokes; generic prompt/comedy and error lines leaked monkey identity. Newer bodies
  also inherited the low-battery "tell my bananas" line; this is now monkey-only.
  `CharacterHumor` gives all 13 built-ins distinct 3-line joke pools, guards shared
  fallbacks without new RNG calls, and selects suitable rest lines. Prompt names
  the exact body and forbids monkey/banana jokes except for monkey. Studio voice
  uses saved name/relationship/outfit and `analysisSummary`, not monkey defaults.
- `LocalChat` jokes/movement and existing PhoneCommands run before the brain, so
  battery/dance/jokes do not spend cloud quota. Public health never calls Gemini.
- v10.29: Cloud default, dual FABs, Explain-more chip, worker 30-40 / detail 560 already live.
  Worker tests: 7 passed. Full Android unit suite: 533 passed (0 failed), including GoldenTrace.
  Tag `v10.29` is new (never move `v10.28`). Official APK `settai-v10.29.apk` (15,266,426 bytes,
  10.29 / 67, same debug signing cert as v10.28). BUILD_PLAY_BUNDLE stays off.
- v10.28 focused Android tests: 10 passed; Workers runtime tests: 6 passed (mock
  Gemini; actual DO concurrency). Final full suite: 528 passed, including all 13 GoldenTrace tests. Worker tests
  are now a separate read-only, no-secrets CI job (mocked Gemini only).
- **Publication approved and completed:** repo is now PRIVATE. Existing tag
  `v10.28` stays at `68f6eb364e23a54deb2403f01c998f5160788262` (never move it).
  Release: https://github.com/planp1125-pixel/set-tai/releases/tag/v10.28 .
  Verified local APK `settai-v10.28.apk` (15,264,882 bytes, 10.28 / 66, same
  signing certificate as v10.27) was uploaded to that release alongside desktop
  assets. The tag CI's Android job failed at the RealOverlayPathTest setup hover
  assertion; other hover/GoldenTrace tests passed. Do not call that tag run green.
- **Test-only post-release fix:** `RealOverlayPathTest` no longer assumes the
  preparatory mid-air release must hover after exactly 30 frames. Its bounded
  `awaitHover` waits for real `debugHovering` (up to 900 frames), with failure
  diagnostics for character/saver, frames, hover, falling, arc/phase and box.
  All actual swipe/WindowManager/curve assertions remain. No production code,
  physics, Touch Feel, GoldenTrace or version changes; no new tag is needed.
  Focused regression passed twice; full local suite passed all 528 tests, including
  all 13 GoldenTrace tests. The test-only follow-up is on main, not a moved tag.
- CI Play bundle remains OFF. Never move tags or force push. No key/keystore added.

## 1. What the app is
Set-Tai (Settai, "mischievous" in Tamil) is a **floating overlay companion app** for Android. It is not a launcher and not a full-screen app.
Procedurally drawn 2D cartoon characters live on top of every app. They walk, float, fly, fall, react to touch and to the phone (charger, battery, keyboard, notifications), use superpowers, play small games and can chat.
They chat through an optional AI brain: an on-device model or an online API, used **only when "Give Brain" is on**.
- Package: `com.combo.monkeycompanion`. `minSdk 26`, `targetSdk 35`. Flavors: `full` (sideload) and `play` (Play Store).
- Main character on fresh installs: **Kutti Satan** (`devil`), a white devil with black oval eyes, the same as the app icon. Old installs keep their chosen character.

## 2. Module map
| Path | What's inside |
|---|---|
| `app/` | The Android app: overlay service, `MonkeyView`, activities (Main, Settings, Studio, Diary, Skills, PowerChoice …), AI hub, agent/accessibility, Robolectric tests (`app/src/test`). |
| `shared/` | Pure Kotlin + Android canvas engine shared by app and desktop: characters, rigs/renderers, powers, landings, physics, mind, Body Sense, theme. |
| `desktop/` | Desktop (Linux/Windows) build of the companion plus render/preview tests that write PNG sheets. |
| `tools/`, `docs/` | Helper scripts; older docs (`docs/CHANGELOG.md` is the long history up to v10.11, `DISNEY_12.md`, `M1_ANALYSIS.md`). |
| `.github/workflows/build.yml` | CI. |

Key files:
- `app/.../overlay/MonkeyView.kt`: the overlay view and the frame loop. It is very large. It holds touch, double-tap powers, the long-press ring (`showRing` / `onMenuItem`), speech (`speak(SCRIPT|INFO|AI)`, `sayInfo`), the Body Sense snapshot and `BSN.record` events.
- `shared/.../brain/Superpowers.kt`: the `Superpower` sealed family, `Superpowers.all` (the current character's enabled powers) and `choose()`.
- `shared/.../brain/PowerPrefs.kt`: v10.17 power choice. Only `devil` is choosable; built-ins return their fixed `powers`.
- `shared/.../brain/V1016Powers.kt`: Kutti Satan's powers, including Fireball and Juggle (v10.17).
- `shared/.../brain/Landings.kt`: landing-style pools per character. Devil: floaty landings, with jets only if boost/swoop/jets are enabled.
- `shared/.../ai/BodySense.kt`: what the AI "feels": position, state, mood, battery, time, energy, quiet time, keyboard, app, plus a fading feelings log.
- `shared/.../ai/BodyVoice.kt`: rate-limited spontaneous AI lines when Brain is on.
- `shared/.../engine/impact/ImpactPlay.kt` + `MonkeyView.tryToss / stepImpact / impactHit / drawImpactWord` (v10.20, the core): physical comedy for every character. Released HIGH (>= 25% of the screen above the floor) and fast (>= 1400 dp/s), or a flyer thrown very hard (>= 2800 dp/s), he flies under gravity and SPLATs flat on the left/right glass (slides down, peels off, falls, dizzy stars, shakes it off), THWACKs head-first into the top edge, or lands as a PANCAKE (accordion spring). Pushes from near the floor keep the old edge-hide (GoldenTrace `hide_unhide_monkey`). Squash is a canvas scale around a pivot in `drawMonkey`, so every renderer gets it. Charger: the FIRST plug-in ever shocks every character (`Fun5Store.shocks`), with a universal soot face (`drawWithSoot`: darkens whatever was drawn + white blinking eyes + smoke), then he remembers (`engine/impact/ShockLines`). Sulk pose (arms folded, turned away) + goodnight yawn are pose overrides in `applyDailyPoses`. Daily challenge: `shared/.../v5/Challenge.kt` + `Fun5Store.noteChallenge` (shown in the hello and the heart popup; +25 XP). No Random anywhere in the new code.
- **Swipe rule (v10.26)** in `MonkeyView.settleAfterDrag`: normal swipe (450..`SwipeTravel.FLICK_DP` = 1600 dp/s) = the character's own trip (`engine/swipe/SwipeTravel`); up/down on a flyer = a tour (`TOUR_UP` / `TOUR_DOWN`, a cubic curve inside the screen, longer); faster = a flick: hide at a close edge, otherwise thrown (`tryToss` → SPLAT / THWACK / PANCAKE). A haptic tick marks the flick speed while dragging. Jets: Armour Anna only (`hasJetPower`); Superboy = cape flight; Rocket Girl = her rocket.
- `shared/.../engine/show/Drama.kt` (v10.22): the mix-and-match drama, 5×6×5×4×4 = 2,400 shows (`Drama.parts(n)`, `Drama.build`). `gather()` starts from each real window's place (`ActorStart`: floor/wall/top/hidden; walls and top use the app's own climbing/hanging poses via `Track.edge`), every act starts with `restage()` (both move together, order kept, so they never merge) and ends apart unless it's a touch moment (`b.touch`). The windows report where they are through `ChaseShowHub.where` (`MonkeyView.showWho`), the stage draws them at their real scale on their real floor line, and `ChaseShowHub.finalOf` puts each window where the drama left it. `ShowEpisodeTest` checks all 2,400.
- v10.25.1: MainActivity's version label reads `packageInfo.versionName` (never hard-code it). Swipe down on a hovering body without `hasJetPower()` = `beginSmartFall()` instead of `rocketLanding` (that big arc climbs first). `Landings.ARC_IDS` = armour, superboy, rocketgirl: the ONLY bodies that may loop/arc/jet. `Landings.pool` strips JETS/SCREAM_JETS/ROCKET_ARC for everyone else; `flyTo` (non-ARC) = own swipe trip, or a gentle `slideFrom` glide for idle patrols (why == null); `rocketLanding` (non-ARC) = `beginSmartFall`. Test: `noCharacterButTheJetHeroesEverLoopsWhenSwipedFromTheBottom`. Kutti Satan has jets only while a rocket/jet power is firing. Kutti Satan/Angel swipe = `SwipeTravel.Style.MAGIC_HOPS` (3-5 puff hops, `SwipeFx.puffRed`).
- Fling rule (v10.25): at the top of `settleAfterDrag` (speed > `SWIPE_TRIP_DP`): aimed past / released near a side edge = `hideToEdge`; long throw from far (past the edge by > half a screen) = `tryToss(force = true)` SPLAT; aimed above the top = THWACK (ivy boosted to reach the top; stars shown during HOLD/FALL); else `trySwipeTrip`. `tryToss` without `force` does nothing now. Jets/thrust only when `hasJetPower()` (drawLandingThrust). Mask Man's SHEET_TRICK target keeps the swiped height; a trip ending above the floor calls `beginSmartFall()`.
- Swipe trips (v10.24): `engine/swipe/SwipeTravel.kt` (per-character `Style`, `target()`, `Trip.frame()` position/scale/alpha/rot/fx, `Trip.applyPose()`), props in `rig/SwipeFx.kt`. `MonkeyView.trySwipeTrip` runs in `settleAfterDrag` right after `tryToss`; `stepSwipeTrip` in `stepPhysics`; drawMonkey applies the frame. Styles: surfer SURF show, monkey DIVE_POP, hollowman MOONWALK, gajju EAR_FLAP (fast ears via `pose.dvAura` in GajjuRenderer), mask SHEET_TRICK, billa POUNCE, chittu MOUSE_HOLE, skater SKATE, custom RUN; armour/superboy/rocketgirl/devil/angel = null (old behaviour). Hard flings at a close edge still edge-hide; down swipes keep the old drop/land. `tryToss` now only fires for UPWARD throws (a sideways swipe never splats). Test: `V1024SwipeTest` (also writes skater-preview.png and swipes-preview.png).
- Skater Girl (v10.24, id `skater`): `character/V1024Skater.kt`, `rig/V1024SkaterRenderer.kt` (`SkaterRenderer`, `SkaterPeek`), `brain/V1024SkaterPowers.kt` (KickflipShowPower = main, GrindPower, BoardSpinPower). Slots: dvAura = on the board, dvSpell = kickflip roll, surfSpray = grind sparks. Last in `CharacterRegistry.all` and `Population.allIds`.
- Angel (v10.23, id `angel`): `character/V1023Angel.kt` (body, voice, adapt), `rig/V1023AngelRenderer.kt` (`AngelRenderer` extends `DevilRenderer`, which is now `open`; `AngelPeek`), `brain/V1023AngelPowers.kt` (HealingGlowPower = main, HaloSpinPower, AngelFlightPower, AngelFloatPower; fixed, not choosable). She borrows the devil's pose slots: dvSpell = healing sparkles, dvAura = warm glow, dvClone = halo spin, dvFire = wing flap speed. Her blink is `DevilBlink` offset by 1.7 s so the pair never blink together. Registered second in `CharacterRegistry.all`, last in `Population.allIds` (so crew picks for other characters are unchanged). Test: `V1023AngelTest` (also writes build/test-out/angel-preview.png and angel-with-satan.png). Angel-vs-Kutti-Satan dramas are not written yet.
- Surfing Girl (v10.22): `PowerStep.glide/swell` + `PowerFlight.glide()` = a continuous surf ride (speed ramps up, pumps, friction stop; carves; `glideLean`/`glideSpeed` → `AnimContext.carveLean/glideSpeed/gliding` → `SurferGirl.ride`). The renderer's water uses screen-fixed ripples (`AnimEngine.screenFeetX`).
- `shared/.../engine/show/Episode.kt`, `Episodes.kt`, `EpisodeRenderer.kt` + `app/.../overlay/ShowStageView.kt` / `ChaseShowHub.kt` (v10.21 Show 2.0): the Billa & Chittu cartoon episodes. An episode is a dope sheet: one `Track` per actor/prop made of timed segments (`move`, `hold`, `shape`, `dash` = wind-up/zip/skid, `pop`/`dive` for the mouse hole) with cartoon eases, face overrides (`Expr`), lines (speech bubbles over the speaker), effects (`Cue`), sounds + buzzes (`Beep`, names mapped in `audio/Sfx.byName`), a title card and an iris-out. Pure function of time, no Random. Episodes play in turn (`settai_show` prefs `next_episode`). `ShowEpisodeTest` guards no-teleport / no-overlap / readable lines. The old `ChaseShow`/`ChaseRun`/`StageRenderer` stay (tests) but are no longer drawn. Sounds come from `tools/gen_sfx.py`. To preview without a phone, compile `shared/` with the desktop canvas shim and render frames (see the desktop `EpisodeRenderTest`).
- `shared/.../v5/Bond.kt` + `app/.../fun5/Fun5Store.kt` (`bond`, `checkIn`, `takeMoment`, `patBond`) + `app/.../fun5/Stage.kt` (daily moments) (v10.19): the Bond. Friendship level/XP/streak stay in `Friendship`; Bond adds warmth (cools per missed day, level never drops), the daily check-in (hello / grace = 1 free missed day per week / playful sulk until a pat / welcome back after 5+ days), goodnight after 10 PM, and the AI's `YOUR BOND` prompt line (ChatHub.bondNote). The friendship heart is drawn in `MonkeyView.drawFriendHeart`. Switches: Settings › 💛 Engagement (Fun5Store.Feature with engagement = true). No Random anywhere (lines picked by date).
- `shared/.../ai/react/*` + `app/.../ai/ReactionHub.kt` (v10.18): the "Feel the touch" reaction engine. Every touch gets an AI-written line (instant from a prepared bank, plus fresh thoughts for big moments), with per-character anti-repeat memory saved in `files/reactions/`. Hooks are in `MonkeyView.feelTouch` / `stepReactionRefill`. Read `docs/REACTION_ENGINE.md` first.
- `app/.../ai/ChatHub.kt`, `app/.../ai/AppSettings.kt`: AI routing and all preferences (`defaultCharacter()` sets devil on detected fresh installs; `enabledPowers` per character).
- `shared/.../character/Character.kt`: `CharacterRegistry` and `CharacterNames`. `V1016Devil.kt` is Kutti Satan; `CustomCompanion.kt` plus `app/.../ui/CompanionStudioActivity.kt` are the user-created characters, which have their own multi-select powers.
- `app/.../theme/ThemeSkin.kt` (v10.17.1): restyles every activity's view tree after layout (hooked in `App.onActivityCreated`): grey buttons in light mode, and the System/Light/Dark mode (pref `theme_mode`, set in Settings → Appearance). Never used by the overlay.
- `shared/.../theme/Th.kt`: red / black / white palette and the colour-mapping helpers used across the UI.
- `shared/.../rig/*Renderer.kt`: all drawing (procedural `Canvas` only).

## 3. Build and test locally
```
./gradlew :app:assembleFullDebug                    # APK -> app/build/outputs/apk/full/debug/
./gradlew :app:testFullDebugUnitTest                 # app unit + Robolectric tests (slow: ~20+ min)
./gradlew :app:testFullDebugUnitTest --tests '*GoldenTraceTest'   # always run this one
./gradlew :desktop:test                              # render previews -> build/test-out/*.png
```
JDK 21. Screenshots from Robolectric screen tests go to `build/test-out/`. `CompanionStudioActivity` hangs under Robolectric, so don't screenshot it in tests.

## 4. CI / release flow
- **v10.24: the Play bundle (Play APK + AAB) is switched OFF in CI** to save time/memory; only `set-tai-full-release.apk` is built. Turn it back on with `BUILD_PLAY_BUNDLE: "true"` in `.github/workflows/build.yml` (step "Build release APKs + Play bundle"). CI sometimes dies with `OutOfMemoryError` in `packageFullRelease`: just rerun the failed job.
1. Push to `main`. The **Build** workflow runs the unit tests (step limit **28 min**, job 75 min), builds the APKs + AAB and publishes the full APK as a **pre-release `ci-<run number>`** (Releases). No Actions artifacts are stored any more (the free plan has only 0.5 GB of Actions storage; the job also deletes old artifacts).
2. For a release, create a **new** tag `vX.Y[.Z]` on the green commit. The workflow then publishes a GitHub **Release** with the full APK, Play APK, AAB and the Linux/Windows desktop builds (desktop jobs only run for `v*` tags).
3. Signing uses a keystore from repo secrets (decoded in CI). The Play signing key and the Store listing are not set up yet.
If the unit-test step times out, just re-run the job. It is usually load, not a real failure.

## 5. STANDING RULES (do not break)
- **Overlay only.** It is not a launcher.
- **Bump `versionCode`** (and `versionName` plus the version text in `MainActivity`) on every release.
- **AI is OFF unless "Give Brain" is on.** When Brain is on, characters speak AI lines from Body Sense and canned lines are suppressed. When it's off, the scripted lines stay.
- **Procedural drawing only**: no image assets for characters or effects. The launcher icon is the one exception: a traced raster.
- **`GoldenTraceTest` must pass.** Never change the order or number of frame-loop `Random` calls. Use time-based or deterministic logic instead, like `DevilBlink`.
- **No power cooldowns.**
- **Double-tap = a random enabled power, with the main (signature) power first.**
- **The 💬 chat button stays faint** and never covers the face.
- **Timers persist through interruptions**: reminders and focus timers survive restarts.
- **Never force-push and never move or delete tags.** Make a new tag instead, e.g. `v10.13.1-r2`.
- The repo is **private, with no licence file**. **Never commit API keys** or keystores.
- **A character the user hid stays hidden (v10.21.2, strict).** Only the user's tap/drag on its tab, or something the user asks for (chat, reminders they set, an explicit power), brings it out. Automatic things (mind, skits, charger trip, comfort, utility/watchdog alerts, cricket, AI actions) must call `autoUnhide()`, which refuses for a user hide (`userHidden` = hidden and not resting). Rest hides (idle rest, screen-off) may come back as before.
- The user's message to every character is universal: features should work for all characters unless they are specific on purpose.

## 6. Owner preferences
- Explain things **simply**, in short, plain words.
- Look: a **red / black / white** theme (#E0101A, #0D0D0D, white) matching the icon. Buttons are soft grey, not glaring white. Dark mode is optional (System / Light / Dark).
- **Kutti Satan is the main character** and has **all powers**: vanish & portal (main, always first), teleport hops, float a buddy, spell sparks, shadow clones, levitate, flight swoop, fireball, juggling, heat-vision (laser) eyes, spin dance and the rocket (Diwali) boost. The user picks which are on from his long-press **Powers** ring → **☑️ Choose** (`PowerChoiceActivity`), and the choice is saved.
- **Built-in characters keep their fixed powers**, with no picker. **Created (Studio) characters** have settable powers in the Studio.
- **Body Sense**: the AI should "feel" the body (position, motion, mood, time, battery, energy, touch, pain/comfort, needs, surroundings). Speech comes from the AI when Brain is on.
- The icon is a red background with a white peeking devil and black oval eyes, traced from the owner's reference. Don't redesign it without asking.

## 7. Known issues and risks
- Flaky auto-rest test, root cause found and fixed in v10.17: a timed `PEEK` state never ended in `MoodController`, so the character could stay stuck peeking forever and never rest. Timed peeks now end by themselves. The test also prints a `debugRestBlock` diagnostic if it ever fails again. The whole suite is still close to the 28 min CI limit; re-run once if it times out.
- Float-a-buddy: the lifted partner can clip at the top edge on small windows.
- Shadow clones can be cut off at the window edges.
- Fresh-install detection (`firstInstallTime == lastUpdateTime`) decides whether the devil is the default. Reinstalls and restores may behave unexpectedly.
- Borrowed powers on the devil (swoop, laser, dance, boost) use the generic power animations, so they look less tailored than his own magic. Juggling currently reuses the banana juggle drawing.
- The "occasional" Diwali rocket is a normal random entry; it has no lower weight yet.
- `CompanionStudioActivity` hangs in Robolectric screen tests.

## 8. Pending / next ideas
- Left over: Kutti Satan/Angel idle patrol flights still use the shared arc (no jets, but not hops/wing flaps); the wall ride is drawn mid-air (no real wall); Kutti Satan & Angel black-magic swipes; swipe trips are not tested on the phone yet.
- Polish the devil to match the icon more closely (head shape, eye size and placement).
- A final name for Kutti Satan (the owner will decide). Change `CharacterNames.DEVIL`.
- Play Store: signing key, listing and screenshots (later, when the owner asks).
- Optional "All rights reserved" line in README.
- v5/v10 backlog not done yet (see `FUTURE_PLAN.md` §3): M5 charger reactions for the remaining characters, M6 cat-and-mouse hide-and-seek, M7 shared physics toys (balls rolling all over the screen, water toys), M8 local memory and relationships.
- Weighting so the rocket ride is rarer, and red juggling balls for the devil.

## v10.108.0 swipe flights and faster CI
- Minmini (firefly), Pei Kutti (ghost) and Meenu (mermaid) no longer leave the rocket FLAME/SMOKE trail on swipe
  flights (MonkeyView.arcTrail). Minmini flies on her wings with no trail; Pei Kutti leaves faint WISP puffs.
- Meenu has her own swipe style, SwipeTravel.Style.SWIM: a rippling glide with stroking arms and a bubble trail
  (Frame.bubbles, drawn in SwipeFx.drawFront).
- CI (likeness.yml): the face / photo unit tests (LookTracer, PortraitAppearance, CustomCompanionStudio, PhotoBeard)
  are OFF for normal pushes. Turn them on with [face] in the commit message or by running the workflow by hand.
  A new "Slowest test classes" step prints the 15 slowest test classes from the JUnit XML.

## v10.108.1 merge
- Merges feature/friend-visits up to 9ebef47 (Agy's v10.108.0: pattern-based effect names on the server, "update to
  see" fallbacks for unknown characters / powers / effects, Zorp's neck and UFO fix) with this branch's v10.108.0.
- CI: SlingGameViewTest (~870 s), VisitPowerShowTest (~260 s) and V1027FeelTest (~225 s) join the face tests in the
  [full] / [face] / run-by-hand group, so normal builds skip them.

## v10.114.2 own idle legs (Natya, Veera, Kaaval Veeran, Zoe, Professor)
- Veera, Kaaval, Zoe and Professor renderers had copied Natya's two-bone legs, whose knees always open outward
  (Bharatanatyam turnout), so every body bob or walk step made the same dancer knee motion; Kaaval's and Professor's
  breathing bobbed bodyY, pumping their knees. Now: knee splay factor in solveLegs (Veera 0.6, Kaaval 0.35, Zoe 0.5,
  Professor 0.4); Kaaval and Professor breathe with squashY; own idle feet: Natya weight sway, Veera readyFeet,
  Kaaval watchmanFeet, Zoe casualFeet, Professor professorFeet. Tara (rope legs) unchanged.

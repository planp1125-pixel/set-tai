# Release checklist (before the Play Store release)

Things switched off or relaxed for testing that must be turned back on for release.

- [x] **Proposal wait** — `ProposalRules.ENFORCE_WAIT` in
  `app/src/main/java/com/combo/monkeycompanion/visits/VisitProposals.kt` is `true`
  (one proposal per friend every 7 days, 30 days after "Let's stay friends").
- [x] **Karuppu's thunder** (Kaaval Veeran's rare scene with Karuppasamy) — set `KaruppuThunderRules.TEST_DEFAULT` in
  `app/src/main/java/com/combo/monkeycompanion/visits/KaruppuThunderRules.kt` to `false`, so it comes only now and then
  on a double-tap (about 1 in 25, never twice within 6 hours) and can be sent to a friend once a week. Test builds play
  it on every double-tap and lift the weekly limit.
- [x] **Delete my account** inside the app (Settings) — v10.124. Needs the Worker deploy with `/v1/account/delete`.
- [ ] Play Console: Data deletion answers point to the in-app button and https://planplabs.com/delete-account.html
- [ ] Play Console target audience: 18+ (the welcome screen asks "I'm 18 or older").
- [x] **Android 16 (API 36)** target, and every native library works with 16 KB memory pages — v10.131. Every test build checks
  this with `tools/check_play_ready.py`; put `[store]` in a commit message to get the store file (AAB) as well.
- [ ] **Upload key.** The key in the SETTAI_KEYSTORE_* secrets is a debug key, which Google Play refuses. Make a new key (alias
  `upload`, one password) on your own computer, keep a backup, and add the secrets `POPPAL_UPLOAD_KEYSTORE_BASE64` and
  `POPPAL_UPLOAD_PASSWORD`. Never put the key or its password in the repo or a chat.
- [ ] **After the first upload:** Google signs the store app with its own key. Add that key's SHA-1 to the Google sign-in client and its
  SHA-256 to the Worker's app links (`cloudflare/friend-visits/README.md`), or sign-in and invite links fail in the store app.
- [x] Hide "Test many photos" in Character Studio > Advanced (hidden in release builds via `BuildConfig.DEBUG`).

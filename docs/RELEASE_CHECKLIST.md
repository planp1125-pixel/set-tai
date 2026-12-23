# Release checklist (before the Play Store release)

Things switched off or relaxed for testing that must be turned back on for release.

- [x] **Proposal wait** — `ProposalRules.ENFORCE_WAIT` in
  `app/src/main/java/com/combo/monkeycompanion/visits/VisitProposals.kt` is `true`
  (one proposal per friend every 7 days, 30 days after "Let's stay friends").
- [ ] Play Console target audience: 18+ (the welcome screen asks "I'm 18 or older").
- [x] Hide "Test many photos" in Character Studio > Advanced (hidden in release builds via `BuildConfig.DEBUG`).

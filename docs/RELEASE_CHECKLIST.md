# Release checklist (before the Play Store release)

Things switched off or relaxed for testing that must be turned back on for release.

- [ ] **Proposal wait** — `ProposalRules.ENFORCE_WAIT` in
  `app/src/main/java/com/combo/monkeycompanion/visits/VisitProposals.kt` must be `true`
  (one proposal per friend every 7 days, 30 days after "Let's stay friends"). It is `false` for testing (v10.82.2).
- [ ] Play Console target audience: 18+ (the welcome screen asks "I'm 18 or older").
- [ ] Hide "Test many photos" in Character Studio > Advanced (developer tool).

# Friend Visits

Open **Home → Friends → Try a sample visit** for a demo on one phone. The visitor uses the companion’s animated body and speech bubble. Tap a visitor to reply or long-press to send a heart.

## Test online

Deploy this separate Worker using an authorized Cloudflare account.

```sh
cd cloudflare/friend-visits
npx wrangler@4.158.0 deploy
```

Set the GitHub Actions repository variable `SETTAI_VISIT_SERVER` to the base HTTPS address. The build workflow passes it as the Gradle property `settaiVisitServer`. A manual test-branch run can override it with the `visit_server` input. You can also set it directly in a local preview build.

```sh
./gradlew -PsettaiVisitPreview -PsettaiVisitServer=https://your-worker.workers.dev :app:assemblePlayDebug
```

For verified Android App Links, set the Worker variable `ANDROID_APP_LINKS` to a JSON array of signing associations. Use the installed APK’s signing certificate, including the Play App Signing certificate when testing Play-distributed builds.

```json
[
  {
    "package_name": "com.combo.monkeycompanion",
    "sha256_cert_fingerprints": ["REPLACE_WITH_COLON_SEPARATED_SHA256_FINGERPRINT"]
  }
]
```

A side-by-side preview uses package `com.combo.monkeycompanion.visits` and its debug certificate. The Worker serves these associations at `/.well-known/assetlinks.json`. If verified opening is unavailable, the invite page offers an **Open in Settai** button and a copyable code.

Install the same build on two phones. In **Chats**, choose **Invite a friend** and save a display name if prompted. Share the invite through WhatsApp or another app. Opening the link in Settai connects the phones after setup. Each link works once and expires after 24 hours. Chats show the latest message and unread count for each friend, plus the pinned AI chat. Messages that sync to the phone stay in its local history after the Worker clears read copies.

In **Characters**, pick a main character, choose its size, and tap **Start companion**. The companion’s chat button opens the same inbox in a popup. With both companions running, a send starts a round trip. The sender runs off the edge and returns after their friend’s visitor leaves. If delivery takes longer than two minutes, the sender returns while the visit stays queued. Close messages from one sender share a visit when they arrive within 2.5 seconds. Detected calls, fullscreen apps and games defer the visitor and show an envelope. Usage Access helps detect external games. Android can suppress overlays on protected screens.

**Chat settings** controls who can send actions. The Worker accepts up to three actions per sender and recipient in a rolling minute. Actions are saved as messages and can be replayed from a chat. The Screen crack animation draws its own lines on a transparent canvas.

Android message notifications need notification permission. A running companion checks for messages while the phone is locked when Android lets the process run. When the companion is off, a periodic Android job checks for messages on the system’s schedule, with a 15-minute minimum interval.

Use a Worker deployed in your own Cloudflare account for connections that should survive beyond a temporary test. The SQLite-backed Durable Object is available on the Workers Free plan, within its quotas.

The Worker holds messages and invite state in a SQLite-backed Durable Object. An alarm deletes read messages seven days after their first read. For messages that already had a read receipt before this change, the seven days start at migration. The prototype uses device-bound accounts and HTTPS. Use sample text when testing.

```sh
node --test cloudflare/friend-visits/worker.test.mjs
./gradlew :app:testFullDebugUnitTest --tests '*GoldenTraceTest' --tests '*Visit*Test'
```

### Discovery, status, and safety

Choose a username in **Chats → Settings → Username and who can find me**. Exact username search starts invite-only. Selecting **Everyone** opts into exact search and, if a college code is set, the same-code list. Share college codes privately. Search and college results show a public name and character preview. Status is shared with accepted friends. A streak counts consecutive UTC days when both friends sent at least one non-action message and can stay active until the end of the following day.

Requests require approval and are limited to 10 per UTC day per sender. Declining prevents the same account from sending another request for seven days. An invite still connects the two accounts when the recipient chooses **Connect**. Blocking stops both directions, removes the connection, and cancels pending visits and requests. Unblocking allows a new connection. Reports store a reason category with the account IDs. Chat messages are excluded from reports.

The phone keeps at most the last 90 days and 1,000 messages per friend. The existing seven-day server cleanup begins when a message is read.

### Owner dashboard

Set the Worker secret `OWNER_STATS_KEY` to a random key of at least 32 characters. Open `/owner` on the Worker and enter that key. For a programmatic read, send it in the Authorization header as a Bearer token to `GET /v1/owner/stats`. Keep the key out of URLs and app builds.

Activity counts include background requests from registered phones. Figures use UTC, and “this week” includes today and the six previous UTC dates. Messages and animated actions have separate counts. New-user and invite event counts begin when this schema is enabled. The owner dashboard groups college users by a private-code fingerprint so the secret codes stay out of stats responses. Stats expose counts without profiles or message content.

### Plan for push and pair storage

1. Add an opt-in Android Firebase Messaging client and an authenticated device-token registry. Keep the existing Worker queues while introducing FCM. Send a wake-up event with a conversation and event ID and fetch the message over the existing authenticated HTTPS channel. The app can queue an overlay with a running companion or post a private Android notification when locked or off. Handle token rotation, deduplicate retries, and keep the existing poll and scheduled job for missed pushes.
2. Keep profiles, discovery, requests, invites, and blocks in the directory Durable Object. Route accepted conversations to a Durable Object keyed by the sorted two account IDs. Store conversation writes, read receipts, expiry, and visit-return state together. Publish a small event to a recipient inbox index so phones can catch up without polling every pair. Check access at the directory before returning content and propagate block changes to the pair and index.
3. Use a durable outbox with replay-safe event IDs for cross-object notifications and reconciliation. Aggregate counts separately from message content. Migrate by backfilling existing conversations with their stable IDs, then shadow-check pair reads and enable routing in a limited rollout. Keep the existing routing available for rollback until read receipts, deletes, and round trips match.
4. Test both phones with the app in the background, a locked screen, unavailable FCM, expired tokens, duplicate and out-of-order delivery, and blocks during an in-flight visit. Measure push-to-render time before reducing poll frequency. Keep the existing companion and busy-screen rules during the rollout.

### Sign in with Google (v10.56)

Google sign-in lets a person keep their username and friends when they change or reset their phone. The app asks
Google (Android Credential Manager) for an ID token; this Worker checks Google's signature, the audience and the expiry,
then links the account to Google's stable account id (`sub`). No email or profile data is stored.

1. In Google Cloud console (APIs & Services › Credentials) create an **OAuth client ID** of type **Web application**
   (its ID is the one the app and Worker use) and one of type **Android** with package `com.combo.monkeycompanion`
   and the SHA-1 of the signing certificate (printed by the CI "Collect APKs" step; for Play builds also the Play
   App Signing SHA-1).
2. Worker: `npx wrangler@4.158.0 secret put GOOGLE_CLIENT_ID` and paste the **web** client ID
   (several IDs can be comma-separated).
3. GitHub › Settings › Secrets and variables › Actions › Variables: `SETTAI_GOOGLE_CLIENT_ID` = the same web client ID.

Routes: `POST /v1/google/link` (signed-in phone links its account) and `POST /v1/google/restore` (a new phone takes
over the linked account; the old phone is signed out). `GET /v1/home` returns `google: true|false`.

### Mobile number and friends from contacts (v10.121)

People can add their mobile number after signing in. The phone turns the number into E.164 form (`+919876543210`)
and sends only its SHA-256 (hex). The Worker keeps `HMAC-SHA256(PHONE_PEPPER, that hash)` in `phone_numbers`, so
the table alone can't be turned back into numbers by guessing. Numbers are not checked by SMS yet (`verified = 0`);
when Firebase phone codes are added, a verified row hides unverified claims of the same number.

With the contacts permission, the app hashes each contact number the same way and posts them to
`POST /v1/contacts/match` (at most 200 per call, 3,000 per account per UTC day, 30 calls a day). The answer lists the
PopPal accounts whose number matched and who left "People who have my number can find me" on, at most 3 per number,
without blocked accounts. The list is not stored; only which accounts matched (handles) is kept for 30 days in
`contact_matches`, so a friend request to a match is allowed even if that person's username search is off.

Routes: `GET /v1/phone` → `{ phone, verified, findable }`; `POST /v1/phone` with `{ hash }` to save, `{ hash: null }`
to remove, `{ findable }` to switch. Until the secret is set these return 503.

```sh
npx wrangler@4.158.0 secret put PHONE_PEPPER   # a random value of 32+ characters; never change it later
```

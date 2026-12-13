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

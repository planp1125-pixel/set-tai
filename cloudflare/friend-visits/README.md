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

Install the same build on two phones. Set your display name from **Home → Friends**, then choose **Invite a friend**. Display names can repeat and can be edited without changing your saved connections. Settai saves the name on the phone first and syncs it when the configured server is reachable. Your Friends list and current avatar are saved on the Worker. Share the link through WhatsApp. Opening the invite in Settai connects the two accounts after setup. An invite works once and expires after 24 hours. Try the three quick messages with one phone on mobile data and the other on Wi-Fi.

Start the floating companion and leave **Floating friend visits** enabled on Home. When both phones have a floating companion running, sending a message starts a round trip. The sender’s character runs off the edge, enters over the friend’s current screen, shows the message, says “Bye!”, and leaves. The server sends the character home after departure. If delivery takes longer than two minutes, the sender’s character returns while the visit stays queued. The floating service delivers over the Android launcher and regular apps with Settai closed. Android Usage Access is optional and helps detect games from other apps. Reading a traveling message in the inbox leaves its floating visit queued. During a detected call, game, or fullscreen activity, the visitor waits at the edge without showing the message. Android can suppress overlays on some protected screens.

## Storage

Use a Worker deployed in your own Cloudflare account for connections that should survive beyond a temporary test. The SQLite-backed Durable Object is available on the Workers Free plan, within its quotas.

The Worker holds messages and invite state in a SQLite-backed Durable Object. An alarm deletes read messages seven days after their first read. For messages that already had a read receipt before this change, the seven days start at migration. The prototype uses device-bound accounts and HTTPS. Use sample text when testing.

```sh
node --test cloudflare/friend-visits/worker.test.mjs
./gradlew :app:testFullDebugUnitTest --tests '*GoldenTraceTest' --tests '*Visit*Test'
```

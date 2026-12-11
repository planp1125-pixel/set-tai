# Friend Visits

Open **Explore → Connect → Friend Visits → Try a sample visit** to see two visitors and step through their messages. The sample runs on one phone without a server.

For a two-phone test, deploy this separate Worker using an authorized Cloudflare account:

```sh
cd cloudflare/friend-visits
npx wrangler@4.158.0 deploy
```

Open the Worker address with `/health` appended to confirm it responds. Enter the base HTTPS address on both phones in **Set up online visits**. Create distinct handles, search for the other handle, send a request, and accept it on the other phone. Tap the friend's character to send a message. Try it with one phone on cellular and the other on Wi-Fi. On a third phone, connect a second friend and confirm their messages open in a separate visit.

The Worker stores friend connections and messages in a SQLite-backed Durable Object. Android polls for visits while Friend Visits is open. Turning on **Visits over other apps** also enables a short preview when the existing Settai overlay is running and the screen is unlocked. Messages wait on the service between visits. The preview uses built-in characters. Private custom characters appear as the default monkey.

Each installation has a private device credential. This prototype has device-bound accounts, recent history, and HTTPS transport. It currently has no account recovery, push delivery while the overlay service is stopped, or end-to-end encryption. Use sample text during testing.

Run the service integration tests with Node.js 24 or later:

```sh
node --test cloudflare/friend-visits/worker.test.mjs
```

Build a side-by-side Android preview from the repo root:

```sh
./gradlew -PsettaiVisitPreview :app:assemblePlayDebug
```

The APK is in `app/build/outputs/apk/play/debug/`. Its package is `com.combo.monkeycompanion.visits`, so the current Settai installation can stay on the phone.

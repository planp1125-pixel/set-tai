import { ownerAppFile, ownerPage } from "./owner-page.mjs";
import { verifyGoogleIdToken, GoogleTokenError } from "./google-auth.mjs";
import { createFcmSender } from "./fcm.mjs";

const handlePattern = /^[a-z0-9_]{3,24}$/;
const tokenPattern = /^[a-f0-9]{64}$/;
const identifier = /^[a-zA-Z0-9_-]{2,40}$/;
const effectPattern = /^[a-z0-9_]{2,40}$/;
const powerPattern = /^[a-z0-9_]{2,40}$/;
const uuidPattern = /^[a-f0-9-]{36}$/;
const minute = 60_000;
const dayMs = 24 * 60 * minute;
const retention = 7 * 24 * 60 * minute;
const inviteLifetime = 24 * 60 * minute;
const invitePattern = /^[a-f0-9]{64}$/;
const quickMessages = new Map([["nudge", "Nudge"], ["heart", "❤️"], ["safe", "Reached safely"], ["smile", "😊"]]);
const actions = new Map([
  ["dance", "💃 Dance"], ["crack", "⚡ Screen crack"], ["hug", "🤗 Hug"], ["kiss", "💋 Kiss"],
  ["party", "🎉 Party"], ["splash", "💦 Splash"], ["power", "✨ Superpower"], ["sleep", "💤 Sleep"],
  ["nudge", "👋 Nudge"]
]);
// v10.69 gifts: the visitor asks "May I show?" first. The body is an optional one-line note (or this default label).
const gifts = new Map([
  ["flower_shower", "🌸 Flower shower"], ["cake", "🎂 Surprise cake"], ["fireworks", "🎆 Fireworks"],
  // v11.0 shared character effects any character can send
  ["kolam", "🪔 Rangoli kolam"], ["fireflies", "🌟 Firefly lights"], ["dragon_fire", "🔥 Dragon fire"], ["ufo_beam", "🛸 UFO beam"],
  // v10.82 proposals (ask-first like gifts; the answer comes back as a normal chat line)
  ["propose_ring", "💍 Ring"], ["propose_rose", "🌹 Red rose"], ["propose_bouquet", "💐 Bouquet"],
  ["propose_fireworks", "🎆 Fireworks heart"], ["propose_balloon", "🎈 Balloon ring"], ["propose_fireflies", "💛 Firefly heart"],
  ["propose_night_heart", "🌙 Night-light heart"], ["propose_spray_heart", "🎨 Spray-paint heart"]
]);
// Non-animated kinds bypass action settings and the 3/min animated limit, and count toward streaks.
// Any other valid effect/action/gift name matching effectPattern is treated as animated without needing a server update.
const nonAnimatedKinds = ["text", "heart", "safe", "smile"];
const nonAnimatedList = nonAnimatedKinds.map(() => "?").join(", ");
const nonAnimatedSet = new Set(nonAnimatedKinds);
const giftNoteLimit = 80;
function formatEffectLabel(kind) {
  const words = kind.split("_").filter(Boolean).map((w) => (w === "ufo" || w === "ai" || w === "dj" ? w.toUpperCase() : w));
  if (!words.length) return "✨ New effect";
  const text = words.join(" ");
  return "✨ " + text[0].toUpperCase() + text.slice(1);
}
const stages = new Set(["in_class", "exam", "free", "sleeping", "eating"]);
const campusPattern = /^[a-z0-9-]{8,32}$/;
const dayAt = (time = Date.now()) => Math.floor(time / dayMs);
// v10.121 contacts: the phone sends SHA-256 (hex) of each number in E.164 form, never the number itself.
const phoneHashPattern = /^[a-f0-9]{64}$/;
const contactBatchMax = 200; // fits the 16 KB request limit; the app sends a big list in parts
const contactDailyHashes = 3000;
const contactMatchLifetime = 30 * dayMs;
const accountsPerNumber = 3;
const ownerStatsRoute = "/v1/owner/stats";
const usageDays = 60;

function htmlPage(body) {
  return new Response(body, {
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "public, max-age=300",
      "Referrer-Policy": "no-referrer",
      "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'",
    },
  });
}

const legalCss = `<style>
  body{font-family:system-ui,-apple-system,sans-serif;max-width:720px;margin:0 auto;padding:28px 20px 60px;background:#16151b;color:#f5f0e8;line-height:1.6}
  h1{font-size:28px;margin:0 0 8px} h2{font-size:18px;margin:28px 0 8px;color:#ff8a8f}
  p,li{color:#d5cedf} a{color:#7ee0c6} .card{background:#23212a;border:1px solid #383444;border-radius:14px;padding:16px 18px;margin:16px 0}
  .muted{color:#9f97ad;font-size:13px}
</style>`;

const privacyPolicyPage = `<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>PopPal Privacy Policy</title>${legalCss}</head><body>
<h1>PopPal Privacy Policy</h1>
<p class="muted">Effective date: December 2026 · Developer: PlanP Labs (planplabs.com)</p>
<div class="card"><strong>Short version:</strong> Your selfie photos never leave your phone. We only store the minimum data needed for your cartoon avatar, friend list, and messages.</div>
<h2>1. Photos &amp; Cartoon Creation</h2>
<p>When you pick a photo in Character Studio, all face tracing runs 100% on your device. Your photo is never uploaded to our servers or shared with third parties. Only the drawn cartoon style (colors, hair style, outfit, and vector shapes) is synced so your friends can see your cartoon character.</p>
<h2>2. Data We Collect</h2>
<ul>
  <li><strong>Account info:</strong> Display name, optional @username, optional Google Sign-In ID (if you choose to link Google), and your cartoon avatar settings.</li>
  <li><strong>Friend Visits &amp; Messages:</strong> Friend connections, messages, gifts/actions, and delivery/read receipts so your friends can visit your screen.</li>
  <li><strong>Mobile number (optional):</strong> If you add your number, we keep only a scrambled code made from it (a keyed hash), not the number itself, so friends who saved your number can find you. You can turn &ldquo;People who have my number can find me&rdquo; off or remove the number in Settings.</li>
  <li><strong>Contacts (only if you allow it):</strong> To show which of your contacts already use PopPal, the app turns each number into a scrambled code on your phone and sends only those codes. Names and numbers never leave your phone. We check the codes and do not store them; we keep only which PopPal accounts matched, for 30 days, so you can send them a friend request.</li>
  <li><strong>Push Notification Token:</strong> A Firebase Cloud Messaging (FCM) device token used solely to wake your phone when a friend sends a message or friend request. Message text is never sent through Firebase.</li>
  <li><strong>Usage counts:</strong> which days your account sent something, and how many of each kind of surprise were sent each day (never the message text). We use this only to see whether PopPal keeps being fun for friends, and remove it after 60 days.</li>
</ul>
<h2>3. How We Use &amp; Protect Data</h2>
<p>All network traffic is encrypted in transit over HTTPS/TLS. Messages are not end-to-end encrypted yet: our server stores them so they can be delivered, and removes them 7 days after they are read. We do not sell your personal data, run third-party ad trackers, or share your messages with advertisers.</p>
<h2>4. Age Requirement</h2>
<p>PopPal is intended for users aged 18 and older.</p>
<h2>5. Account &amp; Data Deletion</h2>
<p>You can delete your account and all associated server data at any time, in the app under Settings &rarr; Delete my account, or see our <a href="/delete-account">Account Deletion page</a>.</p>
<h2>6. Contact</h2>
<p>Questions? Email us at <a href="mailto:planp1125@gmail.com">planp1125@gmail.com</a>.</p>
</body></html>`;

const deleteAccountPage = `<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Delete Your PopPal Account</title>${legalCss}</head><body>
<h1>Delete Your PopPal Account</h1>
<p class="muted">Developer: PlanP Labs (planplabs.com)</p>
<div class="card">
  <strong>Fastest way, inside the app:</strong>
  <p>Open PopPal &rarr; <strong>Settings</strong> &rarr; <strong>Delete my account</strong>. Everything on our server is removed at once.</p>
</div>
<div class="card">
  <strong>Or by email:</strong>
  <p>Email <a href="mailto:planp1125@gmail.com?subject=Delete%20PopPal%20Account">planp1125@gmail.com</a> from your Google Sign-In email (or include your PopPal <strong>@username</strong> and display name) with the subject <strong>Delete PopPal Account</strong>.</p>
</div>
<h2>What Gets Deleted</h2>
<ul>
  <li>Your account profile (display name, @username, Google link, scrambled mobile number, and cartoon avatar data)</li>
  <li>Contact matches made from your account</li>
  <li>All friend connections and pending friend requests</li>
  <li>All stored messages, gifts/visits, and push notification tokens</li>
</ul>
<p>Photos you used in Character Studio are stored only on your device and are removed automatically when you clear app data or uninstall PopPal.</p>
<h2>Timeline</h2>
<p>Deleting in the app is immediate. Email requests are processed within <strong>7 days</strong>, and all server records are permanently removed with no retention period.</p>
</body></html>`;

function json(value, status = 200) {
  return Response.json(value, { status, headers: { "Cache-Control": "no-store" } });
}

class RequestError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function requireValue(condition, status, message) {
  if (!condition) throw new RequestError(status, message);
}

function validAppearance(appearance) {
  try { return JSON.parse(appearance)?.facePortraitBase64 === ""; }
  catch { return false; }
}

async function tokenHash(token) {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token));
  return Array.from(new Uint8Array(bytes), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

async function ownerAuthorized(authorization, key) {
  const token = authorization?.match(/^Bearer ([\x21-\x7e]{32,128})$/)?.[1];
  if (!token || typeof key !== "string" || key.length < 32) return false;
  const [actual, expected] = await Promise.all([tokenHash(token), tokenHash(key)]);
  let difference = 0;
  for (let i = 0; i < expected.length; i++) difference |= actual.charCodeAt(i) ^ expected.charCodeAt(i);
  return difference === 0;
}

async function readJson(request) {
  requireValue(request.body, 400, "A JSON body is required.");
  const reader = request.body.getReader();
  const decoder = new TextDecoder("utf-8", { fatal: true });
  let size = 0;
  let text = "";
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > 16_384) {
        await reader.cancel();
        throw new RequestError(413, "That request is too large.");
      }
      text += decoder.decode(value, { stream: true });
    }
    const body = JSON.parse(text + decoder.decode());
    requireValue(body && typeof body === "object" && !Array.isArray(body), 400, "Expected a JSON object.");
    return body;
  } catch (error) {
    if (error instanceof RequestError) throw error;
    throw new RequestError(400, "Invalid JSON.");
  }
}

const invitationPage = `<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<title>PopPal friend invite</title>
<h1>PopPal friend invite</h1>
<p><a id="open" hidden>Open in PopPal</a></p>
<p>If the app does not open, copy this code into Friend Visits.</p>
<code id="code"></code>
<script>
const code = location.hash.slice(1);
if (/^[a-f0-9]{64}$/.test(code)) {
  const open = document.getElementById("open");
  open.href = "settai-visit://invite/" + code;
  open.hidden = false;
  document.getElementById("code").textContent = code;
} else {
  document.getElementById("code").textContent = "Invalid invite";
}
</script></html>`;

function assetLinks(config) {
  try {
    const associations = typeof config === "string" ? JSON.parse(config) : config;
    if (!Array.isArray(associations)) return [];
    return associations.filter(({ package_name, sha256_cert_fingerprints }) =>
      typeof package_name === "string" && /^[a-zA-Z0-9_.]+$/.test(package_name) &&
      Array.isArray(sha256_cert_fingerprints) && sha256_cert_fingerprints.length > 0 &&
      sha256_cert_fingerprints.every((value) => typeof value === "string" && /^([a-fA-F0-9]{2}:){31}[a-fA-F0-9]{2}$/.test(value))
    ).map(({ package_name, sha256_cert_fingerprints }) => ({
      relation: ["delegate_permission/common.handle_all_urls"],
      target: { namespace: "android_app", package_name, sha256_cert_fingerprints }
    }));
  } catch {
    return [];
  }
}

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (request.method === "GET" && path === "/health") return json({ service: "settai-friend-visits" });
    if (request.method === "GET" && path === "/privacy") return htmlPage(privacyPolicyPage);
    if (request.method === "GET" && path === "/delete-account") return htmlPage(deleteAccountPage);
    if (request.method === "GET" && path === "/.well-known/assetlinks.json") {
      return json(assetLinks(env.ANDROID_APP_LINKS));
    }
    if (request.method === "GET" && path === "/invite") {
      return new Response(invitationPage, { headers: {
        "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store",
        "Referrer-Policy": "no-referrer",
        "Content-Security-Policy": "default-src 'none'; script-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'"
      } });
    }
    if (request.method === "GET" && path === "/owner") return ownerPage();
    if (request.method === "GET" && path.startsWith("/owner/")) {
      const file = ownerAppFile(path);
      if (file) return file;
    }
    if (path === ownerStatsRoute &&
        !(await ownerAuthorized(request.headers.get("Authorization"), env.OWNER_STATS_KEY))) {
      return json({ error: "Owner key required." }, 401);
    }
    if (!path.startsWith("/v1/")) {
      return json({ error: "Unknown route." }, 404);
    }
    return env.VISITS.get(env.VISITS.idFromName("friend-visits")).fetch(request);
  }
};

export class Visits {
  constructor(state, env = {}) {
    this.storage = state.storage;
    this.sql = state.storage.sql;
    this.ownerKey = env.OWNER_STATS_KEY;
    // v10.56 Google sign-in: GOOGLE_CLIENT_ID = the OAuth *web* client ID(s) the app asks tokens for (comma-separated)
    this.googleClientIds = String(env.GOOGLE_CLIENT_ID ?? "").split(",").map((v) => v.trim()).filter(Boolean);
    this.verifyGoogle = env.verifyGoogle ?? ((token) => verifyGoogleIdToken(token, this.googleClientIds));
    this.sendPush = env.sendPush ?? createFcmSender(env.FCM_SERVICE_ACCOUNT);
    // v10.121 phone numbers: PHONE_PEPPER is a Worker secret. The phone sends SHA-256 of the number; the server keeps only
    // HMAC(PHONE_PEPPER, that hash), so a copy of the database alone can't be turned back into numbers by guessing.
    this.phonePepper = typeof env.PHONE_PEPPER === "string" && env.PHONE_PEPPER.length >= 16 ? env.PHONE_PEPPER : null;
    this.waitUntil = typeof state.waitUntil === "function" ? state.waitUntil.bind(state) : null;
    this.sql.exec(`
      CREATE TABLE IF NOT EXISTS profiles (
        handle TEXT PRIMARY KEY, token_hash TEXT NOT NULL UNIQUE, character TEXT NOT NULL
      );
      CREATE TABLE IF NOT EXISTS links (
        low TEXT NOT NULL, high TEXT NOT NULL, sender TEXT NOT NULL, accepted INTEGER NOT NULL DEFAULT 0,
        PRIMARY KEY (low, high)
      );
      CREATE INDEX IF NOT EXISTS links_high ON links(high);
      CREATE TABLE IF NOT EXISTS messages (
        id INTEGER PRIMARY KEY AUTOINCREMENT, sender TEXT NOT NULL, recipient TEXT NOT NULL,
        character TEXT NOT NULL, body TEXT NOT NULL, nonce TEXT NOT NULL, sent INTEGER NOT NULL,
        UNIQUE (sender, nonce)
      );
      CREATE INDEX IF NOT EXISTS messages_delivery ON messages(recipient, sender, id);
      CREATE TABLE IF NOT EXISTS reads (
        owner TEXT NOT NULL, peer TEXT NOT NULL, message_id INTEGER NOT NULL, PRIMARY KEY (owner, peer)
      );
      CREATE TABLE IF NOT EXISTS invites (
        digest TEXT PRIMARY KEY, owner TEXT NOT NULL, expires INTEGER NOT NULL, redeemed_by TEXT
      );
      CREATE INDEX IF NOT EXISTS invites_expiry ON invites(expires);
      CREATE TABLE IF NOT EXISTS limits (
        scope TEXT NOT NULL, subject TEXT NOT NULL, slot INTEGER NOT NULL, count INTEGER NOT NULL,
        PRIMARY KEY (scope, subject)
      );
      CREATE TABLE IF NOT EXISTS action_settings (owner TEXT PRIMARY KEY, mode TEXT NOT NULL, chosen TEXT NOT NULL);
      CREATE INDEX IF NOT EXISTS messages_sender ON messages(sender, id);
      CREATE TABLE IF NOT EXISTS friend_requests (
        id INTEGER PRIMARY KEY AUTOINCREMENT, sender TEXT NOT NULL, recipient TEXT NOT NULL,
        sent INTEGER NOT NULL, state TEXT NOT NULL DEFAULT 'pending', decided INTEGER
      );
      CREATE UNIQUE INDEX IF NOT EXISTS one_pending_request ON friend_requests(sender, recipient) WHERE state = 'pending';
      CREATE INDEX IF NOT EXISTS requests_recipient ON friend_requests(recipient, state, id);
      CREATE INDEX IF NOT EXISTS requests_sender ON friend_requests(sender, sent);
      CREATE TABLE IF NOT EXISTS blocks (
        owner TEXT NOT NULL, peer TEXT NOT NULL, PRIMARY KEY(owner, peer)
      );
      CREATE TABLE IF NOT EXISTS reports (
        reporter TEXT NOT NULL, peer TEXT NOT NULL, day INTEGER NOT NULL, reason TEXT NOT NULL,
        PRIMARY KEY(reporter, peer, day)
      );
      CREATE TABLE IF NOT EXISTS pair_days (
        low TEXT NOT NULL, high TEXT NOT NULL, day INTEGER NOT NULL, mask INTEGER NOT NULL,
        PRIMARY KEY(low, high, day)
      );
      CREATE TABLE IF NOT EXISTS google_accounts (
        sub TEXT PRIMARY KEY, handle TEXT NOT NULL UNIQUE, linked INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS invite_counts (
        day INTEGER PRIMARY KEY, created INTEGER NOT NULL DEFAULT 0, used INTEGER NOT NULL DEFAULT 0
      );
      CREATE TABLE IF NOT EXISTS push_tokens (
        handle TEXT PRIMARY KEY, token TEXT NOT NULL, updated INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS phone_numbers (
        handle TEXT PRIMARY KEY, phone_key TEXT NOT NULL, verified INTEGER NOT NULL DEFAULT 0,
        findable INTEGER NOT NULL DEFAULT 1, updated INTEGER NOT NULL
      );
      CREATE INDEX IF NOT EXISTS phone_lookup ON phone_numbers(phone_key, findable);
      CREATE TABLE IF NOT EXISTS contact_matches (
        owner TEXT NOT NULL, peer TEXT NOT NULL, matched INTEGER NOT NULL, PRIMARY KEY(owner, peer)
      );
      -- v10.124 usage counts for the owner page (never message text). Rows older than 60 days are removed.
      CREATE TABLE IF NOT EXISTS send_days (handle TEXT NOT NULL, day INTEGER NOT NULL, PRIMARY KEY(handle, day));
      CREATE INDEX IF NOT EXISTS send_days_day ON send_days(day);
      CREATE TABLE IF NOT EXISTS pair_send_days (
        low TEXT NOT NULL, high TEXT NOT NULL, day INTEGER NOT NULL, PRIMARY KEY(low, high, day)
      );
      CREATE INDEX IF NOT EXISTS pair_send_days_day ON pair_send_days(day);
      CREATE TABLE IF NOT EXISTS kind_days (day INTEGER NOT NULL, kind TEXT NOT NULL, sends INTEGER NOT NULL,
        PRIMARY KEY(day, kind));
      CREATE TABLE IF NOT EXISTS deleted_days (day INTEGER PRIMARY KEY, accounts INTEGER NOT NULL);
    `);
    // Existing visits have a read cursor but no timestamp. Give those messages seven days from migration.
    const columns = new Set(this.rows("PRAGMA table_info(messages)").map(({ name }) => name));
    this.storage.transactionSync(() => {
      const profileColumns = new Set(this.rows("PRAGMA table_info(profiles)").map(({ name }) => name));
      if (!profileColumns.has("display_name")) this.sql.exec("ALTER TABLE profiles ADD COLUMN display_name TEXT");
      if (!profileColumns.has("appearance")) this.sql.exec("ALTER TABLE profiles ADD COLUMN appearance TEXT");
      if (!profileColumns.has("wardrobe")) this.sql.exec("ALTER TABLE profiles ADD COLUMN wardrobe TEXT");
      if (!profileColumns.has("username")) this.sql.exec("ALTER TABLE profiles ADD COLUMN username TEXT");
      if (!profileColumns.has("discoverable")) this.sql.exec("ALTER TABLE profiles ADD COLUMN discoverable INTEGER NOT NULL DEFAULT 0");
      if (!profileColumns.has("college")) this.sql.exec("ALTER TABLE profiles ADD COLUMN college TEXT");
      if (!profileColumns.has("status")) this.sql.exec("ALTER TABLE profiles ADD COLUMN status TEXT");
      if (!profileColumns.has("created_at")) this.sql.exec("ALTER TABLE profiles ADD COLUMN created_at INTEGER");
      if (!profileColumns.has("active_at")) this.sql.exec("ALTER TABLE profiles ADD COLUMN active_at INTEGER");
      if (!columns.has("journey")) this.sql.exec("ALTER TABLE messages ADD COLUMN journey INTEGER NOT NULL DEFAULT 0");
      if (!columns.has("returned_at")) this.sql.exec("ALTER TABLE messages ADD COLUMN returned_at INTEGER");
      if (!columns.has("kind")) this.sql.exec("ALTER TABLE messages ADD COLUMN kind TEXT NOT NULL DEFAULT 'text'");
      if (!columns.has("appearance")) this.sql.exec("ALTER TABLE messages ADD COLUMN appearance TEXT");
      if (!columns.has("wardrobe")) this.sql.exec("ALTER TABLE messages ADD COLUMN wardrobe TEXT");
      if (!columns.has("power")) this.sql.exec("ALTER TABLE messages ADD COLUMN power TEXT");
      if (!columns.has("read_at")) {
        this.sql.exec("ALTER TABLE messages ADD COLUMN read_at INTEGER");
        this.sql.exec(`UPDATE messages SET read_at = ? WHERE EXISTS (
          SELECT 1 FROM reads r WHERE r.owner = messages.recipient AND r.peer = messages.sender AND r.message_id >= messages.id
        )`, Date.now());
      }
      if (!this.rows("PRAGMA table_info(message_receipts)").length) {
        this.sql.exec(`
          CREATE TABLE message_receipts (
            revision INTEGER PRIMARY KEY AUTOINCREMENT,
            message_id INTEGER NOT NULL UNIQUE,
            sender TEXT NOT NULL
          );
          CREATE INDEX receipts_sender ON message_receipts(sender, revision);
          INSERT INTO message_receipts (message_id, sender) SELECT id, sender FROM messages WHERE read_at IS NOT NULL;
        `);
      }
    });
    this.sql.exec("CREATE INDEX IF NOT EXISTS messages_expiry ON messages(read_at) WHERE read_at IS NOT NULL");
    this.sql.exec("CREATE UNIQUE INDEX IF NOT EXISTS unique_username ON profiles(username)");
    this.sql.exec("CREATE INDEX IF NOT EXISTS visible_college ON profiles(college, discoverable)");
    this.sql.exec("CREATE INDEX IF NOT EXISTS messages_sent ON messages(sent)");
  }

  async scheduleCleanup() {
    const [message] = this.rows("SELECT MIN(read_at) AS first FROM messages WHERE read_at IS NOT NULL");
    const [invite] = this.rows("SELECT MIN(expires) AS first FROM invites");
    const next = Math.min(message.first == null ? Infinity : message.first + retention, invite.first ?? Infinity);
    if (!Number.isFinite(next)) return;
    const current = await this.storage.getAlarm();
    if (current == null || next < current) await this.storage.setAlarm(Math.max(next, Date.now()));
  }

  async alarm() {
    const now = Date.now();
    this.storage.transactionSync(() => {
      this.sql.exec("DELETE FROM message_receipts WHERE message_id IN (SELECT id FROM messages WHERE read_at <= ?)", now - retention);
      this.sql.exec("DELETE FROM messages WHERE read_at <= ?", now - retention);
    });
    this.sql.exec("DELETE FROM invites WHERE expires <= ?", now);
    this.sql.exec("DELETE FROM contact_matches WHERE matched <= ?", now - contactMatchLifetime);
    this.pruneUsage();
    await this.scheduleCleanup();
  }

  rows(query, ...params) {
    return this.sql.exec(query, ...params).toArray();
  }

  limit(scope, subject, max, period) {
    const slot = Math.floor(Date.now() / period);
    const [row] = this.rows(`
      INSERT INTO limits VALUES (?, ?, ?, 1) ON CONFLICT(scope, subject) DO UPDATE
      SET count = CASE WHEN limits.slot = excluded.slot THEN limits.count + 1 ELSE 1 END,
          slot = excluded.slot RETURNING count
    `, scope, subject, slot);
    requireValue(row.count <= max, 429, "Too many attempts. Try again later.");
  }

  /** Like [limit], but one call can use [amount] of the allowance (contacts count every number sent). */
  limitBy(scope, subject, amount, max, period) {
    const slot = Math.floor(Date.now() / period);
    const [current] = this.rows("SELECT slot, count FROM limits WHERE scope = ? AND subject = ?", scope, subject);
    const used = current && current.slot === slot ? current.count : 0;
    requireValue(used + amount <= max, 429, "You've checked a lot of contacts today. Try again tomorrow.");
    this.sql.exec(`INSERT INTO limits VALUES (?, ?, ?, ?) ON CONFLICT(scope, subject) DO UPDATE
      SET count = excluded.count, slot = excluded.slot`, scope, subject, slot, used + amount);
  }

  profile(handle) {
    return this.rows(`SELECT handle, character, COALESCE(display_name, handle) AS display_name, appearance, wardrobe, username, status
      FROM profiles WHERE handle = ?`, handle)[0];
  }

  displayName(value) {
    const normalized = typeof value === "string" ? value.trim() : "";
    requireValue(normalized.length >= 2 && normalized.length <= 32 && !/[\p{Cc}\u202A-\u202E\u2066-\u2069]/u.test(normalized),
      400, "Enter a display name with 2–32 characters.");
    return normalized;
  }

  avatar(body) {
    const { character, appearance = null, wardrobe = null } = body;
    requireValue(typeof character === "string" && identifier.test(character), 400, "Invalid character.");
    requireValue(appearance == null || (typeof appearance === "string" && appearance.length <= 6000 && validAppearance(appearance)),
      400, "Invalid character appearance.");
    requireValue(wardrobe == null || (typeof wardrobe === "string" && wardrobe.length <= 300), 400, "Invalid wardrobe.");
    return { character, appearance, wardrobe };
  }

  // ---- v10.56 Google sign-in: link this account, or bring it back on a new phone ----
  async googleClaims(body) {
    requireValue(typeof body.id_token === "string", 400, "A Google sign-in token is required.");
    try {
      return await this.verifyGoogle(body.id_token);
    } catch (error) {
      if (error instanceof GoogleTokenError) throw new RequestError(401, "Google sign-in couldn’t be verified. Try again.");
      throw error;
    }
  }

  googleLinked(me) {
    return this.rows("SELECT 1 FROM google_accounts WHERE handle = ?", me).length > 0;
  }

  async linkGoogle(me, body) {
    this.limit("google", me, 10, 60 * minute);
    const { sub } = await this.googleClaims(body);
    const [owner] = this.rows("SELECT handle FROM google_accounts WHERE sub = ?", sub);
    requireValue(!owner || owner.handle === me, 409, "This Google account is already linked to another PopPal account.");
    this.storage.transactionSync(() => {
      this.sql.exec("DELETE FROM google_accounts WHERE handle = ?", me);
      this.sql.exec("INSERT INTO google_accounts (sub, handle, linked) VALUES (?, ?, ?)", sub, me, Date.now());
    });
    return { profile: this.profile(me), google: true };
  }

  /** A new phone signs in with Google: the linked account moves to this phone (the old phone is signed out). */
  async restoreWithGoogle(hash, body, ip) {
    this.limit("google-restore", ip, 20, 60 * minute);
    const { sub } = await this.googleClaims(body);
    const [link] = this.rows("SELECT handle FROM google_accounts WHERE sub = ?", sub);
    requireValue(link, 404, "No PopPal account is linked to this Google account yet.");
    const [current] = this.rows("SELECT handle FROM profiles WHERE token_hash = ?", hash);
    requireValue(!current || current.handle === link.handle, 409, "This phone already has a different PopPal account.");
    this.sql.exec("UPDATE profiles SET token_hash = ?, active_at = ? WHERE handle = ?", hash, Date.now(), link.handle);
    this.sql.exec("DELETE FROM push_tokens WHERE handle = ?", link.handle);
    return { profile: this.profile(link.handle), google: true };
  }

  // ---- v10.121 phone numbers and contact matching ----
  async phoneKey(hash) {
    requireValue(this.phonePepper, 503, "Phone numbers aren't set up on this server yet.");
    if (!this.phoneHmac) {
      this.phoneHmac = await crypto.subtle.importKey("raw", new TextEncoder().encode(this.phonePepper),
        { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    }
    const mac = await crypto.subtle.sign("HMAC", this.phoneHmac, new TextEncoder().encode(hash));
    return Array.from(new Uint8Array(mac), (byte) => byte.toString(16).padStart(2, "0")).join("");
  }

  phoneSettings(me) {
    const [row] = this.rows("SELECT verified, findable FROM phone_numbers WHERE handle = ?", me);
    return { phone: row != null, verified: row?.verified === 1, findable: row ? row.findable === 1 : true };
  }

  /** {hash} saves the number (unverified for now; SMS codes can set verified later), {hash: null} removes it,
   *  {findable} turns "people who have my number can find me" on or off. */
  async savePhone(me, body) {
    const findable = body.findable === undefined ? undefined : body.findable;
    requireValue(findable === undefined || typeof findable === "boolean", 400, "Choose whether people can find you by number.");
    if (body.hash === null) {
      this.sql.exec("DELETE FROM phone_numbers WHERE handle = ?", me);
      return this.phoneSettings(me);
    }
    if (body.hash !== undefined) {
      requireValue(typeof body.hash === "string" && phoneHashPattern.test(body.hash), 400, "Invalid phone number.");
      this.limit("phone-change", me, 5, dayMs);
      const key = await this.phoneKey(body.hash);
      const [current] = this.rows("SELECT phone_key, findable FROM phone_numbers WHERE handle = ?", me);
      if (current?.phone_key !== key) {
        this.sql.exec(`INSERT INTO phone_numbers (handle, phone_key, verified, findable, updated) VALUES (?, ?, 0, ?, ?)
          ON CONFLICT(handle) DO UPDATE SET phone_key = excluded.phone_key, verified = 0, findable = excluded.findable,
          updated = excluded.updated`, me, key, (findable ?? (current ? current.findable === 1 : true)) ? 1 : 0, Date.now());
        return this.phoneSettings(me);
      }
    }
    if (findable !== undefined) {
      this.sql.exec("UPDATE phone_numbers SET findable = ?, updated = ? WHERE handle = ?", findable ? 1 : 0, Date.now(), me);
    }
    return this.phoneSettings(me);
  }

  /** The phone sends hashed contact numbers; the answer says which belong to PopPal accounts. The list itself is not kept:
   *  only who matched whom (handles), for 30 days, so a friend request to a match is allowed. */
  async matchContacts(me, body) {
    const hashes = Array.isArray(body.hashes) ? [...new Set(body.hashes)] : null;
    requireValue(hashes && hashes.length <= contactBatchMax && hashes.every((h) => typeof h === "string" && phoneHashPattern.test(h)),
      400, `Send up to ${contactBatchMax} contact numbers at a time.`);
    if (!hashes.length) return { matches: [] };
    requireValue(this.phonePepper, 503, "Phone numbers aren't set up on this server yet.");
    this.limit("contacts-match", me, 30, dayMs);
    this.limitBy("contacts-hashes", me, hashes.length, contactDailyHashes, dayMs);
    const byKey = new Map();
    for (const hash of hashes) byKey.set(await this.phoneKey(hash), hash);
    const keys = [...byKey.keys()];
    const found = [];
    for (let i = 0; i < keys.length; i += 100) {
      const part = keys.slice(i, i + 100);
      found.push(...this.rows(`SELECT handle, phone_key, verified FROM phone_numbers
        WHERE findable = 1 AND handle <> ? AND phone_key IN (${part.map(() => "?").join(", ")})`, me, ...part));
    }
    const perKey = new Map();
    for (const row of found) {
      if (this.blocked(me, row.handle)) continue;
      const list = perKey.get(row.phone_key) ?? [];
      list.push(row);
      perKey.set(row.phone_key, list);
    }
    const now = Date.now();
    const matches = [];
    for (const [key, list] of perKey) {
      // once someone has proved the number with an SMS code, only they show for it
      const trusted = list.some((r) => r.verified === 1) ? list.filter((r) => r.verified === 1) : list;
      for (const row of trusted.slice(0, accountsPerNumber)) {
        const profile = this.publicProfile(row.handle);
        if (!profile) continue;
        this.sql.exec(`INSERT INTO contact_matches (owner, peer, matched) VALUES (?, ?, ?)
          ON CONFLICT(owner, peer) DO UPDATE SET matched = excluded.matched`, me, row.handle, now);
        matches.push({ hash: byKey.get(key), verified: row.verified === 1, profile });
      }
    }
    return { matches };
  }

  contactMatched(me, peer) {
    return this.rows("SELECT 1 FROM contact_matches WHERE owner = ? AND peer = ? AND matched > ?",
      me, peer, Date.now() - contactMatchLifetime).length > 0;
  }

  savePushToken(me, body) {
    requireValue(typeof body.token === "string" && body.token.length <= 512, 400, "Invalid push token.");
    const token = body.token.trim();
    if (!token) {
      this.sql.exec("DELETE FROM push_tokens WHERE handle = ?", me);
      return { registered: false };
    }
    this.sql.exec(`INSERT INTO push_tokens (handle, token, updated) VALUES (?, ?, ?)
      ON CONFLICT(handle) DO UPDATE SET token = excluded.token, updated = excluded.updated`, me, token, Date.now());
    return { registered: true };
  }

  queuePush(recipient, data) {
    if (!this.sendPush) return;
    const [row] = this.rows("SELECT token FROM push_tokens WHERE handle = ?", recipient);
    if (!row?.token) return;
    const token = row.token;
    const task = Promise.resolve()
      .then(() => this.sendPush(token, data))
      .then((result) => {
        if (result?.unregistered) {
          this.sql.exec("DELETE FROM push_tokens WHERE handle = ? AND token = ?", recipient, token);
        }
      })
      .catch(() => {});
    if (this.waitUntil) this.waitUntil(task);
  }

  register(hash, body, ip) {
    const { character, appearance, wardrobe } = this.avatar(body);
    const displayName = body.display_name == null ? null : this.displayName(body.display_name);
    const handle = displayName == null ? body.handle : "friend_" + crypto.randomUUID().replaceAll("-", "").slice(0, 17);
    requireValue(typeof handle === "string" && handlePattern.test(handle), 400, "Use 3–24 letters, numbers or underscores for your handle.");
    const [previous] = this.rows("SELECT handle FROM profiles WHERE token_hash = ?", hash);
    if (previous) return { profile: this.profile(previous.handle) };
    this.limit("register", ip, 12, 60 * minute);
    requireValue(!this.profile(handle), 409, "That handle is taken.");
    const now = Date.now();
    this.sql.exec("INSERT INTO profiles (handle, token_hash, character, display_name, appearance, wardrobe, created_at, active_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
      handle, hash, character, displayName, appearance, wardrobe, now, now);
    return { profile: this.profile(handle) };
  }

  updateProfile(me, body) {
    const name = body.display_name === undefined ? null : this.displayName(body.display_name);
    const avatar = body.character === undefined ? null : this.avatar(body);
    requireValue(name != null || avatar != null, 400, "No profile changes to save.");
    if (name != null) this.sql.exec("UPDATE profiles SET display_name = ? WHERE handle = ?", name, me);
    if (avatar != null) this.sql.exec("UPDATE profiles SET character = ?, appearance = ?, wardrobe = ? WHERE handle = ?",
      avatar.character, avatar.appearance, avatar.wardrobe, me);
    return { profile: this.profile(me) };
  }

  peers(me) {
    return this.rows(`
      SELECT p.handle, p.character, COALESCE(p.display_name, p.handle) AS display_name, p.appearance, p.wardrobe, p.status, p.username,
        recent.body AS preview, recent.sent AS preview_at,
        (SELECT COUNT(*) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle AND m.read_at IS NULL) AS unread,
        (SELECT MAX(m.id) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle AND m.read_at IS NULL) AS latest
      FROM links l JOIN profiles p ON p.handle = CASE WHEN l.low = ? THEN l.high ELSE l.low END
      LEFT JOIN messages recent ON recent.id = (
        SELECT m.id FROM messages m WHERE m.recipient = ? AND m.sender = p.handle ORDER BY m.id DESC LIMIT 1
      )
      WHERE l.accepted = 1 AND (l.low = ? OR l.high = ?)
      ORDER BY recent.id DESC, display_name COLLATE NOCASE, p.handle
    `, me, me, me, me, me, me).map(peer => ({ ...peer, ...this.streak(me, peer.handle) }));
  }

  link(me, peer) {
    const [low, high] = [me, peer].sort();
    return this.rows("SELECT * FROM links WHERE low = ? AND high = ?", low, high)[0];
  }

  blocked(me, peer) {
    return this.rows("SELECT 1 FROM blocks WHERE (owner = ? AND peer = ?) OR (owner = ? AND peer = ?)",
      me, peer, peer, me).length > 0;
  }

  publicProfile(handle) {
    const row = this.profile(handle);
    if (!row) return null;
    const { character, display_name, username } = row;
    let appearance = null;
    if (row.appearance) {
      const spec = JSON.parse(row.appearance);
      const safe = { facePortraitBase64: "" };
      for (const color of ["skinColor", "hairColor", "outfitColor", "accentColor", "pantsColor"]) {
        if (Number.isInteger(spec[color])) safe[color] = spec[color];
      }
      // v10.123.1: the whole drawing (face shape, beard, traced hair, body size), still without the name or personality
      for (const str of ["gender", "ageGroup", "hairStyle", "facialHair", "outfitStyle", "bodyBuild", "faceMode", "lookShapes",
        "faceMesh", "faceShape", "eyeStyle", "moustacheShape", "beardStyle", "beardTone", "hairTrace", "flightStyle"]) {
        if (typeof spec[str] === "string" && spec[str].length <= 4500) safe[str] = spec[str];
      }
      for (const num of ["bodyWidthScale", "heightScale", "shoulderScale", "companionScale", "faceOffsetX", "faceOffsetY", "faceZoomScale"]) {
        if (Number.isFinite(spec[num])) safe[num] = spec[num];
      }
      for (const flag of ["glasses", "darkLenses", "hairBow", "jasmine", "wings", "cape", "hasBindi", "cheekStubble", "ownMoustache"]) {
        if (typeof spec[flag] === "boolean") safe[flag] = spec[flag];
      }
      appearance = JSON.stringify(safe);
    }
    // v10.123.1: the outfit switches too (hat, cape...), so a request shows what the sender really wears
    return { handle, character, display_name, username, appearance, wardrobe: row.wardrobe ?? null };
  }

  discovery(me) {
    const [row] = this.rows("SELECT username, discoverable, college FROM profiles WHERE handle = ?", me);
    return { username: row.username, discoverable: row.discoverable === 1, has_college: row.college != null };
  }

  async saveDiscovery(me, body) {
    const username = typeof body.username === "string" ? body.username.trim().toLowerCase() : "";
    requireValue(username === "" || handlePattern.test(username), 400, "Use 3–24 letters, numbers, or underscores for your username.");
    requireValue(typeof body.discoverable === "boolean", 400, "Choose who can find you.");
    requireValue(!body.discoverable || username, 400, "Choose a username before turning on discovery.");
    let college;
    if (body.college_code !== undefined) {
      const code = typeof body.college_code === "string" ? body.college_code.trim().toLowerCase() : null;
      requireValue(code != null && (code === "" || campusPattern.test(code)), 400, "Use 8–32 letters, numbers, or hyphens for the college code.");
      college = code ? await tokenHash("settai-college:" + code) : null;
    }
    const [current] = this.rows("SELECT username, college FROM profiles WHERE handle = ?", me);
    requireValue(!username || !this.rows("SELECT 1 FROM profiles WHERE username = ? AND handle <> ?", username, me).length,
      409, "That username is taken.");
    if (college != null && college !== current.college) this.limit("college-change", me, 3, dayMs);
    this.sql.exec("UPDATE profiles SET username = ?, discoverable = ?, college = ? WHERE handle = ?",
      username || null, body.discoverable ? 1 : 0, college === undefined ? current.college : college, me);
    return this.discovery(me);
  }

  findUser(me, value) {
    const username = value?.trim().toLowerCase();
    requireValue(username && handlePattern.test(username), 400, "Enter an exact username.");
    this.limit("username-search", me, 40, minute);
    const [row] = this.rows("SELECT handle FROM profiles WHERE username = ? AND discoverable = 1 AND handle <> ?", username, me);
    return row && !this.blocked(me, row.handle) ? this.publicProfile(row.handle) : null;
  }

  college(me) {
    const [row] = this.rows("SELECT college, discoverable FROM profiles WHERE handle = ?", me);
    if (!row.college || !row.discoverable) return [];
    return this.rows(`
      SELECT p.handle FROM profiles p WHERE p.college = ? AND p.discoverable = 1 AND p.handle <> ?
        AND NOT EXISTS (SELECT 1 FROM blocks b WHERE (b.owner = ? AND b.peer = p.handle) OR (b.owner = p.handle AND b.peer = ?))
      ORDER BY p.username LIMIT 30
    `, row.college, me, me, me).map(p => this.publicProfile(p.handle));
  }

  requests(me) {
    const pending = this.rows(`
      SELECT id, sender, recipient FROM friend_requests
      WHERE state = 'pending' AND (sender = ? OR recipient = ?) ORDER BY id DESC
    `, me, me);
    return { requests: pending.map(r => ({
      id: r.id, incoming: r.recipient === me, profile: this.publicProfile(r.recipient === me ? r.sender : r.recipient)
    })) };
  }

  acceptedRequests(me) {
    const since = Date.now() - 7 * dayMs;
    const accepted = this.rows(`
      SELECT r.id, r.recipient, r.decided FROM friend_requests r
      JOIN links l ON l.low = MIN(r.sender, r.recipient) AND l.high = MAX(r.sender, r.recipient)
      WHERE r.sender = ? AND r.state = 'accepted' AND r.decided >= ? AND l.accepted = 1
      ORDER BY r.decided DESC, r.id DESC LIMIT 100
    `, me, since);
    return { accepted: accepted.filter(r => !this.blocked(me, r.recipient)).map(r => ({
      id: r.id, profile: this.publicProfile(r.recipient), accepted_at: r.decided
    })) };
  }

  requestFriend(me, peer) {
    requireValue(typeof peer === "string" && handlePattern.test(peer) && peer !== me, 400, "Choose another account.");
    const [target] = this.rows("SELECT discoverable FROM profiles WHERE handle = ?", peer);
    // v10.121: someone found in your contacts can get a request even if their username search is off
    requireValue(target && (target.discoverable || this.contactMatched(me, peer)) && !this.blocked(me, peer), 404,
      "This account is unavailable for requests.");
    if (this.link(me, peer)?.accepted === 1) return { connected: true };
    const [pending] = this.rows(`SELECT id, sender FROM friend_requests WHERE state = 'pending'
      AND ((sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?))`, me, peer, peer, me);
    if (pending) return { id: pending.id, incoming: pending.sender !== me };
    const now = Date.now();
    const [recent] = this.rows(`SELECT 1 FROM friend_requests WHERE sender = ? AND recipient = ?
      AND state = 'declined' AND decided > ? LIMIT 1`, me, peer, now - 7 * dayMs);
    requireValue(!recent, 429, "Please wait before requesting this person again.");
    this.limit("friend-request", me, 10, dayMs);
    const [created] = this.rows("INSERT INTO friend_requests (sender, recipient, sent) VALUES (?, ?, ?) RETURNING id",
      me, peer, now);
    this.queuePush(peer, { type: "request", peer: me, id: String(created.id) });
    return { id: created.id, incoming: false };
  }

  respondFriend(me, { id, accept }) {
    requireValue(Number.isSafeInteger(id) && id > 0 && typeof accept === "boolean", 400, "Invalid request response.");
    return this.storage.transactionSync(() => {
      const [request] = this.rows("SELECT sender, state FROM friend_requests WHERE id = ? AND recipient = ?", id, me);
      requireValue(request && !this.blocked(me, request.sender), 404, "This request is unavailable.");
      const state = accept ? "accepted" : "declined";
      if (request.state === state) return { state };
      requireValue(request.state === "pending", 409, "This request was already handled.");
      if (accept) {
        const [low, high] = [me, request.sender].sort();
        this.sql.exec("INSERT INTO links VALUES (?, ?, ?, 1) ON CONFLICT(low, high) DO UPDATE SET accepted = 1",
          low, high, request.sender);
      }
      this.sql.exec("UPDATE friend_requests SET state = ?, decided = ? WHERE id = ?", state, Date.now(), id);
      if (accept) {
        this.queuePush(request.sender, { type: "request_accepted", peer: me, id: String(id) });
      }
      return { state };
    });
  }

  blockList(me) {
    return this.rows("SELECT peer FROM blocks WHERE owner = ? ORDER BY peer", me).map(({ peer }) => this.publicProfile(peer));
  }

  blockFriend(me, peer) {
    requireValue(me !== peer && this.profile(peer), 404, "This account is unavailable.");
    return this.storage.transactionSync(() => {
      this.sql.exec("INSERT OR IGNORE INTO blocks VALUES (?, ?)", me, peer);
      this.disconnect(me, peer);
      this.sql.exec(`UPDATE friend_requests SET state = 'closed', decided = ?
        WHERE state = 'pending' AND ((sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?))`,
        Date.now(), me, peer, peer, me);
      const [low, high] = [me, peer].sort();
      this.sql.exec("DELETE FROM pair_days WHERE low = ? AND high = ?", low, high);
      // A previously queued visit must stay cancelled even if the two accounts connect again later.
      this.sql.exec(`UPDATE messages SET returned_at = COALESCE(returned_at, ?)
        WHERE (sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?)`, Date.now(), me, peer, peer, me);
      return {};
    });
  }

  unblockFriend(me, peer) {
    this.sql.exec("DELETE FROM blocks WHERE owner = ? AND peer = ?", me, peer);
    return {};
  }

  reportFriend(me, peer, reason) {
    requireValue(me !== peer && this.profile(peer), 404, "This account is unavailable.");
    requireValue(["spam", "harassment", "other"].includes(reason), 400, "Choose a report reason.");
    if (this.rows("SELECT 1 FROM reports WHERE reporter = ? AND peer = ? AND day = ?", me, peer, dayAt()).length) return {};
    this.limit("report", me, 10, dayMs);
    this.sql.exec("INSERT INTO reports VALUES (?, ?, ?, ?)", me, peer, dayAt(), reason);
    return {};
  }

  setStatus(me, status) {
    requireValue(stages.has(status), 400, "Choose a status from the stage.");
    this.sql.exec("UPDATE profiles SET status = ? WHERE handle = ?", status, me);
    return { status };
  }

  recordStreak(me, peer) {
    const [low, high] = [me, peer].sort();
    this.sql.exec(`INSERT INTO pair_days VALUES (?, ?, ?, ?) ON CONFLICT(low, high, day)
      DO UPDATE SET mask = pair_days.mask | excluded.mask`, low, high, dayAt(), me === low ? 1 : 2);
  }

  streak(me, peer) {
    const [low, high] = [me, peer].sort();
    const today = dayAt();
    let expected = today;
    let count = 0;
    let endsAt = 0;
    for (const { day } of this.rows("SELECT day FROM pair_days WHERE low = ? AND high = ? AND mask = 3 ORDER BY day DESC",
      low, high)) {
      if (count === 0) {
        if (day === today - 1) {
          expected--;
          endsAt = (today + 1) * dayMs;
        }
      }
      if (day !== expected) break;
      expected--;
      count++;
    }
    return { streak: count, streak_ends_at: endsAt };
  }

  countInvite(kind) {
    this.sql.exec(`INSERT INTO invite_counts VALUES (?, ?, ?) ON CONFLICT(day) DO UPDATE SET
      created = invite_counts.created + excluded.created, used = invite_counts.used + excluded.used`,
      dayAt(), kind === "created" ? 1 : 0, kind === "used" ? 1 : 0);
  }

  /** v10.124: who sent on which day (kept 60 days) and how many of each kind, for the owner page only. */
  countSend(me, peer, kind) {
    const day = dayAt();
    const [low, high] = [me, peer].sort();
    this.sql.exec("INSERT OR IGNORE INTO send_days VALUES (?, ?)", me, day);
    this.sql.exec("INSERT OR IGNORE INTO pair_send_days VALUES (?, ?, ?)", low, high, day);
    this.sql.exec(`INSERT INTO kind_days VALUES (?, ?, 1) ON CONFLICT(day, kind) DO UPDATE SET sends = kind_days.sends + 1`,
      day, kind);
  }

  pruneUsage() {
    const old = dayAt() - usageDays;
    this.sql.exec("DELETE FROM send_days WHERE day < ?", old);
    this.sql.exec("DELETE FROM pair_send_days WHERE day < ?", old);
    this.sql.exec("DELETE FROM kind_days WHERE day < ?", old);
    this.sql.exec("DELETE FROM deleted_days WHERE day < ?", old);
  }

  /** Do people come back? For each of the last 14 sign-up days: how many joined, sent anything, and sent again later. */
  usage() {
    const day = dayAt();
    const [pairs] = this.rows(`SELECT
      COUNT(DISTINCT CASE WHEN day = ? THEN low || ' ' || high END) AS pairs_today,
      COUNT(DISTINCT CASE WHEN day >= ? THEN low || ' ' || high END) AS pairs_this_week,
      COUNT(DISTINCT CASE WHEN day >= ? THEN low || ' ' || high END) AS pairs_this_month FROM pair_send_days`, day, day - 6, day - 29);
    const [senders] = this.rows(`SELECT COUNT(DISTINCT CASE WHEN day = ? THEN handle END) AS senders_today,
      COUNT(DISTINCT CASE WHEN day >= ? THEN handle END) AS senders_this_week FROM send_days`, day, day - 6);
    // A pair is "steady" when it sent something on 3 or more different days in the last 7.
    const [steady] = this.rows(`SELECT COUNT(*) AS steady_pairs FROM (
      SELECT low, high FROM pair_send_days WHERE day >= ? GROUP BY low, high HAVING COUNT(*) >= 3)`, day - 6);
    const kinds = this.rows(`SELECT kind, SUM(sends) AS sends FROM kind_days WHERE day >= ? GROUP BY kind ORDER BY sends DESC`, day - 6);
    const cohorts = this.rows(`SELECT CAST(p.created_at / ? AS INTEGER) AS joined, COUNT(*) AS joined_users,
        COUNT(CASE WHEN EXISTS (SELECT 1 FROM send_days s WHERE s.handle = p.handle) THEN 1 END) AS sent_any,
        COUNT(CASE WHEN EXISTS (SELECT 1 FROM send_days s WHERE s.handle = p.handle AND s.day = CAST(p.created_at / ? AS INTEGER) + 1) THEN 1 END) AS back_day_1,
        COUNT(CASE WHEN EXISTS (SELECT 1 FROM send_days s WHERE s.handle = p.handle AND s.day BETWEEN CAST(p.created_at / ? AS INTEGER) + 7 AND CAST(p.created_at / ? AS INTEGER) + 13) THEN 1 END) AS back_week_2
      FROM profiles p WHERE p.created_at IS NOT NULL AND p.created_at >= ? GROUP BY joined ORDER BY joined DESC`,
      dayMs, dayMs, dayMs, dayMs, (day - 13) * dayMs).map((row) => ({ ...row, joined: new Date(row.joined * dayMs).toISOString().slice(0, 10) }));
    const [deleted] = this.rows("SELECT COALESCE(SUM(accounts), 0) AS accounts_deleted_month FROM deleted_days WHERE day >= ?", day - 29);
    return { ...pairs, ...senders, ...steady, ...deleted, kinds_this_week: kinds, signups_last_14_days: cohorts };
  }

  /**
   * v10.124 "Delete my account" from inside the app: everything the server keeps about this account goes at once.
   * Friends keep only what is already on their own phones.
   */
  deleteAccount(me, body) {
    requireValue(body?.confirm === "DELETE", 400, "Confirm the deletion first.");
    this.storage.transactionSync(() => {
      const mine = "SELECT id FROM messages WHERE sender = ? OR recipient = ?";
      this.sql.exec(`DELETE FROM message_receipts WHERE message_id IN (${mine}) OR sender = ?`, me, me, me);
      this.sql.exec("DELETE FROM messages WHERE sender = ? OR recipient = ?", me, me);
      this.sql.exec("DELETE FROM reads WHERE owner = ? OR peer = ?", me, me);
      this.sql.exec("DELETE FROM links WHERE low = ? OR high = ?", me, me);
      this.sql.exec("DELETE FROM pair_days WHERE low = ? OR high = ?", me, me);
      this.sql.exec("DELETE FROM pair_send_days WHERE low = ? OR high = ?", me, me);
      this.sql.exec("DELETE FROM send_days WHERE handle = ?", me);
      this.sql.exec("DELETE FROM friend_requests WHERE sender = ? OR recipient = ?", me, me);
      this.sql.exec("DELETE FROM blocks WHERE owner = ? OR peer = ?", me, me);
      this.sql.exec("DELETE FROM reports WHERE reporter = ? OR peer = ?", me, me);
      this.sql.exec("DELETE FROM invites WHERE owner = ?", me);
      this.sql.exec("UPDATE invites SET redeemed_by = NULL WHERE redeemed_by = ?", me);
      this.sql.exec("DELETE FROM action_settings WHERE owner = ?", me);
      this.sql.exec("DELETE FROM google_accounts WHERE handle = ?", me);
      this.sql.exec("DELETE FROM push_tokens WHERE handle = ?", me);
      this.sql.exec("DELETE FROM phone_numbers WHERE handle = ?", me);
      this.sql.exec("DELETE FROM contact_matches WHERE owner = ? OR peer = ?", me, me);
      this.sql.exec("DELETE FROM limits WHERE subject = ?", me);
      this.sql.exec("DELETE FROM profiles WHERE handle = ?", me);
      this.sql.exec(`INSERT INTO deleted_days VALUES (?, 1) ON CONFLICT(day) DO UPDATE SET accounts = deleted_days.accounts + 1`, dayAt());
    });
    return { deleted: true };
  }

  stats() {
    const day = dayAt();
    const today = day * dayMs;
    const [users] = this.rows(`SELECT COUNT(*) AS users_total,
      COUNT(CASE WHEN created_at >= ? THEN 1 END) AS users_today,
      COUNT(CASE WHEN active_at >= ? THEN 1 END) AS active_today,
      COUNT(CASE WHEN active_at >= ? THEN 1 END) AS active_this_week FROM profiles`, today, today, today - 6 * dayMs);
    const [traffic] = this.rows(`SELECT COUNT(CASE WHEN kind IN (${nonAnimatedList}) THEN 1 END) AS messages_today,
      COUNT(CASE WHEN kind NOT IN (${nonAnimatedList}) THEN 1 END) AS actions_today FROM messages WHERE sent >= ?`,
      ...nonAnimatedKinds, ...nonAnimatedKinds, today);
    const [requests] = this.rows(`SELECT COUNT(*) AS requests_sent,
      COUNT(CASE WHEN state = 'accepted' THEN 1 END) AS requests_accepted FROM friend_requests`);
    const [invites] = this.rows(`SELECT COALESCE(SUM(CASE WHEN day = ? THEN created ELSE 0 END), 0) AS invites_today,
      COALESCE(SUM(used), 0) AS invites_used FROM invite_counts`, day);
    const [reports] = this.rows("SELECT COUNT(*) AS reports_today FROM reports WHERE day = ?", day);
    const [google] = this.rows("SELECT COUNT(*) AS users_with_google FROM google_accounts");
    const [phones] = this.rows("SELECT COUNT(*) AS users_with_phone FROM phone_numbers");
    const colleges = this.rows(`SELECT SUBSTR(college, 1, 16) AS college_id, COUNT(*) AS users FROM profiles
      WHERE college IS NOT NULL GROUP BY college ORDER BY college_id`);
    return { ...users, ...traffic, ...requests, ...invites, ...reports, ...google, ...phones, usage: this.usage(),
      users_per_college_code: colleges };
  }

  async createInvite(me) {
    this.limit("invite", me, 20, 60 * minute);
    const token = Array.from(crypto.getRandomValues(new Uint8Array(32)), (b) => b.toString(16).padStart(2, "0")).join("");
    const digest = await tokenHash(token);
    this.storage.transactionSync(() => {
      this.sql.exec("INSERT INTO invites (digest, owner, expires) VALUES (?, ?, ?)", digest, me, Date.now() + inviteLifetime);
      this.countInvite("created");
    });
    return { code: token };
  }

  async redeemInvite(me, code) {
    requireValue(typeof code === "string" && invitePattern.test(code), 400, "That invite code is invalid.");
    this.limit("redeem", me, 40, minute);
    const digest = await tokenHash(code);
    return this.storage.transactionSync(() => {
      const [invite] = this.rows("SELECT * FROM invites WHERE digest = ?", digest);
      requireValue(invite && invite.expires > Date.now(), 404, "That invite has expired or is invalid.");
      requireValue(invite.owner !== me, 400, "Send this invite to a friend to use it.");
      requireValue(!this.blocked(me, invite.owner), 404, "That invite has expired or is invalid.");
      const [low, high] = [me, invite.owner].sort();
      if (invite.redeemed_by === me && this.link(me, invite.owner)?.accepted === 1) return { profile: this.profile(invite.owner) };
      requireValue(invite.redeemed_by == null, 409, "That invite was already used.");
      this.sql.exec("UPDATE invites SET redeemed_by = ? WHERE digest = ?", me, digest);
      this.sql.exec(`INSERT INTO links VALUES (?, ?, ?, 1) ON CONFLICT(low, high) DO UPDATE SET accepted = 1`,
        low, high, invite.owner);
      this.sql.exec(`UPDATE friend_requests SET state = 'closed', decided = ?
        WHERE state = 'pending' AND ((sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?))`,
        Date.now(), me, invite.owner, invite.owner, me);
      this.countInvite("used");
      return { profile: this.profile(invite.owner) };
    });
  }

  disconnect(me, peer) {
    const link = this.link(me, peer);
    if (!link) return {};
    this.sql.exec("DELETE FROM links WHERE low = ? AND high = ?", link.low, link.high);
    return {};
  }

  floatingVisits(me) {
    return this.rows(`
      SELECT m.id, m.sender, m.recipient, m.character, m.body, m.sent, m.kind, m.appearance, m.wardrobe, m.power, m.journey, m.read_at,
             COALESCE(p.display_name, p.handle) AS sender_name
      FROM messages m JOIN profiles p ON p.handle = m.sender
      JOIN links l ON l.low = MIN(m.sender, m.recipient) AND l.high = MAX(m.sender, m.recipient) AND l.accepted = 1
      WHERE m.recipient = ? AND (
        m.returned_at IS NULL AND (m.journey = 1 OR m.read_at IS NULL)
      ) ORDER BY m.id LIMIT 24
    `, me);
  }

  pendingJourneys(me, ids) {
    requireValue(Array.isArray(ids) && ids.length <= 30 &&
      ids.every((id) => Number.isSafeInteger(id) && id > 0), 400, "Invalid visit IDs.");
    if (!ids.length) return [];
    const placeholders = ids.map(() => "?").join(", ");
    return this.rows(`
      SELECT m.id FROM messages m
      JOIN links l ON l.low = MIN(m.sender, m.recipient) AND l.high = MAX(m.sender, m.recipient) AND l.accepted = 1
      WHERE m.sender = ? AND m.journey = 1 AND m.returned_at IS NULL AND m.id IN (${placeholders})
    `, me, ...ids).map(({ id }) => id);
  }

  returnVisit(me, id) {
    requireValue(Number.isSafeInteger(id) && id > 0 && this.rows(
      "SELECT 1 FROM messages WHERE recipient = ? AND id = ?", me, id
    ).length, 404, "This visit is no longer available.");
    this.storage.transactionSync(() => {
      this.sql.exec("UPDATE messages SET returned_at = ? WHERE id = ? AND returned_at IS NULL", Date.now(), id);
      this.sql.exec("INSERT OR IGNORE INTO message_receipts (message_id, sender) SELECT id, sender FROM messages WHERE id = ?", id);
    });
    return {};
  }

  delivered(me, ids) {
    requireValue(Array.isArray(ids) && ids.length <= 100 &&
      ids.every(id => Number.isSafeInteger(id) && id > 0), 400, "Invalid message IDs.");
    if (ids.length) {
      const placeholders = ids.map(() => "?").join(", ");
      this.sql.exec(`
        INSERT OR IGNORE INTO message_receipts (message_id, sender)
        SELECT m.id, m.sender FROM messages m
        JOIN links l ON l.low = MIN(m.sender, m.recipient) AND l.high = MAX(m.sender, m.recipient) AND l.accepted = 1
        WHERE m.recipient = ? AND m.id IN (${placeholders})
      `, me, ...ids);
    }
    return {};
  }

  sync(me, after, receiptsAfter = null) {
    requireValue(Number.isSafeInteger(after) && after >= 0, 400, "Invalid message cursor.");
    requireValue(receiptsAfter == null || (Number.isSafeInteger(receiptsAfter) && receiptsAfter >= 0), 400, "Invalid receipt cursor.");
    const messages = this.rows(`
      SELECT m.id, m.sender, m.recipient, m.character, m.body, m.sent, m.kind, m.appearance, m.wardrobe, m.power, m.read_at,
        CASE WHEN m.read_at IS NOT NULL THEN 'read' WHEN r.revision IS NOT NULL THEN 'delivered' ELSE 'sent' END AS receipt
      FROM messages m
      JOIN links l ON l.low = MIN(m.sender, m.recipient) AND l.high = MAX(m.sender, m.recipient) AND l.accepted = 1
      LEFT JOIN message_receipts r ON r.message_id = m.id
      WHERE m.id > ? AND (m.sender = ? OR m.recipient = ?)
      ORDER BY m.id LIMIT 100
    `, after, me, me);
    if (receiptsAfter == null) return { messages };
    // Edits to older messages have their own cursor, independent of the message IDs.
    const receipts = this.rows(`
      SELECT r.revision, m.id, CASE WHEN m.read_at IS NOT NULL THEN 'read' ELSE 'delivered' END AS receipt
      FROM message_receipts r JOIN messages m ON m.id = r.message_id
      JOIN links l ON l.low = MIN(m.sender, m.recipient) AND l.high = MAX(m.sender, m.recipient) AND l.accepted = 1
      WHERE r.sender = ? AND r.revision > ?
      ORDER BY r.revision LIMIT 100
    `, me, receiptsAfter);
    return { messages, receipts };
  }

  actionSettings(me) {
    const [saved] = this.rows("SELECT mode, chosen FROM action_settings WHERE owner = ?", me);
    return saved ? { mode: saved.mode, chosen: JSON.parse(saved.chosen) } : { mode: "everyone", chosen: [] };
  }

  saveActionSettings(me, { mode, chosen }) {
    requireValue(["everyone", "chosen", "off"].includes(mode) && Array.isArray(chosen) && chosen.length <= 100 &&
      chosen.every((peer) => typeof peer === "string" && handlePattern.test(peer)), 400, "Invalid action settings.");
    this.sql.exec(`INSERT INTO action_settings VALUES (?, ?, ?) ON CONFLICT(owner) DO UPDATE
      SET mode = excluded.mode, chosen = excluded.chosen`, me, mode, JSON.stringify([...new Set(chosen)]));
    return this.actionSettings(me);
  }

  conversation(me, peer, method, action, body) {
    requireValue(this.link(me, peer)?.accepted === 1, 403, "Connect with this friend first.");
    if (method === "GET" && !action) {
      const [unread] = this.rows("SELECT MIN(id) AS first FROM messages WHERE recipient = ? AND sender = ? AND read_at IS NULL", me, peer);
      const fields = "id, sender, recipient, character, body, sent, kind, appearance, wardrobe, power";
      const conversation = "((sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?))";
      const older = this.rows(`SELECT ${fields} FROM messages WHERE ${conversation} AND (? IS NULL OR id < ?) ORDER BY id DESC LIMIT 30`,
        me, peer, peer, me, unread.first, unread.first).reverse();
      const next = unread.first == null ? [] : this.rows(`SELECT ${fields} FROM messages WHERE ${conversation} AND id >= ? ORDER BY id LIMIT 50`,
        me, peer, peer, me, unread.first);
      return { messages: [...older, ...next], firstUnread: unread.first };
    }
    if (method === "POST" && action === "read") {
      requireValue(Number.isSafeInteger(body.id) && this.rows(
        "SELECT 1 FROM messages WHERE id = ? AND recipient = ? AND sender = ?", body.id, me, peer
      ).length, 400, "Invalid read position.");
      this.storage.transactionSync(() => {
        const [changed] = this.rows("UPDATE messages SET read_at = ? WHERE id = ? AND read_at IS NULL RETURNING sender", Date.now(), body.id);
        if (changed) this.sql.exec("INSERT OR REPLACE INTO message_receipts (message_id, sender) VALUES (?, ?)", body.id, changed.sender);
      });
      return {};
    }
    if (method === "POST" && !action) {
      const kind = body.kind ?? "text";
      requireValue(typeof kind === "string" && effectPattern.test(kind), 400, "Invalid message kind.");
      const typed = typeof body.text === "string" ? body.text.trim() : "";
      const isKnownQuickOrAction = quickMessages.has(kind) || actions.has(kind);
      const isGiftOrCustomEffect = kind !== "text" && !isKnownQuickOrAction;
      if (isGiftOrCustomEffect) {
        requireValue([...typed].length <= giftNoteLimit && !/[\p{Cc}\u202A-\u202E\u2066-\u2069]/u.test(typed),
          400, "Gift notes can be one line of up to 80 characters.");
      }
      const text = kind === "text"
        ? typed
        : isGiftOrCustomEffect
          ? (typed || gifts.get(kind) || formatEffectLabel(kind))
          : (quickMessages.get(kind) ?? actions.get(kind));
      requireValue(text.length >= 1 && text.length <= 500, 400, "Messages can be up to 500 characters.");
      requireValue(typeof body.nonce === "string" && uuidPattern.test(body.nonce), 400, "Invalid message ID.");
      const { character, appearance, wardrobe } = this.avatar(body);
      // Superpower gifts can name which of the sender's powers to play (a short id like "rocket").
      const power = kind === "power" && typeof body.power === "string" && powerPattern.test(body.power) ? body.power : null;
      const [existing] = this.rows("SELECT id, recipient, body, kind, journey FROM messages WHERE sender = ? AND nonce = ?", me, body.nonce);
      if (existing) {
        requireValue(existing.recipient === peer && existing.body === text && existing.kind === kind, 409, "This message ID is already used.");
        return { id: existing.id, journey: existing.journey === 1 };
      }
      this.limit("send", me, 60, minute);
      const isAnimated = !nonAnimatedSet.has(kind);
      if (isAnimated) {
        const settings = this.actionSettings(peer);
        requireValue(settings.mode === "everyone" || (settings.mode === "chosen" && settings.chosen.includes(me)),
          403, "This friend has turned off actions from you.");
        // Use a rolling window so the limit applies across minute boundaries.
        const [recent] = this.rows(`SELECT COUNT(*) AS sent FROM messages WHERE sender = ? AND recipient = ? AND sent > ? AND kind NOT IN (${nonAnimatedList})`,
          me, peer, Date.now() - minute, ...nonAnimatedKinds);
        requireValue(recent.sent < 3, 429, "You can send this friend up to 3 actions per minute.");
      }
      const result = this.storage.transactionSync(() => {
        if (body.keep_profile !== true) this.sql.exec("UPDATE profiles SET character = ?, appearance = ?, wardrobe = ? WHERE handle = ?",
          character, appearance, wardrobe, me);
        const journey = body.journey === true;
        const [message] = this.rows(`INSERT INTO messages (sender, recipient, character, body, nonce, sent, kind, appearance, wardrobe, power, journey)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id`, me, peer, character, text, body.nonce, Date.now(), kind, appearance, wardrobe, power, journey ? 1 : 0);
        if (!isAnimated) this.recordStreak(me, peer);
        this.countSend(me, peer, kind);
        return { id: message.id, journey };
      });
      this.queuePush(peer, { type: "message", peer: me, id: String(result.id) });
      return result;
    }
    throw new RequestError(404, "Unknown route.");
  }

  async fetch(request) {
    try {
      const url = new URL(request.url);
      const path = url.pathname;
      const method = request.method;
      if (method === "GET" && path === ownerStatsRoute) {
        requireValue(await ownerAuthorized(request.headers.get("Authorization"), this.ownerKey), 401, "Owner key required.");
        return json(this.stats());
      }
      const token = request.headers.get("Authorization")?.replace(/^Bearer /, "");
      requireValue(token && tokenPattern.test(token), 401, "A PopPal account is required.");
      const hash = await tokenHash(token);
      const body = method === "POST" ? await readJson(request) : {};
      if (method === "POST" && path === "/v1/register") {
        return json(this.register(hash, body, request.headers.get("CF-Connecting-IP") ?? "local"));
      }
      if (method === "POST" && path === "/v1/google/restore") {
        return json(await this.restoreWithGoogle(hash, body, request.headers.get("CF-Connecting-IP") ?? "local"));
      }
      const [account] = this.rows("SELECT handle, active_at FROM profiles WHERE token_hash = ?", hash);
      requireValue(account, 401, "This account is not available on this server.");
      const me = account.handle;
      const now = Date.now();
      if (account.active_at == null || dayAt(account.active_at) !== dayAt(now)) {
        this.sql.exec("UPDATE profiles SET active_at = ? WHERE handle = ?", now, me);
      }
      if (method === "POST" && path === "/v1/account/delete") return json(this.deleteAccount(me, body));
      if (method === "POST" && path === "/v1/google/link") return json(await this.linkGoogle(me, body));
      if (method === "POST" && path === "/v1/push/register") return json(this.savePushToken(me, body));
      if (path === "/v1/phone") {
        if (method === "GET") return json(this.phoneSettings(me));
        if (method === "POST") return json(await this.savePhone(me, body));
      }
      if (method === "POST" && path === "/v1/contacts/match") return json(await this.matchContacts(me, body));
      if (method === "GET" && path === "/v1/home") {
        await this.scheduleCleanup();
        return json({ profile: this.profile(me), peers: this.peers(me), google: this.googleLinked(me) });
      }
      if (method === "GET" && path === "/v1/sync") {
        const receiptsAfter = url.searchParams.get("receipts_after");
        return json(this.sync(me, Number(url.searchParams.get("after") ?? 0), receiptsAfter == null ? null : Number(receiptsAfter)));
      }
      if (method === "POST" && path === "/v1/receipts/delivered") return json(this.delivered(me, body.ids));
      if (path === "/v1/discovery") {
        if (method === "GET") return json(this.discovery(me));
        if (method === "POST") return json(await this.saveDiscovery(me, body));
      }
      if (method === "POST" && path === "/v1/status") return json(this.setStatus(me, body.status));
      if (method === "GET" && path === "/v1/search") return json({ profile: this.findUser(me, url.searchParams.get("username")) });
      if (method === "GET" && path === "/v1/college") return json({ peers: this.college(me) });
      if (path === "/v1/activity" && method === "GET") return json(this.acceptedRequests(me));
      if (path === "/v1/requests") {
        if (method === "GET") return json(this.requests(me));
        if (method === "POST") return json(this.requestFriend(me, body.peer));
      }
      if (method === "POST" && path === "/v1/requests/respond") return json(this.respondFriend(me, body));
      if (method === "GET" && path === "/v1/blocks") return json({ peers: this.blockList(me) });
      if (path === "/v1/action-settings") {
        if (method === "GET") return json(this.actionSettings(me));
        if (method === "POST") return json(this.saveActionSettings(me, body));
      }
      if (method === "GET" && path === "/v1/visits/incoming") return json({ visits: this.floatingVisits(me) });
      if (method === "POST" && path === "/v1/visits/outgoing") return json({ pending: this.pendingJourneys(me, body.ids) });
      if (method === "POST" && path === "/v1/visits/return") return json(this.returnVisit(me, body.id));
      if (method === "POST" && path === "/v1/profile") return json(this.updateProfile(me, body));
      if (method === "POST" && path === "/v1/invites") {
        const invite = await this.createInvite(me);
        await this.scheduleCleanup();
        return json(invite);
      }
      if (method === "POST" && path === "/v1/invites/redeem") return json(await this.redeemInvite(me, body.code));
      const match = path.match(/^\/v1\/(friends|messages)\/([a-z0-9_]{3,24})(?:\/(remove|read|block|unblock|report))?$/);
      requireValue(match, 404, "Unknown route.");
      const [, resource, peer, action] = match;
      if (resource === "friends" && method === "POST" && action === "remove") return json(this.disconnect(me, peer));
      if (resource === "friends" && method === "POST" && action === "block") return json(this.blockFriend(me, peer));
      if (resource === "friends" && method === "POST" && action === "unblock") return json(this.unblockFriend(me, peer));
      if (resource === "friends" && method === "POST" && action === "report") return json(this.reportFriend(me, peer, body.reason));
      if (resource === "messages" && (action == null || action === "read")) {
        const result = this.conversation(me, peer, method, action, body);
        if (action === "read") await this.scheduleCleanup();
        return json(result);
      }
      throw new RequestError(404, "Unknown route.");
    } catch (error) {
      if (error instanceof RequestError) return json({ error: error.message }, error.status);
      return json({ error: "The visit service is temporarily unavailable." }, 500);
    }
  }
}

const handlePattern = /^[a-z0-9_]{3,24}$/;
const tokenPattern = /^[a-f0-9]{64}$/;
const identifier = /^[a-zA-Z0-9_-]{1,32}$/;
const uuidPattern = /^[a-f0-9-]{36}$/;
const minute = 60_000;
const retention = 7 * 24 * 60 * minute;
const inviteLifetime = 24 * 60 * minute;
const invitePattern = /^[a-f0-9]{64}$/;
const quickMessages = new Map([["nudge", "Nudge"], ["heart", "❤️"], ["safe", "Reached safely"]]);
const actions = new Map([
  ["dance", "💃 Dance"], ["crack", "⚡ Screen crack"], ["hug", "🤗 Hug"], ["kiss", "💋 Kiss"],
  ["party", "🎉 Party"], ["splash", "💦 Splash"], ["power", "✨ Superpower"], ["sleep", "💤 Sleep"],
  ["nudge", "👋 Nudge"]
]);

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
<title>Settai friend invite</title>
<h1>Settai friend invite</h1>
<p><a id="open" hidden>Open in Settai</a></p>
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
  fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (request.method === "GET" && path === "/health") return json({ service: "settai-friend-visits" });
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
    if (!path.startsWith("/v1/")) return json({ error: "Unknown route." }, 404);
    return env.VISITS.get(env.VISITS.idFromName("friend-visits")).fetch(request);
  }
};

export class Visits {
  constructor(state) {
    this.storage = state.storage;
    this.sql = state.storage.sql;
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
    `);
    // Existing visits have a read cursor but no timestamp. Give those messages seven days from migration.
    const columns = new Set(this.rows("PRAGMA table_info(messages)").map(({ name }) => name));
    this.storage.transactionSync(() => {
      const profileColumns = new Set(this.rows("PRAGMA table_info(profiles)").map(({ name }) => name));
      if (!profileColumns.has("display_name")) this.sql.exec("ALTER TABLE profiles ADD COLUMN display_name TEXT");
      if (!profileColumns.has("appearance")) this.sql.exec("ALTER TABLE profiles ADD COLUMN appearance TEXT");
      if (!profileColumns.has("wardrobe")) this.sql.exec("ALTER TABLE profiles ADD COLUMN wardrobe TEXT");
      if (!columns.has("journey")) this.sql.exec("ALTER TABLE messages ADD COLUMN journey INTEGER NOT NULL DEFAULT 0");
      if (!columns.has("returned_at")) this.sql.exec("ALTER TABLE messages ADD COLUMN returned_at INTEGER");
      if (!columns.has("kind")) this.sql.exec("ALTER TABLE messages ADD COLUMN kind TEXT NOT NULL DEFAULT 'text'");
      if (!columns.has("appearance")) this.sql.exec("ALTER TABLE messages ADD COLUMN appearance TEXT");
      if (!columns.has("wardrobe")) this.sql.exec("ALTER TABLE messages ADD COLUMN wardrobe TEXT");
      if (!columns.has("read_at")) {
        this.sql.exec("ALTER TABLE messages ADD COLUMN read_at INTEGER");
        this.sql.exec(`UPDATE messages SET read_at = ? WHERE EXISTS (
          SELECT 1 FROM reads r WHERE r.owner = messages.recipient AND r.peer = messages.sender AND r.message_id >= messages.id
        )`, Date.now());
      }
    });
    this.sql.exec("CREATE INDEX IF NOT EXISTS messages_expiry ON messages(read_at) WHERE read_at IS NOT NULL");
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
    this.sql.exec("DELETE FROM messages WHERE read_at <= ?", now - retention);
    this.sql.exec("DELETE FROM invites WHERE expires <= ?", now);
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

  profile(handle) {
    return this.rows(`SELECT handle, character, COALESCE(display_name, handle) AS display_name, appearance, wardrobe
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

  register(hash, body, ip) {
    const { character, appearance, wardrobe } = this.avatar(body);
    const displayName = body.display_name == null ? null : this.displayName(body.display_name);
    const handle = displayName == null ? body.handle : "friend_" + crypto.randomUUID().replaceAll("-", "").slice(0, 17);
    requireValue(typeof handle === "string" && handlePattern.test(handle), 400, "Use 3–24 letters, numbers or underscores for your handle.");
    const [previous] = this.rows("SELECT handle FROM profiles WHERE token_hash = ?", hash);
    if (previous) return { profile: this.profile(previous.handle) };
    this.limit("register", ip, 12, 60 * minute);
    requireValue(!this.profile(handle), 409, "That handle is taken.");
    this.sql.exec("INSERT INTO profiles (handle, token_hash, character, display_name, appearance, wardrobe) VALUES (?, ?, ?, ?, ?, ?)",
      handle, hash, character, displayName, appearance, wardrobe);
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
      SELECT p.handle, p.character, COALESCE(p.display_name, p.handle) AS display_name, p.appearance, p.wardrobe,
        recent.body AS preview, recent.sent AS preview_at,
        (SELECT COUNT(*) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle AND m.read_at IS NULL) AS unread,
        (SELECT MAX(m.id) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle AND m.read_at IS NULL) AS latest
      FROM links l JOIN profiles p ON p.handle = CASE WHEN l.low = ? THEN l.high ELSE l.low END
      LEFT JOIN messages recent ON recent.id = (
        SELECT m.id FROM messages m WHERE m.recipient = ? AND m.sender = p.handle ORDER BY m.id DESC LIMIT 1
      )
      WHERE l.accepted = 1 AND (l.low = ? OR l.high = ?)
      ORDER BY recent.id DESC, display_name COLLATE NOCASE, p.handle
    `, me, me, me, me, me, me);
  }

  link(me, peer) {
    const [low, high] = [me, peer].sort();
    return this.rows("SELECT * FROM links WHERE low = ? AND high = ?", low, high)[0];
  }

  async createInvite(me) {
    this.limit("invite", me, 20, 60 * minute);
    const token = Array.from(crypto.getRandomValues(new Uint8Array(32)), (b) => b.toString(16).padStart(2, "0")).join("");
    const digest = await tokenHash(token);
    this.sql.exec("INSERT INTO invites (digest, owner, expires) VALUES (?, ?, ?)", digest, me, Date.now() + inviteLifetime);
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
      const [low, high] = [me, invite.owner].sort();
      if (invite.redeemed_by === me && this.link(me, invite.owner)?.accepted === 1) return { profile: this.profile(invite.owner) };
      requireValue(invite.redeemed_by == null, 409, "That invite was already used.");
      this.sql.exec("UPDATE invites SET redeemed_by = ? WHERE digest = ?", me, digest);
      this.sql.exec(`INSERT INTO links VALUES (?, ?, ?, 1) ON CONFLICT(low, high) DO UPDATE SET accepted = 1`,
        low, high, invite.owner);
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
      SELECT m.id, m.sender, m.recipient, m.character, m.body, m.sent, m.kind, m.appearance, m.wardrobe, m.journey, m.read_at,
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
    this.sql.exec("UPDATE messages SET returned_at = ? WHERE id = ? AND returned_at IS NULL", Date.now(), id);
    return {};
  }

  sync(me, after) {
    requireValue(Number.isSafeInteger(after) && after >= 0, 400, "Invalid message cursor.");
    return { messages: this.rows(`
      SELECT m.id, m.sender, m.recipient, m.character, m.body, m.sent, m.kind, m.appearance, m.wardrobe, m.read_at
      FROM messages m WHERE m.id > ? AND (m.sender = ? OR m.recipient = ?)
      ORDER BY m.id LIMIT 100
    `, after, me, me) };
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
      const fields = "id, sender, recipient, character, body, sent, kind, appearance, wardrobe";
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
      this.sql.exec("UPDATE messages SET read_at = ? WHERE id = ? AND read_at IS NULL", Date.now(), body.id);
      return {};
    }
    if (method === "POST" && !action) {
      const kind = body.kind ?? "text";
      requireValue(kind === "text" || quickMessages.has(kind) || actions.has(kind), 400, "Unknown message kind.");
      const text = kind === "text" ? (typeof body.text === "string" ? body.text.trim() : "") : (quickMessages.get(kind) ?? actions.get(kind));
      requireValue(text.length >= 1 && text.length <= 500, 400, "Messages can be up to 500 characters.");
      requireValue(typeof body.nonce === "string" && uuidPattern.test(body.nonce), 400, "Invalid message ID.");
      const { character, appearance, wardrobe } = this.avatar(body);
      const [existing] = this.rows("SELECT id, recipient, body, kind, journey FROM messages WHERE sender = ? AND nonce = ?", me, body.nonce);
      if (existing) {
        requireValue(existing.recipient === peer && existing.body === text && existing.kind === kind, 409, "This message ID is already used.");
        return { id: existing.id, journey: existing.journey === 1 };
      }
      this.limit("send", me, 60, minute);
      if (actions.has(kind)) {
        const settings = this.actionSettings(peer);
        requireValue(settings.mode === "everyone" || (settings.mode === "chosen" && settings.chosen.includes(me)),
          403, "This friend has turned off actions from you.");
        // Use a rolling window so the limit applies across minute boundaries.
        const [recent] = this.rows("SELECT COUNT(*) AS sent FROM messages WHERE sender = ? AND recipient = ? AND sent > ? AND kind IN (?, ?, ?, ?, ?, ?, ?, ?, ?)",
          me, peer, Date.now() - minute, ...actions.keys());
        requireValue(recent.sent < 3, 429, "You can send this friend up to 3 actions per minute.");
      }
      return this.storage.transactionSync(() => {
        if (body.keep_profile !== true) this.sql.exec("UPDATE profiles SET character = ?, appearance = ?, wardrobe = ? WHERE handle = ?",
          character, appearance, wardrobe, me);
        const journey = body.journey === true;
        const [message] = this.rows(`INSERT INTO messages (sender, recipient, character, body, nonce, sent, kind, appearance, wardrobe, journey)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id`, me, peer, character, text, body.nonce, Date.now(), kind, appearance, wardrobe, journey ? 1 : 0);
        return { id: message.id, journey };
      });
    }
    throw new RequestError(404, "Unknown route.");
  }

  async fetch(request) {
    try {
      const token = request.headers.get("Authorization")?.replace(/^Bearer /, "");
      requireValue(token && tokenPattern.test(token), 401, "A Settai account is required.");
      const hash = await tokenHash(token);
      const url = new URL(request.url);
      const path = url.pathname;
      const method = request.method;
      const body = method === "POST" ? await readJson(request) : {};
      if (method === "POST" && path === "/v1/register") {
        return json(this.register(hash, body, request.headers.get("CF-Connecting-IP") ?? "local"));
      }
      const [account] = this.rows("SELECT handle, character FROM profiles WHERE token_hash = ?", hash);
      requireValue(account, 401, "This account is not available on this server.");
      const me = account.handle;
      if (method === "GET" && path === "/v1/home") {
        await this.scheduleCleanup();
        return json({ profile: this.profile(me), peers: this.peers(me) });
      }
      if (method === "GET" && path === "/v1/sync") return json(this.sync(me, Number(url.searchParams.get("after") ?? 0)));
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
      const match = path.match(/^\/v1\/(friends|messages)\/([a-z0-9_]{3,24})(?:\/(remove|read))?$/);
      requireValue(match, 404, "Unknown route.");
      const [, resource, peer, action] = match;
      if (resource === "friends" && method === "POST" && action === "remove") return json(this.disconnect(me, peer));
      if (resource === "messages") {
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

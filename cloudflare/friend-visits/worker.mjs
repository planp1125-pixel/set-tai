const handlePattern = /^[a-z0-9_]{3,24}$/;
const tokenPattern = /^[a-f0-9]{64}$/;
const identifier = /^[a-zA-Z0-9_-]{1,32}$/;
const uuidPattern = /^[a-f0-9-]{36}$/;
const minute = 60000;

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
      if (size > 4096) {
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

export default {
  fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (request.method === "GET" && path === "/health") return json({ service: "settai-friend-visits" });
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
      CREATE TABLE IF NOT EXISTS limits (
        scope TEXT NOT NULL, subject TEXT NOT NULL, slot INTEGER NOT NULL, count INTEGER NOT NULL,
        PRIMARY KEY (scope, subject)
      );
    `);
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
    return this.rows("SELECT handle, character FROM profiles WHERE handle = ?", handle)[0];
  }

  register(hash, body, ip) {
    const { handle, character } = body;
    requireValue(typeof handle === "string" && handlePattern.test(handle), 400, "Use 3–24 letters, numbers or underscores for your handle.");
    requireValue(typeof character === "string" && identifier.test(character), 400, "Invalid character.");
    const [previous] = this.rows("SELECT handle FROM profiles WHERE token_hash = ?", hash);
    if (previous) return { profile: this.profile(previous.handle) };
    this.limit("register", ip, 12, 60 * minute);
    requireValue(!this.profile(handle), 409, "That handle is taken.");
    this.sql.exec("INSERT INTO profiles VALUES (?, ?, ?)", handle, hash, character);
    return { profile: this.profile(handle) };
  }

  peers(me) {
    return this.rows(`
      SELECT p.handle, p.character, l.sender, l.accepted,
        (SELECT COUNT(*) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle
          AND m.id > COALESCE(r.message_id, 0) AND l.accepted = 1) AS unread,
        (SELECT MAX(m.id) FROM messages m WHERE m.recipient = ? AND m.sender = p.handle
          AND m.id > COALESCE(r.message_id, 0) AND l.accepted = 1) AS latest
      FROM links l JOIN profiles p ON p.handle = CASE WHEN l.low = ? THEN l.high ELSE l.low END
      LEFT JOIN reads r ON r.owner = ? AND r.peer = p.handle
      WHERE l.low = ? OR l.high = ?
      ORDER BY latest DESC, p.handle
    `, me, me, me, me, me, me);
  }

  link(me, peer) {
    const [low, high] = [me, peer].sort();
    return this.rows("SELECT * FROM links WHERE low = ? AND high = ?", low, high)[0];
  }

  requestFriend(me, peer) {
    requireValue(peer !== me && this.profile(peer), 404, "That friend handle was not found.");
    const [low, high] = [me, peer].sort();
    if (!this.link(me, peer)) {
      this.limit("request", me, 20, 60 * minute);
      this.sql.exec("INSERT INTO links (low, high, sender) VALUES (?, ?, ?)", low, high, me);
    }
    return {};
  }

  updateLink(me, peer, accept) {
    const link = this.link(me, peer);
    if (!accept && !link) return {};
    requireValue(link && (!accept || link.sender !== me), 404, "That request is no longer available.");
    if (accept) {
      this.sql.exec("UPDATE links SET accepted = 1 WHERE low = ? AND high = ?", link.low, link.high);
    } else {
      this.storage.transactionSync(() => {
        this.sql.exec("DELETE FROM links WHERE low = ? AND high = ?", link.low, link.high);
        // Clear pending deliveries when a connection is ended.
        for (const [owner, friend] of [[me, peer], [peer, me]]) {
          this.sql.exec(`
            INSERT INTO reads VALUES (?, ?, (SELECT COALESCE(MAX(id), 0) FROM messages WHERE recipient = ? AND sender = ?))
            ON CONFLICT(owner, peer) DO UPDATE SET message_id = MAX(reads.message_id, excluded.message_id)
          `, owner, friend, owner, friend);
        }
      });
    }
    return {};
  }

  conversation(me, peer, method, action, body) {
    requireValue(this.link(me, peer)?.accepted === 1, 403, "Connect with this friend first.");
    if (method === "GET" && !action) {
      const [read] = this.rows("SELECT message_id FROM reads WHERE owner = ? AND peer = ?", me, peer);
      const after = read?.message_id ?? 0;
      const [unread] = this.rows("SELECT MIN(id) AS first FROM messages WHERE recipient = ? AND sender = ? AND id > ?", me, peer, after);
      const fields = "id, sender, recipient, character, body, sent";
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
      this.sql.exec(`INSERT INTO reads VALUES (?, ?, ?) ON CONFLICT(owner, peer)
        DO UPDATE SET message_id = MAX(reads.message_id, excluded.message_id)`, me, peer, body.id);
      return {};
    }
    if (method === "POST" && !action) {
      const text = typeof body.text === "string" ? body.text.trim() : "";
      requireValue(text.length >= 1 && text.length <= 500, 400, "Messages can be up to 500 characters.");
      requireValue(typeof body.nonce === "string" && uuidPattern.test(body.nonce), 400, "Invalid message ID.");
      requireValue(typeof body.character === "string" && identifier.test(body.character), 400, "Invalid character.");
      const [existing] = this.rows("SELECT id, recipient, body FROM messages WHERE sender = ? AND nonce = ?", me, body.nonce);
      if (existing) {
        requireValue(existing.recipient === peer && existing.body === text, 409, "This message ID is already used.");
        return { id: existing.id };
      }
      this.limit("send", me, 60, minute);
      return this.storage.transactionSync(() => {
        this.sql.exec("UPDATE profiles SET character = ? WHERE handle = ?", body.character, me);
        const [message] = this.rows("INSERT INTO messages (sender, recipient, character, body, nonce, sent) VALUES (?, ?, ?, ?, ?, ?) RETURNING id",
          me, peer, body.character, text, body.nonce, Date.now());
        return message;
      });
    }
    throw new RequestError(404, "Unknown route.");
  }

  async fetch(request) {
    try {
      const token = request.headers.get("Authorization")?.replace(/^Bearer /, "");
      requireValue(token && tokenPattern.test(token), 401, "A Settai account is required.");
      const hash = await tokenHash(token);
      const path = new URL(request.url).pathname;
      const method = request.method;
      const body = method === "POST" ? await readJson(request) : {};
      if (method === "POST" && path === "/v1/register") {
        return json(this.register(hash, body, request.headers.get("CF-Connecting-IP") ?? "local"));
      }
      const [account] = this.rows("SELECT handle, character FROM profiles WHERE token_hash = ?", hash);
      requireValue(account, 401, "This account is not available on this server.");
      const me = account.handle;
      if (method === "GET" && path === "/v1/home") return json({ profile: account, peers: this.peers(me) });
      const match = path.match(/^\/v1\/(profiles|friends|messages)\/([a-z0-9_]{3,24})(?:\/(accept|remove|read))?$/);
      requireValue(match, 404, "Unknown route.");
      const [, resource, peer, action] = match;
      if (resource === "profiles" && method === "GET" && !action) {
        this.limit("lookup", me, 60, minute);
        const profile = this.profile(peer);
        requireValue(profile && peer !== me, 404, "That friend handle was not found.");
        return json({ profile });
      }
      if (resource === "friends" && method === "POST") {
        if (!action) return json(this.requestFriend(me, peer));
        if (action === "accept" || action === "remove") return json(this.updateLink(me, peer, action === "accept"));
      }
      if (resource === "messages") return json(this.conversation(me, peer, method, action, body));
      throw new RequestError(404, "Unknown route.");
    } catch (error) {
      if (error instanceof RequestError) return json({ error: error.message }, error.status);
      return json({ error: "The visit service is temporarily unavailable." }, 500);
    }
  }
}

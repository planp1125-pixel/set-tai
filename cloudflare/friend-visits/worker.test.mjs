import assert from "node:assert/strict";
import { createHash, randomUUID } from "node:crypto";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import worker, { Visits } from "./worker.mjs";
import { verifyGoogleIdToken, GoogleTokenError } from "./google-auth.mjs";
const day = 86_400_000;

function setup(t, extraEnv = {}) {
  const database = new DatabaseSync(":memory:");
  t.after(() => database.close());
  let alarmTime = null;
  const storage = {
    getAlarm: async () => alarmTime,
    setAlarm: async (time) => { alarmTime = time; },
    sql: { exec: (statement, ...args) => {
      if (statement.trimStart().startsWith("CREATE TABLE")) {
        database.exec(statement);
        return { toArray: () => [] };
      }
      const query = database.prepare(statement);
      if (query.columns().length) return { toArray: () => query.all(...args) };
      query.run(...args);
      return { toArray: () => [] };
    } },
    transactionSync: (operation) => {
      database.exec("BEGIN");
      try {
        const result = operation();
        database.exec("COMMIT");
        return result;
      } catch (error) {
        database.exec("ROLLBACK");
        throw error;
      }
    }
  };
  const ownerKey = randomUUID().replaceAll("-", "") + randomUUID().replaceAll("-", "");
  const verifyGoogle = async (token) => {
    if (!token.startsWith("google:")) throw new GoogleTokenError("bad token");
    return { sub: token.slice(7), email: null };
  };
  const visits = new Visits({ storage }, { OWNER_STATS_KEY: ownerKey, verifyGoogle, ...extraEnv });
  const env = { OWNER_STATS_KEY: ownerKey, VISITS: { idFromName: (name) => name, get: () => visits } };
  function device(token) {
    return async (path, body, status = 200) => {
      const response = await worker.fetch(new Request("https://visits.example/v1/" + path, {
        method: body === undefined ? "GET" : "POST",
        headers: { Authorization: "Bearer " + token.repeat(64) },
        body: body === undefined ? undefined : JSON.stringify(body)
      }), env);
      const data = await response.json();
      assert.equal(response.status, status, JSON.stringify(data));
      return data;
    };
  }
  function stats(token = null) {
    return worker.fetch(new Request("https://visits.example/v1/owner/stats", {
      headers: token == null ? {} : { Authorization: "Bearer " + token }
    }), env);
  }
  return { device, stats, ownerKey, anu: device("a"), maya: device("b"), ravi: device("c"), guest: device("d"),
    async runAlarm() { alarmTime = null; await visits.alarm(); },
    alarmAt: () => alarmTime };
}

test("one-time invites connect multiple friends without a public search", async (t) => {
  const { anu, maya, ravi, guest } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await maya("profiles/anu", undefined, 404);
  await maya("friends/anu", {}, 404);
  await maya("messages/anu", undefined, 403);

  const firstInvite = await anu("invites", {});
  await anu("invites/redeem", firstInvite, 400);
  assert.equal((await maya("invites/redeem", firstInvite)).profile.handle, "anu");
  assert.equal((await maya("invites/redeem", firstInvite)).profile.handle, "anu");
  await ravi("invites/redeem", firstInvite, 409);
  const secondInvite = await anu("invites", {});
  await ravi("invites/redeem", secondInvite);
  assert.equal((await anu("home")).peers.length, 2);
  await ravi("messages/maya", undefined, 403);

  const first = { text: "I passed!", nonce: randomUUID(), character: "billa", wardrobe: "scarf;" };
  const one = await maya("messages/anu", first);
  assert.deepEqual(await maya("messages/anu", first), one);
  await maya("messages/anu", { ...first, nonce: randomUUID(), kind: "heart" });
  const raviMessage = await ravi("messages/anu", { nonce: randomUUID(), character: "chittu", kind: "safe" });
  const mayaVisit = await anu("messages/maya");
  assert.equal(mayaVisit.firstUnread, one.id);
  assert.deepEqual(mayaVisit.messages.map((message) => [message.body, message.kind, message.wardrobe]),
    [["I passed!", "text", "scarf;"], ["❤️", "heart", "scarf;"]]);
  assert.equal((await anu("messages/ravi")).messages[0].body, "Reached safely");
  await guest("messages/maya", undefined, 401);
  await anu("messages/maya/read", { id: raviMessage.id }, 400);
  await anu("messages/maya/read", { id: mayaVisit.messages[1].id });
  assert.equal((await anu("messages/maya")).firstUnread, one.id);
  await anu("messages/maya/read", { id: one.id });
  assert.equal((await anu("messages/maya")).firstUnread, null);

  await anu("friends/maya/remove", {});
  await maya("messages/anu", undefined, 403);
  await maya("invites/redeem", firstInvite, 409);
});

test("alarm deletes messages seven days from their first read and preserves unread messages", async (t) => {
  const { anu, maya, runAlarm, alarmAt } = setup(t);
  t.mock.method(Date, "now", () => now);

  let now = 10 * day;
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await maya("invites/redeem", await anu("invites", {}));
  const message = () => ({ text: "hi", nonce: randomUUID(), character: "monkey" });
  const { id } = await anu("messages/maya", message());
  const unread = await anu("messages/maya", message());
  await maya("messages/anu/read", { id });
  assert.equal(alarmAt(), now + day);
  now += day;
  await runAlarm();
  assert.equal(alarmAt(), now + 6 * day);
  await maya("messages/anu/read", { id });
  now += 6 * day - 1;
  await runAlarm();
  assert.equal((await maya("messages/anu")).messages.length, 2);
  now += 1;
  await runAlarm();
  assert.deepEqual((await maya("messages/anu")).messages.map((m) => m.id), [unread.id]);
});

test("registration retries preserve identity and other devices cannot claim the handle", async (t) => {
  const { anu, maya } = setup(t);
  const first = await anu("register", { handle: "anu", character: "monkey" });
  const retried = await anu("register", { handle: "anu", character: "monkey" });
  assert.deepEqual(retried, first);
  await maya("register", { handle: "anu", character: "monkey" }, 409);
  await maya("register", { handle: "z", character: "monkey" }, 400);
});

test("display names can repeat and change without changing the connected account", async (t) => {
  const { anu, maya } = setup(t);
  const profile = (await anu("register", { display_name: "  Anu Rose  ", character: "monkey" })).profile;
  const friend = (await maya("register", { display_name: "Anu Rose", character: "billa" })).profile;
  assert.notEqual(profile.handle, friend.handle);
  assert.equal(profile.display_name, "Anu Rose");
  assert.equal(friend.display_name, "Anu Rose");
  await maya("invites/redeem", await anu("invites", {}));
  const updated = (await anu("profile", { display_name: "Anu" })).profile;
  assert.equal(updated.handle, profile.handle);
  const saved = (await maya("home")).peers[0];
  assert.equal(saved.handle, profile.handle);
  assert.equal(saved.display_name, "Anu");
  await anu("profile", { display_name: "\u202eHidden" }, 400);
});

test("home keeps the latest incoming message and updates the avatar independently", async (t) => {
  const { anu, maya, ravi } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await maya("invites/redeem", await anu("invites", {}));
  await ravi("invites/redeem", await anu("invites", {}));
  const { id } = await maya("messages/anu", { text: "I passed!", nonce: randomUUID(), character: "billa" });
  await ravi("messages/anu", { text: "Want to play?", nonce: randomUUID(), character: "chittu" });
  await maya("profile", { character: "devil", wardrobe: "glasses;" });
  await anu("messages/maya/read", { id });
  const { peers } = await anu("home");
  assert.deepEqual(peers.map((p) => [p.handle, p.character, p.preview, p.unread]), [
    ["ravi", "chittu", "Want to play?", 1],
    ["maya", "devil", "I passed!", 0],
  ]);
  assert.equal(peers[1].wardrobe, "glasses;");
  assert.equal((await anu("messages/maya")).messages[0].character, "billa");
});

test("receipt updates travel back to the sender after delivery and read", async (t) => {
  const { anu, maya, ravi } = setup(t);
  for (const [handle, device] of [["anu", anu], ["maya", maya], ["ravi", ravi]]) {
    await device("register", { handle, character: "monkey" });
  }
  await maya("invites/redeem", await anu("invites", {}));
  const { id } = await anu("messages/maya", { character: "monkey", text: "Hi", nonce: randomUUID(), journey: true });
  assert.equal((await maya("sync?after=0")).messages[0].receipt, "sent");
  const receiptPage = (after = 0) => anu(`sync?after=${id}&receipts_after=${after}`);
  assert.deepEqual((await receiptPage()).receipts, []);

  await ravi("receipts/delivered", { ids: [id] });
  await anu("receipts/delivered", { ids: [id] });
  assert.deepEqual((await receiptPage()).receipts, []);
  await maya("receipts/delivered", { ids: [id, id] });
  const [delivered] = (await receiptPage()).receipts;
  assert.equal(delivered.id, id);
  assert.equal(delivered.receipt, "delivered");
  assert.deepEqual((await maya("sync?after=0&receipts_after=0")).receipts, []);
  assert.deepEqual((await anu("visits/outgoing", { ids: [id] })).pending, [id]);
  assert.equal((await maya("home")).peers[0].unread, 1);

  await maya("messages/anu/read", { id });
  const [read] = (await receiptPage(delivered.revision)).receipts;
  assert.equal(read.id, id);
  assert.equal(read.receipt, "read");
  assert.ok(read.revision > delivered.revision);
  await maya("receipts/delivered", { ids: [id] });
  await maya("messages/anu/read", { id });
  assert.deepEqual((await receiptPage()).receipts, [read]);
  assert.deepEqual((await receiptPage(read.revision)).receipts, []);
  assert.equal((await maya("home")).peers[0].unread, 0);
});

test("a read in the inbox does not complete a floating round trip", async (t) => {
  const { anu, maya, ravi } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await maya("invites/redeem", await anu("invites", {}));
  const send = { text: "On my way!", nonce: randomUUID(), character: "monkey", journey: true };
  const trip = await anu("messages/maya", send);
  assert.equal(trip.journey, true);
  assert.deepEqual(await anu("messages/maya", { ...send, journey: false }), trip);
  assert.deepEqual((await anu("visits/outgoing", { ids: [trip.id] })).pending, [trip.id]);
  assert.deepEqual((await ravi("visits/outgoing", { ids: [trip.id] })).pending, []);
  await maya("messages/anu/read", { id: trip.id });
  assert.equal((await maya("messages/anu")).firstUnread, null);
  const [incoming] = (await maya("visits/incoming")).visits;
  assert.deepEqual([incoming.id, incoming.character, incoming.journey], [trip.id, "monkey", 1]);
  assert.deepEqual((await anu("visits/outgoing", { ids: [trip.id] })).pending, [trip.id]);

  await anu("visits/return", { id: trip.id }, 404);
  await ravi("visits/return", { id: trip.id }, 404);
  await maya("visits/return", { id: trip.id });
  await maya("visits/return", { id: trip.id });
  assert.deepEqual((await anu("visits/outgoing", { ids: [trip.id] })).pending, []);
  assert.deepEqual((await maya("visits/incoming")).visits, []);
});

test("actions use receiver choices and a rolling limit for each pair", async (t) => {
  const { anu, maya, ravi } = setup(t);
  let now = 59_900;
  t.mock.method(Date, "now", () => now);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await maya("invites/redeem", await anu("invites", {}));
  await ravi("invites/redeem", await anu("invites", {}));
  const makeAction = (kind) => ({ character: "monkey", kind, nonce: randomUUID(), journey: true });

  await maya("action-settings", { mode: "off", chosen: [] });
  await anu("messages/maya", makeAction("crack"), 403);
  await anu("messages/maya", { kind: "heart", character: "monkey", nonce: randomUUID() });
  await maya("action-settings", { mode: "chosen", chosen: ["anu"] });
  const first = makeAction("dance");
  const sent = await anu("messages/maya", first);
  await anu("messages/maya", makeAction("hug"));
  await anu("messages/maya", makeAction("splash"));
  assert.deepEqual(await anu("messages/maya", first), sent);
  now = 60_100;
  await anu("messages/maya", makeAction("nudge"), 429);
  await anu("messages/ravi", makeAction("party"));
  assert.equal((await maya("visits/incoming")).visits.find(({ id }) => id === sent.id).kind, "dance");

  now += 60_000;
  await anu("messages/maya", makeAction("sleep"));
  assert.deepEqual((await maya("sync?after=" + sent.id)).messages.map(({ kind }) => kind),
    ["hug", "splash", "sleep"]);
  assert.deepEqual((await anu("sync")).messages.map(({ kind }) => kind),
    ["heart", "dance", "hug", "splash", "party", "sleep"]);
  await maya("visits/return", { id: sent.id });
  assert.equal((await maya("visits/incoming")).visits.some(({ id }) => id === sent.id), false);
  assert.equal((await maya("sync")).messages.some(({ id }) => id === sent.id), true);
});

test("exact usernames, private profiles, and opt-in college discovery reveal only public appearance", async (t) => {
  const { anu, maya, ravi } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa",
    appearance: JSON.stringify({ facePortraitBase64: "", skinColor: 1000, analysisSummary: "private text" }) });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await anu("discovery", { username: "Anu_12", discoverable: true, college_code: "group-w2qx8fyv" });
  await maya("discovery", { username: "MAYA_12", discoverable: false, college_code: "group-w2qx8fyv" });
  assert.equal((await anu("search?username=maya_12")).profile, null);
  await anu("requests", { peer: "maya" }, 404);
  assert.deepEqual((await anu("college")).peers, []);
  await maya("discovery", { username: "maya_12", discoverable: true });
  await ravi("discovery", { username: "Maya_12", discoverable: true }, 409);
  await ravi("discovery", { username: "ravi_12", discoverable: true, college_code: "group-separate" });
  assert.equal((await anu("search?username=may")).profile, null);
  const found = (await anu("search?username=Maya_12")).profile;
  assert.deepEqual(Object.keys(found).sort(), ["appearance", "character", "display_name", "handle", "username", "wardrobe"]);
  assert.deepEqual(JSON.parse(found.appearance), { facePortraitBase64: "", skinColor: 1000 });
  await maya("profile", {
    character: "monkey",
    appearance: JSON.stringify({
      facePortraitBase64: "", skinColor: 1000, hairStyle: "SHORT_SWEPT", glasses: true,
      lookShapes: "v4|sample", analysisSummary: "private text", suggestionPrompt: "secret prompt",
      name: "Mani", id: "custom_3", relationship: "self", playfulness: 0.9,
      faceMesh: "m1|abc", faceShape: "oval", beardStyle: "goatee", hairTrace: "t1|xyz", companionScale: 1.3, ownMoustache: true,
    }),
    wardrobe: "hat;",
  });
  const updated = (await anu("search?username=Maya_12")).profile;
  assert.deepEqual(JSON.parse(updated.appearance), {
    facePortraitBase64: "", skinColor: 1000, hairStyle: "SHORT_SWEPT", glasses: true, lookShapes: "v4|sample",
    faceMesh: "m1|abc", faceShape: "oval", beardStyle: "goatee", hairTrace: "t1|xyz", companionScale: 1.3, ownMoustache: true,
  });
  assert.equal(updated.wardrobe, "hat;");
  assert.deepEqual((await anu("college")).peers.map((p) => p.username), ["maya_12"]);
  await maya("discovery", { username: "maya_12", discoverable: false });
  assert.deepEqual((await anu("college")).peers, []);
  assert.equal((await maya("discovery")).has_college, true);
});

test("only the recipient can accept or decline, and only acceptance opens the conversation", async (t) => {
  const { anu, maya, ravi } = setup(t);
  for (const [handle, device] of [["anu", anu], ["maya", maya], ["ravi", ravi]]) {
    await device("register", { handle, character: "monkey" });
    await device("discovery", { username: handle, discoverable: true });
  }
  const request = await anu("requests", { peer: "maya" });
  assert.equal((await maya("requests", { peer: "anu" })).incoming, true);
  assert.equal((await anu("requests", { peer: "maya" })).id, request.id);
  await anu("requests/respond", { id: request.id, accept: true }, 404);
  await anu("messages/maya", { kind: "dance", character: "monkey", nonce: randomUUID() }, 403);
  assert.equal((await maya("requests")).requests[0].incoming, true);
  assert.equal((await maya("requests/respond", { id: request.id, accept: true })).state, "accepted");
  assert.deepEqual((await anu("requests")).requests, []);
  const activity = (await anu("activity")).accepted;
  assert.deepEqual(activity.map(event => [event.id, event.profile.handle]), [[request.id, "maya"]]);
  assert.ok(activity[0].accepted_at > 0);
  assert.deepEqual((await maya("activity")).accepted, []);
  await anu("messages/maya", { character: "monkey", text: "Hello", nonce: randomUUID() });
  assert.equal((await maya("home")).peers.length, 1);

  const declined = await ravi("requests", { peer: "maya" });
  await maya("requests/respond", { id: declined.id, accept: false });
  await maya("requests/respond", { id: declined.id, accept: true }, 409);
  await ravi("requests", { peer: "maya" }, 429);
  await maya("messages/ravi", undefined, 403);
  assert.deepEqual((await ravi("activity")).accepted, []);
  await maya("friends/anu/block", {});
  assert.deepEqual((await anu("activity")).accepted, []);
});

test("request retries count once and each account has a ten-request UTC-day limit", async (t) => {
  const { anu, device } = setup(t);
  let now = 20 * day;
  t.mock.method(Date, "now", () => now);
  await anu("register", { handle: "anu", character: "monkey" });
  for (const [index, token] of [..."0123456789e"].entries()) {
    const peer = device(token);
    const handle = "peer_" + index;
    await peer("register", { handle, character: "billa" });
    await peer("discovery", { username: handle, discoverable: true });
  }
  for (let i = 0; i < 10; i++) {
    const request = await anu("requests", { peer: "peer_" + i });
    assert.equal((await anu("requests", { peer: "peer_" + i })).id, request.id);
  }
  await anu("requests", { peer: "peer_10" }, 429);
  now += day;
  await anu("requests", { peer: "peer_10" });
});

test("block hides the pair both ways, cancels a queued visit, and requires reconnect after unblock", async (t) => {
  const { anu, maya } = setup(t);
  for (const [handle, device] of [["anu", anu], ["maya", maya]]) {
    await device("register", { handle, character: "monkey" });
    await device("discovery", { username: handle, discoverable: true, college_code: "same-class-7a1q" });
  }
  await maya("invites/redeem", await anu("invites", {}));
  const oldInvite = await maya("invites", {});
  const msg = { character: "monkey", kind: "dance", nonce: randomUUID(), journey: true };
  const trip = await maya("messages/anu", msg);
  await anu("friends/maya/report", { reason: "harassment" });
  await anu("friends/maya/block", {});
  assert.deepEqual((await anu("blocks")).peers.map(p => p.handle), ["maya"]);
  assert.deepEqual((await maya("blocks")).peers, []);
  assert.equal((await maya("search?username=anu")).profile, null);
  assert.deepEqual((await anu("college")).peers, []);
  assert.deepEqual((await maya("home")).peers, []);
  assert.deepEqual((await anu("visits/incoming")).visits, []);
  assert.deepEqual((await maya("visits/outgoing", { ids: [trip.id] })).pending, []);
  assert.deepEqual((await anu("sync")).messages, []);
  await maya("messages/anu", msg, 403);
  await maya("requests", { peer: "anu" }, 404);
  await anu("invites/redeem", oldInvite, 404);
  await maya("friends/anu/unblock", {});
  await maya("requests", { peer: "anu" }, 404);
  await anu("friends/maya/unblock", {});
  await maya("messages/anu", { ...msg, nonce: randomUUID() }, 403);
  const pending = await maya("requests", { peer: "anu" });
  await anu("requests/respond", { id: pending.id, accept: true });
  assert.deepEqual((await anu("visits/incoming")).visits, []);
});

test("owner stats protect counts, separate actions, and status and streak stay between accepted friends", async (t) => {
  const { anu, maya, ravi, stats, ownerKey } = setup(t);
  let now = 50 * day + 100;
  t.mock.method(Date, "now", () => now);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  for (const [handle, device] of [["anu", anu], ["maya", maya]]) {
    await device("discovery", { username: handle, discoverable: true, college_code: "group-8210x" });
  }
  const firstInvite = await anu("invites", {});
  const pending = await anu("requests", { peer: "maya" });
  await maya("requests/respond", { id: pending.id, accept: true });
  await maya("status", { status: "in_class" });
  assert.equal((await anu("search?username=maya")).profile.status, undefined);
  const send = text => ({ character: "monkey", text, nonce: randomUUID() });
  await anu("messages/maya", send("sample private text"));
  await maya("messages/anu", send("hello"));
  assert.equal((await anu("home")).peers[0].streak, 1);
  now += day - 50;
  await ravi("register", { handle: "ravi", character: "chittu" });
  await ravi("invites/redeem", firstInvite);
  await anu("invites", {});
  await anu("messages/maya", send("second day"));
  const yesterdayStreak = (await anu("home")).peers.find(p => p.handle === "maya");
  assert.equal(yesterdayStreak.streak, 1);
  assert.equal(yesterdayStreak.streak_ends_at, (Math.floor(now / day) + 1) * day);
  await maya("messages/anu", send("second reply"));
  await maya("messages/anu", { ...send(""), kind: "dance" });
  await ravi("friends/anu/report", { reason: "other" });
  await ravi("friends/anu/report", { reason: "spam" });
  const friend = (await anu("home")).peers.find(p => p.handle === "maya");
  assert.deepEqual([friend.status, friend.streak, friend.streak_ends_at], ["in_class", 2, 0]);
  assert.equal((await stats()).status, 401);
  assert.equal((await stats("a".repeat(64))).status, 401);
  await anu("_owner-stats", undefined, 404);
  const response = await stats(ownerKey);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("Cache-Control"), "no-store");
  const { users_per_college_code: college, usage, ...counts } = await response.json();
  assert.equal(usage.pairs_today, 1);
  assert.deepEqual(counts, {
    users_total: 3, users_today: 1, users_with_google: 0, users_with_phone: 0, active_today: 3, active_this_week: 3, messages_today: 2, actions_today: 1,
    requests_sent: 1, requests_accepted: 1, invites_today: 1, invites_used: 1, reports_today: 1
  });
  assert.deepEqual(college.map(group => group.users), [2]);
  assert.match(college[0].college_id, /^[0-9a-f]{16}$/);
  now += 2 * day;
  assert.equal((await anu("home")).peers.find(p => p.handle === "maya").streak, 0);
});

test("Google sign-in links an account and restores it on a new phone", async (t) => {
  const { anu, maya, guest, device, stats, ownerKey } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  assert.equal((await anu("home")).google, false);
  await anu("google/link", { id_token: "forged" }, 401);
  assert.equal((await anu("google/link", { id_token: "google:111" })).google, true);
  assert.equal((await anu("home")).google, true);
  await maya("google/link", { id_token: "google:111" }, 409);

  // a brand-new phone (never registered) restores anu's account; the old phone is signed out
  await guest("google/restore", { id_token: "google:999" }, 404);
  const restored = await guest("google/restore", { id_token: "google:111" });
  assert.equal(restored.profile.handle, "anu");
  assert.equal((await guest("home")).profile.handle, "anu");
  await anu("home", undefined, 401);
  // a phone that already has another account can't take it over
  await maya("google/restore", { id_token: "google:111" }, 409);
  const response = await stats(ownerKey);
  assert.equal((await response.json()).users_with_google, 1);
});

test("verifyGoogleIdToken checks signature, issuer, audience and expiry", async () => {
  const pair = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048,
    publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"]);
  const jwk = { ...(await crypto.subtle.exportKey("jwk", pair.publicKey)), kid: "k1" };
  const enc = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
  const now = Date.now();
  async function token(claims, kid = "k1", key = pair.privateKey) {
    const head = enc({ alg: "RS256", kid, typ: "JWT" }) + "." + enc(claims);
    const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(head));
    return head + "." + Buffer.from(sig).toString("base64url");
  }
  const good = { iss: "https://accounts.google.com", aud: "web-client", sub: "12345", exp: now / 1000 + 600, iat: now / 1000 };
  const opts = { keys: [jwk], now };
  assert.equal((await verifyGoogleIdToken(await token(good), ["web-client"], opts)).sub, "12345");
  for (const bad of [{ ...good, aud: "other-app" }, { ...good, iss: "evil.example" }, { ...good, exp: now / 1000 - 3600 }]) {
    await assert.rejects(verifyGoogleIdToken(await token(bad), ["web-client"], opts), GoogleTokenError);
  }
  const other = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048,
    publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"]);
  await assert.rejects(verifyGoogleIdToken(await token(good, "k1", other.privateKey), ["web-client"], opts), GoogleTokenError);
  await assert.rejects(verifyGoogleIdToken(await token(good, "k9"), ["web-client"], opts), GoogleTokenError);
  await assert.rejects(verifyGoogleIdToken(await token(good), [], opts), GoogleTokenError);
});

test("gifts support optional one-line notes, respect action settings and rate limits, and smile quick reply works", async (t) => {
  const { anu, maya, stats, ownerKey } = setup(t);
  let now = 80 * day + 100;
  t.mock.method(Date, "now", () => now);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await maya("invites/redeem", await anu("invites", {}));

  const makeGift = (kind, text) => ({ character: "monkey", kind, nonce: randomUUID(), ...(text === undefined ? {} : { text }) });
  // Action settings off blocks gifts too, while smile quick reply still goes through.
  await maya("action-settings", { mode: "off", chosen: [] });
  await anu("messages/maya", makeGift("flower_shower"), 403);
  const smile = await anu("messages/maya", { character: "monkey", kind: "smile", nonce: randomUUID() });
  assert.equal((await maya("messages/anu")).messages.find((m) => m.id === smile.id).body, "😊");

  await maya("action-settings", { mode: "everyone", chosen: [] });
  // Note validation: >80 chars or newline rejected.
  await anu("messages/maya", makeGift("cake", "a".repeat(81)), 400);
  await anu("messages/maya", makeGift("cake", "Happy\nBirthday"), 400);

  // Valid gifts: blank note falls back to default label; custom 1-line note is preserved.
  const g1 = await anu("messages/maya", makeGift("flower_shower", ""));
  const g2 = await anu("messages/maya", makeGift("cake", "  Happy Birthday Maya!  "));
  const g3 = await anu("messages/maya", makeGift("fireworks", "Boom! 🎆"));
  // 4th animated action/gift in same rolling minute hits 429.
  await anu("messages/maya", makeGift("flower_shower"), 429);

  const thread = (await maya("messages/anu")).messages;
  assert.equal(thread.find((m) => m.id === g1.id).body, "🌸 Flower shower");
  assert.equal(thread.find((m) => m.id === g2.id).body, "Happy Birthday Maya!");
  assert.equal(thread.find((m) => m.id === g3.id).body, "Boom! 🎆");

  const counts = await (await stats(ownerKey)).json();
  assert.equal(counts.actions_today, 3);
  assert.equal(counts.messages_today, 1);
});

test("push token registration sends private wake-up pings for messages and requests and clears stale tokens", async (t) => {
  const pushes = [];
  let stale = false;
  const { anu, maya } = setup(t, {
    sendPush: async (token, data) => {
      pushes.push({ token, data });
      return { ok: !stale, unregistered: stale };
    },
  });
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await maya("discovery", { username: "maya_push", discoverable: true });

  assert.deepEqual(await anu("push/register", { token: "fcm-token-anu" }), { registered: true });
  assert.deepEqual(await maya("push/register", { token: "fcm-token-1" }), { registered: true });
  const req = await anu("requests", { peer: "maya" });
  await new Promise((r) => setTimeout(r, 10));
  assert.equal(pushes.length, 1);
  assert.deepEqual(pushes[0], { token: "fcm-token-1", data: { type: "request", peer: "anu", id: String(req.id) } });

  await maya("requests/respond", { id: req.id, accept: true });
  await new Promise((r) => setTimeout(r, 10));
  assert.equal(pushes.length, 2);
  assert.deepEqual(pushes[1], { token: "fcm-token-anu", data: { type: "request_accepted", peer: "maya", id: String(req.id) } });

  const msg = await anu("messages/maya", { character: "monkey", text: "Secret text", nonce: randomUUID() });
  await new Promise((r) => setTimeout(r, 10));
  assert.equal(pushes.length, 3);
  assert.deepEqual(pushes[2], { token: "fcm-token-1", data: { type: "message", peer: "anu", id: String(msg.id) } });
  // Message text must never leak into FCM push data.
  assert.equal(JSON.stringify(pushes[2]).includes("Secret text"), false);

  // Stale UNREGISTERED token is automatically cleared so later messages don't keep trying it.
  stale = true;
  await anu("messages/maya", { character: "monkey", text: "Second", nonce: randomUUID() });
  await new Promise((r) => setTimeout(r, 10));
  assert.equal(pushes.length, 4);
  await anu("messages/maya", { character: "monkey", text: "Third", nonce: randomUUID() });
  await new Promise((r) => setTimeout(r, 10));
  assert.equal(pushes.length, 4);
});

test("privacy policy and account deletion pages are served publicly", async () => {
  const privacy = await worker.fetch(new Request("https://visits.test/privacy"), {});
  assert.equal(privacy.status, 200);
  assert.match(privacy.headers.get("Content-Type"), /text\/html/);
  assert.match(await privacy.text(), /Privacy Policy/);

  const del = await worker.fetch(new Request("https://visits.test/delete-account"), {});
  assert.equal(del.status, 200);
  assert.match(del.headers.get("Content-Type"), /text\/html/);
  assert.match(await del.text(), /Delete Your PopPal Account/);
});

test("a superpower carries the sender's chosen power id, and nothing else does", async (t) => {
  const { anu, maya } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await maya("invites/redeem", await anu("invites", {}));
  await anu("messages/maya", { character: "monkey", kind: "power", power: "rocket", nonce: randomUUID() });
  await anu("messages/maya", { character: "monkey", kind: "power", power: "Rocket!; DROP", nonce: randomUUID() });
  await anu("messages/maya", { character: "monkey", kind: "dance", power: "rocket", nonce: randomUUID() });
  const got = (await maya("messages/anu")).messages.map((m) => [m.kind, m.power]);
  assert.deepEqual(got, [["power", "rocket"], ["power", null], ["dance", null]]);
  assert.equal((await maya("visits/incoming")).visits[0].power, "rocket");
});

test("new sendable effects, characters and powers work by pattern while keeping rate limits and settings", async (t) => {
  const { anu, maya, guest, stats, ownerKey } = setup(t);
  let now = 90 * day + 100;
  t.mock.method(Date, "now", () => now);
  await anu("register", { handle: "anu", character: "zorp_v2" });
  await maya("register", { handle: "maya", character: "jelly_slime_9" });
  await maya("invites/redeem", await anu("invites", {}));

  const sendEffect = (kind, extra = {}) => ({ character: "zorp_v2", kind, nonce: randomUUID(), ...extra });

  // Authentication and invalid effect names are still rejected.
  await guest("messages/maya", sendEffect("rainbow_cloud"), 401);
  for (const bad of ["", "a", "UFO_BEAM", "ufo-beam", "has space", "../etc", "a".repeat(41), 123]) {
    await anu("messages/maya", sendEffect(bad), 400);
  }
  await anu("messages/maya", sendEffect("rainbow_cloud", { character: "bad!char" }), 400);

  // Friend's action settings block future custom effects just like built-in ones.
  await maya("action-settings", { mode: "off", chosen: [] });
  await anu("messages/maya", sendEffect("rainbow_cloud"), 403);
  await maya("action-settings", { mode: "chosen", chosen: ["anu"] });

  // Optional gift note validation still applies to future custom effects.
  await anu("messages/maya", sendEffect("rainbow_cloud", { text: "a".repeat(81) }), 400);
  await anu("messages/maya", sendEffect("rainbow_cloud", { text: "line1\nline2" }), 400);

  // Known (ufo_beam), future custom effect (rainbow_cloud), and future power name all work without a server deploy.
  const ufo = await anu("messages/maya", sendEffect("ufo_beam"));
  const future = await anu("messages/maya", sendEffect("rainbow_cloud"));
  const futurePower = await anu("messages/maya", sendEffect("power", { power: "mega_tractor_beam_2" }));
  // 4th animated send within the rolling minute still hits 429.
  await anu("messages/maya", sendEffect("galaxy_pop_99"), 429);

  // Custom effects never count toward streaks.
  await maya("messages/anu", { character: "jelly_slime_9", kind: "rainbow_cloud", nonce: randomUUID() });
  assert.equal((await anu("home")).peers[0].streak, 0);

  const thread = (await maya("messages/anu")).messages;
  assert.equal(thread.find((m) => m.id === ufo.id).body, "🛸 UFO beam");
  assert.equal(thread.find((m) => m.id === future.id).body, "✨ Rainbow cloud");
  assert.equal(thread.find((m) => m.id === futurePower.id).power, "mega_tractor_beam_2");

  const counts = await (await stats(ownerKey)).json();
  assert.equal(counts.actions_today, 4);
  assert.equal(counts.messages_today, 0);
});

// v10.121 phone numbers and contact matching
const numberHash = (n) => createHash("sha256").update(n).digest("hex");

test("a saved mobile number lets contacts find you, without the server keeping numbers or contact lists", async (t) => {
  const { anu, maya, ravi, guest, runAlarm } = setup(t, { PHONE_PEPPER: "test-pepper-0123456789" });
  for (const [handle, phone] of [["anu", anu], ["maya", maya], ["ravi", ravi]]) await phone("register", { handle, character: "monkey" });
  assert.deepEqual(await maya("phone"), { phone: false, verified: false, findable: true });
  await maya("phone", { hash: "+919876543210" }, 400);
  assert.deepEqual(await maya("phone", { hash: numberHash("+919876543210") }), { phone: true, verified: false, findable: true });
  await ravi("phone", { hash: numberHash("+919811111111"), findable: false });

  // anu's contacts: maya, ravi (not findable), a stranger, and anu herself
  await anu("phone", { hash: numberHash("+919800000000") });
  const contacts = ["+919876543210", "+919811111111", "+919822222222", "+919800000000"].map(numberHash);
  const { matches } = await anu("contacts/match", { hashes: contacts });
  assert.deepEqual(matches.map((m) => [m.hash, m.profile.handle]), [[contacts[0], "maya"]]);
  assert.deepEqual(Object.keys(matches[0].profile).sort(), ["appearance", "character", "display_name", "handle", "username", "wardrobe"]);

  // maya never turned on username search, but a contact match may still send her a request
  await ravi("requests", { peer: "maya" }, 404);
  assert.equal((await anu("requests", { peer: "maya" })).incoming, false);

  // turning "find me by my number" off hides her; removing the number too
  await maya("phone", { findable: false });
  assert.deepEqual((await anu("contacts/match", { hashes: contacts })).matches, []);
  await maya("phone", { findable: true });
  assert.equal((await anu("contacts/match", { hashes: contacts })).matches.length, 1);
  await maya("phone", { hash: null });
  assert.deepEqual((await anu("contacts/match", { hashes: contacts })).matches, []);

  // the server keeps only a keyed hash of each saved number, and no contact list
  await guest("contacts/match", { hashes: contacts }, 401);
  await anu("contacts/match", { hashes: ["nope"] }, 400);
  await anu("contacts/match", { hashes: Array.from({ length: 201 }, (_, i) => numberHash("+9190000" + i)) }, 400);
  await runAlarm();
});

test("contact matching shows everyone who claimed a number, hides blocked accounts and is rate limited", async (t) => {
  const { anu, maya, ravi, device } = setup(t, { PHONE_PEPPER: "test-pepper-0123456789" });
  for (const [handle, phone] of [["anu", anu], ["maya", maya], ["ravi", ravi]]) await phone("register", { handle, character: "monkey" });
  const shared = numberHash("+919876543210");
  await maya("phone", { hash: shared });
  await ravi("phone", { hash: shared });   // someone typed maya's number as theirs
  assert.deepEqual((await anu("contacts/match", { hashes: [shared] })).matches.map((m) => m.profile.handle).sort(), ["maya", "ravi"]);
  await anu("friends/ravi/block", {});
  assert.deepEqual((await anu("contacts/match", { hashes: [shared] })).matches.map((m) => m.profile.handle), ["maya"]);

  // a big contact list counts every number against the daily allowance
  const other = device("e");
  await other("register", { handle: "eela", character: "monkey" });
  const many = Array.from({ length: 200 }, (_, i) => numberHash("+91912345" + String(i).padStart(4, "0")));
  for (let i = 0; i < 15; i++) await other("contacts/match", { hashes: many });
  await other("contacts/match", { hashes: many.slice(0, 1) }, 429);
});

test("phone numbers wait for the server secret before they are accepted", async (t) => {
  const { anu } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await anu("phone", { hash: numberHash("+919876543210") }, 503);
  await anu("contacts/match", { hashes: [numberHash("+919876543210")] }, 503);
  assert.deepEqual((await anu("contacts/match", { hashes: [] })).matches, []);
});

test("delete my account removes everything the server keeps about it, and friends just lose the link", async (t) => {
  const { anu, maya, ravi, stats: rawStats, ownerKey } = setup(t);
  const stats = async () => (await (await rawStats(ownerKey)).json()).usage;
  const users = async () => (await (await rawStats(ownerKey)).json()).users_total;
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  await maya("invites/redeem", await anu("invites", {}));
  await ravi("invites/redeem", await maya("invites", {}));
  await anu("messages/maya", { character: "monkey", text: "hi", nonce: randomUUID() });
  await maya("messages/anu", { character: "billa", text: "hello", nonce: randomUUID() });
  await anu("messages/maya", { character: "monkey", kind: "dance", nonce: randomUUID() });
  let s = await stats();
  assert.equal(s.pairs_today, 1);
  assert.equal(s.senders_today, 2);
  assert.deepEqual(s.kinds_this_week.map((k) => k.kind).sort(), ["dance", "text"]);
  assert.equal(s.signups_last_14_days[0].joined_users, 3);
  assert.equal(s.signups_last_14_days[0].sent_any, 2);

  await maya("account/delete", {}, 400);
  assert.deepEqual(await maya("account/delete", { confirm: "DELETE" }), { deleted: true });
  await maya("home", undefined, 401);
  assert.deepEqual((await anu("home")).peers, []);
  assert.deepEqual((await ravi("home")).peers, []);
  s = await stats();
  assert.equal(await users(), 2);
  assert.equal(s.pairs_today, 0);
  assert.equal(s.senders_today, 1);
  assert.equal(s.accounts_deleted_month, 1);
  // The username is free again for someone new.
  await maya("register", { handle: "maya", character: "billa" });
});

test("the owner page installs as a phone app and shows nothing without the key", async () => {
  const env = { OWNER_STATS_KEY: "k".repeat(40), VISITS: { idFromName: (n) => n, get: () => ({ fetch: () => new Response("{}") }) } };
  const get = (p) => worker.fetch(new Request("https://visits.example" + p), env);
  const page = await (await get("/owner")).text();
  assert.match(page, /rel="manifest" href="\/owner\/manifest.json"/);
  const manifest = await (await get("/owner/manifest.json")).json();
  assert.equal(manifest.display, "standalone");
  assert.deepEqual(manifest.icons.map((i) => i.sizes), ["192x192", "512x512"]);
  for (const size of [192, 512]) {
    const icon = new Uint8Array(await (await get(`/owner/icon-${size}.png`)).arrayBuffer());
    assert.deepEqual([...icon.slice(1, 4)], [80, 78, 71]);   // "PNG"
  }
  assert.equal((await get("/owner/sw.js")).headers.get("Content-Type"), "text/javascript");
  assert.equal((await get("/owner/nope")).status, 404);
  assert.equal((await get("/v1/owner/stats")).status, 401);
});

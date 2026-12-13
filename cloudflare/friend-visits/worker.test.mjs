import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import worker, { Visits } from "./worker.mjs";

function setup(t) {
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
  const visits = new Visits({ storage });
  const env = { VISITS: { idFromName: (name) => name, get: () => visits } };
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
  return { anu: device("a"), maya: device("b"), ravi: device("c"), guest: device("d"),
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
  const day = 86_400_000;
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

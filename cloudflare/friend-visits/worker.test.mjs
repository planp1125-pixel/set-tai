import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import worker, { Visits } from "./worker.mjs";

function setup(t) {
  const database = new DatabaseSync(":memory:");
  t.after(() => database.close());
  const storage = {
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
  return { anu: device("a"), maya: device("b"), ravi: device("c"), guest: device("d") };
}

test("one handle connects to two friends and offline messages stay in each visit", async (t) => {
  const { anu, maya, ravi, guest } = setup(t);
  await anu("register", { handle: "anu", character: "monkey" });
  await maya("register", { handle: "maya", character: "billa" });
  await ravi("register", { handle: "ravi", character: "chittu" });
  assert.equal((await maya("profiles/anu")).profile.handle, "anu");
  await maya("friends/anu", {});
  await ravi("friends/anu", {});
  assert.equal((await anu("home")).peers.length, 2);
  await maya("messages/anu", { text: "Before approval", nonce: randomUUID(), character: "billa" }, 403);
  await maya("friends/anu/accept", {}, 404);
  await anu("friends/maya/accept", {});
  await anu("friends/ravi/accept", {});
  await ravi("messages/maya", undefined, 403);

  const first = { text: "I passed!", nonce: randomUUID(), character: "billa" };
  const one = await maya("messages/anu", first);
  assert.deepEqual(await maya("messages/anu", first), one);
  await maya("messages/anu", { ...first, nonce: randomUUID(), text: "Let's celebrate." });
  const raviMessage = await ravi("messages/anu", { ...first, nonce: randomUUID(), character: "chittu" });
  const mayaVisit = await anu("messages/maya");
  assert.equal(mayaVisit.firstUnread, one.id);
  assert.deepEqual(mayaVisit.messages.map((message) => message.body), ["I passed!", "Let's celebrate."]);
  await guest("messages/maya", undefined, 401);
  await anu("messages/maya/read", { id: raviMessage.id }, 400);
  await anu("messages/maya/read", { id: one.id });
  assert.equal((await anu("messages/maya")).firstUnread, mayaVisit.messages[1].id);
  assert.equal((await anu("messages/ravi")).firstUnread, raviMessage.id);

  await anu("friends/maya/remove", {});
  await maya("messages/anu", undefined, 403);
  await anu("friends/maya", {});
  await maya("friends/anu/accept", {});
  assert.equal((await anu("messages/maya")).firstUnread, null);
});

test("registration retries preserve identity and other devices cannot claim the handle", async (t) => {
  const { anu, maya } = setup(t);
  const first = await anu("register", { handle: "anu", character: "monkey" });
  const retried = await anu("register", { handle: "anu", character: "monkey" });
  assert.deepEqual(retried, first);
  await maya("register", { handle: "anu", character: "monkey" }, 409);
  await maya("register", { handle: "z", character: "monkey" }, 400);
});

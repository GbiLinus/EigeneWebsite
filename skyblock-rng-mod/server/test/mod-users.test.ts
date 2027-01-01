// Run with: node --test "server/test/*.test.ts"   (Node 22.18 or newer; no packages needed)
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";

import { type Card, certificate, cleanLook, makeHandler, type Mojang, realMojang, type Store, supabaseStore } from "../supabase/functions/mod-users/index.ts";

/** Requests the game's own code wrote and signed; the mod's unit test reads the same file. */
const fixture = JSON.parse(readFileSync(new URL("./fixture.json", import.meta.url), "utf8"));
const ID = "0123456789abcdef0123456789abcdef";
const BASE = "https://example.test/mod-users";

class Memory implements Store {
  cards = new Map<string, Card>();
  reads = 0;
  async list() {
    this.reads++;
    return [...this.cards.values()].sort((a, b) => (a.id < b.id ? -1 : 1));
  }
  async put(card: Card) {
    if ((this.cards.get(card.id)?.t ?? 0) > card.t) return false;
    this.cards.set(card.id, card);
    return true;
  }
  async remove(id: string, t: number) {
    if ((this.cards.get(id)?.t ?? 0) <= t) this.cards.delete(id);
  }
}

function setup(change: Partial<Mojang> = {}) {
  const store = new Memory();
  const time = { now: fixture.now as number };
  const mojang: Mojang = { keys: async () => [fixture.mojang], name: async (id) => (id === ID ? "Miner_Max" : null), ...change };
  const handler = makeHandler(store, mojang, () => time.now);
  const post = (page: string, value: unknown) => handler(new Request(`${BASE}/${page}`, { method: "POST", body: typeof value === "string" ? value : JSON.stringify(value) }));
  const get = (tag = "") => handler(new Request(`${BASE}/cards`, { headers: tag ? { "if-none-match": tag } : {} }));
  return { store, time, post, get };
}

/** Keys as Mojang and the game have them, made here. */
async function account(id: string, expires: number) {
  const make = (hash: string) => crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash }, true, ["sign", "verify"]);
  const base64 = (data: ArrayBuffer | Uint8Array) => Buffer.from(data as Uint8Array).toString("base64");
  const mojang = await make("SHA-1");
  const own = await make("SHA-256");
  const key = new Uint8Array(await crypto.subtle.exportKey("spki", own.publicKey));
  const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", mojang.privateKey, certificate(id, expires, key));
  return {
    mojang: base64(new Uint8Array(await crypto.subtle.exportKey("spki", mojang.publicKey))),
    async request(purpose: string, card: unknown) {
      const text = JSON.stringify(card);
      const signed = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", own.privateKey, new TextEncoder().encode(purpose + text));
      return { card: text, key: { expires, key: base64(key), signature: base64(new Uint8Array(signature)) }, signature: base64(new Uint8Array(signed)) };
    },
  };
}

test("a card the game signed goes on the list, and off it again", async () => {
  const { post, get } = setup();
  assert.equal((await post("card", fixture.publish)).status, 200);
  const answer = await get();
  assert.equal(answer.status, 200);
  const { cards } = (await answer.json()) as { cards: Card[] };
  assert.deepEqual(cards, [{ id: ID, name: "Miner_Max", t: fixture.now, look: JSON.parse(fixture.publish.card).look }]);
  assert.equal((await post("remove", fixture.remove)).status, 200);
  assert.deepEqual(await (await get()).json(), { cards: [] });
});

test("the list comes again only when it has changed", async () => {
  const { store, time, post, get } = setup();
  const tag = (await get()).headers.get("etag")!;
  assert.equal((await get(tag)).status, 304);
  assert.equal((await get("W/" + tag)).status, 304);
  assert.equal(store.reads, 1, "every request reads the database");
  await post("card", fixture.publish);
  const changed = await get(tag);
  assert.equal(changed.status, 200);
  assert.notEqual(changed.headers.get("etag"), tag);
  time.now += 31_000;
  assert.equal((await get(changed.headers.get("etag")!)).status, 304);
});

test("nobody can write a card for somebody else", async () => {
  const { store, post } = setup();
  const other = JSON.parse(fixture.publish.card);
  const refused: [string, unknown][] = [
    ["another text", { ...fixture.publish, card: JSON.stringify({ ...other, name: "Somebody" }) }],
    ["another account", { ...fixture.publish, card: JSON.stringify({ ...other, id: "f".repeat(32) }) }],
    ["a longer key", { ...fixture.publish, key: { ...fixture.publish.key, expires: fixture.publish.key.expires + 1 } }],
    ["no signature of Mojang", { ...fixture.publish, key: { ...fixture.publish.key, signature: fixture.publish.signature } }],
    ["a request to be removed", fixture.remove],
  ];
  for (const [what, request] of refused) {
    assert.equal((await post("card", request)).status, 403, what);
  }
  assert.equal((await post("remove", fixture.publish)).status, 403, "a card as a request to be removed");
  assert.equal(store.cards.size, 0);
});

test("a key of somebody who is not Mojang is worth nothing", async () => {
  const forged = await account(ID, fixture.now + 1000);
  const { post } = setup();
  const request = await forged.request("rngdropfx-card-v1\n", { id: ID, name: "Miner_Max", t: fixture.now });
  assert.equal((await post("card", request)).status, 403);
  const trusted = setup({ keys: async () => [fixture.mojang, forged.mojang] });
  assert.equal((await trusted.post("card", request)).status, 200);
});

test("the name is the one of the account", async () => {
  for (const name of ["Somebody", null]) {
    const { post } = setup({ name: async () => name });
    assert.equal((await post("card", fixture.publish)).status, 403);
  }
});

test("old requests and old keys are refused, and an old card replaces no newer one", async () => {
  const late = setup();
  late.time.now += 2 * 60 * 60 * 1000;
  assert.equal((await late.post("card", fixture.publish)).status, 403);
  const person = await account(ID, fixture.now + 1000);
  const { time, store, post } = setup({ keys: async () => [person.mojang] });
  const send = async (t: number) => (await post("card", await person.request("rngdropfx-card-v1\n", { id: ID, name: "Miner_Max", t }))).json();
  assert.deepEqual(await send(fixture.now + 5), { stored: true });
  assert.deepEqual(await send(fixture.now), { stored: false });
  assert.equal(store.cards.get(ID)!.t, fixture.now + 5);
  time.now += 2000;
  assert.equal((await post("card", await person.request("rngdropfx-card-v1\n", { id: ID, name: "Miner_Max", t: time.now }))).status, 403);
});

test("a look holds colours and choices, never a text", () => {
  const name = { c: "#FF0000 #0000FF", e: "PULSE", m: "WAVY", s: 1.5, f: "bu" };
  assert.deepEqual(cleanLook({ name, rank: "name", level: { c: "RAINBOW" }, before: "★", after: "❤" }), { name, rank: "name", level: { c: "RAINBOW" }, before: "★", after: "❤" });
  assert.deepEqual(cleanLook({ name: { c: "#FF0000", e: "buy coins", m: 3, s: 99, f: "xyz", more: "text" }, rank: "other", before: "ab", after: "x", text: "hi" }), { name: { c: "#FF0000" } });
  for (const bad of [undefined, null, [], "text", { name: { c: "red" } }, { name: { c: "#FF0000 ".repeat(6).trim() } }, { rank: "name" }]) {
    assert.equal(cleanLook(bad), undefined);
  }
});

test("nonsense gets an answer and never an error of the server", async () => {
  const { post, get } = setup();
  const handler = makeHandler(new Memory(), { keys: async () => [], name: async () => null });
  assert.equal((await handler(new Request(`${BASE}/other`))).status, 404);
  assert.equal((await handler(new Request(`${BASE}/card`))).status, 404);
  for (const request of ["", "[]", "{", "{}", { card: 1, key: {} }, { card: "{}", key: {} }, { card: "[", key: {} }, { ...fixture.publish, key: {} }, { ...fixture.publish, key: { ...fixture.publish.key, key: "%" } }]) {
    const status = (await post("card", request)).status;
    assert.ok(status === 400 || status === 403, `${status} for ${JSON.stringify(request).slice(0, 60)}`);
  }
  assert.equal((await post("card", "x".repeat(9000))).status, 413);
  assert.equal((await get()).status, 200);
});

test("when Mojang or the database does not answer, the game is told to come back", async () => {
  const quiet = console.error;
  console.error = () => {};
  try {
    const { post } = setup({ name: async () => { throw new Error("down"); } });
    assert.equal((await post("card", fixture.publish)).status, 503);
  } finally {
    console.error = quiet;
  }
});

test("what the database and Mojang are asked", async () => {
  const asked: { url: string; init?: RequestInit }[] = [];
  const answers: Response[] = [];
  const ask = (async (url: string, init?: RequestInit) => {
    asked.push({ url, init });
    return answers.shift()!;
  }) as unknown as typeof fetch;

  answers.push(Response.json(true), Response.json([]), new Response(null, { status: 204 }));
  const store = supabaseStore("https://db.test", "sb_secret_x", ask);
  assert.equal(await store.put({ id: ID, name: "Miner_Max", t: 5 }), true);
  assert.deepEqual(await store.list(), []);
  await store.remove(ID, 6);
  assert.deepEqual(asked.map((one) => one.url), ["card_put", "card_list", "card_remove"].map((name) => `https://db.test/rest/v1/rpc/${name}`));
  assert.deepEqual(JSON.parse(asked[0].init!.body as string), { card_id: ID, card_name: "Miner_Max", card_look: null, card_t: 5 });
  assert.equal(new Headers(asked[0].init!.headers).get("apikey"), "sb_secret_x");
  assert.equal(new Headers(asked[0].init!.headers).get("authorization"), null);
  answers.push(Response.json([]));
  await supabaseStore("https://db.test", "eyJold", ask).list();
  assert.equal(new Headers(asked[3].init!.headers).get("authorization"), "Bearer eyJold");

  asked.length = 0;
  answers.push(Response.json({ playerCertificateKeys: [{ publicKey: "a" }, { publicKey: "b" }] }), Response.json({ id: ID, name: "Miner_Max" }), new Response("", { status: 404 }));
  const mojang = realMojang(ask);
  assert.deepEqual(await mojang.keys(), ["a", "b"]);
  assert.deepEqual(await mojang.keys(), ["a", "b"]);
  assert.equal(await mojang.name(ID), "Miner_Max");
  assert.equal(await mojang.name(ID), null);
  assert.equal(asked.length, 3);
});

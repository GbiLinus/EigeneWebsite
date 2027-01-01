/**
 * The list of players with RNG Drop FX, as a Supabase Edge Function in one file without any packages.
 *
 *   GET  …/mod-users/cards    the whole list; 304 if the caller has this version already (ETag)
 *   POST …/mod-users/card     puts the card of an account on the list
 *   POST …/mod-users/remove   takes an account off the list
 *
 * Nobody has to log in. Mojang gives every account a key for signed chat and signs that key together with the account's id;
 * a request is signed with it. So a card can only come from the account it names. The name is looked up at Mojang, and a
 * look is made of colours and choices only, so nobody can write a text on the list.
 *
 * Kept per player: account id, name, the look of the name and when the card last came in. No addresses, no log.
 */

export interface Card {
  id: string;
  name: string;
  t: number;
  look?: Record<string, unknown>;
}

/** Where the cards are. */
export interface Store {
  list(): Promise<Card[]>;
  /** False if a newer card of this account is there already. */
  put(card: Card): Promise<boolean>;
  remove(id: string, t: number): Promise<void>;
}

/** Mojang's side: its public keys, and the name of an account. */
export interface Mojang {
  /** The keys it signs the accounts' keys with, as Base64. */
  keys(): Promise<string[]>;
  /** The name of this account now; null if there is no such account. */
  name(id: string): Promise<string | null>;
}

const MOST_BYTES = 8192;
/** So far may the clock of a player's computer be off. */
const CLOCK = 60 * 60 * 1000;
/** The list is read from the database at most this often. */
const FRESH = 30 * 1000;

class Refused extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

// ----- What a card may hold -----

const ID = /^[0-9a-f]{32}$/;
const NAME = /^\w{1,16}$/;
const COLORS = /^(?:RAINBOW|#[0-9A-Fa-f]{6}(?: #[0-9A-Fa-f]{6}){0,4})$/;
const CHOICE = /^[A-Z]{1,12}$/;
const LETTERS = /^b?i?u?$/;
/** A sign, never a letter or a digit. */
const SIGN = /^[^\p{L}\p{N}\s\p{C}]{1,2}$/u;

function object(value: unknown): Record<string, unknown> | null {
  return typeof value === "object" && value !== null && !Array.isArray(value) ? (value as Record<string, unknown>) : null;
}

/** Only what is known and right is taken over; null if there is no look. */
function textLook(value: unknown): Record<string, unknown> | null {
  const from = object(value);
  if (from === null || typeof from.c !== "string" || !COLORS.test(from.c)) {
    return null;
  }
  const out: Record<string, unknown> = { c: from.c };
  for (const key of ["e", "m"]) {
    if (typeof from[key] === "string" && CHOICE.test(from[key])) {
      out[key] = from[key];
    }
  }
  if (typeof from.s === "number" && from.s >= 0 && from.s <= 3) {
    out.s = Math.round(from.s * 100) / 100;
  }
  if (typeof from.f === "string" && from.f !== "" && LETTERS.test(from.f)) {
    out.f = from.f;
  }
  return out;
}

export function cleanLook(value: unknown): Record<string, unknown> | undefined {
  const from = object(value);
  const name = textLook(from?.name);
  if (from === null || name === null) {
    return undefined;
  }
  const out: Record<string, unknown> = { name };
  for (const key of ["rank", "level"]) {
    const part = from[key] === "name" ? "name" : textLook(from[key]);
    if (part !== null) {
      out[key] = part;
    }
  }
  for (const key of ["before", "after"]) {
    if (typeof from[key] === "string" && SIGN.test(from[key])) {
      out[key] = from[key];
    }
  }
  return out;
}

// ----- Whose it is -----

function bytes(base64: unknown, most: number): Uint8Array<ArrayBuffer> {
  if (typeof base64 !== "string" || base64.length > most) {
    throw new Refused(400, "no key");
  }
  try {
    return Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
  } catch {
    throw new Refused(400, "no Base64");
  }
}

async function verify(key: Uint8Array<ArrayBuffer>, hash: string, signature: Uint8Array<ArrayBuffer>, data: Uint8Array<ArrayBuffer>): Promise<boolean> {
  try {
    const algorithm = { name: "RSASSA-PKCS1-v1_5", hash };
    return await crypto.subtle.verify(algorithm.name, await crypto.subtle.importKey("spki", key, algorithm, false, ["verify"]), signature, data);
  } catch {
    return false;
  }
}

/** What Mojang signs: the account's id, until when the key is good, and the key itself. */
export function certificate(id: string, expires: number, key: Uint8Array): Uint8Array<ArrayBuffer> {
  const out = new Uint8Array(24 + key.length);
  const view = new DataView(out.buffer);
  view.setBigUint64(0, BigInt("0x" + id.slice(0, 16)));
  view.setBigUint64(8, BigInt("0x" + id.slice(16)));
  view.setBigInt64(16, BigInt(expires));
  out.set(key, 24);
  return out;
}

/** The signed text of a request, after everything about it was checked. */
async function signedBy(request: Record<string, unknown>, purpose: string, mojang: Mojang, now: number): Promise<Record<string, unknown>> {
  const text = request.card;
  const given = object(request.key);
  if (typeof text !== "string" || given === null) {
    throw new Refused(400, "no card");
  }
  let card: Record<string, unknown> | null = null;
  try {
    card = object(JSON.parse(text));
  } catch {
    // Falls through: no card.
  }
  if (card === null || typeof card.id !== "string" || !ID.test(card.id) || typeof card.t !== "number" || !Number.isSafeInteger(card.t)) {
    throw new Refused(400, "no card");
  }
  if (Math.abs(card.t - now) > CLOCK) {
    throw new Refused(403, "the clock is off");
  }
  const expires = given.expires;
  if (typeof expires !== "number" || !Number.isSafeInteger(expires) || expires < now) {
    throw new Refused(403, "the key is too old");
  }
  const key = bytes(given.key, 1024);
  const about = certificate(card.id, expires, key);
  const signature = bytes(given.signature, 1024);
  let known = false;
  for (const signer of await mojang.keys()) {
    known ||= await verify(bytes(signer, 2048), "SHA-1", signature, about);
  }
  if (!known) {
    throw new Refused(403, "the key is not from Mojang");
  }
  if (!(await verify(key, "SHA-256", bytes(request.signature, 1024), new TextEncoder().encode(purpose + text)))) {
    throw new Refused(403, "the signature is wrong");
  }
  return card;
}

// ----- Requests -----

async function body(request: Request): Promise<Record<string, unknown>> {
  if (Number(request.headers.get("content-length") ?? 0) > MOST_BYTES) {
    throw new Refused(413, "too long");
  }
  const text = await request.text();
  if (text.length > MOST_BYTES) {
    throw new Refused(413, "too long");
  }
  try {
    const value = object(JSON.parse(text));
    if (value !== null) {
      return value;
    }
  } catch {
    // Falls through: no JSON.
  }
  throw new Refused(400, "no JSON");
}

function answer(status: number, value: unknown): Response {
  return new Response(JSON.stringify(value), { status, headers: { "content-type": "application/json" } });
}

export function makeHandler(store: Store, mojang: Mojang, clock: () => number = Date.now): (request: Request) => Promise<Response> {
  let list: { text: string; tag: string; at: number } | null = null;

  async function cards(request: Request): Promise<Response> {
    if (list === null || clock() - list.at > FRESH) {
      const text = JSON.stringify({ cards: await store.list() });
      const hash = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text)));
      list = { text, tag: Array.from(hash.slice(0, 12), (b) => b.toString(16).padStart(2, "0")).join(""), at: clock() };
    }
    const headers = { etag: `"${list.tag}"`, "cache-control": "no-cache" };
    // A proxy on the way may mark the tag as weak (W/"…"); it is still this version.
    if ((request.headers.get("if-none-match") ?? "").includes(`"${list.tag}"`)) {
      return new Response(null, { status: 304, headers });
    }
    return new Response(list.text, { headers: { ...headers, "content-type": "application/json" } });
  }

  async function put(request: Request): Promise<Response> {
    const card = await signedBy(await body(request), "rngdropfx-card-v1\n", mojang, clock());
    const id = card.id as string;
    if (typeof card.name !== "string" || !NAME.test(card.name) || (await mojang.name(id)) !== card.name) {
      throw new Refused(403, "the name belongs to somebody else");
    }
    const look = cleanLook(card.look);
    const stored = await store.put({ id, name: card.name, t: card.t as number, ...(look === undefined ? {} : { look }) });
    list = null;
    return answer(200, { stored });
  }

  async function remove(request: Request): Promise<Response> {
    const card = await signedBy(await body(request), "rngdropfx-remove-v1\n", mojang, clock());
    await store.remove(card.id as string, card.t as number);
    list = null;
    return answer(200, { removed: true });
  }

  return async (request) => {
    try {
      const page = new URL(request.url).pathname.split("/").filter(Boolean).pop();
      if (request.method === "GET" && page === "cards") {
        return await cards(request);
      }
      if (request.method === "POST" && page === "card") {
        return await put(request);
      }
      if (request.method === "POST" && page === "remove") {
        return await remove(request);
      }
      return answer(404, { error: "no such page" });
    } catch (error) {
      if (error instanceof Refused) {
        return answer(error.status, { error: error.message });
      }
      console.error(error);
      return answer(503, { error: "try again later" });
    }
  };
}

// ----- The real store and the real Mojang -----

export function supabaseStore(url: string, key: string, ask: typeof fetch = fetch): Store {
  async function call(name: string, values: Record<string, unknown>): Promise<unknown> {
    const headers: Record<string, string> = { apikey: key, "content-type": "application/json" };
    if (!key.startsWith("sb_")) {
      // The older keys are tokens and have to be sent as such too; the newer ones must not.
      headers.authorization = `Bearer ${key}`;
    }
    const response = await ask(`${url}/rest/v1/rpc/${name}`, { method: "POST", headers, body: JSON.stringify(values) });
    if (!response.ok) {
      throw new Error(`${name}: ${response.status} ${await response.text()}`);
    }
    return response.status === 204 ? null : await response.json();
  }
  return {
    list: async () => (await call("card_list", {})) as Card[],
    put: async (card) => (await call("card_put", { card_id: card.id, card_name: card.name, card_look: card.look ?? null, card_t: card.t })) === true,
    remove: async (id, t) => {
      await call("card_remove", { card_id: id, card_t: t });
    },
  };
}

export function realMojang(ask: typeof fetch = fetch, clock: () => number = Date.now): Mojang {
  let known: string[] = [];
  let at = 0;
  return {
    async keys() {
      if (known.length === 0 || clock() - at > 6 * 60 * 60 * 1000) {
        const response = await ask("https://api.minecraftservices.com/publickeys");
        if (!response.ok) {
          throw new Error(`publickeys: ${response.status}`);
        }
        const keys = ((await response.json()) as { playerCertificateKeys: { publicKey: string }[] }).playerCertificateKeys;
        known = keys.map((key) => key.publicKey);
        at = clock();
      }
      return known;
    },
    async name(id) {
      const response = await ask(`https://api.minecraftservices.com/minecraft/profile/lookup/${id}`);
      if (response.status === 404 || response.status === 204) {
        return null;
      }
      if (!response.ok) {
        throw new Error(`profile: ${response.status}`);
      }
      return ((await response.json()) as { name?: string }).name ?? null;
    },
  };
}

interface DenoLike {
  env: { get(name: string): string | undefined };
  serve(handler: (request: Request) => Promise<Response>): unknown;
}

const deno = (globalThis as { Deno?: DenoLike }).Deno;
if (deno !== undefined) {
  const secrets = JSON.parse(deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}") as Record<string, string>;
  const key = secrets.default ?? Object.values(secrets)[0] ?? deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  deno.serve(makeHandler(supabaseStore(deno.env.get("SUPABASE_URL") ?? "", key), realMojang()));
}

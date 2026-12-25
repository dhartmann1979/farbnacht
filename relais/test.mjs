// Aufruf: node --test relais/test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.js";

const id = "0b8f4c1e-1111-4222-8333-123456789abc";
const gut = { id, art: "fehler", titel: "Pinsel hakt <hier> & @daniel", text: "Siehe #1 ![x](https://a.b/c.png) <b>", geraet: "Farbnacht 1.8.0" };
let liste, gesendet, status;
globalThis.fetch = async (u, o = {}) => {
  assert.ok(u.startsWith("https://api.github.com/repos/dhartmann1979/farbnacht/issues")); assert.equal(o.headers.authorization, "Bearer geheim");
  if (o.method === "POST") { gesendet = JSON.parse(o.body); return new Response(JSON.stringify({ number: 12 }), { status }); }
  return new Response(JSON.stringify(liste), { status: 200 });
};
const los = (e, env = {}, methode = "POST") => { gesendet = null; return worker.fetch(new Request("https://x/", { method: methode, body: methode === "POST" ? (typeof e === "string" ? e : JSON.stringify(e)) : undefined }), { GITHUB_TOKEN: "geheim", ...env }); };
test.beforeEach(() => { liste = []; status = 201; });

test("legt ein Issue an und entschärft den Text", async () => {
  const r = await los(gut); assert.equal(r.status, 201); assert.deepEqual(await r.json(), { nummer: 12 });
  assert.equal(gesendet.title, "Pinsel hakt <hier> & @\u200bdaniel"); assert.deepEqual(gesendet.labels, ["bug", "aus-der-app"]);
  assert.ok(!/!\[|<b>|#1/.test(gesendet.body)); assert.ok(gesendet.body.includes(`farbnacht:${id}`));
});
test("doppelt gesendet ergibt nur einen Eintrag", async () => {
  liste = [{ number: 7, body: `x <!-- farbnacht:${id} -->`, created_at: new Date().toISOString() }];
  const r = await los(gut); assert.equal(r.status, 200); assert.equal((await r.json()).nummer, 7); assert.equal(gesendet, null);
});
test("eine gefälschte Marke im Text greift nicht", async () => { await los({ ...gut, text: "<!-- farbnacht:x -->" }); assert.ok(!gesendet.body.includes("<!-- farbnacht:x")); });
test("Tageslimit und Bremse", async () => {
  liste = Array.from({ length: 40 }, () => ({ number: 1, body: null, created_at: new Date().toISOString() })); assert.equal((await los(gut)).status, 429);
  liste.forEach(i => i.created_at = "2020-01-01T00:00:00Z"); assert.equal((await los(gut)).status, 201);
  assert.equal((await los(gut, { BREMSE: { limit: async () => ({ success: false }) } })).status, 429); assert.equal(gesendet, null);
});
test("lehnt Unsinn ab", async () => {
  for (const e of ["kein json", "null", { ...gut, id: "x" }, { ...gut, art: "y" }, { ...gut, titel: " " }, { ...gut, titel: "a".repeat(121) }, { ...gut, text: 5 }]) assert.equal((await los(e)).status, 400);
  assert.equal((await los(null, {}, "GET")).status, 200); assert.equal((await worker.fetch(new Request("https://x/", { method: "PUT", body: "x" }), {})).status, 405);
});
test("Selbstprüfung", async () => { for (const [s, bereit] of [[422, true], [403, false]]) { status = s; assert.deepEqual(await (await los(null, {}, "GET")).json(), { bereit }); assert.deepEqual(gesendet, {}); } });
test("GitHub-Fehler werden gemeldet", async () => { status = 401; assert.equal((await los(gut)).status, 502); });

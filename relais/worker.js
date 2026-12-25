/**
 * Zwischenstelle der Ideen-Birne: nimmt Wünsche und Fehler aus der App an und legt daraus GitHub-Issues an.
 * Läuft als Cloudflare Worker. Der GitHub-Schlüssel liegt nur dort als Secret GITHUB_TOKEN,
 * er darf nichts außer Issues in diesem einen Repo.
 */
const REPO = "dhartmann1979/farbnacht", LABEL = "aus-der-app", MAX_TAG = 40;

const antwort = (status, inhalt) => new Response(JSON.stringify(inhalt), { status, headers: { "content-type": "application/json; charset=utf-8" } });

/** Fremder Text darf niemanden benachrichtigen, nichts verknüpfen und keine Bilder oder HTML einbetten. */
const zahm = s => s.replace(/[\u0000-\u0008\u000b-\u001f\u200b]/g, "").replace(/&/g, "&amp;").replace(/</g, "&lt;")
  .replace(/!\[/g, "!\\[").replace(/@/g, "@\u200b").replace(/#(?=\d)/g, "#\u200b");

export default {
  async fetch(anfrage, env) {
    if (!["GET", "POST"].includes(anfrage.method)) return antwort(405, { fehler: "Nur GET und POST" });
    if (Number(anfrage.headers.get("content-length")) > 20000) return antwort(413, { fehler: "Zu lang" });
    if (env.BREMSE && !(await env.BREMSE.limit({ key: anfrage.headers.get("cf-connecting-ip") ?? "" })).success) return antwort(429, { fehler: "Zu viele Einträge" });

    const github = (pfad, mehr) => fetch(`https://api.github.com/repos/${REPO}${pfad}`, { ...mehr, headers: {
      authorization: `Bearer ${env.GITHUB_TOKEN}`, accept: "application/vnd.github+json", "x-github-api-version": "2022-11-28", "user-agent": "farbnacht-ideen" } });

    // Im Browser aufgerufen: zeigt, ob der Schlüssel Issues anlegen darf. Ohne Titel legt GitHub nichts an und antwortet mit 422.
    if (anfrage.method === "GET") return antwort(200, { bereit: (await github("/issues", { method: "POST", body: "{}" })).status === 422 });

    let e;
    try { e = await anfrage.json(); } catch { return antwort(400, { fehler: "Kein JSON" }); }
    const text = (w, max) => typeof w === "string" && w.length <= max;
    if (!e || !/^[0-9a-f-]{36}$/.test(e.id) || !["wunsch", "fehler"].includes(e.art) || !text(e.titel, 120) || !e.titel.trim() || !text(e.text, 4000) || !text(e.geraet, 200))
      return antwort(400, { fehler: "Angaben unvollständig" });

    // Ein Abruf für zwei Fragen: Kam dieser Eintrag schon an? Und ist das Tageslimit erreicht?
    const r = await github(`/issues?labels=${LABEL}&state=all&sort=created&direction=desc&per_page=100`);
    if (!r.ok) { console.error("GitHub Liste", r.status); return antwort(502, { fehler: "GitHub nicht erreichbar" }); }
    const liste = await r.json(), marke = `<!-- farbnacht:${e.id} -->`;
    const da = liste.find(i => i.body?.includes(marke));
    if (da) return antwort(200, { nummer: da.number });
    if (liste.filter(i => Date.now() - Date.parse(i.created_at) < 86400000).length >= MAX_TAG) return antwort(429, { fehler: "Tageslimit" });

    const n = await github("/issues", { method: "POST", body: JSON.stringify({
      title: zahm(e.titel.trim().replace(/\s+/g, " ")).replace(/&lt;/g, "<").replace(/&amp;/g, "&"),
      body: `${zahm(e.text.trim()) || "(ohne Beschreibung)"}\n\n---\n${e.geraet ? zahm(e.geraet) + "\n" : ""}_Direkt aus der App gesendet._\n${marke}`,
      labels: [e.art === "fehler" ? "bug" : "enhancement", LABEL] }) });
    if (!n.ok) { console.error("GitHub Anlegen", n.status); return antwort(502, { fehler: "GitHub nicht erreichbar" }); }
    return antwort(201, { nummer: (await n.json()).number });
  }
};

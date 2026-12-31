// v10.124.1 PopPal Owner: the owner stats page as a phone app. Open /owner in Chrome on the phone and choose
// "Add to Home screen" (or "Install app"). The owner key can be remembered on that phone only; the server never
// sends anything until the key is given, and the numbers are counts only (never message text).
import { ownerIcon192, ownerIcon512 } from "./owner-icons.mjs";

const page = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#171419">
<meta name="robots" content="noindex">
<link rel="manifest" href="/owner/manifest.json">
<link rel="icon" href="/owner/icon-192.png">
<link rel="apple-touch-icon" href="/owner/icon-192.png">
<title>PopPal Owner</title>
<style>
:root{color-scheme:dark;font:16px system-ui,sans-serif;background:#171419;color:#fff4f5;
  --card:#251b23;--line:#43303c;--soft:#cdb3bf;--pink:#f1a6b5;--good:#8fe3b0;--warn:#ffcf7a}
*{box-sizing:border-box}body{margin:0;padding-bottom:env(safe-area-inset-bottom)}
main{width:min(720px,100%);margin:auto;padding:max(18px,env(safe-area-inset-top)) 16px 32px}
header{display:flex;align-items:center;gap:12px;margin-bottom:18px}
header img{width:40px;height:40px;border-radius:11px}
h1{margin:0;font-size:1.45rem;letter-spacing:-.03em}h1 small{display:block;font-size:.8rem;font-weight:400;color:var(--soft);letter-spacing:0}
h2{margin:26px 0 10px;font-size:.82rem;text-transform:uppercase;letter-spacing:.08em;color:var(--soft)}
p{color:var(--soft);margin:6px 0}label{display:block;font-weight:600;margin-bottom:8px}
input[type=password]{width:100%;font:inherit;border-radius:12px;padding:13px 14px;background:#241a22;color:inherit;border:1px solid #916a7a}
.check{display:flex;gap:10px;align-items:center;font-weight:400;margin:12px 0}
.check input{width:20px;height:20px;accent-color:var(--pink)}
button{font:inherit;border:0;border-radius:12px;padding:13px 16px;background:var(--pink);color:#35131d;font-weight:700;cursor:pointer}
button.ghost{background:transparent;color:var(--pink);border:1px solid #5d3d4b}
button:disabled{opacity:.6}.row{display:flex;gap:10px;flex-wrap:wrap}.row button{flex:1}
:focus-visible{outline:2px solid #f8d2da;outline-offset:3px}#error{color:#ffb5ba;min-height:1.2em}
.hero{background:linear-gradient(160deg,#5a2034,#2a1a24);border:1px solid #6b3a4c;border-radius:20px;padding:20px}
.hero .big{font-size:3.4rem;font-weight:800;line-height:1;margin:6px 0}
.hero .hint{font-size:.92rem}.verdict{display:inline-block;margin-top:10px;padding:5px 10px;border-radius:99px;font-size:.85rem;font-weight:700}
.grid{display:grid;grid-template-columns:repeat(2,1fr);gap:10px}
@media (min-width:560px){.grid{grid-template-columns:repeat(4,1fr)}}
.card{background:var(--card);border:1px solid var(--line);border-radius:16px;padding:13px}
.card .n{font-size:1.7rem;font-weight:800;margin-top:2px}.card .l{font-size:.82rem;color:var(--soft)}
.bars .item{display:grid;grid-template-columns:7.5rem 1fr 2.6rem;gap:10px;align-items:center;margin:8px 0;font-size:.92rem}
.bars .track{height:12px;border-radius:99px;background:#33242e;overflow:hidden}
.bars .fill{height:100%;border-radius:99px;background:linear-gradient(90deg,#f1a6b5,#e2445f)}
.bars .item span:last-child{text-align:right;font-weight:700}
table{width:100%;border-collapse:collapse;font-size:.9rem}th,td{padding:9px 6px;text-align:right;border-bottom:1px solid var(--line)}
th:first-child,td:first-child{text-align:left}th{color:var(--soft);font-weight:600;font-size:.78rem}
.foot{margin-top:24px;font-size:.85rem;color:var(--soft);text-align:center}
.empty{color:var(--soft);font-size:.92rem;padding:8px 0}
</style>
</head>
<body>
<main>
<header><img src="/owner/icon-192.png" alt=""><h1>PopPal Owner<small>How friends are using PopPal</small></h1></header>
<form id="unlock">
  <label for="key">Owner key</label>
  <input id="key" type="password" required autocomplete="off" minlength="32" maxlength="128">
  <label class="check"><input id="remember" type="checkbox" checked> Remember on this phone</label>
  <button style="width:100%">Open</button>
  <p>Tip: in Chrome, tap ⋮ then <b>Add to Home screen</b> to keep this as an app.</p>
</form>
<p id="error" role="status"></p>
<section id="results" hidden>
  <div class="hero">
    <div class="l">Steady friend pairs</div>
    <div class="big" id="steady">0</div>
    <div class="hint">Pairs who sent something on 3 or more of the last 7 days. This is the number that shows people love it.</div>
    <span class="verdict" id="verdict"></span>
  </div>
  <h2>People</h2><div class="grid" id="people"></div>
  <h2>Friends sending</h2><div class="grid" id="friends"></div>
  <h2>What people sent this week</h2><div class="card bars" id="kinds"></div>
  <h2>New users: do they come back?</h2>
  <div class="card"><table><thead><tr><th>Joined</th><th>New</th><th>Sent</th><th>Next day</th><th>Week 2</th></tr></thead>
  <tbody id="cohorts"></tbody></table></div>
  <h2>Growth &amp; safety</h2><div class="grid" id="safety"></div>
  <div class="row" style="margin-top:22px"><button id="refresh">Refresh</button><button class="ghost" id="forget">Forget key</button></div>
  <div class="foot" id="updated"></div>
</section>
</main>
<script>
const $ = (id) => document.getElementById(id);
const store = { get() { try { return localStorage.getItem("owner_key"); } catch { return null; } },
  set(v) { try { localStorage.setItem("owner_key", v); } catch {} }, clear() { try { localStorage.removeItem("owner_key"); } catch {} } };
let key = store.get();
const kindNames = { text:"Chat", heart:"Heart", safe:"Reached safely", crack:"Screen crack", power:"Superpower", party:"Party",
  splash:"Splash", sleep:"Sleep", dance:"Dance", flower_shower:"Flower shower", cake:"Cake", fireworks:"Fireworks",
  kolam:"Kolam", fireflies:"Fireflies", dragon_fire:"Dragon fire", propose_ring:"Ring proposal", propose_rose:"Rose proposal",
  propose_bouquet:"Bouquet proposal", propose_fireworks:"Fireworks proposal", propose_balloon:"Balloon proposal",
  propose_fireflies:"Firefly proposal" };
const nameOf = (k) => kindNames[k] || k.replace(/_/g, " ").replace(/^./, (c) => c.toUpperCase());
const num = (v) => (v ?? 0).toLocaleString();
function cards(target, items) {
  $(target).replaceChildren(...items.map(([label, value]) => {
    const card = document.createElement("div"); card.className = "card";
    const n = document.createElement("div"); n.className = "n"; n.textContent = num(value);
    const l = document.createElement("div"); l.className = "l"; l.textContent = label;
    card.append(n, l); return card;
  }));
}
function render(d) {
  const u = d.usage || {};
  const steady = u.steady_pairs ?? 0;
  $("steady").textContent = num(steady);
  const v = $("verdict");
  if (steady >= 5) { v.textContent = "Great: friends keep coming back"; v.style.background = "#1f4a33"; v.style.color = "#8fe3b0"; }
  else if (steady >= 1) { v.textContent = "Good start: keep inviting pairs"; v.style.background = "#4a3b1a"; v.style.color = "#ffcf7a"; }
  else { v.textContent = "No steady pairs yet"; v.style.background = "#3a2630"; v.style.color = "#f1a6b5"; }
  cards("people", [["Total users", d.users_total], ["New today", d.users_today], ["Active today", d.active_today], ["Active this week", d.active_this_week]]);
  cards("friends", [["Pairs today", u.pairs_today], ["Pairs this week", u.pairs_this_week], ["Pairs in 30 days", u.pairs_this_month],
    ["People sending today", u.senders_today], ["Sending this week", u.senders_this_week], ["Chats today", d.messages_today],
    ["Surprises today", d.actions_today], ["With Google", d.users_with_google]]);
  const kinds = u.kinds_this_week || [];
  const top = Math.max(1, ...kinds.map((k) => k.sends));
  if (!kinds.length) { const e = document.createElement("div"); e.className = "empty"; e.textContent = "Nothing sent this week yet."; $("kinds").replaceChildren(e); }
  else $("kinds").replaceChildren(...kinds.map((k) => {
    const item = document.createElement("div"); item.className = "item";
    const name = document.createElement("span"); name.textContent = nameOf(k.kind);
    const track = document.createElement("div"); track.className = "track";
    const fill = document.createElement("div"); fill.className = "fill"; fill.style.width = Math.max(4, k.sends / top * 100) + "%";
    track.append(fill);
    const count = document.createElement("span"); count.textContent = num(k.sends);
    item.append(name, track, count); return item;
  }));
  const rows = u.signups_last_14_days || [];
  if (!rows.length) { const tr = document.createElement("tr"); const td = document.createElement("td"); td.colSpan = 5; td.className = "empty"; td.textContent = "No new users in the last 14 days."; tr.append(td); $("cohorts").replaceChildren(tr); }
  else $("cohorts").replaceChildren(...rows.map((c) => {
    const tr = document.createElement("tr");
    const date = new Date(c.joined + "T00:00:00Z").toLocaleDateString(undefined, { day: "numeric", month: "short" });
    for (const value of [date, num(c.joined_users), num(c.sent_any), num(c.back_day_1), num(c.back_week_2)]) {
      const td = document.createElement("td"); td.textContent = value; tr.append(td);
    }
    return tr;
  }));
  cards("safety", [["Requests sent", d.requests_sent], ["Requests accepted", d.requests_accepted], ["Invites today", d.invites_today],
    ["Invites used", d.invites_used], ["With mobile no.", d.users_with_phone], ["Reports today", d.reports_today],
    ["Deleted (30 days)", u.accounts_deleted_month]]);
  $("updated").textContent = "Updated " + new Date().toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }) + " · counts use UTC days";
}
async function load() {
  if (!key) return;
  $("error").textContent = "";
  $("refresh").disabled = true;
  try {
    const response = await fetch("/v1/owner/stats", { headers: { Authorization: "Bearer " + key }, cache: "no-store" });
    if (response.status === 401) { store.clear(); key = null; showForm("That key didn’t work. Check your owner key."); return; }
    if (!response.ok) { $("error").textContent = "Stats are temporarily unavailable."; return; }
    render(await response.json());
    $("unlock").hidden = true; $("results").hidden = false;
  } catch {
    $("error").textContent = "Couldn’t reach PopPal. Check your connection.";
  } finally { $("refresh").disabled = false; }
}
function showForm(message) { $("results").hidden = true; $("unlock").hidden = false; $("error").textContent = message || ""; }
$("unlock").addEventListener("submit", (event) => {
  event.preventDefault();
  key = $("key").value.trim(); $("key").value = "";
  if ($("remember").checked) store.set(key); else store.clear();
  load();
});
$("refresh").addEventListener("click", load);
$("forget").addEventListener("click", () => { store.clear(); key = null; showForm("Key forgotten on this phone."); });
document.addEventListener("visibilitychange", () => { if (document.visibilityState === "visible") load(); });
setInterval(() => { if (document.visibilityState === "visible") load(); }, 60000);
if ("serviceWorker" in navigator) navigator.serviceWorker.register("/owner/sw.js", { scope: "/owner" }).catch(() => {});
load();
</script>
</body></html>`;

const manifest = JSON.stringify({
  name: "PopPal Owner", short_name: "PopPal Owner", description: "How friends are using PopPal",
  start_url: "/owner", scope: "/owner", display: "standalone", orientation: "portrait",
  background_color: "#171419", theme_color: "#171419",
  icons: [
    { src: "/owner/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any maskable" },
    { src: "/owner/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any maskable" }
  ]
});

// Installs the app; never caches the stats (each open asks the server again).
const serviceWorker = `self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));
self.addEventListener("fetch", () => {});`;

const security = "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self'; manifest-src 'self'; worker-src 'self'; form-action 'none'; frame-ancestors 'none'; base-uri 'none'";

export function ownerPage() {
  return new Response(page, { headers: {
    "Content-Type": "text/html; charset=utf-8",
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    "X-Content-Type-Options": "nosniff",
    "Content-Security-Policy": security
  } });
}

/** The extra files that make /owner installable on a phone, or null for any other path. */
export function ownerAppFile(path) {
  if (path === "/owner/manifest.json") {
    return new Response(manifest, { headers: { "Content-Type": "application/manifest+json", "Cache-Control": "public, max-age=3600" } });
  }
  if (path === "/owner/sw.js") {
    return new Response(serviceWorker, { headers: { "Content-Type": "text/javascript", "Cache-Control": "no-cache", "Service-Worker-Allowed": "/owner" } });
  }
  const icon = path === "/owner/icon-192.png" ? ownerIcon192 : path === "/owner/icon-512.png" ? ownerIcon512 : null;
  if (icon) {
    const bytes = Uint8Array.from(atob(icon), (c) => c.charCodeAt(0));
    return new Response(bytes, { headers: { "Content-Type": "image/png", "Cache-Control": "public, max-age=86400" } });
  }
  return null;
}

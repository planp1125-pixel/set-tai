const page = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Settai activity</title>
<style>
:root{color-scheme:dark;font:16px system-ui,sans-serif;background:#171419;color:#fff4f5}
*{box-sizing:border-box}body{margin:0}main{width:min(840px,100%);margin:auto;padding:clamp(24px,6vw,64px)}
header{border-bottom:1px solid #5b3744;padding-bottom:20px;margin-bottom:24px}
h1{margin:0 0 8px;font-size:clamp(30px,6vw,52px);letter-spacing:-.055em}h2{margin:26px 0 12px;font-size:1.16rem}
p,label,dt{color:#d4bac5}label{display:block;font-weight:600;margin-bottom:7px}
form>div{display:flex;flex-wrap:wrap;gap:10px}input,button{font:inherit;border-radius:9px;padding:10px 12px}
input{background:#241a22;color:inherit;border:1px solid #916a7a;flex:1 1 180px;min-width:0}
button{border:0;background:#f1a6b5;color:#35131d;font-weight:bold;cursor:pointer}button:disabled{opacity:.65}
:focus-visible{outline:2px solid #f8d2da;outline-offset:3px}#error{color:#ffb5ba}
dl{margin:0;display:grid;grid-template-columns:repeat(auto-fit,minmax(134px,1fr));gap:10px}
dl>div{padding:14px;background:#291e28;border-radius:12px;border:1px solid #48303e}
dt{font-size:.9rem}dd{font-size:1.65rem;margin:4px 0 0;font-weight:bold}#colleges dd{font-size:1.2rem}
</style>
</head>
<body>
<main>
<header><h1>PopPal activity</h1><p>Counts are grouped by UTC day.</p></header>
<form id="unlock" method="post">
<label for="key">Owner key</label>
<div><input id="key" type="password" required autocomplete="off" minlength="32" maxlength="128"><button>View stats</button></div>
</form>
<p id="error" role="status"></p>
<section id="results" hidden>
<h2>Activity</h2><dl id="totals"></dl>
<h2>Do friends keep using it?</h2><dl id="usage"></dl>
<h2>What people sent this week</h2><dl id="kinds"></dl>
<h2>New users (last 14 days): joined / sent anything / came back next day / came back in week 2</h2><dl id="cohorts"></dl>
<h2>Users per college code</h2><dl id="colleges"></dl>
</section>
</main>
<script>
const labels = {
  users_total:"Total users", users_today:"New users today", active_today:"Active today", active_this_week:"Active this week",
  messages_today:"Messages today", actions_today:"Actions today", requests_sent:"Requests sent",
  requests_accepted:"Requests accepted", invites_today:"Invites created today", invites_used:"Invites used", reports_today:"Reports today"
};
const usageLabels = {
  pairs_today:"Friend pairs who sent today", pairs_this_week:"Pairs who sent this week", pairs_this_month:"Pairs who sent in 30 days",
  steady_pairs:"Steady pairs (3+ days of the last 7)", senders_today:"People who sent today", senders_this_week:"People who sent this week",
  accounts_deleted_month:"Accounts deleted (30 days)"
};
const form = document.getElementById("unlock");
const key = document.getElementById("key");
const error = document.getElementById("error");
const results = document.getElementById("results");
const button = form.querySelector("button");
function cell(label, value) {
  const block = document.createElement("div");
  const term = document.createElement("dt");
  const count = document.createElement("dd");
  term.textContent = label;
  count.textContent = value.toLocaleString();
  block.append(term, count);
  return block;
}
form.addEventListener("submit", async (event) => {
  event.preventDefault();
  button.disabled = true;
  results.hidden = true;
  error.textContent = "";
  try {
    const response = await fetch("/v1/owner/stats", { headers: { Authorization: "Bearer " + key.value.trim() }, cache: "no-store" });
    if (!response.ok) {
      error.textContent = response.status === 401 ? "Check your owner key." : "Stats are temporarily unavailable.";
      return;
    }
    const data = await response.json();
    document.getElementById("totals").replaceChildren(...Object.entries(labels).map(([field, label]) => cell(label, data[field])));
    const u = data.usage || {};
    document.getElementById("usage").replaceChildren(...Object.entries(usageLabels).map(([field, label]) => cell(label, u[field] ?? 0)));
    document.getElementById("kinds").replaceChildren(...(u.kinds_this_week || []).map(k => cell(k.kind, k.sends)));
    document.getElementById("cohorts").replaceChildren(...(u.signups_last_14_days || []).map(c =>
      cell(c.joined, c.joined_users + " / " + c.sent_any + " / " + c.back_day_1 + " / " + c.back_week_2)));
    document.getElementById("colleges").replaceChildren(
      ...data.users_per_college_code.map(group => cell(group.college_id, group.users))
    );
    results.hidden = false;
  } catch {
    error.textContent = "Couldn’t load stats.";
  } finally {
    key.value = "";
    button.disabled = false;
  }
});
</script>
</body></html>`;

export function ownerPage() {
  return new Response(page, { headers: {
    "Content-Type": "text/html; charset=utf-8",
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    "X-Content-Type-Options": "nosniff",
    "Content-Security-Policy": "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; form-action 'none'; frame-ancestors 'none'; base-uri 'none'"
  } });
}

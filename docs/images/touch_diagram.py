# Draws docs/images/touch-pass-through.svg/png: how Set-Tai's character shares the screen with other apps.
W, H = 1290, 1120
PX, PY, PW, PH = 0, 150, 360, 740   # phone box inside a panel
ICONS = [("Camera", "#3b82f6"), ("Chrome", "#f59e0b"), ("Maps", "#10b981"), ("Photos", "#ec4899"),
         ("Gmail", "#ef4444"), ("Clock", "#6366f1"), ("Files", "#14b8a6"), ("Music", "#f97316"),
         ("Bank", "#0ea5e9"), ("Notes", "#eab308"), ("Uber", "#64748b"), ("Meet", "#22c55e"),
         ("Pay", "#8b5cf6"), ("Calc", "#06b6d4"), ("Docs", "#2563eb"), ("Store", "#16a34a"),
         ("News", "#dc2626"), ("Fit", "#d946ef"), ("Drive", "#facc15"), ("Mail", "#0284c7")]
COLS = [46, 118, 242, 314]; ROWS = [130, 230, 330, 430, 530]
NEAR = {(1, 3), (2, 3), (1, 4), (2, 4)}   # icons right beside the character
GREEN = "#22c55e"; RED = "#ef4444"
STRIPS = [(148, 420, 212, 490), (138, 483, 222, 548), (160, 545, 200, 593)]
BOX = (120, 410, 240, 600)

def esc(t): return t.replace("&", "&amp;")

def character(alpha, dx=0, walk=False):
    s = f'<g opacity="{alpha}" transform="translate({dx},0)">'
    leg = 6 if walk else 0
    s += f'<rect x="{166-leg}" y="543" width="12" height="46" rx="6" fill="#b3121e"/>'
    s += f'<rect x="{184+leg}" y="543" width="12" height="46" rx="6" fill="#b3121e"/>'
    s += '<ellipse cx="172" cy="591" rx="10" ry="5" fill="#111"/><ellipse cx="190" cy="591" rx="10" ry="5" fill="#111"/>'
    s += '<path d="M160 515 L142 532" stroke="#e51c2a" stroke-width="11" stroke-linecap="round"/>'
    s += '<path d="M200 515 L218 532" stroke="#e51c2a" stroke-width="11" stroke-linecap="round"/>'
    s += '<rect x="157" y="484" width="46" height="64" rx="18" fill="#e51c2a"/>'
    s += '<path d="M160 438 l-8 -20 l18 10 z M200 438 l8 -20 l-18 10 z" fill="#e51c2a"/>'
    s += '<circle cx="180" cy="455" r="30" fill="#fff" stroke="#e51c2a" stroke-width="3"/>'
    s += '<ellipse cx="170" cy="452" rx="5.5" ry="11" fill="#101014"/><ellipse cx="190" cy="452" rx="5.5" ry="11" fill="#101014"/>'
    s += '<circle cx="171.5" cy="447" r="1.8" fill="#fff"/><circle cx="191.5" cy="447" r="1.8" fill="#fff"/>'
    s += '<path d="M172 470 q8 6 16 0" stroke="#101014" stroke-width="2.5" fill="none" stroke-linecap="round"/>'
    return s + '</g>'

def badge(x, y, ok):
    c = GREEN if ok else RED
    mark = '<path d="M-5 0 l3.5 4 l7 -8" stroke="#fff" stroke-width="2.6" fill="none" stroke-linecap="round" stroke-linejoin="round"/>' if ok \
        else '<path d="M-4 -4 l8 8 M4 -4 l-8 8" stroke="#fff" stroke-width="2.6" stroke-linecap="round"/>'
    return f'<g transform="translate({x},{y})"><circle r="10" fill="{c}" stroke="#fff" stroke-width="2"/>{mark}</g>'

def phone(mode):
    s = f'<rect x="-10" y="-10" width="{PW+20}" height="{PH+20}" rx="46" fill="#0b0c10"/>'
    s += f'<defs><linearGradient id="wp{mode}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1e293b"/><stop offset="1" stop-color="#312e81"/></linearGradient>'
    s += f'<clipPath id="clip{mode}"><rect width="{PW}" height="{PH}" rx="38"/></clipPath></defs>'
    s += f'<g clip-path="url(#clip{mode})"><rect width="{PW}" height="{PH}" fill="url(#wp{mode})"/>'
    s += '<text x="28" y="40" font-size="15" fill="#e2e8f0" font-weight="bold">9:41</text>'
    s += '<rect x="290" y="28" width="40" height="14" rx="4" fill="none" stroke="#e2e8f0" stroke-width="1.5"/><rect x="293" y="31" width="26" height="8" rx="2" fill="#e2e8f0"/>'
    i = 0
    for r, y in enumerate(ROWS):
        for c, x in enumerate(COLS):
            name, col = ICONS[i]; i += 1
            s += f'<rect x="{x-24}" y="{y-24}" width="48" height="48" rx="14" fill="{col}"/>'
            s += f'<text x="{x}" y="{y+40}" font-size="11" fill="#e2e8f0" text-anchor="middle">{name}</text>'
    s += f'<rect x="20" y="640" width="{PW-40}" height="76" rx="26" fill="#ffffff" fill-opacity="0.12"/>'
    for x, col in zip([70, 145, 215, 290], ["#22c55e", "#0ea5e9", "#f43f5e", "#a855f7"]):
        s += f'<circle cx="{x}" cy="678" r="24" fill="{col}"/>'
    if mode == "rest" or mode == "buttons":
        s += f'<rect x="{BOX[0]}" y="{BOX[1]}" width="{BOX[2]-BOX[0]}" height="{BOX[3]-BOX[1]}" rx="6" fill="none" stroke="#cbd5e1" stroke-width="1.5" stroke-dasharray="6 5"/>'
        for (x1, y1, x2, y2) in STRIPS:
            s += f'<rect x="{x1}" y="{y1}" width="{x2-x1}" height="{y2-y1}" rx="5" fill="{GREEN}" fill-opacity="0.30"/>'
        s += character(0.8)
        for (x1, y1, x2, y2) in STRIPS:
            s += f'<rect x="{x1}" y="{y1}" width="{x2-x1}" height="{y2-y1}" rx="5" fill="none" stroke="{GREEN}" stroke-width="2.5"/>'
        if mode == "buttons":
            glyph = {
                "chat": '<path d="M-6 -5 h12 a3 3 0 0 1 3 3 v5 a3 3 0 0 1 -3 3 h-6 l-4 3 v-3 h-2 a3 3 0 0 1 -3 -3 v-5 a3 3 0 0 1 3 -3 z" fill="#fff"/>',
                "mic": '<rect x="-3" y="-8" width="6" height="10" rx="3" fill="#fff"/><path d="M-6 0 a6 6 0 0 0 12 0 M0 6 v3" stroke="#fff" stroke-width="1.8" fill="none"/>',
                "friends": '<circle cx="-3.5" cy="-3" r="3" fill="#fff"/><circle cx="4" cy="-3" r="3" fill="#fff"/><path d="M-9 6 a5.5 5 0 0 1 11 0 z M-1 6 a5.5 5 0 0 1 11 0 z" fill="#fff"/>'}
            for (x, y, g, col) in [(141, 585, "chat", "#d97706"), (219, 585, "mic", "#d97706"), (141, 551, "friends", "#6d28d9")]:
                s += f'<circle cx="{x}" cy="{y}" r="18" fill="{GREEN}" fill-opacity="0.30" stroke="{GREEN}" stroke-width="2.5"/>'
                s += f'<g transform="translate({x},{y})"><circle r="12.5" fill="{col}" stroke="#fff" stroke-width="1.5"/>{glyph[g]}</g>'
        for (c, r) in NEAR:
            s += badge(COLS[c] + 20, ROWS[r] - 20, True)
    else:
        s += f'<rect x="{BOX[0]}" y="{BOX[1]}" width="{BOX[2]-BOX[0]}" height="{BOX[3]-BOX[1]}" rx="6" fill="{RED}" fill-opacity="0.30" stroke="{RED}" stroke-width="2.5"/>'
        s += character(1.0, walk=True)
        s += '<path d="M250 500 h44 m-12 -9 l12 9 l-12 9" stroke="#fde047" stroke-width="4" fill="none" stroke-linecap="round" stroke-linejoin="round"/>'
        s += '<path d="M96 470 h-16 M96 500 h-26 M96 530 h-16" stroke="#fde047" stroke-width="3" stroke-linecap="round" opacity="0.8"/>'
        for (c, r) in NEAR:
            s += badge(COLS[c] + 20, ROWS[r] - 20, False)
    return s + '</g>'

PANELS = [
    ("rest", "1 · Standing still", ["Only the body takes touches (green).", "Everything around it goes to your apps,", "even right beside its head and legs."]),
    ("buttons", "2 · After a tap: buttons", ["Chat, mic and friends sit beside the legs,", "each with its own small touch spot.", "The rest still goes to your apps."]),
    ("move", "3 · Walking, flying, powers", ["While it moves, Android's square window", "takes touches for a moment (red).", "Back to body-only ~0.6 s after it stops."]),
]
out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" font-family="DejaVu Sans, sans-serif">',
       f'<rect width="{W}" height="{H}" fill="#f8fafc"/>',
       '<text x="645" y="58" font-size="32" font-weight="bold" fill="#0f172a" text-anchor="middle">How Set-Tai shares the screen with your apps</text>',
       '<text x="645" y="94" font-size="18" fill="#475569" text-anchor="middle">The character floats over other apps, but only its body catches touches. Taps everywhere else reach the app below.</text>']
for i, (mode, title, cap) in enumerate(PANELS):
    ox = 45 + i * 420
    out.append(f'<text x="{ox+PW/2}" y="138" font-size="22" font-weight="bold" fill="#0f172a" text-anchor="middle">{esc(title)}</text>')
    out.append(f'<g transform="translate({ox},{PY+10})">{phone(mode)}</g>')
    for k, line in enumerate(cap):
        out.append(f'<text x="{ox+PW/2}" y="{PY+PH+58+k*24}" font-size="16" fill="#334155" text-anchor="middle">{esc(line)}</text>')
ly = H - 34
items = [("g", "Set-Tai touch area"), ("r", "Touch area while moving"), ("d", "Window edge, not catching touches"), ("ok", "Tap works"), ("no", "Blocked while moving")]
x = 70
for kind, label in items:
    if kind == "g": out.append(f'<rect x="{x}" y="{ly-16}" width="22" height="16" rx="3" fill="{GREEN}" fill-opacity="0.45" stroke="{GREEN}" stroke-width="2"/>')
    elif kind == "r": out.append(f'<rect x="{x}" y="{ly-16}" width="22" height="16" rx="3" fill="{RED}" fill-opacity="0.35" stroke="{RED}" stroke-width="2"/>')
    elif kind == "d": out.append(f'<rect x="{x}" y="{ly-16}" width="22" height="16" rx="3" fill="none" stroke="#94a3b8" stroke-width="1.5" stroke-dasharray="5 4"/>')
    else: out.append(f'<g transform="translate({x+11},{ly-8})">{badge(0, 0, kind == "ok")}</g>')
    out.append(f'<text x="{x+32}" y="{ly-3}" font-size="15" fill="#334155">{label}</text>')
    x += 32 + int(len(label) * 8.6) + 40
out.append('</svg>')
open('/home/claude/set-tai/docs/images/touch-pass-through.svg', 'w').write('\n'.join(out))

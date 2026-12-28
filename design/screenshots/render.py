#!/usr/bin/env python3
"""Renders the README previews: screenshots (light and dark), demo.gif and the animated icons.

These are design previews, not device captures. Colours come from Theme.kt and icons from
OrbitIcons.kt, so they follow the app; layouts mirror the Compose screens by hand.

Needs: pip install playwright pillow "qrcode" && playwright install chromium
Run:   python3 design/screenshots/render.py
"""
import io, json, math, pathlib, re

import qrcode
from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[2]
UI = ROOT / "app/src/main/kotlin/com/orbitcast/app/ui"
FONTS = ROOT / "app/src/main/res/font"
OUT = ROOT / "docs/screenshots"

# ---------- tokens read from the app ----------
theme = (UI / "theme/Theme.kt").read_text()

def css(argb):
    a, r, g, b = (int(argb[i:i + 2], 16) for i in (0, 2, 4, 6))
    return f"rgba({r},{g},{b},{a / 255:.3f})"

def palette(name):
    block = re.search(rf"val {name} = OrbitPalette\((.*?)\n\)", theme, re.S).group(1)
    return {k: css(v) for k, v in re.findall(r"(\w+) = Color\(0x(\w{8})\)", block)}

ICONS = dict(re.findall(r'line\("(\w+)", "([^"]+)"\)', (UI / "art/OrbitIcons.kt").read_text()))
INDIGO, VIOLET, CYAN = "#6C5CE7", "#9B8CFF", "#00CEC9"

def icon(name, color="currentColor", size=21):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="{color}" stroke-width="1.8" '
            f'stroke-linecap="round" stroke-linejoin="round"><path d="{ICONS[name]}"/></svg>')

LOGO = """<svg width="44" height="44" viewBox="18 18 72 72"><g transform="rotate(-35 54 54)" fill="none" stroke="#00CEC9" stroke-width="2.4" stroke-linecap="round"><path d="M24 54A30 11 0 0 1 84 54"/></g>
<path d="M40 31H64L73 40V72a5 5 0 0 1-5 5H40a5 5 0 0 1-5-5V36a5 5 0 0 1 5-5Z" fill="#4B3FB5"/><path d="M43 36H59L66 43V68a5 5 0 0 1-5 5H43a5 5 0 0 1-5-5V41a5 5 0 0 1 5-5Z" fill="#6C5CE7"/>
<path d="M59 36V40a3 3 0 0 0 3 3H66Z" fill="#B3ABFF"/><path d="M49 48V62L61 55Z" fill="#E3E0FF" stroke="#E3E0FF" stroke-width="2.2" stroke-linejoin="round"/>
<g transform="rotate(-35 54 54)"><path d="M24 54A30 11 0 0 0 84 54" fill="none" stroke="#00CEC9" stroke-width="2.4" stroke-linecap="round"/><circle cx="24" cy="54" r="3" fill="#00CEC9"/><circle cx="84" cy="54" r="3.6" fill="#00CEC9"/></g></svg>"""

# ---------- animated art (same geometry as Illustrations.kt); t runs 0..1 ----------
def arc(cx, cy, r, start, sweep, color, width, opacity):
    p = lambda d: (cx + r * math.cos(math.radians(d)), cy + r * math.sin(math.radians(d)))
    (x1, y1), (x2, y2) = p(start), p(start + sweep)
    return (f'<path d="M{x1:.2f} {y1:.2f}A{r:.2f} {r:.2f} 0 0 1 {x2:.2f} {y2:.2f}" fill="none" stroke="{color}" '
            f'stroke-width="{width}" stroke-linecap="round" opacity="{opacity:.3f}"/>')

def planet(cx, cy, r, gid):
    play = f"M{cx - r * .224:.2f} {cy - r * .36:.2f}L{cx + r * .384:.2f} {cy:.2f}L{cx - r * .224:.2f} {cy + r * .36:.2f}Z"
    return (f'<defs><linearGradient id="{gid}" x1="0" y1="0" x2="1" y2="1"><stop stop-color="{VIOLET}"/><stop offset="1" stop-color="#5A45E0"/></linearGradient></defs>'
            f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="url(#{gid})"/><path d="{play}" fill="#fff" stroke="#fff" stroke-width="{r * .11:.2f}" stroke-linejoin="round"/>')

def host_art(t, size=84):
    s = ""
    for i in range(3):
        p = (t + i / 3) % 1
        for start in (-40, 140):
            s += arc(50, 50, 20 + p * 28, start, 80, "#fff", 3.5, (1 - p) * .9)
    s += f'<circle cx="50" cy="50" r="16" fill="#fff"/><ellipse cx="50" cy="50" rx="26" ry="9" transform="rotate(-24 50 50)" fill="none" stroke="{CYAN}" stroke-width="3"/><circle cx="50" cy="50" r="5" fill="{INDIGO}"/>'
    return f'<svg width="{size}" height="{size}" viewBox="0 0 100 100">{s}</svg>'

def client_art(t, p, size=84):
    body, signal = p["accent"], p["signal"]
    bob = math.sin(t * math.tau) * 2.5
    s = f'<g transform="translate(8 {-6 + bob:.2f})"><g transform="rotate(45 50 46)"><path d="M20 46H80" stroke="{body}" stroke-width="3"/>'
    for x in (14, 66):
        s += f'<rect x="{x}" y="37" width="20" height="18" rx="4" fill="{body}"/><path d="M{x + 10} 39V53" stroke="#fff" stroke-opacity=".6" stroke-width="1.5"/>'
    s += f'<rect x="38" y="34" width="24" height="24" rx="7" fill="{INDIGO}"/><circle cx="50" cy="46" r="5" fill="#fff"/></g>'
    for i in range(3):
        k = (t + i / 3) % 1
        s += arc(30, 70, 8 + (1 - k) * 24, 90, 90, signal, 3.5, k)
    return f'<svg width="{size}" height="{size}" viewBox="0 0 100 100">{s}</g></svg>'

def hero(t, p, w=320, h=230):
    cx, cy = w / 2, h / 2
    u = min(w / 2, h * .82)
    dark = p["isDark"]
    s = ""
    for i in range(2):
        k = (t * 6 + i * .5) % 1
        s += f'<circle cx="{cx}" cy="{cy}" r="{u * (.24 + k * .62):.2f}" fill="none" stroke="{p["signal"]}" stroke-width="1.5" opacity="{(1 - k) * .35:.3f}"/>'
    for rx, ry in ((.56, .27), (.94, .46)):
        s += f'<ellipse cx="{cx}" cy="{cy}" rx="{u * rx:.1f}" ry="{u * ry:.1f}" transform="rotate(-14 {cx} {cy})" fill="none" stroke="{p["accent"]}" stroke-opacity="{.28 if dark else .22}" stroke-width="1.2"/>'
    r = u * .23
    s += f'<circle cx="{cx}" cy="{cy}" r="{r * 1.45:.1f}" fill="{INDIGO}" fill-opacity=".18"/>'
    s += planet(cx, cy, round(r, 2), "hp")

    def at(rx, ry, a):
        x, y, q = u * rx * math.cos(a), u * ry * math.sin(a), math.radians(-14)
        return cx + x * math.cos(q) - y * math.sin(q), cy + x * math.sin(q) + y * math.cos(q)

    for (a, dw, dh) in ((t * math.tau + .35, 22, 36), (t * math.tau + 3.6, 40, 27)):
        x, y = at(.94, .46, a)
        s += f'<rect x="{x - dw / 2:.1f}" y="{y - dh / 2:.1f}" width="{dw}" height="{dh}" rx="5" fill="{p["surface"]}" stroke="{p["accent"]}" stroke-width="1.8"/><circle cx="{x:.1f}" cy="{y:.1f}" r="2.5" fill="{p["signal"]}"/>'
    for a, rad, c in ((2.2, 5, p["signal"]), (5.1, 3.5, VIOLET)):
        x, y = at(.56, .27, -t * math.tau * 2 + a)
        s += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{rad}" fill="{c}"/>'
    return f'<svg width="{w}" height="{h}" viewBox="0 0 {w} {h}" style="display:block;overflow:visible">{s}</svg>'

def radar(t, p, size=180):
    r = size / 2
    s = "".join(f'<circle cx="{r}" cy="{r}" r="{r * i / 3 - 1:.1f}" fill="none" stroke="{p["accent"]}" stroke-opacity=".25" stroke-width="1.5"/>' for i in (1, 2, 3))
    s += f'<circle cx="{r}" cy="{r}" r="{r * t:.1f}" fill="none" stroke="{p["signal"]}" stroke-width="2" opacity="{(1 - t) * .6:.3f}"/>'
    sweep = (f'<div style="position:absolute;inset:0;border-radius:50%;transform:rotate({t * 360:.1f}deg);'
             f'background:conic-gradient(from 90deg,transparent 0 75%,color-mix(in srgb,{p["signal"]} 45%,transparent) 100%)"></div>')
    top = f'<path d="M{r} {r}h{r}" transform="rotate({t * 360:.1f} {r} {r})" stroke="{p["signal"]}" stroke-width="2"/>' + planet(r, r, r * .17, "rp")
    return f'<div style="position:relative;width:{size}px;height:{size}px;margin:0 auto">{sweep}<svg style="position:relative" width="{size}" height="{size}">{s}{top}</svg></div>'

# ---------- pieces ----------
def font(name, weight):
    return f"@font-face{{font-family:Outfit;font-weight:{weight};src:url('{(FONTS / name).as_uri()}')}}"

def style(p):
    return f"""<style>
{font('outfit_medium.ttf', 500)}{font('outfit_semibold.ttf', 600)}{font('outfit_bold.ttf', 700)}
*{{box-sizing:border-box;margin:0;padding:0}}
body{{width:360px;height:780px;overflow:hidden;font-family:Roboto,sans-serif;color:{p['ink']};position:relative;
 background:linear-gradient({p['background']},{p['backgroundMid']},{p['background']});-webkit-font-smoothing:antialiased}}
.d{{font-family:Outfit}} .m{{color:{p['muted']}}}
.h1{{font:700 28px/36px Outfit}} .h2{{font:600 24px/32px Outfit}} .t{{font:600 22px/28px Outfit}} .tm{{font:600 16px/24px Outfit}}
.bl{{font-size:16px;line-height:24px}} .b{{font-size:14px;line-height:20px}} .s{{font-size:12px;line-height:16px}} .lb{{font:600 14px/20px Outfit}}
.row{{display:flex;align-items:center;gap:12px}} .col{{display:flex;flex-direction:column;gap:14px}} .grow{{flex:1;min-width:0}}
.card{{background:{p['card']};border:1px solid {p['border']};border-radius:24px;padding:18px;display:flex;flex-direction:column;gap:10px}}
.brand{{background:linear-gradient(135deg,#7B6CF0,#5744D9);color:#fff}}
.circle{{width:44px;height:44px;border-radius:50%;background:{p['card']};border:1px solid {p['border']};display:flex;align-items:center;justify-content:center;flex:none}}
.tile{{width:46px;height:46px;border-radius:15px;display:flex;align-items:center;justify-content:center;flex:none}}
.btn{{height:52px;border-radius:26px;display:flex;align-items:center;justify-content:center;gap:8px;font:600 14px Outfit}}
.ghost{{background:{p['card']};border:1px solid {p['border']}}}
.bar{{height:4px;border-radius:2px;background:{p['border']};overflow:hidden}} .bar i{{display:block;height:100%;background:{p['signal']}}}
</style>"""

def tile(name, color):
    return f'<div class="tile" style="background:color-mix(in srgb,{color} 16%,transparent)">{icon(name, color, 23)}</div>'

def header(title, sub, actions=""):
    return f'<div class="row" style="gap:10px"><div class="grow"><div class="h1" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{title}</div><div class="b m">{sub}</div></div>{actions}</div>'

def circle(name):
    return f'<div class="circle">{icon(name)}</div>'

def backdrop(p):
    dark = p["isDark"]
    k = 1 if dark else .75
    stars = ""
    if dark:
        frac = lambda v: v - math.floor(v)
        stars = "".join(f'<circle cx="{frac(i * .6180339) * 360:.1f}" cy="{frac(i * .7548776 + .13) * 780:.1f}" r="{.5 + (i % 3) * .4:.1f}" fill="#fff" opacity="{.08 + (i % 4) * .05:.2f}"/>' for i in range(44))
    return f"""<svg width="360" height="780" style="position:absolute;inset:0">
<defs><radialGradient id="a" gradientUnits="userSpaceOnUse" cx="342" cy="31" r="360"><stop stop-color="{INDIGO}" stop-opacity="{.3 * k}"/><stop offset="1" stop-color="{INDIGO}" stop-opacity="0"/></radialGradient>
<radialGradient id="b" gradientUnits="userSpaceOnUse" cx="0" cy="718" r="324"><stop stop-color="{CYAN}" stop-opacity="{.18 * k}"/><stop offset="1" stop-color="{CYAN}" stop-opacity="0"/></radialGradient></defs>
<rect width="360" height="780" fill="url(#a)"/><rect width="360" height="780" fill="url(#b)"/>{stars}
<ellipse cx="306" cy="125" rx="252" ry="97" transform="rotate(-28 306 125)" fill="none" stroke="{p['accent']}" stroke-opacity=".12"/></svg>"""

def navbar(p, selected, running):
    items = [("Home", "Home"), ("Host", "Host"), ("Client", "Client"), ("Downloads", "Download"), ("About", "Info")]
    slot = (360 - 28 - 12 - 2) / 5
    html = ""
    for i, (label, ic) in enumerate(items):
        color = ("#fff" if p["isDark"] else p["accent"]) if i == selected else p["muted"]
        dot = f'<b style="position:absolute;top:-2px;right:-3px;width:8px;height:8px;border-radius:4px;background:{p["signal"]}"></b>' if i == 1 and running else ""
        html += (f'<div style="width:{slot}px;display:flex;flex-direction:column;align-items:center;justify-content:center;color:{color};font:500 11px/16px Roboto;position:relative">'
                 f'<span style="position:relative;height:24px">{icon(ic, size=24)}{dot}</span>{label}</div>')
    lens = "rgba(108,92,231,%s)" % (.34 if p["isDark"] else .16)
    edge = "rgba(255,255,255,.28)" if p["isDark"] else "rgba(255,255,255,.95)"
    return f"""<div style="position:absolute;left:14px;right:14px;bottom:26px;height:68px;border-radius:34px;padding:6px;display:flex;
 background:{p['glassTint']};backdrop-filter:blur(22px) saturate(1.3);-webkit-backdrop-filter:blur(22px) saturate(1.3);
 border:1px solid {p['border']};border-top-color:{edge};box-shadow:0 12px 30px rgba(0,0,0,{.4 if p['isDark'] else .14})">
 <div style="position:absolute;top:6px;bottom:6px;left:{6 + slot * selected}px;width:{slot}px;border-radius:30px;background:{lens}"></div>{html}</div>"""

def page(p, content, selected, t, running=False, scroll=0):
    status = f"""<div style="position:absolute;top:0;left:0;right:0;height:32px;display:flex;align-items:center;justify-content:space-between;padding:0 22px;font:500 13px Roboto;z-index:2">
<span>9:41</span><svg width="44" height="12" fill="{p['ink']}"><path d="M0 11h2V8H0zm4 0h2V6H4zm4 0h2V3H8zm4 0h2V0h-2z"/><rect x="24" y="1" width="17" height="10" rx="3" fill="none" stroke="{p['ink']}"/><rect x="26" y="3" width="11" height="6" rx="1"/><rect x="42" y="4" width="2" height="4" rx="1"/></svg></div>"""
    handle = f'<div style="position:absolute;bottom:6px;left:126px;width:108px;height:4px;border-radius:2px;background:{p["ink"]};opacity:.7"></div>'
    return (f'<!doctype html><meta charset="utf-8">{style(p)}<body>{backdrop(p)}'
            f'<div style="position:absolute;top:32px;left:0;right:0;bottom:0;overflow:hidden"><div class="col" style="padding:12px 20px;position:relative;top:{-scroll}px">{content}</div></div>'
            f'{status}{navbar(p, selected, running)}{handle}</body>')

# ---------- screens ----------
def home(p, t):
    def role(title, sub, art, primary):
        cls, sc = ("brand", "rgba(255,255,255,.85)") if primary else ("ghost", p["muted"])
        return f'<div class="{cls} grow" style="border-radius:28px;padding:16px;display:flex;flex-direction:column;gap:6px;{"border:1px solid rgba(255,255,255,.18)" if primary else ""}">{art}<div class="t">{title}</div><div class="s" style="color:{sc}">{sub}</div></div>'
    toggle = circle("Sun" if p["isDark"] else "Moon")
    return page(p, f"""<div style="display:flex;flex-direction:column">
<div class="row" style="gap:6px">{LOGO}<div class="t grow">OrbitCast</div>{toggle}</div>{hero(t, p)}
<div class="d" style="font:700 26px/34px Outfit;white-space:nowrap">Share with devices nearby</div>
<div class="bl m" style="margin-top:6px">Stream and send files over Wi-Fi or a hotspot. No internet needed.</div>
<div style="display:flex;gap:12px;margin-top:18px;align-items:stretch">{role("Host", "Share files from this device", host_art(t), True)}{role("Client", "Open files from a Host", client_art(t, p), False)}</div></div>""", 0, t)

def qr_svg(data, size=208):
    q = qrcode.QRCode(border=1); q.add_data(data); q.make()
    m = q.get_matrix(); n = len(m)
    d = "".join(f"M{x} {y}h1v1h-1z" for y, row in enumerate(m) for x, on in enumerate(row) if on)
    return f'<svg width="{size}" height="{size}" viewBox="0 0 {n} {n}" shape-rendering="crispEdges"><path d="{d}" fill="#0B0D18"/></svg>'

def host(p, t, scroll=0):
    stat = lambda v, l: f'<div class="grow" style="background:rgba(255,255,255,.14);border-radius:18px;padding:10px 14px"><div class="h2">{v}</div><div class="s" style="opacity:.85">{l}</div></div>'
    pin = "".join(f'<div class="grow h2" style="height:48px;border-radius:12px;display:flex;align-items:center;justify-content:center;color:{p["accent"]};background:color-mix(in srgb,{p["accent"]} 12%,transparent)">{d}</div>' for d in "482913")
    switch = f'<div style="width:52px;height:32px;border-radius:16px;background:{p["accent"]};position:relative;flex:none"><b style="position:absolute;width:24px;height:24px;border-radius:12px;top:4px;right:4px;background:{"#0B0D18" if p["isDark"] else "#fff"}"></b></div>'
    return page(p, f"""{header("Host", "Share from this device")}
<div class="brand" style="border-radius:28px;padding:20px;display:flex;flex-direction:column;gap:12px">
<div class="row" style="gap:0"><div class="grow"><div class="h2">Sharing is live</div><div class="b" style="opacity:.85">http://192.168.43.1:8765</div></div>{host_art(t)}</div>
<div style="display:flex;gap:10px">{stat(24, "files shared")}{stat(2, "devices connected")}</div>
<div class="btn" style="background:#fff;color:#3F2FB8">Stop sharing</div></div>
<div style="display:flex;gap:10px"><div class="btn ghost grow">{icon("FolderPlus", size=20)}Add folder</div><div class="btn ghost grow">{icon("FilePlus", size=20)}Add files</div></div>
<div class="card"><div class="row"><div class="grow"><div class="tm">Require PIN</div><div class="s m">Only people with the PIN can browse or stream.</div></div>{switch}</div>
<div style="display:flex;gap:6px">{pin}</div><div class="lb" style="color:{p['accent']};padding:10px 12px">New PIN</div></div>
<div class="card" style="align-items:center"><div style="background:#fff;border-radius:20px;padding:8px;line-height:0">{qr_svg("http://192.168.43.1:8765/?pin=482913")}</div>
<div class="b m" style="text-align:center">Scan from the Client app to join (includes the PIN)</div></div>""", 1, t, running=True, scroll=scroll)

def connect(p, t):
    def found(name, addr):
        return f'<div class="card" style="padding:14px"><div class="row">{tile("Wifi", p["signal"])}<div><div class="tm">{name}</div><div class="b m">{addr}</div></div></div></div>'
    return page(p, f"""{header("Find a Host", "Hosts on this network")}{radar(t, p)}
{found("Living Room Tablet", "192.168.43.1:8765")}{found("Pixel 8", "192.168.43.27:8765")}
<div class="card"><div class="bl m" style="height:56px;border:1px solid {p['muted']};border-radius:16px;padding:16px">Host address</div>
<div class="btn brand" style="opacity:.45">Connect</div><div class="btn ghost">{icon("Qr", size=20)}Scan QR code</div></div>""", 2, t)

def library(p, t):
    dark = p["isDark"]
    colors = {"Video": VIOLET if dark else "#5443CF", "Music": "#2EE6D6" if dark else "#007874",
              "Photo": "#FF8FBC" if dark else "#B72E6B", "Document": "#FFC266" if dark else "#915B00"}
    chips = "".join(f'<div class="lb {"brand" if n == "All Files" else "ghost"}" style="height:38px;border-radius:19px;padding:0 16px;display:flex;align-items:center;white-space:nowrap;flex:none">{n}</div>' for n in ("All Files", "Videos", "Music", "Photos", "Documents"))
    rows = "".join(f'<div class="card" style="padding:10px"><div class="row">{tile(k, colors[k])}<div class="grow"><div class="bl" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{n}</div><div class="s m">{s}</div></div><div style="width:48px;display:flex;justify-content:center">{icon("Download", p["signal"], 24)}</div></div></div>'
        for k, n, s in (("Video", "Goa trip 2026.mp4", "420.6 MB"), ("Music", "Evening raga.mp3", "8.2 MB"), ("Photo", "Family portrait.jpg", "3.4 MB"),
                        ("Document", "Train tickets.pdf", "240.0 KB"), ("Video", "Birthday cake.mp4", "96.1 MB"), ("Photo", "Sunset at the fort.jpg", "2.7 MB")))
    return page(p, f"""{header("Living Room Tablet", "24 shared files", circle("Refresh") + circle("Disconnect"))}
<div style="margin:0 -20px;overflow:hidden;display:flex;gap:8px;padding:0 20px;height:38px">{chips}</div>
<div style="display:flex;flex-direction:column;gap:10px">{rows}</div>""", 2, t)

def downloads(p, t):
    def row(name, line, frac, buttons):
        bar = f'<div class="bar"><i style="width:{frac}%"></i></div>' if frac else ""
        return f'<div class="card" style="padding:14px"><div class="row">{tile("Download", p["signal"])}<div class="grow"><div class="b">{name}</div><div class="s m">{line}</div></div></div>{bar}<div class="row" style="justify-content:flex-end;gap:4px;height:40px">{buttons}</div></div>'
    b = lambda n, c=None: f'<div style="width:44px;display:flex;justify-content:center">{icon(n, c or p["ink"], 24)}</div>'
    clear = f'<div class="lb" style="color:{p["accent"]};padding:10px 12px">Clear</div>'
    return page(p, f"""{header("Downloads", "Saved to Downloads/OrbitCast")}<div style="display:flex;flex-direction:column;gap:10px">
{row("Goa trip 2026.mp4", "268.4 MB of 420.6 MB  ·  12.6 MB/s", 64, b("Pause") + b("Close"))}
{row("Birthday cake.mp4", "Paused  ·  31.0 MB of 96.1 MB", 32, b("Play", p["signal"]) + b("Close"))}
{row("Train tickets.pdf", "Done  ·  240.0 KB", 0, clear)}</div>""", 3, t)

def about(p, t):
    seg = "".join(f'<div class="grow lb {"brand" if n == ("Dark" if p["isDark"] else "Light") else ""}" style="height:40px;border-radius:20px;display:flex;align-items:center;justify-content:center">{n}</div>' for n in ("System", "Light", "Dark"))
    guide = lambda ic, title, steps: f'<div class="card"><div class="row">{tile(ic, p["accent"])}<div class="tm">{title}</div></div><div class="b m">{"<br>".join(steps)}</div></div>'
    return page(p, f"""{header("About", "OrbitCast " + VERSION)}
<div class="card"><div class="tm">Appearance</div><div style="display:flex;padding:4px;border-radius:30px;background:color-mix(in srgb,{p['accent']} 10%,transparent)">{seg}</div></div>
{guide("Host", "Host", ["1. Add a folder or files", "2. Start sharing", "3. Show the PIN or QR code"])}
{guide("Client", "Client", ["1. Join the same network", "2. Pick the Host or scan its QR code", "3. Tap a file to open or download it"])}
<div class="btn brand">View source on GitHub</div>
<div class="s m" style="text-align:center">Free software under the GNU GPL, version 3 or later.</div>""", 4, t)

VERSION = re.search(r'versionName\s*=\s*"([^"]+)"', (ROOT / "app/build.gradle.kts").read_text()).group(1)
SCREENS = {"home": home, "host": host, "host-qr": lambda p, t: host(p, t, scroll=420), "connect": connect,
           "library": library, "downloads": downloads, "about": about}

# ---------- animated SVG icons (SMIL, so they also animate on GitHub) ----------
def smil_icons():
    wave = lambda i, a: (f'<path d="{a}" fill="none" stroke="#fff" stroke-width="3.5" stroke-linecap="round">'
                         f'<animate attributeName="opacity" values="1;.15;1" dur="2.4s" begin="{i * .3}s" repeatCount="indefinite"/></path>')
    waves = "".join(wave(i, f"M{50 + r * .766:.1f} {50 - r * .643:.1f}A{r} {r} 0 0 1 {50 + r * .766:.1f} {50 + r * .643:.1f}") +
                    wave(i, f"M{50 - r * .766:.1f} {50 + r * .643:.1f}A{r} {r} 0 0 1 {50 - r * .766:.1f} {50 - r * .643:.1f}")
                    for i, r in enumerate((24, 34, 44)))
    tile_bg = '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#7B6CF0"/><stop offset="1" stop-color="#5744D9"/></linearGradient></defs><rect width="100" height="100" rx="26" fill="url(#g)"/>'
    host_svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200" viewBox="0 0 100 100">{tile_bg}{waves}<circle cx="50" cy="50" r="16" fill="#fff"/>'
                f'<ellipse cx="50" cy="50" rx="26" ry="9" transform="rotate(-24 50 50)" fill="none" stroke="{CYAN}" stroke-width="3"/><circle cx="50" cy="50" r="5" fill="{INDIGO}"/></svg>')
    sat = f'<g transform="rotate(45 50 46)"><path d="M20 46H80" stroke="#fff" stroke-width="3"/>' + "".join(
        f'<rect x="{x}" y="37" width="20" height="18" rx="4" fill="#fff"/><path d="M{x + 10} 39V53" stroke="{INDIGO}" stroke-width="1.5"/>' for x in (14, 66)) + \
        f'<rect x="38" y="34" width="24" height="24" rx="7" fill="#fff"/><circle cx="50" cy="46" r="5" fill="{INDIGO}"/></g>'
    sig = "".join(f'<path d="M30 {70 + r}A{r} {r} 0 0 1 {30 - r} 70" fill="none" stroke="{CYAN}" stroke-width="3.5" stroke-linecap="round">'
                  f'<animate attributeName="opacity" values=".15;1;.15" dur="2.4s" begin="{i * .3}s" repeatCount="indefinite"/></path>' for i, r in enumerate((24, 16, 8)))
    client_svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200" viewBox="0 0 100 100">{tile_bg}<g transform="translate(8 -6)">'
                  f'<g>{sat}<animateTransform attributeName="transform" type="translate" values="0 0;0 -3;0 0;0 3;0 0" dur="3.2s" repeatCount="indefinite"/></g>{sig}</g></svg>')
    (ROOT / "design/icons/host.svg").write_text(host_svg)
    (ROOT / "design/icons/client.svg").write_text(client_svg)

def main():
    smil_icons()
    OUT.mkdir(parents=True, exist_ok=True)
    palettes = {"dark": {**palette("DarkPalette"), "isDark": True}, "light": {**palette("LightPalette"), "isDark": False}}
    tmp = OUT / "_page.html"
    with sync_playwright() as pw:
        browser = pw.chromium.launch()

        def shot(tab, html):
            tmp.write_text(html)
            tab.goto(tmp.as_uri())
            tab.evaluate("document.fonts.ready")
            return Image.open(io.BytesIO(tab.screenshot())).convert("RGB")

        sharp = browser.new_page(viewport={"width": 360, "height": 780}, device_scale_factor=3)
        for mode, p in palettes.items():
            for name, screen in SCREENS.items():
                shot(sharp, screen(p, .3)).save(OUT / f"{name}-{mode}.png", optimize=True)

        small = browser.new_page(viewport={"width": 360, "height": 780}, device_scale_factor=1)
        frames = []
        for mode, name, n in (("dark", "home", 24), ("dark", "host", 16), ("dark", "connect", 16), ("dark", "library", 8),
                              ("light", "home", 24), ("light", "library", 8)):
            for i in range(n):
                frames.append(shot(small, SCREENS[name](palettes[mode], (i / 24) % 1)))
        # One palette sampled from the whole walkthrough, so both themes keep their colours.
        sample = frames[::6]
        # Small accent areas would be averaged away, so give each one a solid swatch.
        accents = ["#00CEC9", "#2EE6D6", "#007874", "#FF8FBC", "#B72E6B", "#FFC266", "#915B00", "#6C5CE7", "#9B8CFF"]
        sheet = Image.new("RGB", (360 * (len(sample) + len(accents)), 780))
        for i, color in enumerate(accents):
            sheet.paste(color, (360 * (len(sample) + i), 0, 360 * (len(sample) + i + 1), 780))
        for i, f in enumerate(sample):
            sheet.paste(f, (i * 360, 0))
        shared = sheet.quantize(colors=255, method=Image.MEDIANCUT, dither=Image.Dither.NONE)
        frames = [f.quantize(palette=shared, dither=Image.Dither.NONE) for f in frames]
        frames[0].save(ROOT / "docs/demo.gif", save_all=True, append_images=frames[1:], duration=100, loop=0, optimize=True)
        browser.close()
    tmp.unlink()

    # A side-by-side strip for the top of the README.
    picks = ["home-light", "host-dark", "library-dark", "connect-light"]
    shots = []
    for n in picks:
        im = Image.open(OUT / f"{n}.png").convert("RGBA").resize((450, 975), Image.LANCZOS)
        from PIL import ImageDraw
        mask = Image.new("L", im.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 449, 974), 52, fill=255)
        frame = Image.new("RGBA", (466, 991), (0, 0, 0, 0))
        ImageDraw.Draw(frame).rounded_rectangle((0, 0, 465, 990), 60, fill=(48, 52, 82, 255))
        frame.paste(im, (8, 8), mask)
        shots.append(frame)
    strip = Image.new("RGBA", (466 * 4 + 36 * 3, 991), (0, 0, 0, 0))
    for i, s in enumerate(shots):
        strip.paste(s, (i * 502, 0), s)
    strip.save(ROOT / "docs/hero.png", optimize=True)

if __name__ == "__main__":
    main()

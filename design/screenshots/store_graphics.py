#!/usr/bin/env python3
"""Renders the F-Droid icon and feature graphic. Run: python3 design/screenshots/store_graphics.py"""
import pathlib, tempfile

from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[2]
IMAGES = ROOT / "fastlane/metadata/android/en-US/images"
FONTS = ROOT / "app/src/main/res/font"

# Same shapes and colours as res/drawable/ic_launcher_bg.xml and ic_launcher_foreground.xml.
def icon(size):
    def grad(i, a, b):
        return (f'<linearGradient id="{i}" gradientUnits="userSpaceOnUse" x1="24" y1="24" x2="84" y2="84">'
                f'<stop stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>')
    return f"""<svg width="{size}" height="{size}" viewBox="18 18 72 72">
<defs>{grad('bg', '#2A1F6B', '#0B0D18')}{grad('ring', '#00F5D4', '#6C5CE7')}{grad('planet', '#9B8CFF', '#5A45E0')}</defs>
<rect width="108" height="108" fill="url(#bg)"/>
<path d="M26,66C18,54 34,35 58,30S94,34 84,50S50,78 34,73" fill="none" stroke="url(#ring)" stroke-width="4" stroke-linecap="round"/>
<path d="M54,33a21,21 0 1,1 -0.1,0Z" fill="url(#planet)"/>
<path d="M48,44L48,64L66,54Z" fill="#fff" stroke="#fff" stroke-width="3" stroke-linejoin="round"/>
<path d="M84,45a5,5 0 1,1 -0.1,0Z" fill="#00F5D4"/></svg>"""

def feature():
    fonts = "".join(f"@font-face{{font-family:Outfit;font-weight:{w};src:url('{(FONTS / f).as_uri()}')}}"
                    for f, w in (("outfit_medium.ttf", 500), ("outfit_bold.ttf", 700)))
    return f"""<meta charset="utf-8"><style>{fonts}
*{{margin:0;padding:0;box-sizing:border-box}} body{{width:1024px;height:500px;overflow:hidden;font-family:Outfit;color:#F3F4FF;
background:radial-gradient(circle at 85% 0,rgba(108,92,231,.55),transparent 55%),radial-gradient(circle at 0 100%,rgba(0,206,201,.3),transparent 50%),#0B0D18}}
.o{{position:absolute;border:2px solid rgba(155,140,255,.22);border-radius:50%;transform:rotate(-18deg)}}
.t{{position:absolute;left:72px;top:96px}}</style>
<div class="o" style="left:480px;top:80px;width:620px;height:300px"></div><div class="o" style="left:580px;top:130px;width:420px;height:200px"></div>
<div class="t" style="top:150px"><div style="font-weight:700;font-size:84px;line-height:92px">OrbitCast</div>
<div style="font-weight:500;font-size:32px;color:#B9BDDA;margin-top:8px">Share with devices nearby. No internet.</div></div>
<div style="position:absolute;right:120px;top:130px;width:240px;height:240px;border-radius:64px;overflow:hidden;box-shadow:0 30px 80px rgba(0,0,0,.5)">{icon(240)}</div>"""

def main():
    IMAGES.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as pw, tempfile.TemporaryDirectory() as tmp:
        browser = pw.chromium.launch()
        page = browser.new_page()
        for name, html, w, h in (("icon", f"<body style='margin:0'>{icon(512)}", 512, 512),
                                 ("featureGraphic", feature(), 1024, 500)):
            file = pathlib.Path(tmp) / f"{name}.html"
            file.write_text(html)
            page.set_viewport_size({"width": w, "height": h})
            page.goto(file.as_uri())
            page.evaluate("document.fonts.ready")
            page.screenshot(path=str(IMAGES / f"{name}.png"))
        browser.close()

if __name__ == "__main__":
    main()

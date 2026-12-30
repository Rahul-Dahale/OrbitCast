#!/usr/bin/env python3
"""Loading-screen GIF from the app icon (ic_launcher_foreground). Needs cairosvg and Pillow."""
import io, math, pathlib
import cairosvg
from PIL import Image

FRAMES, SIZE, OUTSIDE = 48, 480, "#0F1117"
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw/orbit_loading.gif"
ORBIT = "M26,66C18,54 34,35 58,30S94,34 84,50S50,78 34,73"
# The dot's closed route: it starts where the icon shows it and crosses the gap in the orbit.
ROUTE = [
    ((84, 50), (74, 66), (50, 78), (34, 73)),
    ((34, 73), (29, 71.4), (27.5, 68.5), (26, 66)),
    ((26, 66), (18, 54), (34, 35), (58, 30)),
    ((58, 30), (82, 25), (94, 34), (84, 50)),
]


def bezier(c, t):
    u = 1 - t
    return tuple(u**3 * c[0][i] + 3 * u * u * t * c[1][i] + 3 * u * t * t * c[2][i] + t**3 * c[3][i] for i in (0, 1))


POINTS = [bezier(c, i / 200) for c in ROUTE for i in range(200)]
POINTS.append(POINTS[0])
LENGTHS = [0.0]
for a, b in zip(POINTS, POINTS[1:]):
    LENGTHS.append(LENGTHS[-1] + math.dist(a, b))


def along(f):
    target = (f % 1) * LENGTHS[-1]
    return POINTS[next(i for i, d in enumerate(LENGTHS) if d >= target)]


def gradient(name, a, b):
    return (f'<linearGradient id="{name}" gradientUnits="userSpaceOnUse" x1="24" y1="24" x2="84" y2="84">'
            f'<stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>')


def frame(t):
    pulse = 1 + 0.06 * max(0.0, math.sin(4 * math.pi * t))
    ripples = "".join(
        f'<circle cx="54" cy="54" r="{21 + 12 * p:.2f}" fill="none" stroke="#9B8CFF" stroke-width="1.4" opacity="{0.6 * (1 - p):.2f}"/>'
        for p in ((2 * t) % 1, (2 * t + 0.5) % 1)
    )
    dots = ""
    for k in range(12, -1, -1):  # trail first, dot last
        x, y = along(t - k * 0.012)
        alpha = 1 if k == 0 else 0.5 * (1 - k / 13)
        dots += f'<circle cx="{x:.2f}" cy="{y:.2f}" r="{5 * (1 - k / 16):.2f}" fill="#00F5D4" opacity="{alpha:.2f}"/>'
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="12 12 84 84"><defs>'
        + gradient("ring", "#00F5D4", "#6C5CE7") + gradient("disc", "#9B8CFF", "#5A45E0")
        + '</defs>'
        + ripples
        + f'<path d="{ORBIT}" fill="none" stroke="url(#ring)" stroke-width="4" stroke-linecap="round"/>' + dots
        + f'<g transform="translate(54 54) scale({pulse:.3f}) translate(-54 -54)">'
        + '<circle cx="54" cy="54" r="21" fill="url(#disc)"/>'
        + '<path d="M48,44L48,64L66,54Z" fill="#FFFFFF" stroke="#FFFFFF" stroke-width="3" stroke-linejoin="round"/></g></svg>'
    )
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=SIZE, output_height=SIZE)
    return Image.open(io.BytesIO(png)).convert("RGBA")


frames = [frame(i / FRAMES) for i in range(FRAMES)]
# Soft edges are blended with the app's dark colour; everything else is see-through.
solid = [Image.alpha_composite(Image.new("RGBA", f.size, OUTSIDE), f).convert("RGB") for f in frames]
sheet = Image.new("RGB", (SIZE * 4, SIZE))
for i in range(4):
    sheet.paste(solid[i * FRAMES // 4], (i * SIZE, 0))
palette = sheet.quantize(colors=255)
out = []
for rgba, rgb in zip(frames, solid):
    q = rgb.quantize(palette=palette, dither=Image.Dither.NONE)
    colors = (q.getpalette() + [0] * 768)[:768]
    q.paste(255, mask=rgba.getchannel("A").point(lambda a: 255 if a < 40 else 0))
    q.putpalette(colors)
    out.append(q)
OUT.parent.mkdir(parents=True, exist_ok=True)
out[0].save(OUT, save_all=True, append_images=out[1:], duration=40, loop=0, disposal=2, transparency=255, optimize=False)

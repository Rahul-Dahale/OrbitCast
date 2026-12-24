#!/usr/bin/env python3
"""Generates the OrbitCast logo as Android vector drawables + standalone SVGs.

Usage: python3 generate_logo.py <project-root>

Geometry is defined once (108x108 adaptive-icon viewport, content inside the 66dp safe zone)
and emitted in two palettes: the brand palette (indigo card, cyan orbit) used by the app,
and the original blue palette from the source artwork.
"""
import math
import pathlib
import sys

CX, CY, A, B, ROT = 54.0, 54.0, 30.0, 11.0, -35.0

BRAND = dict(back="#4B3FB5", front="#6C5CE7", fold="#B3ABFF", play="#E3E0FF",
             orbit="#00CEC9", node="#00CEC9", bg="#0F1117")
BLUE = dict(back="#1565A8", front="#2BA3E8", fold="#8FD3FA", play="#B7E4FC",
            orbit="#29A0E8", node="#29A0E8", bg="#000000")

BACK_CARD = "M40,31H64L73,40V72a5,5 0 0 1 -5,5H40a5,5 0 0 1 -5,-5V36a5,5 0 0 1 5,-5Z"
FRONT_CARD = "M43,36H59L66,43V68a5,5 0 0 1 -5,5H43a5,5 0 0 1 -5,-5V41a5,5 0 0 1 5,-5Z"
FOLD = "M59,36V40a3,3 0 0 0 3,3H66Z"
PLAY = "M49,48L49,62L61,55Z"
UPPER_ARC = f"M{CX - A},{CY}A{A},{B} 0 0,1 {CX + A},{CY}"
LOWER_ARC = f"M{CX - A},{CY}A{A},{B} 0 0,0 {CX + A},{CY}"


def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f}a{r},{r} 0 1,0 {2 * r},0a{r},{r} 0 1,0 {-2 * r},0Z"


def on_arc(u, upper):
    """Point on the orbit ellipse (pre-rotation) at parameter u in [0, pi], left to right."""
    x = CX - A * math.cos(u)
    y = CY + (-B if upper else B) * math.sin(u)
    dx = A * math.sin(u)
    dy = (-B if upper else B) * math.cos(u)
    n = math.hypot(dx, dy)
    return x, y, dx / n, dy / n


def arrow(u, upper=False, size=3.4):
    x, y, dx, dy = on_arc(u, upper)
    nx, ny = -dy, dx
    tip = (x + dx * size, y + dy * size)
    b1 = (x - dx * size * 0.7 + nx * size * 0.85, y - dy * size * 0.7 + ny * size * 0.85)
    b2 = (x - dx * size * 0.7 - nx * size * 0.85, y - dy * size * 0.7 - ny * size * 0.85)
    return f"M{tip[0]:.2f},{tip[1]:.2f}L{b1[0]:.2f},{b1[1]:.2f}L{b2[0]:.2f},{b2[1]:.2f}Z"


def shapes(p, mono=False):
    """Ordered list of drawing primitives. 'rot' marks shapes inside the rotated orbit group."""
    ink = "#000000"
    up1, up2 = on_arc(2.35, True), on_arc(2.95, True)
    lo = on_arc(0.55, False)
    s = []
    s.append(dict(d=UPPER_ARC, stroke=ink if mono else p["orbit"], sw=2.4, rot=True))
    s.append(dict(d=circle(up1[0], up1[1], 2.6), fill=ink if mono else p["node"], rot=True))
    s.append(dict(d=circle(up2[0], up2[1], 2.1), fill=ink if mono else p["node"], rot=True))
    s.append(dict(d=BACK_CARD, fill=ink if mono else p["back"], alpha=0.5 if mono else None))
    if mono:
        # Front card with the play triangle cut out (even-odd) so it reads as a single-colour glyph.
        s.append(dict(d=FRONT_CARD + PLAY, fill=ink, evenodd=True))
    else:
        s.append(dict(d=FRONT_CARD, fill=p["front"]))
        s.append(dict(d=FOLD, fill=p["fold"]))
        s.append(dict(d=PLAY, fill=p["play"], stroke=p["play"], sw=2.2))
    s.append(dict(d=LOWER_ARC, stroke=ink if mono else p["orbit"], sw=2.4, rot=True))
    s.append(dict(d=arrow(0.75), fill=ink if mono else p["orbit"], rot=True))
    s.append(dict(d=arrow(2.0), fill=ink if mono else p["orbit"], rot=True))
    s.append(dict(d=circle(CX - A, CY, 3.0), fill=ink if mono else p["node"], rot=True))
    s.append(dict(d=circle(CX + A, CY, 3.6), fill=ink if mono else p["node"], rot=True))
    s.append(dict(d=circle(lo[0], lo[1], 2.3), fill=ink if mono else p["node"], rot=True))
    return s


def to_android(shape_list):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp"',
           '    android:height="108dp"',
           '    android:viewportWidth="108"',
           '    android:viewportHeight="108">']
    in_group = False
    for s in shape_list:
        if s.get("rot") and not in_group:
            out.append(f'    <group android:pivotX="{CX}" android:pivotY="{CY}" android:rotation="{ROT}">')
            in_group = True
        elif not s.get("rot") and in_group:
            out.append("    </group>")
            in_group = False
        ind = "        " if in_group else "    "
        attrs = [f'android:pathData="{s["d"]}"']
        if "fill" in s:
            attrs.append(f'android:fillColor="{s["fill"]}"')
        else:
            attrs.append('android:fillColor="#00000000"')
        if s.get("evenodd"):
            attrs.append('android:fillType="evenOdd"')
        if s.get("alpha"):
            attrs.append(f'android:fillAlpha="{s["alpha"]}"')
        if "stroke" in s:
            attrs.append(f'android:strokeColor="{s["stroke"]}"')
            attrs.append(f'android:strokeWidth="{s["sw"]}"')
            attrs.append('android:strokeLineCap="round"')
            attrs.append('android:strokeLineJoin="round"')
        out.append(f"{ind}<path " + "\n".join(f"{ind}    {a}" for a in attrs)[len(ind) + 4:] + " />")
    if in_group:
        out.append("    </group>")
    out.append("</vector>")
    return "\n".join(out) + "\n"


def to_svg_body(shape_list):
    out = []
    in_group = False
    for s in shape_list:
        if s.get("rot") and not in_group:
            out.append(f'<g transform="rotate({ROT} {CX} {CY})">')
            in_group = True
        elif not s.get("rot") and in_group:
            out.append("</g>")
            in_group = False
        a = [f'd="{s["d"]}"', f'fill="{s.get("fill", "none")}"']
        if s.get("evenodd"):
            a.append('fill-rule="evenodd"')
        if s.get("alpha"):
            a.append(f'fill-opacity="{s["alpha"]}"')
        if "stroke" in s:
            a += [f'stroke="{s["stroke"]}"', f'stroke-width="{s["sw"]}"',
                  'stroke-linecap="round"', 'stroke-linejoin="round"']
        out.append("<path " + " ".join(a) + "/>")
    if in_group:
        out.append("</g>")
    return "\n".join(out)


def svg(p, with_bg):
    body = to_svg_body(shapes(p))
    if with_bg:
        return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="1024" height="1024">\n'
                f'<rect width="108" height="108" rx="24" fill="{p["bg"]}"/>\n'
                f'<g transform="translate(54 54) scale(1.4) translate(-54 -54)">\n{body}\n</g>\n</svg>\n')
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="1024" height="1024">\n{body}\n</svg>\n'


def main(root):
    root = pathlib.Path(root)
    res = root / "app/src/main/res"
    design = root / "design"
    for sub in ("drawable", "mipmap-anydpi-v26"):
        (res / sub).mkdir(parents=True, exist_ok=True)

    fg = to_android(shapes(BRAND))
    mono = to_android(shapes(BRAND, mono=True))
    (res / "drawable/ic_launcher_foreground.xml").write_text(fg)
    (res / "drawable/ic_orbit_logo.xml").write_text(fg)
    (res / "drawable/ic_launcher_monochrome.xml").write_text(mono)
    (res / "drawable/ic_stat_orbit.xml").write_text(mono)

    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
                '</adaptive-icon>\n')
    (res / "mipmap-anydpi-v26/ic_launcher.xml").write_text(adaptive)
    (res / "mipmap-anydpi-v26/ic_launcher_round.xml").write_text(adaptive)

    (res / "drawable/tv_banner.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <item><color android:color="@color/orbit_obsidian" /></item>\n'
        '    <item\n'
        '        android:width="120dp"\n'
        '        android:height="120dp"\n'
        '        android:gravity="center"\n'
        '        android:drawable="@drawable/ic_orbit_logo" />\n'
        '</layer-list>\n')

    (design / "orbitcast_logo.svg").write_text(svg(BRAND, with_bg=False))
    (design / "orbitcast_icon_1024.svg").write_text(svg(BRAND, with_bg=True))
    (design / "orbitcast_icon_original_blue.svg").write_text(svg(BLUE, with_bg=True))
    print("ok")


if __name__ == "__main__":
    main(sys.argv[1])

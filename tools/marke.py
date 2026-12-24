#!/usr/bin/env python3
"""Zeichnet Icon, Logos und Banner und schreibt alle Größen für jede Plattform.

    tools/marke.py        braucht fonttools, rsvg-convert, ImageMagick und Pillow
"""
import json, shutil, subprocess, base64
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from PIL import Image

W = Path(__file__).resolve().parent.parent
M, APP = W / "marke", W / "app"
FONT = TTFont(APP / "src/main/assets/fonts/Exo2-800-italic.ttf")
PLEX = TTFont(APP / "src/main/assets/fonts/IBMPlexSans-600.ttf")


def schrift(text, x, y, g, font=FONT, sperren=0):
    """Text als Pfad, damit die SVGs ohne Schriftdatei gleich aussehen."""
    gs, cm, s = font.getGlyphSet(), font.getBestCmap(), g / font["head"].unitsPerEm
    p = SVGPathPen(gs, ntos=lambda v: f"{v:.1f}".rstrip("0").rstrip("."))
    for c in text:
        n = cm[ord(c)]
        gs[n].draw(TransformPen(p, (s, 0, 0, -s, x, y)))
        x += gs[n].width * s + sperren
    return p.getCommands(), x


DEFS = """<defs>
<linearGradient id="tief" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#0c1547"/><stop offset=".5" stop-color="#070a24"/><stop offset="1" stop-color="#1d0a45"/></linearGradient>
<linearGradient id="kante" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5fe3ff"/><stop offset=".45" stop-color="#2f7dff"/><stop offset="1" stop-color="#d43cff"/></linearGradient>
<linearGradient id="eis" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff"/><stop offset=".5" stop-color="#f1f8ff"/><stop offset="1" stop-color="#8fcdfb"/></linearGradient>
<linearGradient id="neon" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#46d4ff"/><stop offset=".55" stop-color="#5b7bff"/><stop offset="1" stop-color="#d64bff"/></linearGradient>
<radialGradient id="schein"><stop offset="0" stop-color="#3aa0ff" stop-opacity=".6"/><stop offset="1" stop-color="#3a6bff" stop-opacity="0"/></radialGradient>
<radialGradient id="rosa"><stop offset="0" stop-color="#e64bff" stop-opacity=".55"/><stop offset="1" stop-color="#e64bff" stop-opacity="0"/></radialGradient>
</defs>"""
PLATTE = "M108 20H404L492 108V404L404 492H108L20 404V108z"


def motiv(wellen=True):
    """Kantiger Pinsel, der eine Mondsichel aus Farbe zieht."""
    s = ""
    if wellen:
        s += '<path d="M226 92L128 142L84 238L106 344L186 420L292 436L388 392L300 372L226 306L196 214z" fill="#46d4ff" opacity=".13" stroke="#46d4ff" stroke-width="22" stroke-linejoin="round"/>'
        s += '<path d="M226 92L128 142L84 238L106 344L186 420L292 436L388 392L300 372L226 306L196 214z" fill="url(#sichel)"/>'
        s += '<path d="M128 142L84 238L106 344L186 420L150 330L134 236z" fill="#fff" opacity=".22"/>'
        s += '<path d="M330 420L372 440L352 462L318 450zM402 372L424 384L410 402L390 392z" fill="#d64bff"/>'
    p = "M-24 -214L24 -214L32 -196V20H-32V-196z"
    k = "M-40 20H40V72H-40z"
    h = "M-40 72H40L30 130L0 184L-26 130z"
    s += '<g transform="translate(338 214) rotate(32)">'
    s += f'<path d="{p}{k}{h}" fill="#050720" stroke="#050720" stroke-width="30" stroke-linejoin="round"/>'
    s += f'<path d="{p}" fill="url(#eis)"/><path d="{k}" fill="url(#neon)"/><path d="M-40 46H40" stroke="#050720" stroke-width="7"/><path d="{h}" fill="#1e6bff"/><path d="M0 72H40L30 130L0 184z" fill="#38c6ff"/></g>'
    return s


WELLE = '<linearGradient id="sichel" gradientUnits="userSpaceOnUse" x1="110" y1="100" x2="360" y2="430"><stop offset="0" stop-color="#5fe3ff"/><stop offset=".5" stop-color="#5b7bff"/><stop offset="1" stop-color="#d43cff"/></linearGradient>'


def svg(inhalt, b=512, h=512, name="Farbnacht"):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{b}" height="{h}" viewBox="0 0 {b} {h}" role="img" aria-label="{name}">{DEFS.replace("</defs>", WELLE + "</defs>")}{inhalt}</svg>\n'


def rand():
    return "".join(f'<path d="{PLATTE}" fill="none" stroke="url(#kante)" stroke-width="{w}" stroke-linejoin="round" opacity="{o}"/>' for w, o in ((38, .1), (28, .16), (19, .24), (10, 1)))


GRUND = '<ellipse cx="190" cy="180" rx="210" ry="190" fill="url(#schein)"/><ellipse cx="390" cy="430" rx="150" ry="110" fill="url(#rosa)"/>'
clip = f'<clipPath id="c"><path d="{PLATTE}"/></clipPath>'
ICON = f'{clip}<path d="{PLATTE}" fill="url(#tief)"/><g clip-path="url(#c)">{GRUND}{motiv()}</g>{rand()}'
QUADRAT = f'<path d="M0 0H512V512H0z" fill="url(#tief)"/>{GRUND}<g transform="translate(38 38) scale(.85)">{motiv()}</g>'
VORNE = f'<g transform="translate(118 116) scale(.54)">{motiv()}</g>'
HINTEN = f'<path d="M0 0H512V512H0z" fill="url(#tief)"/>{GRUND}'
MAC = f'<g transform="translate(46 46) scale(.82)">{ICON}</g>'
KLEIN = f'<path d="{PLATTE}" fill="url(#tief)" stroke="url(#kante)" stroke-width="30"/><path d="M200 110L110 200L120 330L220 416L370 400L250 320L196 220z" fill="url(#sichel)"/><g transform="translate(330 208) rotate(32)"><path d="M-36 -160H36V60H-36z" fill="#fff"/><path d="M-46 60H46L0 184z" fill="#38c6ff"/></g>'
EINFARBIG = '<g fill="none" stroke="#000" stroke-width="26" stroke-linejoin="round"><path d="M214 100L120 150L84 238L106 344L186 420L292 436L388 392L290 366"/><g transform="translate(338 214) rotate(32)"><path d="M-32 -190H32V40H-32zM-40 40H40L0 176z"/></g></g>'


def wortmarke(x, y, g):
    a, x2 = schrift("FARB", x, y, g)
    b, x3 = schrift("NACHT", x2 + g * .05, y, g)
    return f'<path d="{a}" fill="url(#neon)"/><path d="{b}" fill="url(#eis)"/>', x3


def logo(x, unter=True):
    w, ende = wortmarke(x, 108, 92)
    t, _ = schrift("von Tafkardarso", x + 4, 150, 27, PLEX)
    return w + (f'<path d="{t}" fill="#b9a6ff"/>' if unter else ""), ende


def banner(b, h, bild):
    s = f'<path d="M0 0H{b}V{h}H0z" fill="url(#tief)"/><ellipse cx="{b * .26:.0f}" cy="{h * .5:.0f}" rx="{h * .95:.0f}" ry="{h * .9:.0f}" fill="url(#schein)"/><ellipse cx="{b * .95:.0f}" cy="{h}" rx="{b * .35:.0f}" ry="{h * .8:.0f}" fill="url(#rosa)"/>'
    s += "".join(f'<path d="M{b * .5 + i * 90:.0f} {h}L{b * .62 + i * 90:.0f} 0" stroke="#6f8bff" stroke-width="2" opacity=".10"/>' for i in range(8))
    s += f'<image href="data:image/webp;base64,{bild}" x="0" y="0" width="{h}" height="{h}" preserveAspectRatio="xMidYMid slice" mask="url(#aus)"/>'
    s = f'<linearGradient id="v" x1="0" y1="0" x2="1" y2="0"><stop offset=".72" stop-color="#fff"/><stop offset="1" stop-color="#000"/></linearGradient><mask id="aus"><rect width="{h}" height="{h}" fill="url(#v)"/></mask>' + s
    k = h / 640
    x = h * 1.02
    s += f'<g transform="translate({x:.0f} {h * .13:.0f}) scale({.42 * k:.3f})">{ICON}</g>'
    _, voll = wortmarke(0, 0, 88 * k)
    w, _ = wortmarke(x, h * .62, 88 * k * min(1, (b - x - 40 * k) / voll))
    s += w
    t, _ = schrift("Malen mit Stift, Aquarell, Öl und Vektoren", x + 2, h * .715, 25 * k, PLEX)
    s += f'<path d="{t}" fill="#d9e2ff"/>'
    px = x
    for wort, f in (("4096 Druckstufen", "#46d4ff"), ("Stift-Assistent", "#7f8bff"), ("Android", "#d64bff")):
        t, e = schrift(wort, px + 26 * k, h * .835, 21 * k)
        br, y0, hh = e - px + 26 * k, h * .835 - 31 * k, 46 * k
        s += f'<path d="M{px + 14 * k:.1f} {y0:.1f}H{px + br - 14 * k:.1f}L{px + br:.1f} {y0 + hh / 2:.1f}L{px + br - 14 * k:.1f} {y0 + hh:.1f}H{px + 14 * k:.1f}L{px:.1f} {y0 + hh / 2:.1f}z" fill="#0a1030" fill-opacity=".7" stroke="{f}" stroke-width="{1.6 * k:.1f}"/><path d="{t}" fill="#f4f8ff"/>'
        px += br + 14 * k
    return s


def png(quelle, ziel, b, h=None):
    ziel.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["rsvg-convert", "-w", str(b), "-h", str(h or b), quelle, "-o", ziel], check=True)


def main():
    M.mkdir(exist_ok=True)
    dat = {"icon": ICON, "icon-quadrat": QUADRAT, "icon-klein": KLEIN, "icon-einfarbig": EINFARBIG, "android-vorne": VORNE, "android-hinten": HINTEN}
    for n, i in dat.items():
        (M / f"{n}.svg").write_text(svg(i))
    l, ende = logo(196)
    (M / "logo-breit.svg").write_text(svg(f'<g transform="translate(8 8) scale(.32)">{ICON}</g>{l}', round(ende + 16), 180))
    w, ende = wortmarke(6, 108, 92)
    (M / "schriftzug.svg").write_text(svg(w, round(ende + 14), 140))
    bild = base64.b64encode((M / "tafkardarso.webp").read_bytes()).decode()
    for n, b, h in (("banner", 1600, 500), ("vorschau", 1280, 640)):
        (M / "tmp.svg").write_text(svg(banner(b, h, bild), b, h))
        png(M / "tmp.svg", M / f"{n}.png", b, h)
    (M / "tmp.svg").unlink()
    subprocess.run(["rsvg-convert", "-z", "2", M / "logo-breit.svg", "-o", M / "logo-breit.png"], check=True)

    q = lambda g: M / ("icon-klein.svg" if g <= 32 else "icon.svg")
    set_ = M / "iconset"
    for g in (16, 24, 32, 48, 64, 128, 256, 512, 1024):
        png(q(g), set_ / f"icon-{g}.png", g)
    png(M / "icon-quadrat.svg", set_ / "apple-touch-icon.png", 180)
    for g in (192, 512):
        png(M / "icon-quadrat.svg", set_ / f"maskable-{g}.png", g)
    subprocess.run(["convert", *[set_ / f"icon-{g}.png" for g in (16, 24, 32, 48, 64, 256)], set_ / "favicon.ico"], check=True)
    (set_ / "site.webmanifest").write_text(json.dumps({"name": "Farbnacht", "icons": [{"src": f"icon-{g}.png", "sizes": f"{g}x{g}", "type": "image/png"} for g in (256, 512)] + [{"src": f"maskable-{g}.png", "sizes": f"{g}x{g}", "type": "image/png", "purpose": "maskable"} for g in (192, 512)], "theme_color": "#04051A", "background_color": "#04051A"}, indent=2) + "\n")

    (APP / "src/main/res/drawable-nodpi").mkdir(parents=True, exist_ok=True)
    # Hintergrund: weiche Lichter mit etwas Rauschen gegen Streifen
    import numpy as np
    y, x = np.mgrid[0:600, 0:960] / np.array([600, 600]).reshape(2, 1, 1)
    b = np.zeros((600, 960, 3)) + (4, 5, 26)
    for mx, my, r, f, s in ((0, -.05, 1.0, (30, 107, 255), .26), (1.65, 1.1, .95, (176, 43, 255), .17)):
        d = np.clip(1 - np.hypot(x - mx, y - my) / r, 0, 1)[..., None]
        b += (np.array(f) - b) * (d * d * (3 - 2 * d)) * s
    b += np.random.default_rng(1).uniform(-.6, .6, b.shape)
    Image.fromarray(np.clip(b, 0, 255).round().astype("uint8")).save(APP / "src/main/res/drawable-nodpi/himmel.png")

    # Android
    res = APP / "src/main/res"
    for n, f in (("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)):
        png(M / "icon.svg", res / f"mipmap-{n}/ic_launcher.png", int(48 * f))
        png(M / "android-vorne.svg", res / f"mipmap-{n}/ic_launcher_vorne.png", int(108 * f))
        png(M / "android-hinten.svg", res / f"mipmap-{n}/ic_launcher_hinten.png", int(108 * f))
    (res / "drawable-nodpi").mkdir(exist_ok=True)
    png(M / "icon-einfarbig.svg", res / "drawable-nodpi/ic_mono.png", 192)
    subprocess.run(["convert", M / "banner.png", "-quality", "88", res / "drawable-nodpi/banner.webp"], check=True)
    subprocess.run(["rsvg-convert", "-h", "150", M / "schriftzug.svg", "-o", res / "drawable-nodpi/schriftzug.png"], check=True)
    a = res / "mipmap-anydpi-v26/ic_launcher.xml"
    a.parent.mkdir(exist_ok=True)
    a.write_text('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@mipmap/ic_launcher_hinten" />\n    <foreground android:drawable="@mipmap/ic_launcher_vorne" />\n    <monochrome android:drawable="@drawable/ic_mono_vorne" />\n</adaptive-icon>\n')
    # Übersicht
    u = Image.new("RGB", (1200, 330), "#04051a")
    x = 30
    for g in (256, 128, 64, 48, 32, 24, 16):
        i = Image.open(set_ / f"icon-{g}.png").convert("RGBA")
        u.paste(i, (x, 165 - g // 2), i)
        x += g + 28
    for n in ("maskable-192", "apple-touch-icon"):
        i = Image.open(set_ / f"{n}.png").convert("RGBA").resize((180, 180))
        u.paste(i, (x, 75), i)
        x += 200
    u.save(M / "iconset.png")


main()

#!/usr/bin/env python3
"""Sprueht das Wandbild fuer die Widmung: MEGGY als eigenes Graffiti in den Tafkardarso-Farben.

Die Buchstaben sind selbst gebaut (Balken mit Kanten und Pfeilen), nur die kleinen Tags nutzen Sedgwick Ave Display (OFL).
Braucht fonttools, shapely, numpy, Pillow und rsvg-convert. Aufruf: tools/graffiti.py [Ausgabe.webp]
"""
import math, random, subprocess, sys, tempfile
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from shapely.geometry import Polygon, LineString, Point
from shapely.ops import unary_union
from shapely import affinity

R = Path(__file__).resolve().parent.parent
SCHRIFT = R / "app/src/main/assets/fonts/SedgwickAveDisplay-Regular.ttf"
ZIEL = Path(sys.argv[1]) if len(sys.argv) > 1 else R / "app/src/main/res/drawable-nodpi/meggy.webp"
B, H = 1600, 840
random.seed(7); rng = np.random.default_rng(7)


def balken(x0, y0, w0, x1, y1, w1, a0=0, a1=0):
    """Balken von Punkt zu Punkt, an beiden Enden verschieden breit und schraeg angeschnitten."""
    l = math.hypot(x1 - x0, y1 - y0); ux, uy = (x1 - x0) / l, (y1 - y0) / l; nx, ny = -uy, ux
    return Polygon([(x0 + nx * w0 - ux * a0, y0 + ny * w0 - uy * a0), (x0 - nx * w0 + ux * a0, y0 - ny * w0 + uy * a0),
                    (x1 - nx * w1 + ux * a1, y1 - ny * w1 + uy * a1), (x1 + nx * w1 - ux * a1, y1 + ny * w1 - uy * a1)])


def pfeil(x, y, winkel, g):
    c, s = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))
    return Polygon([(x + c * u - s * v, y + s * u + c * v) for u, v in ((-g * .35, -g), (g * 1.25, 0), (-g * .35, g), (0, 0))])


def m():
    return [balken(34, 300, 38, 62, 20, 30, 10, -8), balken(48, 28, 28, 140, 190, 27, -10, 0), balken(140, 190, 27, 226, 6, 31, 0, 10),
            balken(214, 14, 31, 246, 262, 36, 0, -8), Polygon([(6, 262), (74, 282), (84, 316), (-26, 330)]), Polygon([(214, 246), (284, 236), (318, 300), (222, 296)]),
            Polygon([(24, 40), (82, 4), (96, 46), (52, 74)])]


def e():
    return [balken(52, 296, 33, 44, 22, 33), balken(30, 40, 31, 214, 14, 25, 8, 14), balken(40, 158, 26, 172, 146, 22, 0, -12),
            balken(30, 278, 31, 218, 288, 26, -8, -14), Polygon([(190, -8), (236, -18), (216, 66), (182, 48)]), pfeil(182, 147, -4, 38)]


def g(schwung=0):
    t = [balken(196, 38, 31, 92, 22, 32, 6, 0), balken(104, 12, 32, 34, 82, 33, 0, 0), balken(38, 66, 33, 36, 236, 33), balken(28, 214, 33, 98, 290, 32),
         balken(84, 284, 31, 206, 278, 31), balken(196, 300, 30, 202, 166, 31, 0, 4), balken(222, 172, 25, 116, 168, 22, 0, 10), Polygon([(176, 4), (236, 0), (222, 84), (184, 72)])]
    t.append(pfeil(122, 169, 180, 34) if schwung else Polygon([(224, 262), (262, 318), (200, 322)]))
    return t


def y():
    return [balken(26, 8, 34, 104, 150, 31, -12, 0), balken(212, -30, 34, 100, 152, 31, 12, 0), balken(106, 132, 32, 92, 330, 34),
            Polygon([(176, -48), (254, -62), (250, 8), (212, 14)]), Polygon([(-12, -4), (52, -20), (74, 24), (14, 36)]),
            # Der Abstrich laeuft als Pfeil unter dem ganzen Wort zurueck
            Polygon([(126, 318), (108, 372), (-330, 402), (-575, 394), (-575, 368), (-330, 362), (60, 318)]), pfeil(-560, 381, 183, 44)]


def wort():
    teile, lage = [], [(m(), 0, 14, -5, 1.0), (e(), 296, 22, 3, .97), (g(), 500, -4, -4, 1.03), (g(1), 726, 14, 4, 1.0), (y(), 952, 6, -2, 1.05)]
    for t, x, yy, dreh, k in lage:
        f = unary_union([p.buffer(0) for p in t]).buffer(3, join_style=2).buffer(-5, join_style=2).buffer(2, join_style=1)
        f = affinity.scale(affinity.rotate(f, dreh, origin=(110, 150)), k, k, origin=(110, 150))
        teile.append(affinity.skew(affinity.translate(f, x, yy), xs=-7, origin=(0, 300)))
    a = unary_union(teile).bounds; k = 1180 / (a[2] - a[0])
    return [affinity.translate(affinity.scale(t, k, k, origin=(0, 0)), 215 - a[0] * k, 222 - a[1] * k) for t in teile]


def d(f):
    aus = []
    for p in ([f] if f.geom_type == "Polygon" else f.geoms):
        for r in [p.exterior, *p.interiors]: aus.append("M" + "L".join(f"{x:.1f} {y:.1f}" for x, y in r.coords[:-1]) + "Z")
    return "".join(aus)


def tag(text, x, yy, g, winkel, farbe, breite=0):
    f = TTFont(SCHRIFT); s = f.getGlyphSet(); c = f.getBestCmap(); k = g / f["head"].unitsPerEm; px = 0; o = ""
    for z in text:
        p = SVGPathPen(s); s[c[ord(z)]].draw(p); o += f'<path transform="translate({px} 0)" d="{p.getCommands()}"/>'; px += s[c[ord(z)]].width
    return f'<g transform="translate({x} {yy}) rotate({winkel}) scale({k} {-k})" fill="{farbe}" stroke="{farbe}" stroke-width="{breite / k}">{o}</g>'


def svg(inhalt, defs=""):
    with tempfile.TemporaryDirectory() as t:
        q, z = Path(t) / "a.svg", Path(t) / "a.png"
        q.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" width="{B}" height="{H}" viewBox="0 0 {B} {H}"><defs>{defs}</defs>{inhalt}</svg>')
        subprocess.run(["rsvg-convert", q, "-o", z], check=True)
        return Image.open(z).convert("RGBA")


def nebel(breite, hoehe, stufen):
    a = np.zeros((hoehe, breite), np.float32)
    for g, s in stufen:
        n = Image.fromarray((rng.random((hoehe // g + 2, breite // g + 2)) * 255).astype(np.uint8)).resize((breite, hoehe), Image.BICUBIC)
        a += np.asarray(n, np.float32) / 255 * s
    return a


def farbwolke(bild, cx, cy, rx, ry, farbe, staerke):
    """Spruehnebel: weiche Wolke, am Rand in einzelne Tropfen aufgeloest."""
    yy, xx = np.mgrid[0:H, 0:B].astype(np.float32)
    r = np.sqrt(((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2) + (nebel(B, H, [(120, .5), (45, .25)]) - .37) * .9
    v = np.clip(1.15 - r, 0, 1) ** 1.3 * staerke
    v = np.clip(v * (.72 + .56 * rng.random((H, B), np.float32)), 0, 1)
    koernung = (rng.random((H, B), np.float32) < np.clip(1.35 - r, 0, 1) * .05) * .8
    maske = Image.fromarray((np.maximum(v, koernung * staerke) * 255).astype(np.uint8))
    bild.paste(Image.new("RGBA", (B, H), farbe), (0, 0), maske)


def wand():
    grund = np.zeros((H, B, 3), np.float32); grund[:] = (13, 16, 46)
    korn = nebel(B, H, [(160, 14), (40, 9), (6, 6), (1, 5)]) - 17
    zh, zb = 58, 148
    for z in range(H // zh + 1):
        for s in range(-1, B // zb + 2):
            x0, y0 = s * zb + (z % 2) * zb // 2, z * zh
            grund[max(0, y0 + 3):y0 + zh - 3, max(0, x0 + 3):max(0, x0 + zb - 3)] += np.array([9, 11, 24]) + rng.random() * 10 - 3
            grund[max(0, y0 + 3):y0 + 5, max(0, x0 + 3):max(0, x0 + zb - 3)] += 9
    grund += korn[..., None]
    return Image.fromarray(np.clip(grund, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(.7)).convert("RGBA")


def stern(x, y, r, dreh=0):
    return "M" + "L".join(f"{x + math.cos(math.radians(dreh + i * 45)) * (r if i % 2 == 0 else r * .13):.1f} {y + math.sin(math.radians(dreh + i * 45)) * (r if i % 2 == 0 else r * .13):.1f}" for i in range(8)) + "Z"


def bauen():
    b = wand()
    farbwolke(b, 1130, 330, 470, 330, (72, 60, 255, 255), .5)
    farbwolke(b, 430, 480, 520, 300, (20, 120, 255, 255), .75)
    farbwolke(b, 1180, 540, 460, 250, (190, 36, 235, 255), .8)
    farbwolke(b, 800, 250, 420, 190, (56, 198, 255, 255), .55)
    w = wort(); alles = unary_union(w)
    aussen = alles.buffer(17, join_style=2, mitre_limit=2.2)
    # Block nach rechts unten
    block = unary_union([affinity.translate(aussen, i * 1.5, i * 2.1) for i in range(0, 21)])
    rand = unary_union([aussen, block]).buffer(9, join_style=1)
    verl = '<linearGradient id="{}" gradientUnits="userSpaceOnUse" x1="{}" y1="{}" x2="{}" y2="{}">{}</linearGradient>'
    st = lambda *s: "".join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in s)
    defs = (verl.format("fuell", 300, 250, 1240, 640, st((0, "#7DF0FF"), (.28, "#22A4FF"), (.52, "#3D55FF"), (.76, "#A62BFF"), (1, "#FF4FD8")))
            + verl.format("licht", 0, 250, 0, 600, st((0, "#FFFFFF"), (.45, "#FFFFFF"), (1, "#FFFFFF"))).replace('stop-color="#FFFFFF"/></linear', 'stop-color="#FFFFFF" stop-opacity="0"/></linear').replace('offset="0.45" stop-color="#FFFFFF"', 'offset="0.45" stop-color="#FFFFFF" stop-opacity=".12"').replace('offset="0" stop-color="#FFFFFF"', 'offset="0" stop-color="#FFFFFF" stop-opacity=".6"')
            + verl.format("block", 250, 300, 1350, 760, st((0, "#0E2FA8"), (.5, "#3A17A8"), (1, "#7A0FA0")))
            + '<filter id="weich" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="16"/></filter><filter id="duft" x="-5%" y="-5%" width="110%" height="110%"><feGaussianBlur stdDeviation="1.1"/></filter>'
            + f'<clipPath id="k"><path d="{d(alles)}" clip-rule="evenodd"/></clipPath>')
    o = f'<path d="{d(affinity.translate(rand, 8, 16))}" fill="#02030F" opacity=".75" filter="url(#weich)"/>'
    o += f'<path d="{d(rand)}" fill="none" stroke="#63DBFF" stroke-width="16" opacity=".55" filter="url(#weich)"/>'
    # Laufnasen unter dem Block
    ux0, uy0, ux1, uy1 = rand.bounds
    for x in [262, 330, 402, 585, 640, 742, 905, 960, 1108, 1215, 1290]:
        s = rand.intersection(LineString([(x, 0), (x, H)]))
        if s.is_empty: continue
        yu = s.bounds[3]; l = random.uniform(30, 120); r = random.uniform(2.6, 4.8)
        o += f'<path d="M{x - r * 2.4} {yu - 6}Q{x - r} {yu + 6} {x - r * .8} {yu + l * .6}L{x - r} {yu + l}A{r} {r * 1.5} 0 0 0 {x + r} {yu + l}L{x + r * .8} {yu + l * .6}Q{x + r} {yu + 6} {x + r * 2.4} {yu - 6}Z" fill="{"#8FE6FF" if x < 860 else "#F08BFF"}"/>'
    o += f'<path d="{d(rand)}" fill="#EAF9FF"/><path d="{d(rand.buffer(-5))}" fill="#05061C"/><path d="{d(block)}" fill="url(#block)"/>'
    # Kanten des Blocks
    for t in range(4, 21, 4): o += f'<path d="{d(affinity.translate(aussen, t * 1.5, t * 2.1))}" fill="none" stroke="#070825" stroke-width="1.6" opacity=".35"/>'
    o += f'<path d="{d(aussen)}" fill="#060720"/>'
    # Buchstaben einzeln, damit sie sich ueberlappen
    for i in (0, 2, 4, 1, 3):
        t = w[i]
        o += f'<path d="{d(t.buffer(9, join_style=2, mitre_limit=2))}" fill="#060720"/><path d="{d(t)}" fill="url(#fuell)" fill-rule="evenodd"/>'
        x0, y0, x1, y1 = t.bounds
        innen = f'<clipPath id="i{i}"><path d="{d(t)}" clip-rule="evenodd"/></clipPath>'
        z = "".join(f'<circle cx="{random.uniform(x0, x1):.0f}" cy="{y1 - (y1 - y0) * random.random() ** 1.8 * .62:.0f}" r="{random.choice([4, 6, 7, 10, 15, 20])}" fill="{random.choice(["#FFFFFF", "#7DF0FF", "#FF9BF0", "#12106B"])}" opacity="{random.uniform(.16, .42):.2f}"/>' for _ in range(24))
        z += f'<path d="M{x0} {y0 + (y1 - y0) * .5}L{x1} {y0 + (y1 - y0) * .3}L{x1} {y0 - 20}L{x0} {y0 - 20}Z" fill="#FFFFFF" opacity=".16"/>'
        z += f'<path d="{d(t)}" fill="none" stroke="#0A0B3A" stroke-width="15" opacity=".28" transform="translate(-5 -6)"/>'
        o += f'<defs>{innen}</defs><g clip-path="url(#i{i})">{z}</g>'
        kern = t.buffer(-9, join_style=2)
        if not kern.is_empty:   # Glanzkante links oben
            glanz = kern.difference(affinity.translate(kern, 4.5, 6))
            o += f'<path d="{d(glanz)}" fill="#FFFFFF" opacity=".92"/>' if not glanz.is_empty else ""
    for x, yy, r in ((258, 262, 46), (752, 232, 30), (1010, 262, 26), (1352, 206, 52), (560, 505, 22)): o += f'<path d="{stern(x, yy, r)}" fill="#FFFFFF"/><circle cx="{x}" cy="{yy}" r="{r * .5}" fill="#FFFFFF" opacity=".35" filter="url(#weich)"/>'
    # Krone ueber dem M
    kr = "M0 78L-14 4L26 40L50 -22L78 38L118 0L104 78Z"
    o += f'<g transform="translate(300 112) rotate(-9) scale(1.12)"><path d="{kr}" fill="none" stroke="#05061C" stroke-width="22" stroke-linejoin="round"/><path d="{kr}" fill="#FFD84A" stroke="#FFF6C9" stroke-width="5" stroke-linejoin="round"/><path d="M4 62L102 62" stroke="#E08A00" stroke-width="7"/><circle cx="-14" cy="2" r="9" fill="#FFF6C9"/><circle cx="50" cy="-24" r="10" fill="#FFF6C9"/><circle cx="118" cy="-2" r="9" fill="#FFF6C9"/></g>'
    # Herz
    hz = "M0 28C-46 -10 -34 -48 -8 -44C2 -42 4 -32 4 -28C8 -40 20 -50 36 -40C58 -24 34 10 0 28Z"
    o += f'<g transform="translate(1432 610) rotate(10) scale(1.35)"><path d="{hz}" fill="none" stroke="#05061C" stroke-width="16"/><path d="{hz}" fill="#FF3FA8" stroke="#FFD3EC" stroke-width="4"/><path d="M-22 -26Q-20 -36 -10 -35" stroke="#FFF" stroke-width="5" fill="none" stroke-linecap="round"/></g>'
    o += f'<g filter="url(#duft)">{tag("für", 520, 190, 158, -7, "#F4F8FF", 3)}{tag("Tafkardarso", 1040, 806, 80, -4, "#F4F8FF", 1.5)}<path d="M1040 824Q1220 800 1424 794L1402 808" stroke="#F4F8FF" stroke-width="5" fill="none" stroke-linecap="round"/></g>'
    # Spritzer
    for _ in range(170):
        x, yy = random.gauss(800, 460), random.gauss(440, 220); r = random.choice([1.2, 1.6, 2, 2.6, 3.4, 5])
        o += f'<circle cx="{x:.0f}" cy="{yy:.0f}" r="{r}" fill="{random.choice(["#8FE6FF", "#F08BFF", "#FFFFFF", "#4C6BFF"])}" opacity="{random.uniform(.35, .9):.2f}"/>' if not rand.contains(Point(x, yy)) else ""
    b.alpha_composite(svg(o, defs))
    yy, xx = np.mgrid[0:H, 0:B]; v = 1 - .5 * np.clip(np.hypot((xx - B / 2) / (B * .62), (yy - H / 2) / (H * .72)) - .45, 0, 1)
    a = np.asarray(b.convert("RGB"), np.float32) * v[..., None]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


if __name__ == "__main__":
    if ZIEL.suffix == ".webp": wand().convert("RGB").resize((800, 420)).point(lambda v: int(v * .8)).save(ZIEL.with_name("meggy_wand.webp"), quality=70, method=6)
    random.seed(7); rng = np.random.default_rng(7)
    b = bauen(); b.save(ZIEL, quality=88, method=6) if ZIEL.suffix == ".webp" else b.save(ZIEL)
    print(ZIEL, ZIEL.stat().st_size)

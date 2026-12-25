package de.tafkardarso.farbnacht;

import java.util.*;

/** Setzt Stiftpunkte in Farbe um. Druck, Neigung und Richtung laufen als float durch die ganze Kette. */
final class Engine {
    static final class Pt {
        float x, y, p, tilt, ori;
        Pt(float x, float y, float p, float tilt, float ori) { this.x = x; this.y = y; this.p = p; this.tilt = tilt; this.ori = ori; }
    }

    /** Symmetrie: 0 aus, 1 senkrecht, 2 waagerecht, 3 vierfach, 4+ Drehsymmetrie mit n Armen. */
    int symmetrie;
    private final Doc d;
    private Brush b;
    private int farbe;
    private TileEdit e;
    private Layer l;
    private Zug[] z;
    private List<Layer.VStroke> vorVek;
    private boolean vekWeg;
    private final Random zufall = new Random(1);
    boolean laeuft;
    /** Schaltet die Glaettung ab, fuer Lineal und Formen. */
    boolean gerade;

    Engine(Doc d) { this.d = d; }

    private final class Zug {
        Pt roh, glatt, p1, p2, mitte;
        float rest, richt = Float.NaN;
        boolean erster = true;
        float[] br, bg, bb, ba, bh, sr, sg, sb, sa, sn;
        Layer.VStroke v;
        boolean gefuellt;
        boolean voll() { return gefuellt; }
        /** Lage dieser Symmetrie-Kopie: gespiegelte Kopien drehen den Pinselwinkel um. */
        boolean gespiegelt; float dreh;
        /** Lack je Feld der Wand, nur beim Spruehen. */
        float[] lack;
    }

    private int kopien() { return symmetrie == 0 ? 1 : symmetrie < 3 ? 2 : symmetrie == 3 ? 4 : symmetrie; }

    private Pt spiegel(Pt p, int i) {
        if (i == 0) return p;
        float cx = d.w / 2f, cy = d.h / 2f;
        if (symmetrie < 4) {
            boolean sx = symmetrie == 1 || symmetrie == 3 && (i & 1) == 1, sy = symmetrie == 2 || symmetrie == 3 && (i & 2) == 2;
            return new Pt(sx ? d.w - p.x : p.x, sy ? d.h - p.y : p.y, p.p, p.tilt, sx != sy ? -p.ori : p.ori);
        }
        double a = 2 * Math.PI * i / symmetrie, c = Math.cos(a), s = Math.sin(a);
        return new Pt((float) (cx + (p.x - cx) * c - (p.y - cy) * s), (float) (cy + (p.x - cx) * s + (p.y - cy) * c), p.p, p.tilt, p.ori + (float) a);
    }

    void start(Brush brush, int farbe, Pt p) {
        auslaufen();
        b = brush; this.farbe = farbe; l = d.akt();
        laeuft = true; vekWeg = false;
        z = new Zug[kopien()];
        for (int i = 0; i < z.length; i++) {
            z[i] = new Zug();
            z[i].gespiegelt = i > 0 && symmetrie < 4 && i < 3;
            z[i].dreh = symmetrie > 3 ? (float) (2 * Math.PI * i / symmetrie) : 0;
        }
        if (b.art == Brush.Art.AQUARELL) {
            if (d.nass != null && d.nass.ebene != l) d.trocknen();
            if (d.nass == null) d.nass = new Wet(d, l, 1 - b.wasser);
            d.nass.merken();
        } else {
            d.trocknen();
            if (b.art == Brush.Art.VEKTOR || l.vec != null) { if (l.vec == null) l.vec = new ArrayList<>(); vorVek = l.vec; } // Probestrich: leere Pixel-Ebene wird zur Vektor-Ebene
            else e = new TileEdit(d, l);
        }
        weiter(p);
    }

    /** Neuer Eingabepunkt: glaetten, dann als quadratische Kurve durch die Mittelpunkte ziehen. */
    void weiter(Pt roh) {
        if (b.art == Brush.Art.AQUARELL && d.nass == null) { d.nass = new Wet(d, l, 1 - b.wasser); d.nass.merken(); } // mitten im Strich getrocknet
        for (int i = 0; i < z.length; i++) {
            Zug q = z[i];
            Pt p = spiegel(roh, i);
            q.roh = p;
            if (q.glatt == null || gerade) q.glatt = p;
            else {
                float k = 1 - b.glatt * .93f, kp = 1 - b.glatt * .6f;
                q.glatt = new Pt(q.glatt.x + (p.x - q.glatt.x) * k, q.glatt.y + (p.y - q.glatt.y) * k, q.glatt.p + (p.p - q.glatt.p) * kp, p.tilt, p.ori);
            }
            punkt(q, q.glatt);
        }
    }

    private void punkt(Zug q, Pt p) {
        if (q.p1 == null) { q.p1 = p; q.mitte = p; return; }
        if (Math.hypot(p.x - q.p1.x, p.y - q.p1.y) < .35 && q.p2 == null) {
            q.p1.p = Math.max(q.p1.p, p.p);
            return;
        }
        Pt m = lerp(q.p1, p, .5f);
        kurve(q, q.mitte, q.p1, m);
        q.mitte = m; q.p1 = p; q.p2 = p;
    }

    private static Pt lerp(Pt a, Pt b, float t) {
        return new Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.p + (b.p - a.p) * t, a.tilt + (b.tilt - a.tilt) * t, t < .5f ? a.ori : b.ori);
    }

    private void kurve(Zug q, Pt a, Pt c, Pt e) {
        float len = (float) (Math.hypot(c.x - a.x, c.y - a.y) + Math.hypot(e.x - c.x, e.y - c.y));
        int n = Math.max(1, (int) (len / 2) + 1);
        Pt v = a;
        for (int i = 1; i <= n; i++) {
            float t = i / (float) n;
            Pt p = lerp(lerp(a, c, t), lerp(c, e, t), t);
            strecke(q, v, p);
            v = p;
        }
    }

    private float gr(Pt p) {
        float g = b.groesse * (1 - b.pGroesse + b.pGroesse * p.p);
        if (b.neigung > 0) g *= 1 + 3.2f * b.neigung * p.tilt;
        return Math.max(g, .6f);
    }

    private void strecke(Zug q, Pt a, Pt p) {
        float dx = p.x - a.x, dy = p.y - a.y, len = (float) Math.hypot(dx, dy);
        if (len > .01f) {
            float w = (float) Math.atan2(dy, dx);
            if (Float.isNaN(q.richt)) q.richt = w;
            else {
                float df = (float) Math.IEEEremainder(w - q.richt, 2 * Math.PI);
                q.richt += df * Math.min(1, len / Math.max(4, gr(p) * .25f));
            }
        }
        float s = 0;
        if (q.erster) { q.erster = false; tupfer(q, a); q.rest = schrittweite(a); }
        while (s + q.rest <= len) {
            s += q.rest;
            Pt m = lerp(a, p, len == 0 ? 0 : s / len);
            tupfer(q, m);
            q.rest = schrittweite(m);
        }
        q.rest -= len - s;
    }

    private float schrittweite(Pt p) {
        float g = gr(p) * Math.max(.25f, b.rund);
        return Math.max(b.art == Brush.Art.VEKTOR ? 1.5f : .5f, g * b.abstand);
    }

    private void tupfer(Zug q, Pt p) {
        float g = gr(p), r = g / 2;
        float druck = 1 - b.pDeck + b.pDeck * p.p;
        if (l.vec != null) {
            if (b.art == Brush.Art.RADIERER) {
                List<Layer.VStroke> n = new ArrayList<>();
                for (Layer.VStroke s : l.vec) if (!s.trifft(p.x, p.y, r)) n.add(s);
                if (n.size() != l.vec.size()) { l.vec = n; vekWeg = true; }
            } else {
                if (q.v == null) q.v = new Layer.VStroke(farbe | 0xFF000000);
                q.v.punkt(p.x, p.y, Math.max(.3f, r));
                if (z.length == 1) d.live = q.v;
                d.ungueltig(p.x - r * 2 - 4, p.y - r * 2 - 4, p.x + r * 2 + 4, p.y + r * 2 + 4);
            }
            return;
        }
        switch (b.art) {
            case AQUARELL: d.nass.tupfer(p.x, p.y, r, b.haerte, druck, b.wasser, b.fluss, farbe); break;
            case SPRUEH: spruehen(q, p, r, druck); break;
            case OEL: case WISCH: borsten(q, p, r, druck); break;
            default: stempel(q, p, r, druck);
        }
    }

    private Layer.VStroke sammel() {
        final Layer.VStroke s = new Layer.VStroke(farbe | 0xFF000000);
        for (Zug q : z) if (q.v != null) s.pfad.addPath(q.v.pfad);
        return s;
    }

    /** Maskenpinsel: schreibt Deckung als float, erst beim Zusammenrechnen wird auf 8 Bit gerundet. */
    private void stempel(Zug zug, Pt p, float r, float druck) {
        float cx = p.x, cy = p.y;
        if (b.streuung > 0) { cx += (zufall.nextFloat() - .5f) * r * 4 * b.streuung; cy += (zufall.nextFloat() - .5f) * r * 4 * b.streuung; }
        float rund = b.rund, wi = (float) Math.toRadians(zug.gespiegelt ? b.winkel : -b.winkel) + zug.dreh;
        if (b.neigung > 0 && p.tilt > .02f) { rund = Math.min(rund, 1 - .55f * p.tilt * b.neigung); wi = p.ori; }
        float cos = (float) Math.cos(wi), sin = (float) Math.sin(wi), ry = Math.max(.5f, r * rund);
        float aus = r < .5f ? r * 2 : 1;
        r = Math.max(r, .5f);
        int x0 = Math.max(0, (int) (cx - r - 1)), y0 = Math.max(0, (int) (cy - r - 1)), x1 = Math.min(d.w - 1, (int) (cx + r + 1)), y1 = Math.min(d.h - 1, (int) (cy + r + 1));
        if (x0 > x1 || y0 > y1) return;
        final int S = TileEdit.S;
        boolean max = b.art == Brush.Art.DECKEND;
        float fluss = druck * b.fluss * aus * (1 - .45f * p.tilt * b.neigung), h = b.haerte, kontrast = b.grob > 0 ? 5 : 3.2f, fuell = .12f + .95f * p.p * (1 - .3f * p.tilt);
        if (b.art == Brush.Art.RADIERER || max) fuell = .45f + .75f * p.p;
        float korn = b.korn, inv = 1 / r, inv2 = 1 / ry;
        for (int ty = y0 / S; ty <= y1 / S; ty++) for (int tx = x0 / S; tx <= x1 / S; tx++) {
            TileEdit.Tile k = e.mitMaske(tx, ty);
            float[] m = k.maske;
            int ax = Math.max(x0, tx * S), bx = Math.min(x1, tx * S + S - 1), ay = Math.max(y0, ty * S), by = Math.min(y1, ty * S + S - 1);
            k.beruehrt(ax - tx * S, ay - ty * S, bx - tx * S, by - ty * S);
            for (int y = ay; y <= by; y++) {
                int i = (y - ty * S) * S + ax - tx * S;
                float dy = y + .5f - cy;
                for (int x = ax; x <= bx; x++, i++) {
                    float dx = x + .5f - cx, u = (dx * cos + dy * sin) * inv, v = (dy * cos - dx * sin) * inv2;
                    float q = u * u + v * v;
                    if (q > 1.9f && q * ry * ry > (ry + 1) * (ry + 1)) continue;
                    float t = (float) Math.sqrt(q), c = (1 - t) * ry + .5f;
                    if (c <= 0) continue;
                    if (c > 1) c = 1;
                    if (h < 1 && t > h) { float s = (1 - t) / (1 - h); if (s <= 0) continue; s = s * s * (3 - 2 * s); if (s < c) c = s; }
                    if (korn > 0) {
                        int gi = (y & 255) << 8 | x & 255;
                        float g = Px.KORN[gi] * (1 - b.grob) + Px.GROB[gi] * b.grob;
                        g = (fuell - g) * kontrast + .5f;
                        g = g < 0 ? 0 : g > 1 ? 1 : g;
                        c *= 1 - korn + korn * g;
                    }
                    c *= fluss;
                    if (max) { if (c > m[i]) m[i] = c; } else m[i] += (1 - m[i]) * c;
                }
            }
        }
    }

    // ---------- Spruehdose ----------
    /** Eine Farbnase, die an der Wand herunterlaeuft. */
    private static final class Nase { float x, y, r, rest, weg, drall; }
    private final List<Nase> nasen = new ArrayList<>();
    private float still, halten;
    private boolean neueNase;

    /** Ein Spruehstoss: koerniger Kegel, dazu Troepfchen neben dem Strahl. Wo viel Lack zusammenkommt, laeuft er. */
    private void spruehen(Zug zug, Pt p, float r, float druck) {
        still = 0;
        float wi = (float) Math.toRadians(zug.gespiegelt ? b.winkel : -b.winkel) + zug.dreh, cos = (float) Math.cos(wi), sin = (float) Math.sin(wi);
        float aus = r < .5f ? r * 2 : 1;
        r = Math.max(r, .5f);
        float ry = Math.max(.5f, r * b.rund), inv = 1 / r, inv2 = 1 / ry, fluss = druck * b.fluss * aus, h = b.haerte, korn = b.korn;
        int x0 = Math.max(0, (int) (p.x - r - 1)), y0 = Math.max(0, (int) (p.y - r - 1)), x1 = Math.min(d.w - 1, (int) (p.x + r + 1)), y1 = Math.min(d.h - 1, (int) (p.y + r + 1));
        int ox = zufall.nextInt(256), oy = zufall.nextInt(256); // jeder Stoss bekommt anderes Korn
        final int S = TileEdit.S;
        for (int ty = y0 / S; x0 <= x1 && y0 <= y1 && ty <= y1 / S; ty++) for (int tx = x0 / S; tx <= x1 / S; tx++) {
            TileEdit.Tile k = e.mitMaske(tx, ty);
            float[] m = k.maske;
            int ax = Math.max(x0, tx * S), bx = Math.min(x1, tx * S + S - 1), ay = Math.max(y0, ty * S), by = Math.min(y1, ty * S + S - 1);
            k.beruehrt(ax - tx * S, ay - ty * S, bx - tx * S, by - ty * S);
            for (int y = ay; y <= by; y++) {
                int i = (y - ty * S) * S + ax - tx * S;
                float dy = y + .5f - p.y;
                for (int x = ax; x <= bx; x++, i++) {
                    float dx = x + .5f - p.x, u = (dx * cos + dy * sin) * inv, v = (dy * cos - dx * sin) * inv2, t = (float) Math.sqrt(u * u + v * v);
                    float c = Math.min(1, (1 - t) * ry + .5f);
                    if (c <= 0) continue;
                    if (t > h) { float s = Math.max(0, (1 - t) / (1.0001f - h)); c = Math.min(c, s * s * (3 - 2 * s)); }
                    if (korn > 0) c *= 1 - korn + korn * Px.clamp((c * 1.1f - Px.KORN[(y + oy & 255) << 8 | x + ox & 255]) * 6 + .5f, 0, 1.4f);
                    m[i] += (1 - m[i]) * Math.min(1, c * fluss);
                }
            }
        }
        int n = b.farbmenge <= 0 ? 0 : (int) (b.farbmenge * (1.5f + b.groesse * .05f) * (.3f + .7f * druck) + zufall.nextFloat());
        for (int i = 0; i < n; i++) {
            float a = (float) zufall.nextGaussian() * .62f * r, q = (float) zufall.nextGaussian() * .62f * ry, g = zufall.nextFloat();
            tropfen(p.x + a * cos - q * sin, p.y + a * sin + q * cos, .45f + g * g * g * (1 + b.groesse * .014f), .35f + .6f * zufall.nextFloat(), false);
        }
        if (b.wasser > 0) lackAuf(zug, p, r, druck);
    }

    private void lackAuf(Zug zug, Pt p, float r, float druck) {
        float feld = Math.max(6, b.groesse * .3f), schwelle = 9 / b.wasser;
        int fw = (int) (d.w / feld) + 1, fh = (int) (d.h / feld) + 1, x = (int) (p.x / feld), y = (int) (p.y / feld);
        if (p.x < 0 || p.y < 0 || x >= fw || y >= fh) return;
        if (zug.lack == null) zug.lack = new float[fw * fh];
        if ((zug.lack[y * fw + x] += druck) < schwelle || nasen.size() >= 60) return;
        for (int k = Math.max(0, x - 1); k <= Math.min(fw - 1, x + 1); k++) zug.lack[y * fw + k] = -schwelle * zufall.nextFloat();
        Nase n = new Nase();
        n.x = p.x + (zufall.nextFloat() - .5f) * r * .9f; n.y = p.y + r * b.rund * .3f;
        n.r = Px.clamp(b.groesse * .06f, 1.6f, 7) * (.7f + .6f * zufall.nextFloat());
        n.rest = n.weg = r * .7f + (40 + b.groesse * (1 + 2.6f * zufall.nextFloat())) * (.5f + .5f * b.wasser);
        nasen.add(n);
        neueNase = true;
    }

    /** Runder Klecks. Mit max bleibt die staerkste Deckung stehen, damit Laeufer glatte Kanten behalten. */
    private void tropfen(float cx, float cy, float r, float deckung, boolean max) {
        int x0 = Math.max(0, (int) Math.floor(cx - r - 1)), y0 = Math.max(0, (int) Math.floor(cy - r - 1)), x1 = Math.min(d.w - 1, (int) (cx + r + 1)), y1 = Math.min(d.h - 1, (int) (cy + r + 1));
        final int S = TileEdit.S;
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float c = (r - (float) Math.hypot(x + .5f - cx, y + .5f - cy) + .5f);
            if (c <= 0) continue;
            c = Math.min(1, c) * deckung;
            TileEdit.Tile k = e.mitMaske(x / S, y / S);
            int i = (y % S) * S + x % S;
            k.maske[i] = max ? Math.max(k.maske[i], c) : k.maske[i] + (1 - k.maske[i]) * c;
            k.beruehrt(x % S, y % S, x % S, y % S);
        }
    }

    /** Laeuft gerade Farbe herunter? */
    boolean fliesst() { return !nasen.isEmpty(); }

    /** Ist seit der letzten Frage eine Farbnase entstanden? */
    boolean getropft() { boolean n = neueNase; neueNase = false; return n; }

    /** Zeit vergeht: Steht die Dose still, sprueht sie an derselben Stelle weiter, und Farbnasen laufen. */
    void zeit(float s) {
        if (e == null || b.art != Brush.Art.SPRUEH) return;
        float vorher = still += s;
        if (laeuft && still > .05f) {
            halten = Math.min(.2f, halten + s);
            for (; halten >= .033f; halten -= .033f) for (Zug q : z) if (q.glatt != null) tupfer(q, q.glatt);
            still = vorher;
        } else halten = 0;
        for (Iterator<Nase> i = nasen.iterator(); i.hasNext(); ) if (fliessen(i.next(), s)) i.remove();
        if (laeuft) zeigen();
        else if (nasen.isEmpty()) auslaufen();
        else { e.maskeAnwenden(farbe, b.deck, false); e.schieben(); }
    }

    /** Erst schnell, dann immer langsamer; unten sammelt sich ein Tropfen. Wahr, wenn die Nase steht. */
    private boolean fliessen(Nase n, float s) {
        float w = Math.min(n.rest, (24 + 2.2f * n.rest) * s);
        for (float g = 0; g < w; g += 1) {
            n.drall = Px.clamp(n.drall + (zufall.nextFloat() - .5f) * .03f, -.06f, .06f);
            n.x += n.drall; n.y += 1;
            tropfen(n.x, n.y, n.r * (.62f + .38f * n.rest / n.weg), 1, true);
        }
        n.rest -= Math.max(w, .5f);
        if (n.rest > 0) return false;
        tropfen(n.x, n.y, n.r, 1, true); tropfen(n.x, n.y - n.r * .7f, n.r * .85f, 1, true);
        return true;
    }

    /** Bringt laufende Farbe sofort zu Ende und schliesst den Strich ab, damit er ein einziger Schritt im Verlauf ist. */
    private void auslaufen() {
        d.laeufer = null;
        if (laeuft || e == null) return;
        for (Nase n : nasen) while (!fliessen(n, .1f)) { }
        nasen.clear();
        e.maskeAnwenden(farbe, b.deck, false);
        e.schieben(); e.fertig();
        e = null;
    }

    private static final int N = 48;

    /** Oel und Wischer: jede Borste traegt eigene Farbe, nimmt Farbe vom Bild auf und gibt sie wieder ab. */
    private void borsten(Zug q, Pt p, float r, float druck) {
        boolean oel = b.art == Brush.Art.OEL;
        r = Math.max(r, 1);
        if (q.br == null) {
            q.br = new float[N]; q.bg = new float[N]; q.bb = new float[N]; q.ba = new float[N]; q.bh = new float[N + 1];
            q.sr = new float[N]; q.sg = new float[N]; q.sb = new float[N]; q.sa = new float[N]; q.sn = new float[N];
            float v = 0;
            for (int i = 0; i < N; i++) {
                v = v * .45f + (zufall.nextFloat() - .5f);
                q.bh[i] = v;
                if (oel) { float t = 1 + v * .14f; q.br[i] = Px.clamp((farbe >> 16 & 255) * t, 0, 255); q.bg[i] = Px.clamp((farbe >> 8 & 255) * t, 0, 255); q.bb[i] = Px.clamp((farbe & 255) * t, 0, 255); q.ba[i] = 255; }
            }
        }
        float w = Float.isNaN(q.richt) ? 0 : q.richt, cos = (float) Math.cos(w), sin = (float) Math.sin(w);
        int x0 = Math.max(0, (int) (p.x - r - 1)), y0 = Math.max(0, (int) (p.y - r - 1)), x1 = Math.min(d.w - 1, (int) (p.x + r + 1)), y1 = Math.min(d.h - 1, (int) (p.y + r + 1));
        if (x0 > x1 || y0 > y1) return;
        Arrays.fill(q.sr, 0); Arrays.fill(q.sg, 0); Arrays.fill(q.sb, 0); Arrays.fill(q.sa, 0); Arrays.fill(q.sn, 0);
        final int S = TileEdit.S;
        byte[] sel = d.sel;
        boolean sperre = l.alphaSperre, saugen = !oel && !q.voll();
        float fl = druck * b.fluss * (oel ? .8f : 1), h = b.haerte, fuell = .2f + .95f * p.p;
        for (int y = y0; y <= y1; y++) {
            float dy = y + .5f - p.y;
            TileEdit.Tile k = null;
            for (int x = x0; x <= x1; x++) {
                if (k == null || x % S == 0) k = e.at(x / S, y / S);
                float dx = x + .5f - p.x, dd = dx * dx + dy * dy;
                if (dd > (r + .5f) * (r + .5f)) continue;
                float t = (float) Math.sqrt(dd), c = r - t + .5f;
                if (c > 1) c = 1;
                t /= r;
                if (t > h) { float s = (1 - t) / (1.0001f - h); s = Math.max(0, s); c = Math.min(c, s * s * (3 - 2 * s)); }
                float v = ((dy * cos - dx * sin) / r * .5f + .5f) * (N - 1);
                int bi = v < 0 ? 0 : v >= N - 1 ? N - 2 : (int) v;
                float f = Px.clamp(v - bi, 0, 1);
                int i = (y % S) * S + x % S, o = k.cur[i];
                float oa = o >>> 24, or = o >> 16 & 255, og = o >> 8 & 255, ob = o & 255;
                int si = f < .5f ? bi : bi + 1;
                q.sr[si] += or * c; q.sg[si] += og * c; q.sb[si] += ob * c; q.sa[si] += oa * c; q.sn[si] += c;
                if (saugen) continue;
                if (b.korn > 0) {
                    float g = Px.KORN[(y & 255) << 8 | x & 255] * .55f + (q.bh[bi] * .5f + .5f) * .45f;
                    g = Px.clamp((fuell - g) * 4 + .5f, 0, 1);
                    c *= 1 - b.korn + b.korn * g;
                }
                c *= fl;
                if (sel != null) c *= (sel[y * d.w + x] & 255) / 255f;
                if (c <= 0) continue;
                float na = q.ba[bi] + (q.ba[bi + 1] - q.ba[bi]) * f, nr = q.br[bi] + (q.br[bi + 1] - q.br[bi]) * f, ng = q.bg[bi] + (q.bg[bi + 1] - q.bg[bi]) * f, nb = q.bb[bi] + (q.bb[bi + 1] - q.bb[bi]) * f;
                if (sperre) { if (oa == 0) continue; float s = oa / Math.max(1, na); nr *= s; ng *= s; nb *= s; na = oa; }
                int A = (int) (oa + (na - oa) * c + rund(na - oa));
                A = Math.min(255, Math.max(0, A));
                int R = grenz(or + (nr - or) * c + rund(nr - or), A), G = grenz(og + (ng - og) * c + rund(ng - og), A), B = grenz(ob + (nb - ob) * c + rund(nb - ob), A);
                k.cur[i] = A << 24 | R << 16 | G << 8 | B;
                k.beruehrt(x % S, y % S, x % S, y % S);
            }
        }
        // Aufnahme und Nachschub
        float auf = oel ? .22f * (1 - b.farbmenge * .85f) : .55f, nach = oel ? b.farbmenge * b.farbmenge * .16f : 0;
        float FR = farbe >> 16 & 255, FG = farbe >> 8 & 255, FB = farbe & 255;
        for (int i = 0; i < N; i++) {
            if (q.sn[i] < .01f) { if (!saugen) continue; }
            float n = Math.max(.01f, q.sn[i]), a = q.sa[i] / n;
            if (oel) {
                if (a > 4) {
                    float k = auf * a / 255, s = 255 / a;
                    q.br[i] = pigment(q.br[i], Math.min(255, q.sr[i] / n * s), k);
                    q.bg[i] = pigment(q.bg[i], Math.min(255, q.sg[i] / n * s), k);
                    q.bb[i] = pigment(q.bb[i], Math.min(255, q.sb[i] / n * s), k);
                }
                float g = 1 + q.bh[i] * .14f;
                q.br[i] += (Math.min(255, FR * g) - q.br[i]) * nach; q.bg[i] += (Math.min(255, FG * g) - q.bg[i]) * nach; q.bb[i] += (Math.min(255, FB * g) - q.bb[i]) * nach;
            } else {
                float k = saugen ? 1 : auf;
                q.br[i] += (q.sr[i] / n - q.br[i]) * k; q.bg[i] += (q.sg[i] / n - q.bg[i]) * k; q.bb[i] += (q.sb[i] / n - q.bb[i]) * k; q.ba[i] += (a - q.ba[i]) * k;
            }
        }
        if (saugen) q.gefuellt = true;
    }

    private static float rund(float df) { return .5f + (df > 0 ? .25f : df < 0 ? -.25f : 0); }

    private static int grenz(float v, int a) { return v < 0 ? 0 : v > a ? a : (int) v; }

    /** Halb additiv, halb multiplikativ gemischt - naeher an echter Farbe als reines RGB. */
    private static float pigment(float a, float c, float k) {
        float lin = a + (c - a) * k;
        float geo = (float) Math.exp(Math.log(a + 6) * (1 - k) + Math.log(c + 6) * k) - 6;
        return Math.max(0, lin * .4f + geo * .6f);
    }

    /** Nach einem Schwung Punkte: Ergebnis in die Ebene schreiben. */
    void zeigen() {
        if (!laeuft) return;
        if (l.vec != null) { if (vekWeg) { vekWeg = false; l.rendern(); d.allesUngueltig(); } else if (z.length > 1) d.live = sammel(); return; }
        if (e != null) {
            if (b.art == Brush.Art.DECKEND || b.art == Brush.Art.AUFBAU || b.art == Brush.Art.SPRUEH || b.art == Brush.Art.RADIERER) e.maskeAnwenden(farbe, b.deck, b.art == Brush.Art.RADIERER);
            e.schieben();
        } else if (d.nass != null) d.nass.strichZeichnen();
    }

    void ende() {
        if (!laeuft) return;
        for (Zug q : z) {
            if (b.glatt > 0 && !gerade && q.p2 != null && Math.hypot(q.roh.x - q.glatt.x, q.roh.y - q.glatt.y) > 1)
                for (int i = 0; i < 5; i++) punkt(q, q.glatt = lerp(q.glatt, new Pt(q.roh.x, q.roh.y, q.glatt.p, q.roh.tilt, q.roh.ori), i == 4 ? 1 : .5f));
            if (q.p2 == null) { q.erster = true; strecke(q, q.p1, q.p1); }
            else kurve(q, q.mitte, lerp(q.mitte, q.p1, .5f), q.p1);
        }
        zeigen();
        laeuft = false;
        if (!nasen.isEmpty()) { d.laeufer = this::auslaufen; return; } // der Strich ist fertig, sobald nichts mehr laeuft
        if (l.vec != null) {
            if (b.art == Brush.Art.RADIERER) { if (l.vec != vorVek) d.merkeVektor(l, vorVek, l.vec); }
            else {
                List<Layer.VStroke> n = new ArrayList<>(l.vec);
                android.graphics.Canvas c = new android.graphics.Canvas(l.schreibbar());
                for (Zug q : z) if (q.v != null) { n.add(q.v); q.v.malen(c); d.ungueltig(q.v.box.left, q.v.box.top, q.v.box.right, q.v.box.bottom); }
                l.vec = n;
                d.live = null;
                d.merkeVektor(l, vorVek, n);
            }
        } else if (e != null) e.fertig();
        e = null;
    }

    void abbruch() {
        if (!laeuft) return;
        laeuft = false;
        nasen.clear();
        if (l.vec != null) { d.live = null; if (l.vec != vorVek) { l.vec = vorVek; l.rendern(); } d.allesUngueltig(); }
        else if (e != null) e.verwerfen();
        else if (d.nass != null) { d.nass.zurueck(); if (!d.nass.benutzt) d.nass = null; d.allesUngueltig(); }
        e = null;
    }
}

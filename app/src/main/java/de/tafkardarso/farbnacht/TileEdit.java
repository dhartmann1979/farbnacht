package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;

/** Kachelweise Bearbeitung einer Ebene: haelt das Original (fuer Rueckgaengig) und eine Fliesskomma-Maske. */
final class TileEdit {
    static final int S = 128;

    static final class Tile {
        int tx, ty, w, h;
        int[] orig, cur;
        float[] maske;
        boolean neu, je;
        /** Geaenderter Bereich seit dem letzten Schieben; leer heisst bei neu = true: die ganze Kachel. */
        int x0 = S, y0 = S, x1 = -1, y1 = -1;

        void beruehrt(int ax, int ay, int bx, int by) {
            neu = true;
            if (ax < x0) x0 = ax; if (ay < y0) y0 = ay; if (bx > x1) x1 = bx; if (by > y1) y1 = by;
        }
    }

    final Doc d;
    final Layer l;
    final int sx, sy;
    final Tile[] t;

    TileEdit(Doc d, Layer l) {
        this.d = d; this.l = l;
        sx = (d.w + S - 1) / S; sy = (d.h + S - 1) / S;
        t = new Tile[sx * sy];
    }

    Tile at(int tx, int ty) {
        Tile k = t[ty * sx + tx];
        if (k == null) {
            k = new Tile();
            k.tx = tx; k.ty = ty;
            k.w = Math.min(S, d.w - tx * S); k.h = Math.min(S, d.h - ty * S);
            k.orig = new int[S * S];
            Px.get(l.schreibbar(), k.orig, 0, S, tx * S, ty * S, k.w, k.h);
            k.cur = k.orig.clone();
            t[ty * sx + tx] = k;
        }
        return k;
    }

    Tile mitMaske(int tx, int ty) {
        Tile k = at(tx, ty);
        if (k.maske == null) k.maske = new float[S * S];
        return k;
    }

    static int ueber(int dst, float sa, float sr, float sg, float sb, boolean sperre) {
        int da = dst >>> 24;
        if (sperre) { float f = da / 255f; sa *= f; sr *= f; sg *= f; sb *= f; if (da == 0) return dst; }
        float k = 1 - (sperre ? sa / da : sa / 255f);
        if (k < 0) k = 0;
        int a = sperre ? da : (int) (sa + da * k + .5f);
        int r = (int) (sr + (dst >> 16 & 255) * k + .5f), g = (int) (sg + (dst >> 8 & 255) * k + .5f), b = (int) (sb + (dst & 255) * k + .5f);
        if (a > 255) a = 255;
        return a << 24 | Math.min(r, a) << 16 | Math.min(g, a) << 8 | Math.min(b, a);
    }

    /** Maske mit Farbe (oder als Radierer) auf das Original rechnen. */
    void maskeAnwenden(int farbe, float deck, boolean radieren) {
        float R = farbe >> 16 & 255, G = farbe >> 8 & 255, B = farbe & 255;
        byte[] sel = d.sel;
        boolean sp = l.alphaSperre;
        for (Tile k : t) {
            if (k == null || !k.neu || k.maske == null) continue;
            boolean teil = k.x1 >= 0;
            int ax = teil ? k.x0 : 0, ay = teil ? k.y0 : 0, bx = teil ? k.x1 + 1 : k.w, by = teil ? k.y1 + 1 : k.h;
            for (int y = ay; y < by; y++) {
                int i = y * S + ax, si = (k.ty * S + y) * d.w + k.tx * S + ax;
                for (int x = ax; x < bx; x++, i++, si++) {
                    float m = k.maske[i];
                    if (m <= 0) { k.cur[i] = k.orig[i]; continue; }
                    m *= deck;
                    if (sel != null) m *= (sel[si] & 255) * (1 / 255f);
                    int o = k.orig[i];
                    if (radieren) {
                        if (sp) continue;
                        float f = 1 - m;
                        int a = (int) ((o >>> 24) * f + .5f);
                        k.cur[i] = a << 24 | Math.min(a, (int) ((o >> 16 & 255) * f + .5f)) << 16 | Math.min(a, (int) ((o >> 8 & 255) * f + .5f)) << 8 | Math.min(a, (int) ((o & 255) * f + .5f));
                    } else k.cur[i] = ueber(o, 255 * m, R * m, G * m, B * m, sp);
                }
            }
        }
    }

    void schieben() {
        Bitmap b = l.schreibbar();
        for (Tile k : t) if (k != null && k.neu) {
            boolean teil = k.x1 >= 0;
            int ax = teil ? k.x0 : 0, ay = teil ? k.y0 : 0, bw = teil ? k.x1 + 1 - ax : k.w, bh = teil ? k.y1 + 1 - ay : k.h;
            Px.put(b, k.cur, ay * S + ax, S, k.tx * S + ax, k.ty * S + ay, bw, bh);
            d.ungueltig(k.tx * S + ax, k.ty * S + ay, k.tx * S + ax + bw - 1, k.ty * S + ay + bh - 1);
            k.neu = false; k.je = true;
            k.x0 = k.y0 = S; k.x1 = k.y1 = -1;
        }
        if (d.akt() != l) d.allesUngueltig(); // Ebene mitten im Strich gewechselt
    }

    void verwerfen() {
        for (int i = 0; i < t.length; i++) if (t[i] != null) {
            Tile k = t[i];
            if (k.je || k.neu) {
                Px.put(l.schreibbar(), k.orig, 0, S, k.tx * S, k.ty * S, k.w, k.h);
                d.ungueltig(k.tx * S, k.ty * S, k.tx * S + k.w - 1, k.ty * S + k.h - 1);
            }
            t[i] = null;
        }
    }

    void fertig() {
        final java.util.ArrayList<Tile> f = new java.util.ArrayList<>();
        for (Tile k : t) if (k != null && k.je) { k.maske = null; f.add(k); }
        if (f.isEmpty()) return;
        final Layer la = l;
        d.merke(new Doc.Akt() {
            private void an(boolean alt) { Bitmap b = la.schreibbar(); for (Tile k : f) Px.put(b, alt ? k.orig : k.cur, 0, S, k.tx * S, k.ty * S, k.w, k.h); }
            public void zurueck() { an(true); }
            public void vor() { an(false); }
            public long bytes() { return f.size() * (S * S * 8L + 64); }
        });
    }
}

package de.tafkardarso.farbnacht;

/** Kachelweise Bearbeitung einer Ebene: haelt das Original (fuer Rueckgaengig) und eine Fliesskomma-Maske. */
final class TileEdit {
    static final int S = 128;

    static final class Tile {
        int tx, ty, w, h;
        int[] orig, cur;
        float[] maske;
        boolean neu, je;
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
            Px.get(l.bmp, k.orig, 0, S, tx * S, ty * S, k.w, k.h);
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
            for (int y = 0; y < k.h; y++) {
                int i = y * S, si = (k.ty * S + y) * d.w + k.tx * S;
                for (int x = 0; x < k.w; x++, i++, si++) {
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
        for (Tile k : t) if (k != null && k.neu) {
            Px.put(l.bmp, k.cur, 0, S, k.tx * S, k.ty * S, k.w, k.h);
            d.ungueltig(k.tx * S, k.ty * S, k.tx * S + k.w - 1, k.ty * S + k.h - 1);
            k.neu = false; k.je = true;
        }
    }

    void verwerfen() {
        for (int i = 0; i < t.length; i++) if (t[i] != null) {
            Tile k = t[i];
            if (k.je || k.neu) {
                Px.put(l.bmp, k.orig, 0, S, k.tx * S, k.ty * S, k.w, k.h);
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
            private void an(boolean alt) { for (Tile k : f) Px.put(la.bmp, alt ? k.orig : k.cur, 0, S, k.tx * S, k.ty * S, k.w, k.h); }
            public void zurueck() { an(true); }
            public void vor() { an(false); }
            public long bytes() { return f.size() * (S * S * 8L + 64); }
        });
    }
}

package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;
import java.util.Arrays;

/** Schwarzweissbild fuer Thermodrucker. Ein Bit je Punkt, das hoechste Bit liegt links, 1 ist schwarz. */
final class Raster {
    static final int FOTO = 0, PUNKTE = 1, STRICH = 2;
    final int w, h, zeile;
    final byte[] d;

    Raster(int w, int h) { this.w = w; this.h = h; zeile = (w + 7) / 8; d = new byte[zeile * h]; }

    boolean an(int x, int y) { return (d[y * zeile + (x >> 3)] >> (7 - (x & 7)) & 1) != 0; }
    void setze(int x, int y) { d[y * zeile + (x >> 3)] |= (byte) (0x80 >> (x & 7)); }
    byte[] reihe(int y) { return Arrays.copyOfRange(d, y * zeile, (y + 1) * zeile); }
    boolean leer(int y) { for (int i = y * zeile; i < (y + 1) * zeile; i++) if (d[i] != 0) return false; return true; }

    /**
     * Rechnet ein deckendes Bild auf w Punkte Breite um. h = 0 behaelt das Seitenverhaeltnis, sonst liegt das Bild mittig auf w mal h.
     * hell geht von 0 (dunkel) bis 1 (hell).
     */
    static Raster aus(Bitmap b, int w, int h, int art, float hell) {
        int bw = b.getWidth(), bh = b.getHeight(), zw = w, zh = Math.max(1, Math.round(w * (float) bh / bw));
        if (h > 0 && zh > h) { zh = h; zw = Math.max(1, Math.min(w, Math.round(h * (float) bw / bh))); }
        Raster r = new Raster(w, h > 0 ? h : zh);
        int x0 = (w - zw) / 2, y0 = (r.h - zh) / 2;
        float[] kurve = new float[256];
        for (int i = 0; i < 256; i++) kurve[i] = (float) Math.pow(i / 255.0, Math.pow(2, (.5 - hell) * 3));
        // Flaechenmittel: jede Zeile des Originals verteilt sich anteilig auf die Zielzeilen
        int[] p = new int[bw];
        float[] q = new float[zw], fehler = new float[zw + 2], unten = new float[zw + 2];
        int geladen = -1;
        float[] reihe = new float[zw];
        for (int y = 0; y < zh; y++) {
            float a = y * (float) bh / zh, e = Math.min(bh, (y + 1) * (float) bh / zh), summe = 0;
            Arrays.fill(q, 0);
            for (int s = (int) a; s < bh && s < e; s++) {
                float g = Math.min(e, s + 1) - Math.max(a, s);
                if (g <= 0) continue;
                if (s != geladen) { b.getPixels(p, 0, bw, 0, s, bw, 1); schrumpfen(p, reihe); geladen = s; }
                for (int x = 0; x < zw; x++) q[x] += reihe[x] * g;
                summe += g;
            }
            Arrays.fill(unten, 0);
            for (int x = 0; x < zw; x++) {
                float v = kurve[Px.clamp(Math.round(q[x] / summe), 0, 255)];
                boolean s;
                if (v > .985f) s = false; // Papierweiss bleibt frei von Punkten
                else if (art == STRICH) s = v < .5f;
                else if (art == PUNKTE) s = v < (BAYER[(y & 7) << 3 | x & 7] + .5f) / 64;
                else {
                    float t = v + fehler[x + 1];
                    s = t < .5f;
                    float f = t - (s ? 0 : 1);
                    fehler[x + 2] += f * 7 / 16; unten[x] += f * 3 / 16; unten[x + 1] += f * 5 / 16; unten[x + 2] += f / 16;
                }
                if (s) r.setze(x0 + x, y0 + y);
            }
            float[] t = fehler; fehler = unten; unten = t;
        }
        return r;
    }

    private static void schrumpfen(int[] p, float[] z) {
        for (int x = 0; x < z.length; x++) {
            float a = x * (float) p.length / z.length, e = Math.min(p.length, (x + 1) * (float) p.length / z.length), v = 0, summe = 0;
            for (int s = (int) a; s < p.length && s < e; s++) {
                float g = Math.min(e, s + 1) - Math.max(a, s);
                int c = p[s];
                v += g * (.299f * (c >> 16 & 255) + .587f * (c >> 8 & 255) + .114f * (c & 255)); summe += g;
            }
            z[x] = v / summe;
        }
    }

    private static final int[] BAYER = new int[64];
    static { for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) { int v = 0; for (int i = 0; i < 3; i++) { int a = x >> i & 1, b = y >> i & 1; v |= ((a ^ b) << 1 | b) << 2 * (2 - i); } BAYER[y << 3 | x] = v; } }

    /** Um 90 Grad im Uhrzeigersinn gedreht. */
    Raster gedreht() {
        Raster r = new Raster(h, w);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (an(x, y)) r.setze(h - 1 - y, x);
        return r;
    }

    /** Bringt das Bild mittig auf eine feste Breite. Was uebersteht, faellt weg. */
    Raster breite(int n) {
        if (n == w) return this;
        Raster r = new Raster(n, h);
        int v = (n - w) / 2;
        for (int y = 0; y < h; y++) for (int x = Math.max(0, -v); x < w && x + v < n; x++) if (an(x, y)) r.setze(x + v, y);
        return r;
    }

    /** Ohne die leeren Zeilen am Anfang und am Ende, spart Papier auf der Rolle. */
    Raster ohneRand() {
        int o = 0, u = h;
        while (o < u && leer(o)) o++;
        while (u > o && leer(u - 1)) u--;
        if (o == 0 && u == h || u == o) return this;
        Raster r = new Raster(w, u - o);
        System.arraycopy(d, o * zeile, r.d, 0, r.d.length);
        return r;
    }

    Bitmap bild() {
        int[] p = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) p[y * w + x] = an(x, y) ? 0xFF000000 : 0xFFFFFFFF;
        Bitmap b = Bitmap.createBitmap(p, w, h, Bitmap.Config.ARGB_8888);
        b.setHasMipMap(true);
        return b;
    }
}

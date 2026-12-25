package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;
import java.util.Arrays;
import java.util.stream.IntStream;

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

    /** Das Bild in Grau und in Druckgroesse. Helligkeit und Umsetzung lassen sich daraus neu rechnen, ohne das Original noch einmal zu lesen. */
    static final class Grau {
        final int w, h, bw, bh;
        final byte[] d;

        /** Passt ein deckendes Bild auf w Punkte Breite ein. h = 0 behaelt das Seitenverhaeltnis, sonst liegt das Bild mittig auf w mal h. */
        Grau(Bitmap b, int w, int h) {
            int zw = w, zh = Math.max(1, Math.round(w * (float) b.getHeight() / b.getWidth()));
            if (h > 0 && zh > h) { zh = h; zw = Math.max(1, Math.min(w, Math.round(h * (float) b.getWidth() / b.getHeight()))); }
            this.w = w; this.h = h > 0 ? h : zh; bw = zw; bh = zh; d = new byte[bw * bh];
            IntStream.range(0, (bh + 63) / 64).parallel().forEach(i -> rechnen(b, i * 64, Math.min(bh, (i + 1) * 64)));
        }

        /** Flaechenmittel: jede Zeile des Originals verteilt sich anteilig auf die Zielzeilen. */
        private void rechnen(Bitmap b, int von, int bis) {
            int qw = b.getWidth(), qh = b.getHeight(), geladen = -1;
            int[] p = new int[qw];
            float[] q = new float[bw], reihe = new float[bw];
            for (int y = von; y < bis; y++) {
                float a = y * (float) qh / bh, e = Math.min(qh, (y + 1) * (float) qh / bh), summe = 0;
                Arrays.fill(q, 0);
                for (int s = (int) a; s < qh && s < e; s++) {
                    float g = Math.min(e, s + 1) - Math.max(a, s);
                    if (g <= 0) continue;
                    if (s != geladen) { b.getPixels(p, 0, qw, 0, s, qw, 1); schrumpfen(p, reihe); geladen = s; }
                    for (int x = 0; x < bw; x++) q[x] += reihe[x] * g;
                    summe += g;
                }
                for (int x = 0; x < bw; x++) d[y * bw + x] = (byte) Px.clamp(Math.round(q[x] / summe), 0, 255);
            }
        }
    }

    /** hell geht von 0 (dunkel) bis 1 (hell). */
    static Raster aus(Grau g, int art, float hell) {
        Raster r = new Raster(g.w, g.h);
        int zw = g.bw, x0 = (g.w - zw) / 2, y0 = (g.h - g.bh) / 2;
        float[] kurve = new float[256], fehler = new float[zw + 2], unten = new float[zw + 2];
        for (int i = 0; i < 256; i++) kurve[i] = (float) Math.pow(i / 255.0, Math.pow(2, (.5 - hell) * 3));
        for (int y = 0; y < g.bh; y++) {
            Arrays.fill(unten, 0);
            for (int x = 0; x < zw; x++) {
                float v = kurve[g.d[y * zw + x] & 255];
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

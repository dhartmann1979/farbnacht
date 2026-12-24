package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;

/** Rohzugriff auf vormultiplizierte Pixel, ohne den verlustbehafteten Umweg ueber getPixels(). */
final class Px {
    private Px() {}

    static void get(Bitmap b, int[] o, int off, int stride, int x, int y, int w, int h) {
        b.setPremultiplied(false);
        b.getPixels(o, off, stride, x, y, w, h);
        b.setPremultiplied(true);
    }

    static void put(Bitmap b, int[] o, int off, int stride, int x, int y, int w, int h) {
        b.setPremultiplied(false);
        b.setPixels(o, off, stride, x, y, w, h);
        b.setPremultiplied(true);
    }

    static float clamp(float v, float a, float b) { return v < a ? a : v > b ? b : v; }

    static int clamp(int v, int a, int b) { return v < a ? a : v > b ? b : v; }

    static Bitmap neu(int w, int h) { return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); }

    /** Kachelbares Papierkorn, 256x256, gleichmaessig ueber 0..1 verteilt. */
    static final float[] KORN = korn(7, 64, 5, 0.72f);
    static final float[] GROB = korn(23, 24, 5, 0.6f);

    private static float[] korn(int seed, int f0, int okt, float abfall) {
        java.util.Random r = new java.util.Random(seed);
        float[] a = new float[65536];
        float amp = 1;
        for (int o = 0, f = f0; o < okt && f <= 256; o++, f = Math.min(f * 2, 512), amp *= abfall) {
            float[] g = new float[f * f];
            for (int i = 0; i < g.length; i++) g[i] = r.nextFloat();
            for (int y = 0; y < 256; y++) for (int x = 0; x < 256; x++) {
                float u = x * f / 256f, v = y * f / 256f;
                int i = (int) u, j = (int) v, i1 = (i + 1) % f, j1 = (j + 1) % f;
                float s = u - i, t = v - j;
                s = s * s * (3 - 2 * s); t = t * t * (3 - 2 * t);
                float p = g[j * f + i] + (g[j * f + i1] - g[j * f + i]) * s;
                float q = g[j1 * f + i] + (g[j1 * f + i1] - g[j1 * f + i]) * s;
                a[y * 256 + x] += (p + (q - p) * t) * amp;
            }
        }
        float[] z = a.clone();
        java.util.Arrays.sort(z);
        for (int i = 0; i < a.length; i++) a[i] = java.util.Arrays.binarySearch(z, a[i]) / 65535f;
        for (int i = 0; i < a.length; i++) a[i] = Math.abs(a[i]);
        return a;
    }
}

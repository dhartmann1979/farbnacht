package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;
import java.util.*;

/**
 * Nasse Aquarellschicht auf einem groberen Gitter. Farbe wird als Absorption je Kanal gefuehrt,
 * dadurch mischt sie subtraktiv: Blau und Gelb ergeben Gruen, nicht Grau.
 */
final class Wet {
    final Doc d;
    final Layer ebene;
    final int sc, w, h;
    final float[] W, kr, kg, kb, dr, dg, db;
    final Bitmap bild;
    final float trocknung;
    int x0, y0, x1, y1;       // benutzter Bereich (Gitter)
    boolean nass, benutzt;
    private int takt;
    private final int[] zeile;
    private static final float EPS = .004f;
    private static final float[] EXP = new float[4097];
    static { for (int i = 0; i < 4097; i++) EXP[i] = (float) Math.exp(-i / 512.0); }
    private final ArrayDeque<Object[]> stand = new ArrayDeque<>();

    Wet(Doc d, Layer l, float trocknung) {
        this.d = d; ebene = l; this.trocknung = trocknung;
        sc = Math.max(2, (Math.max(d.w, d.h) + 639) / 640);
        w = (d.w + sc - 1) / sc; h = (d.h + sc - 1) / sc;
        int n = w * h;
        W = new float[n]; kr = new float[n]; kg = new float[n]; kb = new float[n];
        dr = new float[n]; dg = new float[n]; db = new float[n];
        bild = Px.neu(w, h);
        zeile = new int[n];
        x0 = w; y0 = h;
    }

    void merken() {
        if (stand.size() >= 4) stand.removeFirst();
        stand.addLast(new Object[]{W.clone(), kr.clone(), kg.clone(), kb.clone(), dr.clone(), dg.clone(), db.clone(), new int[]{x0, y0, x1, y1}});
    }

    /** Letzten Strich zuruecknehmen; false, wenn kein Stand mehr da ist. */
    boolean zurueck() {
        Object[] s = stand.pollLast();
        if (s == null) return false;
        float[][] z = {W, kr, kg, kb, dr, dg, db};
        for (int i = 0; i < 7; i++) System.arraycopy((float[]) s[i], 0, z[i], 0, W.length);
        int ax = x0, ay = y0, bx = x1, by = y1;
        zeichnen(ax, ay, bx, by);
        int[] r = (int[]) s[7];
        x0 = r[0]; y0 = r[1]; x1 = r[2]; y1 = r[3];
        benutzt = x1 > x0;
        nass = benutzt;
        return true;
    }

    void tupfer(float cx, float cy, float rad, float haerte, float druck, float wasser, float menge, int farbe) {
        cx /= sc; cy /= sc;
        rad = Math.max(rad / sc, .7f);
        float s = menge * druck * .24f;
        float ar = absorb(farbe >> 16 & 255) * s, ag = absorb(farbe >> 8 & 255) * s, ab = absorb(farbe & 255) * s;
        int ax = Math.max(0, (int) (cx - rad - 1)), ay = Math.max(0, (int) (cy - rad - 1));
        int bx = Math.min(w, (int) (cx + rad + 2)), by = Math.min(h, (int) (cy + rad + 2));
        if (ax >= bx || ay >= by) return;
        byte[] sel = d.sel;
        float wz = (.25f + wasser) * (.45f + .55f * druck);
        for (int y = ay; y < by; y++) for (int x = ax; x < bx; x++) {
            float dx = x + .5f - cx, dy = y + .5f - cy, r = (float) Math.sqrt(dx * dx + dy * dy);
            float c = Px.clamp((rad - r) * .55f + .5f + (welle(x, y) - .5f) * Math.min(2.2f, rad * .22f), 0, 1);
            if (c <= 0) continue;
            if (sel != null && sel[Math.min(d.h - 1, y * sc) * d.w + Math.min(d.w - 1, x * sc)] == 0) continue;
            float t = r / rad;
            if (t > haerte) { float q = Px.clamp((1 - t) / (1.001f - haerte), 0, 1); c *= .35f + .65f * q; }
            int i = y * w + x;
            if (W[i] < wz * c) W[i] += (wz * c - W[i]) * .6f;
            kr[i] += ar * c; kg[i] += ag * c; kb[i] += ab * c;
        }
        x0 = Math.min(x0, Math.max(0, ax - 2)); y0 = Math.min(y0, Math.max(0, ay - 2));
        x1 = Math.max(x1, Math.min(w, bx + 2)); y1 = Math.max(y1, Math.min(h, by + 2));
        fx0 = Math.min(fx0, ax - 2); fy0 = Math.min(fy0, ay - 2); fx1 = Math.max(fx1, bx + 2); fy1 = Math.max(fy1, by + 2);
        nass = benutzt = true;
    }

    private static final float[] WELLE = new float[4096];
    static {
        java.util.Random r = new java.util.Random(5);
        float[] g = new float[256];
        for (int i = 0; i < 256; i++) g[i] = r.nextFloat();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            float u = x / 4f, v = y / 4f; int i = (int) u, j = (int) v; float s = u - i, t = v - j;
            s = s * s * (3 - 2 * s); t = t * t * (3 - 2 * t);
            float a = g[j * 16 + i] * (1 - s) + g[j * 16 + (i + 1 & 15)] * s, b = g[(j + 1 & 15) * 16 + i] * (1 - s) + g[(j + 1 & 15) * 16 + (i + 1 & 15)] * s;
            WELLE[y * 64 + x] = a * (1 - t) + b * t;
        }
    }
    private static float welle(int x, int y) { return WELLE[(y & 63) << 6 | x & 63]; }

    private static float absorb(int c) { return (float) -Math.log(Math.max(c / 255f, .015f)); }

    /** Ein Simulationsschritt: Wasser fliesst, traegt Pigment mit, sammelt es am Rand und trocknet. */
    void schritt() {
        if (!nass) return;
        takt++;
        boolean rueck = (takt & 1) == 0;
        float ev = .0018f + trocknung * .012f;
        int nx0 = w, ny0 = h, nx1 = 0, ny1 = 0;
        boolean noch = false;
        for (int q = y0; q < y1; q++) {
            int y = rueck ? y1 - 1 - (q - y0) : q;
            for (int p = x0; p < x1; p++) {
                int x = rueck ? x1 - 1 - (p - x0) : p;
                int i = y * w + x;
                float sp = .30f + .5f * welle(x + 17, y + 5);
                if (x + 1 < w) tausch(i, i + 1, sp);
                if (y + 1 < h) tausch(i, i + w, sp);
                float a = W[i];
                if (a <= 0) continue;
                // am Rand verdunstet mehr: das zieht Wasser und Pigment nach aussen und bildet den dunklen Saum
                boolean rand = x == 0 || y == 0 || x == w - 1 || y == h - 1 || W[i - 1] <= 0 || W[i + 1] <= 0 || W[i - w] <= 0 || W[i + w] <= 0;
                a -= rand ? Math.min(a * .5f, ev * 5) + ev : ev;
                float f = a < .08f ? .10f : .006f;
                if (a < EPS) { f = 1; a = 0; } else {
                    noch = true;
                    if (x < nx0) nx0 = x; if (x >= nx1) nx1 = x + 1;
                    if (y < ny0) ny0 = y; if (y >= ny1) ny1 = y + 1;
                }
                W[i] = a;
                float t;
                t = kr[i] * f; kr[i] -= t; dr[i] += t;
                t = kg[i] * f; kg[i] -= t; dg[i] += t;
                t = kb[i] * f; kb[i] -= t; db[i] += t;
            }
        }
        nass = noch;
        if (noch) {
            x0 = Math.min(x0, Math.max(0, nx0 - 1)); y0 = Math.min(y0, Math.max(0, ny0 - 1));
            x1 = Math.max(x1, Math.min(w, nx1 + 1)); y1 = Math.max(y1, Math.min(h, ny1 + 1));
        }
    }

    private void tausch(int i, int j, float sp) {
        float a = W[i], b = W[j];
        if (a <= 0 && b <= 0) return;
        float df = a - b;
        // Oberflaechenspannung: trockenes Papier wird erst bei genug Wasser benetzt
        if (b <= 0 && df < sp || a <= 0 && df > -sp) return;
        float f = df * .18f;
        if (f > 0) {
            float k = Math.min(.24f, f / a);
            float r = kr[i] * k, g = kg[i] * k, c = kb[i] * k;
            kr[i] -= r; kr[j] += r; kg[i] -= g; kg[j] += g; kb[i] -= c; kb[j] += c;
            W[i] -= f; W[j] += f;
        } else if (f < 0) {
            float k = Math.min(.24f, -f / b);
            float r = kr[j] * k, g = kg[j] * k, c = kb[j] * k;
            kr[j] -= r; kr[i] += r; kg[j] -= g; kg[i] += g; kb[j] -= c; kb[i] += c;
            W[i] -= f; W[j] += f;
        }
        if (a > 0 && b > 0) {
            float m = Math.min(a, b) * .16f;
            if (m > .2f) m = .2f;
            float r = (kr[i] - kr[j]) * m, g = (kg[i] - kg[j]) * m, c = (kb[i] - kb[j]) * m;
            kr[i] -= r; kr[j] += r; kg[i] -= g; kg[j] += g; kb[i] -= c; kb[j] += c;
        }
    }

    boolean gross() { return (x1 - x0) * (y1 - y0) > 60000; }

    private int fx0 = 1 << 20, fy0 = 1 << 20, fx1, fy1;

    /** Nur den gerade bemalten Bereich neu zeichnen. */
    void strichZeichnen() {
        zeichnen(Math.max(x0, fx0), Math.max(y0, fy0), Math.min(x1, fx1), Math.min(y1, fy1));
        fx0 = fy0 = 1 << 20; fx1 = fy1 = 0;
    }

    void zeichnen() { zeichnen(x0, y0, x1, y1); }

    void zeichnen(int ax, int ay, int bx, int by) {
        if (ax >= bx || ay >= by) return;
        int bw = bx - ax;
        for (int y = ay; y < by; y++) for (int x = ax; x < bx; x++) {
            int i = y * w + x, z = (y - ay) * bw + x - ax;
            // 1-2-1-Glaettung: zusammen mit dem Hochskalieren bleiben keine Gitterstufen sichtbar
            float r, g, b;
            if (x > 0 && y > 0 && x < w - 1 && y < h - 1) {
                r = (kr[i] + dr[i]) * 4 + (kr[i - 1] + dr[i - 1] + kr[i + 1] + dr[i + 1] + kr[i - w] + dr[i - w] + kr[i + w] + dr[i + w]) * 2 + kr[i - w - 1] + dr[i - w - 1] + kr[i - w + 1] + dr[i - w + 1] + kr[i + w - 1] + dr[i + w - 1] + kr[i + w + 1] + dr[i + w + 1];
                g = (kg[i] + dg[i]) * 4 + (kg[i - 1] + dg[i - 1] + kg[i + 1] + dg[i + 1] + kg[i - w] + dg[i - w] + kg[i + w] + dg[i + w]) * 2 + kg[i - w - 1] + dg[i - w - 1] + kg[i - w + 1] + dg[i - w + 1] + kg[i + w - 1] + dg[i + w - 1] + kg[i + w + 1] + dg[i + w + 1];
                b = (kb[i] + db[i]) * 4 + (kb[i - 1] + db[i - 1] + kb[i + 1] + db[i + 1] + kb[i - w] + db[i - w] + kb[i + w] + db[i + w]) * 2 + kb[i - w - 1] + db[i - w - 1] + kb[i - w + 1] + db[i - w + 1] + kb[i + w - 1] + db[i + w - 1] + kb[i + w + 1] + db[i + w + 1];
                r *= .0625f; g *= .0625f; b *= .0625f;
            } else { r = kr[i] + dr[i]; g = kg[i] + dg[i]; b = kb[i] + db[i]; }
            if (r + g + b < .002f) { zeile[z] = 0; continue; }
            float k = .93f + .14f * welle(x * 2, y * 2);
            r = ex(r * k); g = ex(g * k); b = ex(b * k);
            float min = Math.min(r, Math.min(g, b));
            zeile[z] = (int) ((1 - min) * 255 + .5f) << 24 | (int) ((r - min) * 255 + .5f) << 16 | (int) ((g - min) * 255 + .5f) << 8 | (int) ((b - min) * 255 + .5f);
        }
        Px.put(bild, zeile, 0, bw, ax, ay, bw, by - ay);
        d.ungueltig(ax * sc - sc, ay * sc - sc, bx * sc + sc, by * sc + sc);
    }

    private static float ex(float a) {
        float f = a * 512;
        int i = (int) f;
        return i >= 4096 ? EXP[4096] : EXP[i] + (EXP[i + 1] - EXP[i]) * (f - i);
    }
}

package de.tafkardarso.farbnacht;

import android.graphics.Bitmap;
import java.util.Random;
import java.util.stream.IntStream;

/** Waende und Dosenfarben fuer den Graffiti-Modus. Die Waende werden gerechnet, es liegen keine Bilder in der App. */
final class Graffiti {
    private Graffiti() { }

    static final String GRUPPE = "Graffiti";
    /** An diesen Namen erkennt das Atelier die beiden Ebenen einer Wand. */
    static final String WAND = "Wand", STRUKTUR = "Wandstruktur";
    static final String[] WAENDE = {"Beton", "Ziegel", "Putz", "Rolltor", "Schwarze Wand"};

    static final int[] DOSEN = {
            0xFFF7F7F2, 0xFFFFE14A, 0xFFFFB000, 0xFFFF6A1F, 0xFFE4202C, 0xFFA3122B, 0xFF5B1A1E,
            0xFFFF9EC4, 0xFFFF3D94, 0xFFC026D3, 0xFF6D28D9, 0xFF2B1B6B, 0xFF1D4ED8, 0xFF38BDF8,
            0xFF7DE8D8, 0xFF14B8A6, 0xFF16A34A, 0xFFA3E635, 0xFFB9BEC7, 0xFF6B7280, 0xFF111216};
    static final String[] NAMEN = {
            "Kreideweiß", "Zitrone", "Honig", "Orange", "Signalrot", "Weinrot", "Ochsenblut",
            "Kaugummi", "Pink", "Magenta", "Violett", "Nachtblau", "Royalblau", "Eisblau",
            "Minze", "Türkis", "Grün", "Limette", "Silber", "Betongrau", "Tiefschwarz"};

    static final class Wand {
        /** Die Farbe der Wand und darueber, was auch unter dem Lack zu sehen bleibt: Fugen, Poren, Lamellen. */
        final Bitmap farbe, struktur;
        Wand(Bitmap f, Bitmap s) { farbe = f; struktur = s; }
    }

    /** Kleine Ansicht fuer die Tafel, schon verrechnet. */
    static Bitmap vorschau(int art) {
        Wand w = rechnen(art, 176, 100, 4.6f);
        new android.graphics.Canvas(w.farbe).drawBitmap(w.struktur, 0, 0, null);
        return w.farbe;
    }

    /** Grosse Bilder werden kleiner gerechnet und dann hochgezogen, das haelt Speicher und Wartezeit im Rahmen. */
    static Wand bauen(int art, int w, int h) {
        float f = Math.min(1, 2176f / Math.max(w, h));
        int bw = Math.max(1, Math.round(w * f)), bh = Math.max(1, Math.round(h * f));
        Wand k = rechnen(art, bw, bh, 2176f / Math.max(bw, bh));
        if (bw == w && bh == h) return k;
        return new Wand(gross(k.farbe, w, h), gross(k.struktur, w, h));
    }

    private static Bitmap gross(Bitmap b, int w, int h) {
        Bitmap g = Px.neu(w, h);
        new android.graphics.Canvas(g).drawBitmap(b, null, new android.graphics.Rect(0, 0, w, h), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        return g;
    }

    /** mass: wie viele Einheiten der Wand auf ein Pixel kommen. Ein Ziegel ist 210 Einheiten breit. */
    private static Wand rechnen(int art, int w, int h, float mass) {
        final float[] hoehe = new float[w * h], dunkel = new float[w * h];
        final int[] farbe = new int[w * h], st = new int[w * h];
        IntStream.range(0, h).parallel().forEach(y -> {
            float[] p = new float[2];
            for (int x = 0; x < w; x++) { int i = y * w + x; farbe[i] = punkt(art, x * mass, y * mass, p); hoehe[i] = p[0]; dunkel[i] = p[1]; }
        });
        final float k = 1 / mass;
        IntStream.range(0, h).parallel().forEach(y -> {
            int o = Math.max(0, y - 1) * w, u = Math.min(h - 1, y + 1) * w;
            for (int x = 0; x < w; x++) {
                // Licht von links oben
                float l = (hoehe[u + Math.min(w - 1, x + 1)] - hoehe[o + Math.max(0, x - 1)]) * k;
                float s = Px.clamp(-l, 0, 1) * .5f + dunkel[y * w + x], g = Px.clamp(l, 0, 1) * .34f;
                float a = Px.clamp(s + g, 0, .7f);
                int v = s + g <= 0 ? 0 : Math.round(255 * g / (s + g) * a); // vormultipliziert
                st[y * w + x] = Math.round(a * 255) << 24 | v << 16 | v << 8 | v;
            }
        });
        Bitmap f = Px.neu(w, h), s = Px.neu(w, h);
        Px.put(f, farbe, 0, w, 0, 0, w, h); Px.put(s, st, 0, w, 0, 0, w, h);
        return new Wand(f, s);
    }

    private static final int[] STEINE = {0xFF9C4A38, 0xFF8A3F32, 0xFFB0604A, 0xFF7C3A33, 0xFFA5533C};

    /** Farbe an einer Stelle der Wand; p bekommt Hoehe und Abdunklung. */
    private static int punkt(int art, float x, float y, float[] p) {
        float fleck = wolke(x * .0032f, y * .0032f, 4), fein = wolke(x * .12f, y * .12f, 2), korn = rausch(x * .7f, y * .7f);
        switch (art) {
            case 1: case 4: {
                float v = (rausch(x * .05f, y * .05f) - .5f) * 5, w = (rausch(x * .05f + 40, y * .05f + 9) - .5f) * 5;
                int r = (int) Math.floor((y + w) / 72);
                float sx = x + v + (r & 1) * 105;
                int c = (int) Math.floor(sx / 210);
                float fx = sx - c * 210, fy = y + w - r * 72, d = Math.min(Math.min(fx, 210 - fx), Math.min(fy, 72 - fy));
                float t = weich((d - 3.5f) / 5), z = wuerfel(c, r), q = wuerfel(c + 31, r + 57);
                p[0] = t * 6 + (fein - .5f) * 2.2f * t + korn * .35f;
                p[1] = (1 - t) * .3f + Math.max(0, .3f - fein) * .4f * t;
                if (art == 4) return hell(Ui.mix(0xFF14151A, 0xFF1E2027, t), 1 + (fleck - .5f) * .5f + (z - .5f) * .16f);
                return hell(Ui.mix(0xFFB3AA9C, STEINE[(int) (z * 4.99f)], t), .94f + (q - .5f) * .2f + (fleck - .5f) * .35f + (korn - .5f) * .1f);
            }
            case 2: {
                float g = wolke(x * .045f, y * .045f, 3);
                p[0] = g * 9 + korn * .5f;
                p[1] = Math.max(0, .4f - g) * .4f;
                return hell(0xFFE2DBCB, .97f + (fleck - .5f) * .22f + (korn - .5f) * .04f);
            }
            case 3: {
                float f = (y % 66) / 66, bogen = (float) Math.sin(Math.PI * Math.min(1, f / .88f));
                p[0] = f > .88f ? 0 : bogen * 13;
                p[1] = f > .88f ? .42f : Math.max(0, f - .6f) * .5f;
                float rost = weich((fleck - .66f) * 9) * weich((fein - .45f) * 5);
                return hell(Ui.mix(0xFF8E9BAA, 0xFF8A5A3A, rost * .75f), .98f + (fleck - .5f) * .22f + (korn - .5f) * .04f);
            }
            default: {
                float px = x % 725, py = y % 540, naht = Math.min(Math.min(px, 725 - px), Math.min(py, 540 - py));
                float s = 1 - weich((naht - 1.2f) / 2.4f), lx = Math.min(Math.abs(px - 130), Math.abs(px - 595)), ly = Math.min(Math.abs(py - 110), Math.abs(py - 430));
                float loch = 1 - weich(((float) Math.hypot(lx, ly) - 11) / 3), pore = weich((wolke(x * .09f + 7, y * .09f, 2) - .84f) * 16);
                p[0] = fein * 1.1f - loch * 9 - s * 5 - pore * 3 + korn * .3f;
                p[1] = s * .3f + loch * .4f + pore * .2f;
                float tafel = wuerfel((int) (x / 725), (int) (y / 540));
                return hell(0xFFACAAA4, .96f + (fleck - .5f) * .42f + (tafel - .5f) * .1f + (korn - .5f) * .05f);
            }
        }
    }

    private static int hell(int c, float k) {
        int r = (int) Px.clamp((c >> 16 & 255) * k, 0, 255), g = (int) Px.clamp((c >> 8 & 255) * k, 0, 255), b = (int) Px.clamp((c & 255) * k, 0, 255);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static float weich(float t) { t = Px.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static final float[] GITTER = new float[65536];
    static { Random r = new Random(41); for (int i = 0; i < 65536; i++) GITTER[i] = r.nextFloat(); }

    private static float wuerfel(int x, int y) { return GITTER[(y * 37 & 255) << 8 | x * 91 & 255]; }

    /** Weiches Rauschen zwischen 0 und 1, wiederholt sich nach 256 Feldern. */
    private static float rausch(float x, float y) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y);
        float s = x - i, t = y - j;
        s = s * s * (3 - 2 * s); t = t * t * (3 - 2 * t);
        int a = (j & 255) << 8, b = (j + 1 & 255) << 8, l = i & 255, r = i + 1 & 255;
        float o = GITTER[a | l] + (GITTER[a | r] - GITTER[a | l]) * s, u = GITTER[b | l] + (GITTER[b | r] - GITTER[b | l]) * s;
        return o + (u - o) * t;
    }

    private static float wolke(float x, float y, int okt) {
        float s = 0, a = .5f, n = 0;
        for (int i = 0; i < okt; i++) { s += rausch(x + i * 17, y + i * 31) * a; n += a; a *= .5f; x *= 2; y *= 2; }
        return s / n;
    }
}

package de.tafkardarso.farbnacht;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.IntStream;
import java.util.zip.CRC32;

/**
 * Unsichtbares Wasserzeichen in der Helligkeit der Pixel. Ein Muster aus 128 x 128 Feldern zu je 2 x 2 Pixeln wiederholt sich ueber
 * das ganze Bild und hebt oder senkt jedes Feld um wenige Stufen. Ein Drittel der Felder dient zum Wiederfinden: Dieses
 * Suchmuster ist zu allen Achsen und Diagonalen symmetrisch, darum wird es auch gedreht und gespiegelt erkannt. Die uebrigen
 * Felder tragen Name und Tag, mehrfach abgesichert durch einen Faltungscode und eine Pruefsumme. Kennt kein Android, nur Zahlen.
 */
final class Wasserzeichen {
    private Wasserzeichen() {}

    static final int F = 128, G = 2 * F;            // Felder und Pixel je Kachel
    static final int NAME = 24;                     // Laenge des Namens in UTF-8-Bytes
    private static final int BYTES = 1 + 2 + NAME + 4, BITS = BYTES * 8 + 6, CODE = BITS * 3;
    private static final int[] POLY = {0133, 0171, 0165};
    private static final byte[] SUCH = new byte[F * F];    // -1, 1 oder 0 fuer Datenfelder
    private static final short[] PLATZ = new short[F * F]; // Codebit je Datenfeld, sonst -1
    private static final byte[] FARBE = new byte[F * F];   // Vorzeichen je Datenfeld, damit kein Muster sichtbar wird

    static {
        // java.util.Random ist genau festgelegt und liefert ueberall dieselbe Folge. Die Zahlen hier nie aendern, sonst sind alte Zeichen verloren.
        Random r = new Random(0x4E616368);
        for (int y = 0; y < F / 2; y++) for (int x = 0; x <= y; x++) {
            byte v = (byte) (r.nextInt(3) == 0 ? r.nextBoolean() ? 1 : -1 : 0);
            for (int k = 0; k < 8; k++) { int a = (k & 1) == 0 ? x : y, b = (k & 1) == 0 ? y : x; if ((k & 2) > 0) a = F - 1 - a; if ((k & 4) > 0) b = F - 1 - b; SUCH[b * F + a] = v; }
        }
        List<Integer> frei = new ArrayList<>();
        for (int i = 0; i < F * F; i++) { PLATZ[i] = -1; if (SUCH[i] == 0) frei.add(i); }
        Collections.shuffle(frei, r);
        for (int i = 0; i < frei.size(); i++) { PLATZ[frei.get(i)] = (short) (i % CODE); FARBE[frei.get(i)] = (byte) (r.nextBoolean() ? 1 : -1); }
    }

    /** Kuerzt auf die Laenge, die ins Zeichen passt, ohne ein Zeichen zu zerteilen. */
    static String passend(String s) {
        s = s.trim();
        while (s.getBytes(StandardCharsets.UTF_8).length > NAME) s = s.substring(0, s.offsetByCodePoints(s.length(), -1));
        return s.trim();
    }

    // ---------- Einbetten ----------
    /** Muster fuer einen Namen und einen Tag (Tage seit 1970). */
    static byte[] kachel(String name, int tag) {
        byte[] n = passend(name).getBytes(StandardCharsets.UTF_8), b = new byte[BYTES];
        b[0] = 1; b[1] = (byte) (tag >> 8); b[2] = (byte) tag;
        System.arraycopy(n, 0, b, 3, n.length);
        int crc = crc(b);
        for (int i = 0; i < 4; i++) b[BYTES - 4 + i] = (byte) (crc >> 24 - 8 * i);
        byte[] c = new byte[CODE];
        for (int i = 0, z = 0; i < BITS; i++) {
            z = (z << 1 | (i < BYTES * 8 ? b[i / 8] >> 7 - i % 8 & 1 : 0)) & 127;
            for (int k = 0; k < 3; k++) c[i * 3 + k] = (byte) (Integer.bitCount(z & POLY[k]) & 1);
        }
        byte[] m = SUCH.clone();
        for (int i = 0; i < m.length; i++) if (m[i] == 0) m[i] = (byte) (c[PLATZ[i]] == 1 ? FARBE[i] : -FARBE[i]);
        return m;
    }

    private static int crc(byte[] b) { CRC32 c = new CRC32(); c.update(b, 0, BYTES - 4); return (int) c.getValue(); }

    /**
     * Zeichnet das Muster in die Zeilen von bis unter bis. p enthaelt h Zeilen, die erste ist Zeile y0 des Bildes. Die Zeilen
     * darueber und darunter helfen nur beim Einschaetzen: In unruhigen Stellen faellt mehr nicht auf, dort wird das Zeichen kraeftiger.
     */
    static void einbetten(int[] p, int w, int h, int y0, int von, int bis, byte[] kachel, int ox, int oy) {
        byte[] l = hell(p, w, h);
        IntStream.range(von, bis).parallel().forEach(y -> {
            float[] s = new float[w];
            streuung(l, w, h, y, null, s);
            int fy = (y + y0 + oy) % G / 2 * F;
            for (int x = 0; x < w; x++) {
                int v = p[y * w + x], a = v >>> 24;
                if (a == 0) continue;
                float st = STAERKE + Math.min(1.5f, s[x] / 8);
                int r = v >> 16 & 255, g = v >> 8 & 255, b = v & 255, hoch = Math.max(r, Math.max(g, b)), tief = Math.min(r, Math.min(g, b));
                // Am hellen und am dunklen Ende ist nur in eine Richtung Platz: das ganze Muster ruecken, statt die Haelfte abzuschneiden
                if (hoch > 255 - st || tief < st) st = STAERKE; // reines Weiss neben einem Strich faellt eher auf
                float ruck = tief > 127 ? Math.min(0, 255 - hoch - st) : hoch < 128 ? Math.max(0, st - tief) : 0;
                int d = Math.round(kachel[fy + (x + ox) % G / 2] * st + ruck);
                p[y * w + x] = a << 24 | Px.clamp(r + d, 0, 255) << 16 | Px.clamp(g + d, 0, 255) << 8 | Px.clamp(b + d, 0, 255);
            }
        });
    }
    private static final float STAERKE = 1.5f; // in Helligkeitsstufen von 255

    // ---------- Helligkeit ----------
    /** Helligkeit 0 bis 255, Durchsichtiges auf Weiss. */
    static byte[] hell(int[] p, int w, int h) {
        byte[] l = new byte[w * h];
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int i = y * w; i < (y + 1) * w; i++) { int v = p[i], a = v >>> 24, c = (77 * (v >> 16 & 255) + 150 * (v >> 8 & 255) + 29 * (v & 255) + 128) >> 8; l[i] = (byte) (a == 255 ? c : (c * a + 255 * (255 - a) + 127) / 255); }
        });
        return l;
    }

    private static final int R = 3; // Umkreis fuer Mittelwert und Streuung
    /** Mittelwert und Streuung im Umkreis jedes Pixels der Zeile y. */
    private static void streuung(byte[] l, int w, int h, int y, float[] mittel, float[] streu) {
        int[] s = new int[w + 2 * R + 1], q = new int[w + 2 * R + 1];
        int o = Math.max(0, y - R), u = Math.min(h - 1, y + R);
        for (int x = 0; x < w; x++) { int a = 0, b = 0; for (int i = o * w + x; i <= u * w + x; i += w) { int v = l[i] & 255; a += v; b += v * v; } s[x] = a; q[x] = b; }
        int a = 0, b = 0;
        for (int x = 0; x < Math.min(R, w); x++) { a += s[x]; b += q[x]; }
        for (int x = 0; x < w; x++) {
            if (x + R < w) { a += s[x + R]; b += q[x + R]; }
            if (x - R - 1 >= 0) { a -= s[x - R - 1]; b -= q[x - R - 1]; }
            float n = (Math.min(w - 1, x + R) - Math.max(0, x - R) + 1) * (u - o + 1), m = a / n;
            if (mittel != null) mittel[x] = m;
            streu[x] = (float) Math.sqrt(Math.max(0, b / n - m * m));
        }
    }

    /** Was vom Bild uebrig bleibt, wenn die Umgebung abgezogen ist. Ruhige Stellen zaehlen mehr als unruhige. */
    static byte[] rest(byte[] l, int w, int h) {
        byte[] e = new byte[w * h];
        IntStream.range(0, h).parallel().forEach(y -> {
            float[] m = new float[w], s = new float[w];
            streuung(l, w, h, y, m, s);
            for (int x = 0; x < w; x++) e[y * w + x] = (byte) Px.clamp(Math.round(((l[y * w + x] & 255) - m[x]) * 60 / (s[x] + 1.2f)), -90, 90);
        });
        return e;
    }

    // ---------- Suchen ----------
    static final class Fund {
        String name; int tag; float mass; int drehung; boolean gespiegelt;
        /** Tag im Format 25.12.2026. */
        String datum() { return java.time.LocalDate.ofEpochDay(tag).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")); }
    }
    static final class Ergebnis { final List<Fund> funde = new ArrayList<>(); /** Suchmuster erkannt, aber nichts lesbar. */ boolean spuren; }

    private static final class Kandidat { double sx, sy; int ox, oy; float z; }

    /** Durchsucht ein Bild. weit meldet den Fortschritt in Prozent, false als Antwort bricht ab. */
    static Ergebnis suchen(byte[] hell, int w, int h, java.util.function.IntPredicate weit) {
        byte[] r = rest(hell, w, h);
        Ergebnis e = new Ergebnis();
        // Unveraenderte Groesse zuerst, das ist der haeufigste Fall und geht schnell
        versuchen(e, r, w, h, beste(falten(r, w, h, 0, 0, w, h, 1, 1), 1, 1, 6));
        if (!e.funde.isEmpty()) return e;
        // Sonst alle Groessen durchgehen, erst an der Stelle mit dem meisten Inhalt, dann daneben
        int n = Math.min(768, Math.min(w, h)), bw = Math.min(w, Math.max(n, 768)), bh = Math.min(h, Math.max(n, 768));
        List<int[]> orte = orte(r, w, h, bw, bh);
        double st = 1 + 1.6 / Math.max(bw, bh); int schritte = (int) Math.ceil(Math.log(GROSS / KLEIN) / Math.log(st)), block = 32;
        for (int o = 0; o < orte.size(); o++) {
            int[] q = orte.get(o); List<Kandidat> alle = new ArrayList<>();
            for (int b = 0; b < schritte; b += 2 * block) {
                if (weit != null && !weit.test((int) (100.0 * (o + b / (double) schritte) / orte.size()))) return e;
                final int b0 = b;
                IntStream.range(0, block).parallel().mapToObj(i -> {
                    double s1 = KLEIN * Math.pow(st, b0 + 2 * i), s2 = s1 * st;
                    return doppelt(falten(r, w, h, q[0], q[1], bw, bh, s1, s1), falten(r, w, h, q[0], q[1], bw, bh, s2, s2), s1, s2);
                }).forEachOrdered(alle::addAll);
            }
            alle.sort((a, b) -> Float.compare(b.z, a.z));
            versuchen(e, r, w, h, alle.subList(0, Math.min(8, alle.size())));
            if (!e.funde.isEmpty()) return e;
        }
        return e;
    }
    static final double KLEIN = .3, GROSS = 2.1;

    /** Bis zu drei Ausschnitte mit dem staerksten Signal, die sich wenig ueberdecken. */
    private static List<int[]> orte(byte[] r, int w, int h, int bw, int bh) {
        List<int[]> alle = new ArrayList<>(), l = new ArrayList<>();
        for (int j = 0; j < 5; j++) for (int i = 0; i < 5; i++) {
            int x = (w - bw) * i / 4, y = (h - bh) * j / 4, n = 0;
            for (int b = y; b < y + bh; b += 5) for (int a = x; a < x + bw; a += 5) if (Math.abs(r[b * w + a]) > 12) n++;
            alle.add(new int[]{x, y, n + (i == 2 && j == 2 ? 1 : 0)});
        }
        alle.sort((a, b) -> b[2] - a[2]);
        for (int[] a : alle) {
            boolean neu = l.size() < 3;
            for (int[] b : l) neu &= Math.abs(a[0] - b[0]) >= bw / 2 || Math.abs(a[1] - b[1]) >= bh / 2;
            if (neu) l.add(a);
        }
        return l;
    }

    /** Legt alle Kacheln eines Ausschnitts uebereinander; sx und sy sind die Vergroesserung seit dem Einbetten. */
    private static float[] falten(byte[] r, int w, int h, int x0, int y0, int bw, int bh, double sx, double sy) {
        float[] f = new float[G * G];
        int[] sp = new int[bw];
        for (int x = 0; x < bw; x++) sp[x] = (int) ((x + x0 + .5) / sx) & G - 1;
        for (int y = 0; y < bh; y++) { int z = ((int) ((y + y0 + .5) / sy) & G - 1) * G, i = (y + y0) * w + x0; for (int x = 0; x < bw; x++) f[z + sp[x]] += r[i + x]; }
        return f;
    }

    private static float[] spektrum() {
        float[] re = new float[G * G], im = new float[G * G];
        for (int y = 0; y < G; y++) for (int x = 0; x < G; x++) re[y * G + x] = SUCH[(y / 2) * F + x / 2];
        fft2(re, im, false);
        float[] s = new float[2 * G * G];
        for (int i = 0; i < G * G; i++) { s[2 * i] = re[i]; s[2 * i + 1] = im[i]; }
        return s;
    }

    private static List<Kandidat> beste(float[] f, double sx, double sy, int n) { float[] k = f.clone(), i = new float[f.length]; vergleich(k, i); return spitzen(k, sx, sy, n); }
    /** Zwei Groessen in einem Durchgang: Realteil und Imaginaerteil stoeren sich nicht, weil das Muster reell ist. */
    private static List<Kandidat> doppelt(float[] a, float[] b, double s1, double s2) { vergleich(a, b); List<Kandidat> l = spitzen(a, s1, s1, 1); l.addAll(spitzen(b, s2, s2, 1)); return l; }

    private static void vergleich(float[] re, float[] im) {
        fft2(re, im, false);
        for (int i = 0; i < re.length; i++) { float a = re[i], b = im[i], c = SPEK[2 * i], d = -SPEK[2 * i + 1]; re[i] = a * c - b * d; im[i] = a * d + b * c; }
        re[0] = im[0] = 0;
        fft2(re, im, true);
    }

    private static List<Kandidat> spitzen(float[] k, double sx, double sy, int n) {
        double q = 0; for (float v : k) q += v * v;
        float s = (float) Math.sqrt(q / k.length);
        List<Kandidat> l = new ArrayList<>();
        if (s == 0) return l;
        for (int m = 0; m < n; m++) {
            int b = 0; for (int i = 1; i < k.length; i++) if (k[i] > k[b]) b = i;
            Kandidat c = new Kandidat(); c.sx = sx; c.sy = sy; c.ox = b % G; c.oy = b / G; c.z = k[b] / s; l.add(c);
            for (int y = -4; y <= 4; y++) for (int x = -4; x <= 4; x++) k[(c.oy + y & G - 1) * G + (c.ox + x & G - 1)] = 0;
        }
        return l;
    }

    private static void versuchen(Ergebnis e, byte[] r, int w, int h, List<Kandidat> l) {
        for (Kandidat k : l) {
            if (k.z < 4.5f) continue;
            float vorher = k.z;
            Kandidat b = k.sx == 1 && k.z > 12 ? k : fein(r, w, h, k);
            Fund f = lesen(falten(r, w, h, 0, 0, w, h, b.sx, b.sy), b);
            if (f == null) { e.spuren |= Math.max(vorher, b.z) > 9 && ueberall(r, w, h, b); continue; }
            boolean neu = true; for (Fund g : e.funde) neu &= !(g.name.equals(f.name) && g.tag == f.tag);
            if (neu) e.funde.add(f);
        }
    }

    /** Ein echtes Zeichen steckt in allen Teilen des Bildes an derselben Stelle der Kachel, ein zufaellig aehnliches Motiv nur in einem. */
    private static boolean ueberall(byte[] r, int w, int h, Kandidat k) {
        for (int i = 0; i < 4; i++) {
            Kandidat t = beste(falten(r, w, h, i % 2 * (w / 2), i / 2 * (h / 2), w / 2, h / 2, k.sx, k.sy), k.sx, k.sy, 1).stream().findFirst().orElse(null);
            if (t == null || t.z < 4.5f || (Math.abs(t.ox - k.ox) + 2) % G > 4 || (Math.abs(t.oy - k.oy) + 2) % G > 4) return false;
        }
        return true;
    }

    /** Verbessert die Groesse schrittweise am ganzen Bild. Breite und Hoehe getrennt, weil beim Verkleinern auf ganze Pixel gerundet wird. */
    private static Kandidat fein(byte[] r, int w, int h, Kandidat k) {
        Kandidat b = beste(falten(r, w, h, 0, 0, w, h, k.sx, k.sy), k.sx, k.sy, 1).get(0);
        for (double st = .0012; st > .00004; st *= .6) for (int a = 0; a < 3; a++) {
            final Kandidat m = b; final double t = st; final int art = a;
            b = IntStream.of(-2, -1, 1, 2).parallel().mapToObj(i -> { double x = art == 2 ? m.sx : m.sx * (1 + i * t), y = art == 1 ? m.sy : m.sy * (1 + i * t); return beste(falten(r, w, h, 0, 0, w, h, x, y), x, y, 1).get(0); }).reduce(m, (x, y) -> y.z > x.z ? y : x);
        }
        return b;
    }

    /** Liest die Datenfelder an einer gefundenen Stelle in allen acht Lagen. */
    private static Fund lesen(float[] f, Kandidat k) {
        float[] g = new float[F * F];
        for (int y = 0; y < G; y++) for (int x = 0; x < G; x++) g[y / 2 * F + x / 2] += f[(y + k.oy & G - 1) * G + (x + k.ox & G - 1)];
        for (int lage = 0; lage < 8; lage++) {
            float[] c = new float[CODE];
            for (int y = 0; y < F; y++) for (int x = 0; x < F; x++) {
                int i = y * F + x; if (PLATZ[i] < 0) continue;
                int a = (lage & 4) > 0 ? F - 1 - x : x, b = y;
                for (int d = 0; d < (lage & 3); d++) { int t = a; a = F - 1 - b; b = t; }
                c[PLATZ[i]] += g[b * F + a] * FARBE[i];
            }
            byte[] n = viterbi(c);
            int crc = 0; for (int i = 0; i < 4; i++) crc = crc << 8 | n[BYTES - 4 + i] & 255;
            if (crc != crc(n) || n[0] != 1) continue;
            int m = 3; while (m < 3 + NAME && n[m] != 0) m++;
            Fund u = new Fund();
            u.name = new String(n, 3, m - 3, StandardCharsets.UTF_8); u.tag = (n[1] & 255) << 8 | n[2] & 255; u.mass = (float) Math.sqrt(k.sx * k.sy); u.drehung = (lage & 3) * 90; u.gespiegelt = (lage & 4) > 0;
            return u;
        }
        return null;
    }

    /** Sucht die Bitfolge, die am besten zu den weichen Werten passt. */
    private static byte[] viterbi(float[] c) {
        float[] m = new float[64], n = new float[64]; Arrays.fill(m, -1e30f); m[0] = 0;
        long[] weg = new long[BITS];
        for (int i = 0; i < BITS; i++) {
            float[] v = new float[8];
            for (int k = 0; k < 8; k++) for (int j = 0; j < 3; j++) v[k] += (k >> j & 1) == 1 ? c[i * 3 + j] : -c[i * 3 + j];
            for (int z = 0; z < 64; z++) { // z: die letzten sechs Bits danach
                int a = z >> 1, b = a | 32;
                float x = m[a] + v[aus(a << 1 | z & 1)], y = m[b] + v[aus(b << 1 | z & 1)];
                if (y > x) { n[z] = y; weg[i] |= 1L << z; } else n[z] = x;
            }
            float[] t = m; m = n; n = t;
        }
        byte[] b = new byte[BYTES];
        for (int i = BITS - 1, z = 0; i >= 0; i--) { if (i < BYTES * 8 && (z & 1) == 1) b[i / 8] |= 128 >> i % 8; z = z >> 1 | (int) (weg[i] >>> z & 1) << 5; }
        return b;
    }
    private static int aus(int z) { return Integer.bitCount(z & POLY[0]) & 1 | (Integer.bitCount(z & POLY[1]) & 1) << 1 | (Integer.bitCount(z & POLY[2]) & 1) << 2; }

    // ---------- Schnelle Fouriertransformation, 256 x 256 ----------
    private static final float[] COS = new float[G / 2], SIN = new float[G / 2];
    private static final int[] TAUSCH = new int[G];
    static { for (int i = 0; i < G / 2; i++) { COS[i] = (float) Math.cos(2 * Math.PI * i / G); SIN[i] = (float) -Math.sin(2 * Math.PI * i / G); } for (int i = 0; i < G; i++) TAUSCH[i] = Integer.reverse(i) >>> 24; }

    private static final float[] SPEK = spektrum();

    private static void fft2(float[] re, float[] im, boolean zurueck) {
        for (int y = 0; y < G; y++) fft(re, im, y * G, zurueck);
        wenden(re); wenden(im);
        for (int y = 0; y < G; y++) fft(re, im, y * G, zurueck);
        wenden(re); wenden(im);
    }
    private static void wenden(float[] a) { for (int y = 0; y < G; y++) for (int x = 0; x < y; x++) { float t = a[y * G + x]; a[y * G + x] = a[x * G + y]; a[x * G + y] = t; } }
    private static void fft(float[] re, float[] im, int o, boolean zurueck) {
        for (int i = 0; i < G; i++) { int j = TAUSCH[i]; if (j > i) { float t = re[o + i]; re[o + i] = re[o + j]; re[o + j] = t; t = im[o + i]; im[o + i] = im[o + j]; im[o + j] = t; } }
        for (int n = 1; n < G; n <<= 1) for (int k = 0, d = G / 2 / n; k < n; k++) {
            float c = COS[k * d], e = zurueck ? -SIN[k * d] : SIN[k * d];
            for (int i = o + k; i < o + G; i += 2 * n) { int j = i + n; float a = re[j] * c - im[j] * e, b = re[j] * e + im[j] * c; re[j] = re[i] - a; im[j] = im[i] - b; re[i] += a; im[i] += b; }
        }
    }
}

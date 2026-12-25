package de.tafkardarso.farbnacht;
import android.app.*; import android.content.*; import android.graphics.*; import android.view.*;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*;

/** Macht alle Bilder fuer das Handbuch, siehe tools/handbuch.sh. Die gezeigten Gemaelde malt die echte Pinsel-Engine. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Handbuch {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    public static void main(String[] a) { JUnitCore c = new JUnitCore(); c.addListener(new org.junit.internal.TextListener(System.out)); org.junit.runner.Request r = org.junit.runner.Request.aClass(Handbuch.class);
        if (a.length > 0) r = r.filterWith(Description.createTestDescription(Handbuch.class, a[0])); // ein Name macht nur diese Bilder
        System.exit(c.run(r).wasSuccessful() ? 0 : 1); }
    static final int W = 2176, H = 1600;
    static Random z;
    static Doc d; static Engine e;

    static Brush b(String id, float gr) { for (Brush x : Brush.alle()) if (x.id.equals(id)) { x.groesse = gr; return x; } throw new AssertionError(id); }
    static void zug(Brush b, int f, T.F l, int n) { float[] a = l.at(0); e.start(b, f, new Engine.Pt(a[0], a[1], a[2], 0, 0)); for (int i = 1; i <= n; i++) { a = l.at(i / (float) n); e.weiter(new Engine.Pt(a[0], a[1], a[2], 0, 0)); if (i % 8 == 0) e.zeigen(); } e.ende(); }
    static void trocken(int n) { for (int i = 0; i < n && d.nass != null && d.nass.nass; i++) d.nass.schritt(); d.trocknen(); }
    static T.F l(float x0, float y0, float x1, float y1, float p0, float p1) { return t -> new float[]{x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, p0 + (p1 - p0) * t}; }
    static int misch(int a, int b, float t) { int r = 0xFF; for (int s = 16; s >= 0; s -= 8) r = r << 8 | Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t); return r; }
    static void blatt(String t) { z = new Random(7); d = Doc.neu(W, H); d.titel = t; e = new Engine(d); }
    static void ebene(String n) { d.neueEbene(false); d.akt().name = n; }

    /** Bergsee bei Nacht: Himmel, Mond, Berge, Spiegelung, Baeume auf eigenen Ebenen. */
    static Doc see() {
        blatt("Bergsee bei Nacht"); d.akt().name = "Himmel";
        int[] f = {0xFF0A1450, 0xFF1B2F9E, 0xFF5B45C8, 0xFFB050D8, 0xFFF08AB4, 0xFFFFC9A0};
        for (int y = 0; y < H; y += 40) { float t = Math.min(.999f, y < 950 ? y / 950f : 1 - (y - 950) / 700f) * 5; int c = misch(f[(int) t], f[(int) t + 1], t % 1); for (int k = 0; k < 2; k++) zug(b("gouache", 130), c, l(-80, y + z.nextInt(24), W + 80, y + z.nextInt(24), 1, 1), 60); }
        for (int i = 0; i < 26; i++) { float y = 60 + z.nextInt(700), x = z.nextInt(W); zug(b("airbrush", 200), i % 2 == 0 ? 0xFFE9A8FF : 0xFF7FB8FF, l(x - 260, y + 40, x + 260, y - 30, .25f, .5f), 40); }
        ebene("Mond und Sterne");
        for (int i = 0; i < 170; i++) { float x = z.nextInt(W), y = z.nextInt(620); zug(b("tusche", 4 + z.nextInt(6)), 0xFFFFFFFF, l(x, y, x + 1, y, .9f, .9f), 2); }
        for (int i = 0; i < 5; i++) zug(b("airbrush", 420), 0xFFFFE9C8, l(1560, 330, 1570, 330, .8f, .8f), 20);
        zug(b("tusche", 190), 0xFFFFF6E0, l(1565, 330, 1566, 330, 1, 1), 3);
        int[] bf = {0xFF6A4FB8, 0xFF3D3494, 0xFF1C1F66};
        for (int k = 0; k < 3; k++) {
            ebene(k == 0 ? "Berge hinten" : k == 1 ? "Berge Mitte" : "Ufer");
            float basis = 760 + k * 85, hub = 300 - k * 85, a = z.nextFloat() * 9; float[] h = new float[W / 8 + 2];
            for (int i = 0; i < h.length; i++) { double x = i * 8 / 260.0 + a; h[i] = (float) (basis - hub * (.45 + .3 * Math.sin(x) + .18 * Math.sin(x * 2.3 + 1) + .07 * Math.sin(x * 7.1)) + z.nextInt(7)); }
            for (int i = 0; i < h.length; i++) zug(b("tusche", 14), bf[k], l(i * 8, h[i], i * 8, 985, 1, 1), 30);
            if (k == 0) for (int i = 0; i < h.length; i += 2) if (h[i] < 610) zug(b("kreide", 16), 0xFFF4E8FF, l(i * 8, h[i] + 6, i * 8 - 30, h[i] + 60 + z.nextInt(50), .9f, .1f), 14);
        }
        ebene("Wasser");
        for (int i = 0; i < 130; i++) { float y = 1000 + (float) Math.pow(z.nextFloat(), 1.4) * 580, x = z.nextInt(W), w = 90 + z.nextInt(300); zug(b("oel_trocken", 12 + (y - 1000) / 20), misch(0xFF3D3494, i % 3 == 0 ? 0xFFF08AB4 : 0xFF1B2F9E, z.nextFloat()), l(x - w, y, x + w, y, .5f, .7f), 40); }
        for (int i = 0; i < 46; i++) { float y = 1000 + i * 12, w = 30 + i * 2.2f + z.nextInt(50); zug(b("gouache", 9), 0xFFFFE9C8, l(1565 - w, y, 1565 + w, y, .4f, .8f), 20); }
        ebene("Bäume");
        for (int[] p : new int[][]{{120, 1420, 760}, {290, 1500, 620}, {30, 1530, 560}, {440, 1560, 400}, {2060, 1500, 700}, {1900, 1560, 480}}) {
            zug(b("tusche", 18), 0xFF070A2E, l(p[0], p[1], p[0], p[1] - p[2], 1, .2f), 30);
            for (float t = .04f; t < 1; t += .028f) for (int s = -1; s <= 1; s += 2) { float w = (1 - t * .5f - .5f) * p[2] * .42f + 14 * t + 4, y = p[1] - p[2] * (.97f - (1 - t) * 0) + p[2] * (t) * .9f; w = p[2] * .2f * t + 8; zug(b("tusche", 13), 0xFF070A2E, l(p[0], y, p[0] + s * (w + z.nextInt(20)), y + w * .35f + z.nextInt(12), 1, .15f), 14); }
        }
        for (int i = 0; i < W; i += 7) zug(b("tusche", 9), 0xFF070A2E, l(i, H + 5, i + z.nextInt(40) - 20, H - 40 - z.nextInt(70) - (float) Math.abs(i - W / 2) / 14, 1, .05f), 12);
        return d;
    }

    static final int[] AF = {0xFFE0357F, 0xFFFF7A3D, 0xFF8A3FE0, 0xFFFFC22E};
    /** Aquarellblumen, nass in nass. */
    static Doc blumen(boolean nass) {
        blatt("Mohn im Aquarell");
        for (int i = 0; i < 7; i++) { float x = 200 + i * 290, y = 1000 + z.nextInt(300); zug(b("aqua_nass", 190), i % 2 == 0 ? 0xFF8FD0B0 : 0xFFA8D8F0, l(x - 200, y, x + 200, y + 60, .25f, .35f), 40); }
        trocken(500);
        float[][] m = {{560, 520, 210}, {1120, 380, 250}, {1660, 560, 200}, {860, 860, 150}, {1420, 880, 160}};
        for (float[] p : m) { float x = p[0]; zug(b("aqua_lasur", 26), 0xFF2F7F4F, t -> new float[]{x + (float) Math.sin(t * 2.4) * 60, p[1] + p[2] * .6f + (H - p[1]) * t, .5f}, 60); }
        for (int i = 0; i < 9; i++) { float x = 300 + i * 200, y = 1200 + z.nextInt(200); zug(b("aqua_lasur", 60), i % 2 == 0 ? 0xFF3E9A5B : 0xFF1F6F6A, l(x, y + 160, x + 120 - z.nextInt(240), y - 120, .9f, .1f), 40); }
        trocken(500);
        for (int q = 0; q < m.length; q++) {
            float[] p = m[q];
            for (int k = 0; k < 6; k++) { double w = k * Math.PI / 3 + q; float r = p[2] * .55f, cx = p[0] + (float) Math.cos(w) * r, cy = p[1] + (float) Math.sin(w) * r * .8f; zug(b("aqua_nass", p[2] * .85f), AF[(q + k % 2) % 4], t -> new float[]{cx + (float) Math.cos(t * 6.3) * r * .35f, cy + (float) Math.sin(t * 6.3) * r * .3f, .7f}, 40); }
            zug(b("aqua_nass", p[2] * .3f), 0xFF3A1452, l(p[0] - 14, p[1], p[0] + 14, p[1] + 8, .9f, .9f), 16);
        }
        if (nass) { for (int i = 0; i < 70; i++) d.nass.schritt(); d.nass.zeichnen(); }
        trocken(900);
        for (float[] p : m) for (int k = 0; k < 16; k++) { double w = k * .3927; float r = p[2] * (.22f + z.nextFloat() * .12f); zug(b("tusche", 9), 0xFF2A0E3C, l(p[0], p[1], p[0] + (float) Math.cos(w) * r, p[1] + (float) Math.sin(w) * r, .2f, .9f), 12); }
        return d;
    }

    static void mandala(Engine e) {
        e.symmetrie = 8; Handbuch.e = e;
        int[] f = {0xFF1E6BFF, 0xFF38C6FF, 0xFFC77DFF, 0xFFB02BFF, 0xFFE0357F};
        for (int i = 0; i < 5; i++) { float r = 110 + i * 125; zug(b("tusche", 22 - i * 2), f[i], t -> new float[]{W / 2f + (float) Math.sin(t * .785 ) * r * (1 + .28f * (float) Math.sin(t * Math.PI)), H / 2f - (float) Math.cos(t * .785) * r * (1 + .28f * (float) Math.sin(t * Math.PI)), .3f + .7f * (float) Math.sin(t * Math.PI)}, 60); }
        for (int i = 0; i < 4; i++) { float r = 190 + i * 130; int k = i; zug(b("feder", 26), f[4 - i], t -> new float[]{W / 2f + (float) Math.sin(t * 6.28) * (24 + k * 9), H / 2f - r - (float) Math.cos(t * 6.28) * (44 + k * 8), .8f}, 60); }
        zug(b("airbrush", 150), 0xFFFFC22E, l(W / 2f, H / 2f - 60, W / 2f + 20, H / 2f - 60, .8f, .8f), 10);
        e.symmetrie = 0;
    }

    /** Bleistiftskizze: Kugel mit Schraffur und Schatten. */
    static Doc skizze() {
        blatt("Kugelstudie"); float cx = 1050, cy = 720, r = 400;
        for (int k = 0; k < 3; k++) { float o = k * 7; zug(b("bleistift", 7), 0xFF26242A, t -> new float[]{cx + (float) Math.cos(t * 6.5) * (r + o), cy + (float) Math.sin(t * 6.5) * (r - o), .5f}, 160); }
        for (int s = 0; s < 3; s++) for (float a = -.98f; a < 1; a += .022f) { float x = a * r * .7f, k = (float) Math.sqrt(1 - a * a) * r; double w = -.8 + s * .45; float von = s == 0 ? -.1f : s == 1 ? .25f : .5f; float c = (float) Math.cos(w), n = (float) Math.sin(w), q = a * r; zug(b("bleistift", 9), 0xFF26242A, l(cx + q * c - k * von * n, cy + q * n + k * von * c, cx + q * c - k * .97f * n, cy + q * n + k * .97f * c, .15f, .5f + s * .1f), 30); }
        for (int i = 0; i < 90; i++) { float y = cy + r * .93f + i * 1.7f; float w = 560 * (float) Math.sqrt(Math.max(0, 1 - Math.pow((i - 45) / 46.0, 2))); zug(b("kohle", 14), 0xFF26242A, l(cx + 130 - w, y, cx + 130 + w, y + 12, .5f, .1f), 30); }
        zug(b("bleistift", 8), 0xFF26242A, l(150, 1130, 2030, 1120, .5f, .3f), 80);
        return d;
    }

    // ---------- Graffiti ----------
    static float druck = .8f;
    /** Sprueht an einem Pfad entlang, jede Kontur in einem Zug. */
    static void entlang(Brush b, int f, Path p) {
        PathMeasure m = new PathMeasure(p, false); float[] q = new float[2];
        do { float n = m.getLength(); if (n < 12) continue; int k = (int) (n / 7) + 2; zug(b, f, t -> { m.getPosTan(n * t, q, null); return new float[]{q[0], q[1], druck}; }, k); } while (m.nextContour());
        d.trocknen();
    }
    /** Fuellt einen Pfad in Bahnen, mit der Auswahl als Schablone. */
    static void bahnen(Path form, Brush b, int f, float y0, float y1, float schritt) {
        d.auswahl(new Path(form)); RectF r = new RectF(); form.computeBounds(r, true);
        for (float y = y0; y <= y1; y += schritt) zug(b, f, l(r.left - 40, y, r.right + 40, y + z.nextInt(12), .85f, .9f), 90);
        d.trocknen(); d.auswahl(null);
    }
    static Path schrift(Context c, String t, float gr, float x, float y, float rund) {
        Paint p = new Paint(); p.setTypeface(Typeface.createFromAsset(c.getAssets(), "fonts/Exo2-800-italic.ttf")); p.setTextSize(gr); p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(rund); p.setStrokeJoin(Paint.Join.ROUND);
        Path a = new Path();
        for (int i = 0; i < t.length(); i++) {
            Path e = new Path(), g = new Path(); p.getTextPath(t, i, i + 1, 0, 0, e); p.getFillPath(e, g); g.op(g, new Path(), Path.Op.UNION);
            Matrix m = new Matrix(); m.setRotate((i % 2 == 0 ? -5 : 4), gr * .3f, -gr * .3f); m.postTranslate(x, y + (i % 2 == 0 ? 0 : -gr * .06f)); g.transform(m); a.addPath(g); x += p.measureText(t, i, i + 1) + rund * .42f;
        }
        return a;
    }
    /** Ein Piece auf der Ziegelwand: Wolke, 3D-Block, Fill-in, Outline, Glanzlichter. */
    static Doc piece(Context c) {
        z = new Random(5); d = Doc.neu(2560, 1440); d.titel = "Nachtschicht"; e = new Engine(d); Graffiti.Wand w = Graffiti.bauen(1, 2560, 1440);
        d.ebenen.get(0).bmp = w.farbe; d.ebenen.get(0).name = Graffiti.WAND; d.ebenen.add(new Layer(Graffiti.STRUKTUR, w.struktur));
        Path t = schrift(c, "NACHT", 560, 330, 910, 66), alle = new Path(); alle.op(t, new Path(), Path.Op.UNION);
        ebene("Wolke"); int[] wf = {0xFF2B1B6B, 0xFF6D28D9, 0xFF1D4ED8, 0xFF38BDF8};
        for (int i = 0; i < 34; i++) { double a = i * .185; float x = 1280 + (float) Math.cos(a) * 1010, y = 740 + (float) Math.sin(a) * 400, r = 90 + z.nextInt(60); int k = i; zug(b("g_nebel", 300), wf[k % 4], s -> new float[]{x + (float) Math.cos(s * 9) * r, y + (float) Math.sin(s * 9) * r * .7f, .9f}, 50); }
        for (int i = 0; i < 9; i++) zug(b("g_fat", 170), 0xFF2B1B6B, l(330, 430 + i * 85, 2230, 420 + i * 85, .9f, .9f), 90);
        ebene("3D-Block"); Path block = new Path();
        for (int i = 0; i <= 26; i++) { Path q = new Path(); alle.offset(i * 2.6f, i * 2.6f, q); block.op(q, Path.Op.UNION); }
        bahnen(block, b("g_standard", 70), 0xFF111216, 330, 1130, 34);
        ebene("Fill-in"); bahnen(alle, b("g_fat", 130), 0xFFFF3D94, 380, 1050, 52); bahnen(alle, b("g_nebel", 280), 0xFFFFE14A, 380, 520, 60); bahnen(alle, b("g_nebel", 220), 0xFFFF6A1F, 610, 680, 60); bahnen(alle, b("g_nebel", 260), 0xFF6D28D9, 960, 1080, 55);
        d.auswahl(new Path(alle)); for (int i = 0; i < 26; i++) { float x = 260 + z.nextInt(2050), y = 640 + z.nextInt(330), r = 8 + z.nextInt(26); zug(b("g_lack", 9), i % 3 == 0 ? 0xFFFFE14A : 0xFFFF9EC4, s -> new float[]{x + (float) Math.cos(s * 6.5) * r, y + (float) Math.sin(s * 6.5) * r, .8f}, 24); } d.trocknen(); d.auswahl(null);
        ebene("Outline"); druck = .9f; entlang(b("g_skinny", 26), 0xFF111216, t);
        Path rand = new Path(block); rand.op(alle, Path.Op.UNION); Paint p = new Paint(); p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(46); p.setStrokeJoin(Paint.Join.ROUND); Path aussen = new Path(); p.getFillPath(rand, aussen); aussen.op(new Path(), Path.Op.UNION); entlang(b("g_skinny", 20), 0xFF7DE8D8, aussen);
        ebene("Glanzlichter"); Path hell = new Path(), weg = new Path(); alle.offset(17, 19, hell); alle.offset(27, 31, weg); hell.op(weg, Path.Op.DIFFERENCE); hell.op(alle, Path.Op.INTERSECT); bahnen(hell, b("g_fat", 130), 0xFFF7F7F2, 380, 760, 50);
        for (float[] q : new float[][]{{330, 300}, {2260, 330}, {1390, 250}}) { for (int k = 0; k < 4; k++) { double a = k * Math.PI / 4; float r = k % 2 == 0 ? 62 : 26; zug(b("g_lack", 10), 0xFFF7F7F2, l(q[0] - (float) Math.cos(a) * r, q[1] - (float) Math.sin(a) * r, q[0] + (float) Math.cos(a) * r, q[1] + (float) Math.sin(a) * r, .5f, .5f), 16); } zug(b("g_nebel", 90), 0xFFF7F7F2, l(q[0], q[1], q[0] + 2, q[1], .8f, .8f), 10); }
        d.aktiv = 2; for (int i = 0; i < 5; i++) { float x = 520 + i * 370 + z.nextInt(60); for (int y = 1100; y > 700; y -= 6) if (d.akt().bmp.getPixel((int) x, y) >>> 24 > 200) { Brush q = b("g_standard", 34); q.farbmenge = 0; e.start(q, 0xFF111216, new Engine.Pt(x, y - 16, .9f, 0, 0)); for (int k = 0; k < 62; k++) e.zeit(.016f); e.ende(); d.trocknen(); break; } }
        d.allesUngueltig();
        return d;
    }
    static void bild(Bitmap b, String n) throws Exception { try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/shots/" + n + ".webp")) { assertTrue(b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 84, o)); } }

    /** Alle Dosen nebeneinander und die fuenf Waende. */
    static void tafeln(Context c) throws Exception {
        z = new Random(2); d = Doc.neu(1440, 1010); e = new Engine(d); Graffiti.Wand w = Graffiti.bauen(0, 1440, 1010); d.ebenen.get(0).bmp = w.farbe; d.ebenen.add(new Layer("s", w.struktur)); ebene("x");
        int[] f = {0xFF111216, 0xFFE4202C, 0xFFFF3D94, 0xFF1D4ED8, 0xFF6D28D9, 0xFF14B8A6, 0xFFF7F7F2}; int i = 0; Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(Typeface.createFromAsset(c.getAssets(), "fonts/Exo2-700-italic.ttf")); p.setTextSize(34); p.setColor(0xFF111216);
        for (Brush b : Brush.alle()) if (b.gruppe.equals("Graffiti")) { float y = 105 + i * 130; if (b.id.equals("g_nebel")) b.groesse = 130; zug(b, f[i++], t -> new float[]{420 + t * 640, y + (float) Math.sin(t * 9) * 22, .35f + .6f * (float) Math.sin(t * 3.14)}, 90); e.start(b, f[i - 1], new Engine.Pt(1180 + i % 4 * 62, y - 14, 1, 0, 0)); for (int k = 0; k < 75; k++) e.zeit(.016f); e.ende(); d.trocknen(); }
        Bitmap g = d.flach(true); Canvas k = new Canvas(g); i = 0; for (Brush b : Brush.alle()) if (b.gruppe.equals("Graffiti")) k.drawText(b.name, 60, 117 + 130 * i++, p); p.setTextSize(24); k.drawText("Strich", 690, 40, p); k.drawText("1 Sekunde gehalten", 1130, 40, p); bild(g, "graffiti-caps");
        g = Px.neu(1440, 330); k = new Canvas(g); k.drawColor(0xFF14151A); p.setColor(-1); p.setTextSize(27);
        for (i = 0; i < 5; i++) { w = Graffiti.bauen(i, 2176, 1600); Rect von = new Rect(0, 0, 1040, 1000), nach = new Rect(i * 288 + 6, 6, i * 288 + 282, 272); Paint q = new Paint(Paint.FILTER_BITMAP_FLAG); k.drawBitmap(w.farbe, von, nach, q); k.drawBitmap(w.struktur, von, nach, q); k.drawText(Graffiti.WAENDE[i], nach.left + 4, 312, p); }
        bild(g, "graffiti-waende");
    }

    @Test public void graffiti() throws Exception {
        Context c = app(); tafeln(c); sichern(c, piece(c), 9);
        Studio s = offen("w9"); s.graffiti(true); s.waehle(s.finde("g_skinny")); s.lw.farbe = 0xFFFF3D94; s.d.aktiv = 3; foto(s, "graffiti"); tafel(s, "graffiti", "graffiti-tafel");
        s = T.studio(new Intent().putExtra("kurs", 7)); final Studio k = s; s.graffiti(true); s.wand(0, false); T.warte(() -> k.hatWand()); s.lw.farbe = 0xFFE4202C; s.kurse.start(7); for (int i = 0; i < 5; i++) T.tipp(s, "Überspringen");
        e = s.lw.en; d = s.d; zug(b("g_skinny", 34), 0xFFE4202C, t -> new float[]{500 + t * 1100, 800 + (float) Math.sin(t * 14) * 190 * (1 - t * .5f), .75f}, 160); zug(b("g_skinny", 30), 0xFFE4202C, l(480, 1090, 1650, 1040, .9f, .4f), 90); for (float[] q : new float[][]{{640, 985}, {1010, 970}, {1330, 920}}) { e.start(b("g_skinny", 40), 0xFFE4202C, new Engine.Pt(q[0], q[1], .9f, 0, 0)); for (int i = 0; i < 70; i++) e.zeit(.016f); e.ende(); d.trocknen(); }
        foto(s, "graffiti-kurs");
    }

    static void sichern(Context c, Doc x, int nr) throws Exception { x.id = "w" + nr; Store.sichern(c, x); }

    static Studio offen(String id) throws Exception { Studio s = T.studio(new Intent().putExtra("id", id)); for (int i = 0; i < 400 && s.d == null; i++) { Thread.sleep(25); T.idle(); } assertNotNull(s.d); s.lw.einpassen(); return s; }
    static void tafel(Studio s, String n, String datei) throws Exception { s.tafel(n); foto(s, datei); s.schliessen(); }

    static void foto(Activity a, String n) throws Exception { foto(a, n, null); }
    /** Speichert den Bildschirm verkleinert als WebP im Handbuch, auf Wunsch mit einem Fenster davor. */
    static void foto(Activity a, String n, Dialog f) throws Exception {
        T.bilder(); View v = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); v.draw(c);
        if (f != null) { View w = f.getWindow().getDecorView(); float k = Math.min(1, (v.getHeight() - 60f) / w.getHeight()); c.drawColor(0x99000000); c.translate((v.getWidth() - w.getWidth() * k) / 2, (v.getHeight() - w.getHeight() * k) / 2); c.scale(k, k); w.draw(c); f.dismiss(); }
        try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/shots/" + n + ".webp")) { assertTrue(Bitmap.createScaledBitmap(b, 1440, 1440 * b.getHeight() / b.getWidth(), true).compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, o)); }
    }

    @Before public void ohneNetz() { Update.quelle = Idee.stelle = "http://127.0.0.1:1/"; Update.da = null; Update.lauf = Update.fehler = null; }

    static Context app() { Context c = RuntimeEnvironment.getApplication(); Pen.sp(c).edit().putBoolean("begruesst", true).putBoolean("eingerichtet", true).putBoolean("p.da", true).putBoolean("p.kal", true).putInt("p.stufen", 4096).putString("farben", "ffe0357f ffff7a3d ff8a3fe0 ffffc22e ff38c6ff ff1e6bff ff2f7f4f").putInt("farbe", 0xFFE0357F).putBoolean("kurs.0", true).putBoolean("kurs.1", true).commit(); return c; }

    @Test public void galerieUndStudio() throws Exception {
        Context c = app();
        blatt("Mandala"); mandala(e); sichern(c, d, 4); sichern(c, skizze(), 5); sichern(c, blumen(false), 6); sichern(c, see(), 7);
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); T.idle(); foto(g, "startseite"); T.tipp(g, "Menü"); foto(g, "startmenue"); g.onBackPressed();
        T.tipp(g, "Neues Bild"); foto(g, "neues-bild", ShadowDialog.getLatestDialog());
        Studio s = offen("w7"); s.lw.farbe = 0xFFE0357F; s.waehle(s.finde("bleistift")); foto(s, "studio");
        tafel(s, "ebenen", "ebenen"); tafel(s, "mehr", "menue"); tafel(s, "lernen", "hilfe"); tafel(s, "werkzeuge", "werkzeugmenue"); s.freieLeinwand(true); foto(s, "nur-leinwand"); s.freieLeinwand(false); tafel(s, "export", "speichern");
        s = offen("w6"); s.waehle(s.finde("aqua_nass")); tafel(s, "farbe", "farbe"); tafel(s, "pinsel", "pinsel");
        s.nimm(CanvasView.Werkzeug.AUSWAHL); s.lw.auswahlForm = CanvasView.Form.LASSO;
        Matrix m = s.lw.m; T.strich(s.lw, t -> { float[] p = {1120 + (float) Math.cos(t * 6.28) * 330, 390 + (float) Math.sin(t * 6.28) * 320}; m.mapPoints(p); return new float[]{p[0], p[1], .6f}; }, 60, 0, 0);
        assertNotNull(s.d.selPfad); foto(s, "auswahl");
        s.trafo(null, null); s.lw.trafo.rot = 14; s.lw.trafo.cx += 60; s.lw.trafo.sx = s.lw.trafo.sy = 1.12f; s.lw.invalidate(); foto(s, "transformieren");
        s = T.studio(new Intent()); mandala(s.lw.en); s.lw.en.symmetrie = 8; tafel(s, "hilfen", "symmetrie");
        s = T.studio(new Intent().putExtra("kurs", 2)); foto(s, "kurs");
    }

    @Test public void aquarell() throws Exception {
        app(); Studio s = T.studio(new Intent()); s.waehle(s.finde("aqua_nass")); blumen(true); s.setzen(d); s.lw.einpassen(); foto(s, "aquarell");
    }

    @Test public void stift() throws Exception {
        app(); Kalibrierung k = Robolectric.buildActivity(Kalibrierung.class).setup().get(); T.idle(); T.tipp(k, "Los geht's");
        for (int i = 0; i < 4; i++) T.strich(k.feld, T.linie(250, 150 + i * 190, 1800, 150 + i * 190, .05f, .85f), 150, .5f, 0);
        foto(k, "stift-messen"); T.tipp(k, "Weiter");
        float[][] p = {{.06f, .10f}, {.25f, .32f}, {.55f, .7f}};
        for (float[] q : p) { for (int i = 0; i < 5; i++) T.strich(k.feld, T.linie(200, 150 + i * 120, 1700, 150 + i * 120, q[0], q[1]), 40, .5f, 0); T.tipp(k, "Weiter"); }
        float w = k.feld.getWidth(), h = k.feld.getHeight(); for (float[] a : new float[][]{{.5f, .5f}, {.12f, .15f}, {.88f, .15f}, {.88f, .85f}, {.12f, .85f}}) T.strich(k.feld, T.linie(a[0] * w, a[1] * h, a[0] * w, a[1] * h, .3f, .3f), 1, .5f, 0); T.tipp(k, "Weiter");
        T.strich(k.feld, T.linie(200, 200, 1500, 200, .4f, .5f), 60, .5f, 0); for (int i = 0; i < 4; i++) T.strich(k.feld, T.linie(200, 400 + i * 60, 1500, 400 + i * 60, .4f, .5f), 60, 1.05f, 0); T.tipp(k, "Weiter");
        foto(k, "stift-tasten"); T.tipp(k, "Weiter"); T.idle();
        for (int i = 0; i < 5; i++) T.strich(k.feld, T.linie(80, 130 + i * 150, 850, 150 + i * 150, .05f, .3f + i * .1f), 100, .5f, 0); foto(k, "stift-kurve");
    }

    @Test public void drucken() throws Exception {
        Context c = app(); sichern(c, see(), 7); Drucken p = Druck.menue(offen("w7")); foto(p, "drucken"); p.finish();
        d = Doc.neu(800, 480); d.titel = "Etikett"; e = new Engine(d); int s = 0xFF1D1B1A;
        for (int k = 0; k < 6; k++) { double w = k * Math.PI / 3; zug(b("tusche", 16), s, t -> new float[]{190 + (float) (Math.cos(w) * 80 + Math.cos(t * 6.5) * 52), 210 + (float) (Math.sin(w) * 80 + Math.sin(t * 6.5) * 52), .6f}, 60); }
        zug(b("tusche", 46), s, l(188, 210, 192, 210, 1, 1), 4); zug(b("feder", 20), s, t -> new float[]{390 + t * 330, 250 - (float) Math.sin(t * 25) * 70 * (1 - t * .5f), .8f}, 160); zug(b("airbrush", 130), s, l(360, 390, 740, 390, .3f, .5f), 60);
        sichern(c, d, 8); p = Druck.menue(offen("w8")); foto(p, "drucken-thermo");
    }

    @Test public void einstellungen() throws Exception {
        app(); for (String n : new String[]{"optik", "stift", "maus"}) { Einstellungen x = Robolectric.buildActivity(Einstellungen.class, new Intent().putExtra("seite", n)).setup().get(); foto(x, "einstellungen-" + n); }
    }

    @Test public void signatur() throws Exception {
        Context c = app(); Pen.sp(c).edit().putString("sig.name", "Tafkardarso").commit();
        foto(Robolectric.buildActivity(Einstellungen.class, new Intent().putExtra("seite", "signatur")).setup().get(), "signatur");
        foto(Siegel.zeige(Siegel.datei(see(), Export.Fmt.JPG, true, new Signatur("Tafkardarso", "Bergsee bei Nacht")), "image/jpeg"), "pruefen");
    }

    @Test public void bedienarten() throws Exception {
        Context c = app(); sichern(c, see(), 7);
        for (int i = 1; i < Optik.STILE.length; i++) {
            Optik.stil(c, i); Studio s = offen("w7"); s.waehle(s.finde("bleistift")); s.farbe(0xFFE0357F, true); T.idle(); if (i == Optik.KLAR) s.tafel("pinsel"); foto(s, "bedienart-" + Optik.STILE[i].toLowerCase(Locale.ROOT)); s.finish();
        }
        Optik.stil(c, 0);
    }

    @Test public void updateUndIdee() throws Exception {
        Context c = app(); sichern(c, skizze(), 5);
        Update.da = new Update.Stand(new org.json.JSONObject().put("versionCode", 99).put("versionName", "2.0").put("sha256", "").put("groesse", 1).put("apk", "").put("neu", "• Hier steht, was die neue Version bringt\n• Verbesserungen und behobene Fehler"));
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); foto(g, "update"); Update.da = null;
        Pen.sp(c).edit().putString("idee.titel", "Eigene Farbpaletten speichern").putString("idee.text", "Dann habe ich die Farben für ein Bild immer beisammen.").commit();
        g = Robolectric.buildActivity(Galerie.class).setup().get(); T.idle(); Idee.zeigen(g, new Ui(g)); foto(g, "idee", ShadowDialog.getLatestDialog());
    }
}

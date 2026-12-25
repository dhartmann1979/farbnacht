package de.tafkardarso.farbnacht;
import android.content.Intent; import android.graphics.*; import android.view.*;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*; import java.util.zip.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Rechenkern: Ebenen, Aquarell, Schnappschuss zum Speichern, Eingabe. Jeder Test steht fuer einen behobenen Fehler. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Kern {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    static Brush brush(String id) { for (Brush b : Brush.alle()) if (b.id.equals(id)) return b; throw new AssertionError(id); }
    static void zug(Doc d, Engine e, Brush b, int f, float x0, float y0, float x1, float y1) {
        e.start(b, f, new Engine.Pt(x0, y0, .7f, 0, 0));
        for (int i = 1; i <= 40; i++) { e.weiter(new Engine.Pt(x0 + (x1 - x0) * i / 40, y0 + (y1 - y0) * i / 40, .7f, 0, 0)); if (i % 4 == 0) e.zeigen(); }
        e.ende();
    }
    /** Groesste Abweichung eines Farbkanals. */
    static int abstand(Bitmap a, Bitmap b) {
        int n = a.getWidth() * a.getHeight(), m = 0; int[] p = new int[n], q = new int[n]; a.getPixels(p, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight()); b.getPixels(q, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight());
        for (int i = 0; i < n; i++) for (int s = 0; s < 32; s += 8) m = Math.max(m, Math.abs((p[i] >> s & 255) - (q[i] >> s & 255)));
        return m;
    }
    static Bitmap schirm(Doc d) {
        d.auffrischen(); Bitmap b = Px.neu(d.w, d.h); Canvas c = new Canvas(b);
        for (int i = 0; i < d.kachel.length; i++) c.drawBitmap(d.kachel[i], i % d.kx * Doc.TS, i / d.kx * Doc.TS, null);
        return b;
    }

    @Test public void vektorPinselInDerTafel() throws Exception {
        Studio s = T.studio(new Intent()); s.waehle(s.finde("v_liner")); s.tafel("pinsel");
        for (String id : new String[]{"v_liner", "v_kontur"}) assertTrue(T.summe(Studio.probe(s.finde(id).kopie(), false)) > 0);
        s.schliessen(); T.strich(s.lw, T.linie(500, 500, 1300, 700, .1f, 1), 80, 0, 0); s.tafel("pinsel"); T.shot(s, "60-vektor");
    }

    /** Die Anzeige (mit Zwischenspeicher fuer untere Ebenen) zeigt immer dasselbe wie die volle Berechnung. */
    @Test public void anzeigeGleichFlach() {
        Doc d = Doc.neu(700, 600); Engine e = new Engine(d); Brush t = brush("tusche"); t.groesse = 60;
        for (int i = 0; i < 6; i++) { if (i > 0) d.neueEbene(i == 4); zug(d, e, i == 4 ? brush("v_liner") : t, 0xFF204060 + i * 0x1A2208, 40, 60 + i * 80, 650, 90 + i * 70); }
        d.ebenen.get(1).modus = 1; d.ebenen.get(2).deckkraft = .6f; d.ebenen.get(3).schnitt = true; d.allesUngueltig();
        for (int a : new int[]{3, 5, 2, 0, 4}) {
            d.aktiv = a; assertTrue("Ebene " + a, schirm(d).sameAs(d.flach(true)));
            Brush b = a == 4 ? brush("v_liner") : t;
            zug(d, e, b, 0xFFC1121F, 100, 500, 600, 100); assertTrue("nach Strich " + a, schirm(d).sameAs(d.flach(true)));
            zug(d, e, brush("radierer"), 0, 100, 100, 600, 500); assertTrue("nach Radierer " + a, schirm(d).sameAs(d.flach(true)));
            d.undo(); assertTrue("nach Undo " + a, schirm(d).sameAs(d.flach(true)));
        }
    }

    /** Weitermalen nach Beginn des Speicherns darf nicht in der Datei landen. */
    @Test public void schnappschussBleibtStehen() throws Exception {
        Doc d = Doc.neu(500, 400); Engine e = new Engine(d); Brush t = brush("tusche");
        zug(d, e, t, 0xFF1E6BFF, 50, 50, 450, 300); d.neueEbene(true); zug(d, e, brush("v_liner"), 0xFFC1121F, 50, 300, 450, 60); d.neueEbene(false); zug(d, e, t, 0xFF000000, 20, 200, 480, 200);
        for (boolean gleich : new boolean[]{true, false}) {
            Bitmap vorher = d.flach(true); Doc s = d.schnappschuss(gleich); int n = d.rueck.size();
            for (int i = 0; i < 3; i++) { d.trocknen(); d.aktiv = i; zug(d, e, i == 1 ? brush("v_liner") : t, 0xFFFFD21E, 50, 100 + 40 * i, 450, 350); }
            while (d.rueck.size() > n - 2) d.undo();
            assertFalse(vorher.sameAs(d.flach(true))); assertTrue(vorher.sameAs(s.flach(true)));
            ByteArrayOutputStream o = new ByteArrayOutputStream(); Store.ora(s, s.flach(true), o); s.freigeben(); assertTrue(Layer.GEFROREN.isEmpty());
            File f = File.createTempFile("schnapp", ".ora"); try (OutputStream q = new FileOutputStream(f)) { o.writeTo(q); }
            assertTrue(vorher.sameAs(Store.laden(f).flach(true)));
            while (d.redo()) { }
        }
    }

    /** Export im Hintergrund, waehrend gemalt wird: frueher scheiterte er am umgeschalteten Bild oder vertauschten Fuellmethoden. */
    @Test public void exportBeimMalen() throws Exception {
        Doc d = Doc.neu(900, 700); Engine e = new Engine(d); Brush t = brush("tusche"); t.groesse = 90;
        for (int i = 0; i < 4; i++) { if (i > 0) d.neueEbene(false); zug(d, e, t, 0xFF3060A0 + i * 0x102030, 50, 100 + 120 * i, 850, 150 + 100 * i); d.akt().modus = i; d.akt().deckkraft = 1 - i * .15f; }
        d.allesUngueltig();
        Bitmap soll = d.flach(true); Throwable[] fehler = new Throwable[1]; boolean[] gleich = {true}, fertig = {false};
        Doc s = d.schnappschuss(true);
        Thread h = new Thread(() -> { try { for (int i = 0; i < 6; i++) { gleich[0] &= soll.sameAs(s.flach(true)); Export.schreiben(s, Export.Fmt.ORA, true, new ByteArrayOutputStream()); } } catch (Throwable x) { fehler[0] = x; } fertig[0] = true; });
        h.start(); int n = 0;
        while (h.isAlive() && n < 4000) { d.aktiv = n % 4; zug(d, e, t, 0xFF000000 | n * 999, 50, n * 37 % 700, 850, n * 91 % 700); d.auffrischen(); n++; }
        h.join(); s.freigeben(); if (fehler[0] != null) throw new AssertionError(fehler[0]); assertTrue(gleich[0]); assertTrue(n > 1);
    }

    @Test public void vereinenAendertDasBildNicht() {
        for (int fall = 0; fall < 4; fall++) {
            Doc d = Doc.neu(300, 300); d.ebenen.clear(); int[] f = {0xFF1E6BFF, 0xFFFFD21E, 0xFFC1121F}; Rect[] r = {new Rect(50, 50, 200, 200), new Rect(20, 20, 120, 120), new Rect(80, 80, 280, 280)};
            for (int i = 0; i < 3; i++) { Layer l = new Layer("E" + i, Px.neu(300, 300)); Paint p = new Paint(); p.setColor(f[i]); new Canvas(l.bmp).drawRect(r[i], p); d.ebenen.add(l); }
            d.ebenen.get(1).schnitt = (fall & 1) > 0; d.ebenen.get(2).schnitt = (fall & 2) > 0; d.aktiv = 2;
            Bitmap b = d.flach(true); assertTrue(d.vereinen()); assertTrue("Fall " + fall, b.sameAs(d.flach(true)));
        }
        Doc d = Doc.neu(300, 300); Engine e = new Engine(d); d.akt().vec = new ArrayList<>(); zug(d, e, brush("v_liner"), 0xFF1E6BFF, 20, 20, 280, 280); d.akt().deckkraft = .5f; d.neueEbene(true); zug(d, e, brush("v_liner"), 0xFFC1121F, 20, 150, 280, 150);
        Bitmap b = d.flach(true); assertTrue(d.vereinen()); assertTrue("Vektor mit Deckkraft", abstand(b, d.flach(true)) <= 2);
        d.neueEbene(false); d.akt().sichtbar = false; int n = d.ebenen.size(); assertFalse(d.vereinen()); assertEquals(n, d.ebenen.size());
    }

    @Test public void aquarellZuruecknehmen() {
        Doc d = Doc.neu(1280, 960); Engine e = new Engine(d); Brush b = brush("aqua_nass");
        zug(d, e, b, 0xFF1E6BFF, 200, 200, 700, 400); for (int i = 0; i < 25; i++) d.nass.schritt(); d.nass.zeichnen();
        Bitmap eins = d.flach(true); assertTrue(schirm(d).sameAs(eins));
        zug(d, e, b, 0xFFC1121F, 300, 600, 1000, 300); for (int i = 0; i < 40; i++) { d.nass.schritt(); d.nass.strichZeichnen(); assertTrue(i % 10 > 0 || schirm(d).sameAs(d.flach(true))); }
        assertFalse(eins.sameAs(d.flach(true))); assertTrue(d.undo()); assertTrue("Undo", eins.sameAs(d.flach(true))); assertTrue(d.nass.nass);
        int n = 0; while (d.nass.nass && n++ < 3000) { d.nass.schritt(); d.nass.strichZeichnen(); } assertFalse(d.nass.nass);
        Bitmap teil = d.flach(true); d.nass.zeichnen(); assertTrue("Teilzeichnen vollstaendig", teil.sameAs(d.flach(true)));
        assertTrue(d.undo()); assertNull(d.nass);
    }

    @Test public void trocknenMittenImStrich() {
        Doc d = Doc.neu(400, 300); Engine e = new Engine(d); e.start(brush("aqua_nass"), 0xFF1E6BFF, new Engine.Pt(50, 50, .5f, 0, 0));
        for (int i = 0; i < 40; i++) { if (i == 20) d.trocknen(); e.weiter(new Engine.Pt(50 + i * 7, 50 + i * 5, .5f, 0, 0)); e.zeigen(); } e.ende(); d.trocknen(); assertTrue(T.summe(d.akt().bmp) > 0);
    }

    @Test public void federSpiegeltDenWinkel() {
        Doc d = Doc.neu(400, 400); Engine e = new Engine(d); Brush b = brush("feder"); b.glatt = 0; e.symmetrie = 1; zug(d, e, b, 0xFF000000, 60, 60, 160, 340);
        Bitmap o = d.akt().bmp; Matrix m = new Matrix(); m.setScale(-1, 1); Bitmap s = Bitmap.createBitmap(o, 0, 0, 400, 400, m, false); int[] p = new int[160000], q = new int[160000]; o.getPixels(p, 0, 400, 0, 0, 400, 400); s.getPixels(q, 0, 400, 0, 0, 400, 400);
        long ab = 0, su = 0; for (int i = 0; i < p.length; i++) { ab += Math.abs((p[i] >>> 24) - (q[i] >>> 24)); su += p[i] >>> 24; } assertTrue(ab + " von " + su, ab < su / 200);
    }

    static MotionEvent zwei(int act, float x, float y, float dx) {
        MotionEvent.PointerProperties[] pp = {new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()}; MotionEvent.PointerCoords[] c = {new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()};
        for (int i = 0; i < 2; i++) { pp[i].id = i; pp[i].toolType = 1; c[i].x = x + i * dx; c[i].y = y; c[i].pressure = 1; }
        T.t += 5; return MotionEvent.obtain(1000, T.t, act, 2, pp, c, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    }

    @Test public void zoomenFuelltNichtUndPipetteBleibtAn() {
        Studio s = T.studio(new Intent()); CanvasView v = s.lw; T.t += 5000;
        s.nimm(CanvasView.Werkzeug.FUELLEN); v.dispatchTouchEvent(T.ev(0, 700, 700, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(zwei(5 | 1 << 8, 700, 700, 300)); v.dispatchTouchEvent(zwei(2, 700, 700, 420)); v.dispatchTouchEvent(zwei(6 | 1 << 8, 700, 700, 420)); v.dispatchTouchEvent(T.ev(1, 700, 700, 1, 0, 0, 1, 0)); T.idle();
        assertTrue("Zoomen hat gefuellt", s.d.rueck.isEmpty()); v.einpassen();
        v.dispatchTouchEvent(T.ev(0, 700, 700, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(T.ev(1, 700, 700, 1, 0, 0, 1, 0)); assertEquals(1, s.d.rueck.size());
        v.farbe = 0xFF123456; s.nimm(CanvasView.Werkzeug.PIPETTE); v.m.setTranslate(300, 200); v.m.invert(v.inv);
        v.dispatchTouchEvent(T.ev(0, 100, 100, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(T.ev(2, 800, 800, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(T.ev(1, 800, 800, 1, 0, 0, 1, 0)); T.idle(); assertEquals(0xFF1E6BFF, v.farbe);
    }

    @Test public void oraMitGruppen() throws Exception {
        File f = File.createTempFile("gruppe", ".ora"); Bitmap b = Px.neu(10, 10); b.eraseColor(0xFFFF0000);
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            z.putNextEntry(new ZipEntry("stack.xml")); z.write(("<image w=\"100\" h=\"80\"><stack><layer name=\"oben\" src=\"a.png\" x=\"1\"/><stack x=\"20\" y=\"30\" opacity=\"0.5\"><layer name=\"innen\" src=\"a.png\" x=\"5\" y=\"5\" opacity=\"0.5\"/></stack><stack visibility=\"hidden\"><layer name=\"weg\" src=\"a.png\"/></stack><layer name=\"unten\" src=\"a.png\"/></stack></image>").getBytes(StandardCharsets.UTF_8)); z.closeEntry();
            z.putNextEntry(new ZipEntry("a.png")); b.compress(Bitmap.CompressFormat.PNG, 100, z); z.closeEntry();
        }
        Doc d = Store.laden(f); assertEquals(4, d.ebenen.size()); Layer i = d.ebenen.get(2); assertEquals("innen", i.name); assertEquals(.25f, i.deckkraft, .001f); assertEquals(0, i.bmp.getPixel(24, 35)); assertEquals(0xFFFF0000, i.bmp.getPixel(25, 35)); assertFalse(d.ebenen.get(1).sichtbar); assertTrue(d.ebenen.get(3).sichtbar);
    }

    static <V extends View> List<V> alle(View v, Class<V> k, List<V> l) { if (k.isInstance(v)) l.add(k.cast(v)); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) alle(((ViewGroup) v).getChildAt(i), k, l); return l; }
    static Ui.Bahn regler(Studio s, String name) { for (Ui.Bahn b : alle(s.getWindow().getDecorView(), Ui.Bahn.class, new ArrayList<>())) if (name.contentEquals(b.getContentDescription() == null ? "" : b.getContentDescription())) return b; throw new AssertionError(name); }

    /** Die Tafel bleibt nach einem Strich stehen. Deckkraft zuruecknehmen darf den Strich nicht mitnehmen, die Bilder muessen trotzdem stimmen. */
    @Test public void ebenentafelNachVektorstrich() throws Exception {
        Studio s = T.studio(new Intent()); s.waehle(s.finde("v_liner")); T.strich(s.lw, T.linie(300, 500, 900, 700, .3f, 1), 40, 0, 0); s.tafel("ebenen"); T.idle();
        Ui.Bahn b = regler(s, "Deckkraft"); T.strich(s.lw, T.linie(300, 700, 900, 900, .3f, 1), 40, 0, 0); int n = s.d.akt().vec.size(); assertEquals(2, n);
        assertSame("Tafel wurde ohne Grund neu gebaut", b, regler(s, "Deckkraft"));
        b.c.accept(.7f); b.c.accept(.4f); b.fertig.run(); T.idle(); assertEquals(.4f, s.d.akt().deckkraft, .001f); s.d.undo(); assertEquals(1, s.d.akt().deckkraft, .001f); assertEquals(n, s.d.akt().vec.size());
        s.zustand(); T.idle(); s.d.undo(); assertEquals(1, s.d.akt().vec.size());
        // Wird etwas an den Ebenen geaendert, baut sich die Tafel neu
        b = regler(s, "Deckkraft"); s.d.neueEbene(false); s.zustand(); T.idle(); assertNotSame(b, regler(s, "Deckkraft"));
    }

    /** Nimmt Android dem Regler den Finger weg, muss er trotzdem abschliessen. */
    @Test public void reglerAbgebrochen() {
        Ui.Bahn b = new Ui.Bahn(RuntimeEnvironment.getApplication(), false, 0, 1, .5f, false, 2); b.layout(0, 0, 400, 80); new android.widget.FrameLayout(RuntimeEnvironment.getApplication()).addView(b);
        int[] n = new int[2]; b.c = x -> n[0]++; b.fertig = () -> n[1]++;
        b.onTouchEvent(T.ev(0, 100, 40, 1, 0, 0, 1, 0)); b.onTouchEvent(T.ev(2, 200, 40, 1, 0, 0, 1, 0)); b.onTouchEvent(T.ev(3, 200, 40, 1, 0, 0, 1, 0)); assertTrue(n[0] > 0); assertEquals(1, n[1]);
        b.onTouchEvent(T.ev(0, 100, 40, 1, 0, 0, 1, 0)); b.onTouchEvent(T.ev(3, 100, 40, 1, 0, 0, 1, 0)); assertEquals("nur angetippt", 1, n[1]);
    }

    /** Manche Speicherorte lehnen das Schreibformat wt ab. Der Export probiert dann die anderen, wie das Sichern in Drive. */
    @Test public void exportAnZiel() throws Exception {
        T.Ablage.ziel = File.createTempFile("export", ".png"); T.Ablage.aus = false; T.Ablage.modi.clear(); Robolectric.setupContentProvider(T.Ablage.class, "probe.ablage");
        Studio s = T.studio(new Intent().putExtra("w", 300).putExtra("h", 200)); s.exportieren(Export.Fmt.PNG, true);
        org.robolectric.shadows.ShadowActivity.IntentForResult f = Shadows.shadowOf(s).getNextStartedActivityForResult();
        Shadows.shadowOf(s).receiveResult(f.intent, android.app.Activity.RESULT_OK, new Intent().setData(android.net.Uri.parse("content://probe.ablage/1")));
        T.warte(() -> T.Ablage.ziel.length() > 0); Store.HG.submit(() -> { }).get(); T.idle(); assertEquals("rwt", T.Ablage.modi.get(1)); Bitmap b = BitmapFactory.decodeFile(T.Ablage.ziel.getPath()); assertEquals(300, b.getWidth());
    }

    /** Eine unlesbare Datei darf keinen Rest im Zwischenspeicher lassen. */
    @Test public void kaputterImport() throws Exception {
        File leer = File.createTempFile("leer", ".ora"); Studio s = T.studio(new Intent().setData(android.net.Uri.fromFile(leer)));
        T.warte(() -> { Store.HG.submit(() -> { }).get(); return true; }); assertNull(s.d); assertFalse(new File(s.getCacheDir(), "import.tmp").exists());
    }

    /** Verteiltes Arbeiten: Reihenfolge bleibt, ein Fehler kommt an und danach laeuft nichts mehr. */
    @Test public void verteilt() throws Exception {
        List<Integer> l = new ArrayList<>(); Strom.<Integer>verteilt(40, i -> { android.os.SystemClock.sleep(0); try { Thread.sleep((i * 7) % 5); } catch (InterruptedException e) { throw new IOException(e); } return i; }, (i, x) -> { assertEquals(i, (int) x); l.add(x); }); assertEquals(40, l.size());
        java.util.concurrent.atomic.AtomicInteger an = new java.util.concurrent.atomic.AtomicInteger();
        try { Strom.<Integer>verteilt(40, i -> { an.incrementAndGet(); try { if (i == 3) throw new IOException("drei"); Thread.sleep(5); return i; } catch (InterruptedException e) { return 0; } finally { an.decrementAndGet(); } }, (i, x) -> { }); fail(); } catch (IOException e) { assertEquals("drei", e.getMessage()); }
        assertEquals(0, an.get());
    }

    @Test public void tempo() {
        Doc d = Doc.neu(2176, 1600); Engine e = new Engine(d); Brush t = brush("tusche"), o = brush("oel_satt"), q = brush("aqua_nass"); t.groesse = 120; o.groesse = 120;
        for (int i = 0; i < 12; i++) { if (i > 0) d.neueEbene(false); zug(d, e, t, 0xFF204060 + i * 9999, 100, 100 + i * 100, 2000, 150 + i * 90); d.akt().modus = i % 4; } d.allesUngueltig(); d.auffrischen();
        for (int r = 0; r < 3; r++) for (Brush b : new Brush[]{t, o}) {
            long a = 0, m = 0; e.start(b, 0xFFC1121F, new Engine.Pt(100, 300, .7f, 0, 0));
            for (int i = 1; i <= 200; i++) { long x = System.nanoTime(); e.weiter(new Engine.Pt(100 + i * 9, 300 + i * 4, .7f, 0, 0)); e.zeigen(); long y = System.nanoTime(); d.auffrischen(); a += y - x; m += System.nanoTime() - y; } e.ende();
            if (r == 2) System.out.printf("TEMPO 12 Ebenen %s: Strich %.2f ms, Anzeige %.2f ms je Bild%n", b.id, a / 200e6, m / 200e6);
        }
        d = Doc.neu(2176, 1600); e = new Engine(d); q.groesse = 200; for (int j = 0; j < 8; j++) zug(d, e, q, 0xFF1E6BFF, 150, 200 + j * 160, 2000, 200 + j * 160);
        long s = 0, z = 0, k = 0; for (int i = 0; i < 90; i++) { long x = System.nanoTime(); d.nass.schritt(); long y = System.nanoTime(); d.nass.strichZeichnen(); long w = System.nanoTime(); d.auffrischen(); if (i >= 30) { s += y - x; z += w - y; k += System.nanoTime() - w; } }
        System.out.printf("TEMPO Aquarell ganzes Blatt: Rechnen %.2f, Zeichnen %.2f, Anzeige %.2f ms je Bild%n", s / 60e6, z / 60e6, k / 60e6);
        long x = System.nanoTime(); for (int i = 0; i < 4; i++) d.nass.merken(); System.out.printf("TEMPO Aquarell merken %.2f ms%n", (System.nanoTime() - x) / 4e6);
        d = Doc.neu(2176, 1600); e = new Engine(d); q.groesse = 60; zug(d, e, q, 0xFF1E6BFF, 100, 100, 2100, 1500); d.nass.zeichnen(); while (d.nass.nass) d.nass.schritt(); zug(d, e, q, 0xFF1E6BFF, 300, 1200, 500, 1300); s = 0; for (int i = 0; i < 90; i++) { x = System.nanoTime(); d.nass.schritt(); d.nass.strichZeichnen(); d.auffrischen(); if (i >= 30) s += System.nanoTime() - x; } System.out.printf("TEMPO kleiner nasser Tupfer auf getrocknetem Strich: %.2f ms je Bild%n", s / 60e6);
    }
}

package de.tafkardarso.farbnacht;
import android.content.*; import android.view.*;
import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*;
import org.robolectric.android.controller.*;
import static org.junit.Assert.*;

/** Bedienarten: Umschalten, Merken, Erreichbarkeit aller Werkzeuge, Pucks, feste Tafeln und Gesten. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Stile {
    @Before public void nativ() throws Exception { T.nativ(); }
    @After public void zurueck() { Context c = RuntimeEnvironment.getApplication(); Pen.sp(c).edit().clear().commit(); Optik.laden(c); Optik.stand++; }

    private static Studio atelier(int stil) { Optik.stil(RuntimeEnvironment.getApplication(), stil); return T.studio(new Intent()); }
    private static View da(Studio s, String n) { View v = T.finde(s.wurzel, n); assertNotNull(Optik.STILE[Optik.stil] + ": " + n, v); return v; }

    /** Jede Bedienart muss alles koennen: malen, jede Tafel, Rueckgaengig, jeder Kursschritt findet seinen Knopf. */
    private static void rundgang(String bild) throws Exception {
        for (int i = 0; i < Optik.STILE.length; i++) {
            Studio s = atelier(i); CanvasView v = s.lw;
            s.waehle(s.finde("gouache")); v.farbe = 0xFFE07A5F;
            float w = v.getWidth(), h = v.getHeight();
            T.strich(v, T.linie(w * .35f, h * .4f, w * .6f, h * .5f, .3f, 1), 60, 0, 0);
            assertFalse(s.d.rueck.isEmpty()); T.bilder(); T.shot(s, bild + i);
            for (String n : new String[]{"Pinsel", "Radierer", "Wischer"}) T.tipp(s, n);
            assertEquals("Wischer", v.pinsel.gruppe);
            da(s, "Rückgängig"); da(s, "Wiederholen"); da(s, "Menü"); da(s, "Ebenen"); T.tipp(s, "Auswahl"); assertEquals(CanvasView.Werkzeug.AUSWAHL, v.werkzeug); s.waehle(s.finde("tusche"));
            s.schliessen();
            for (String t : new String[]{"pinsel", "werkzeuge", "farbe", "ebenen", "hilfen", "export", "lernen", "mehr", "graffiti"}) { s.tafel(t); T.idle(); if (t.equals("farbe") || t.equals("pinsel")) { T.bilder(); T.shot(s, bild + i + "-" + t); } if (s.offen != null) s.schliessen(); }
            s.tafel("mehr"); if (!s.hat("export")) { T.tipp(s, "Speichern und teilen"); assertEquals("export", s.offen); } s.schliessen();
            for (String[][] k : Kurse.ALLE) for (int n = 1; n < k.length; n++) if (!k[n][2].isEmpty()) assertNotNull(Optik.STILE[i] + " " + k[n][2], s.marke(k[n][2]));
            // Nur Leinwand raeumt alles weg und bringt alles wieder
            s.freieLeinwand(true); assertEquals(0, v.randL + v.randO + v.randR + v.randU); T.shot(s, bild + i + "-frei"); s.freieLeinwand(false); assertTrue(v.randO > 0);
            // Das eingepasste Blatt liegt frei zwischen allen Leisten
            float[] e = {0, 0, s.d.w, s.d.h}; v.m.mapPoints(e);
            assertTrue(e[0] >= v.randL && e[1] >= v.randO && e[2] <= w - v.randR && e[3] <= h - v.randU);
        }
    }
    @Test public void stileTablet() throws Exception { rundgang("a0"); }
    @Test @Config(qualifiers = "w360dp-h780dp-port-xxhdpi") public void stileHandy() throws Exception { rundgang("a1"); }
    @Test @Config(qualifiers = "w800dp-h600dp-land-hdpi") public void stileKlein() throws Exception { rundgang("a2"); }

    @Test public void stileMerken() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Optik.laden(c);
        Optik.setze(c, "o.welt", 2); Optik.setze(c, "o.namen", false);
        Einstellungen e = T.seite("optik"); T.tipp(e, "Klar"); assertEquals(Optik.KLAR, Optik.stil); assertEquals(1, Optik.welt); assertTrue(Optik.kneifen); assertEquals(1, Optik.ecken); T.shot(e, "a3-klar");
        T.tipp(e, "Glut"); T.tipp(e, "Skizzenbuch"); assertTrue(Optik.ziehen); assertEquals(0, Optik.akzent); T.shot(e, "a3-skizze");
        T.tipp(e, "Farbnacht"); // die Bedienart steht vor der gleichnamigen Farbwelt
        assertEquals(Optik.EIGEN, Optik.stil); assertEquals(2, Optik.welt); assertFalse(Optik.namen); assertFalse(Optik.ziehen);
        T.tipp(e, "Klar"); assertEquals(1, Optik.akzent);
    }
    @Test @Config(qualifiers = "w360dp-h780dp-port-xxhdpi") public void stileEinstellungenHandy() throws Exception { Einstellungen e = T.seite("optik"); T.shot(e, "a4-handy"); T.tipp(e, "Daumen"); T.shot(e, "a4-handy-daumen"); }

    @Test public void stilWechselImAtelier() throws Exception {
        ActivityController<Studio> c = Robolectric.buildActivity(Studio.class, new Intent()); c.setup(); T.idle(); Studio s = c.get();
        T.strich(s.lw, T.linie(700, 500, 1200, 600, .3f, 1), 40, 0, 0); int n = s.d.rueck.size(); s.tafel("farbe");
        for (int i : new int[]{1, 2, 3, 4, 0}) { c.pause(); Optik.stil(s, i); c.resume(); T.idle(); assertEquals(n, s.d.rueck.size()); assertNotNull(s.farbknopf.getParent()); }
        for (int i : new int[]{1, 2, 3, 4}) { c.pause(); Optik.stil(s, i); Optik.setze(s, "linkshand", true); c.resume(); T.idle(); T.bilder(); T.shot(s, "a5-links" + i); }
    }

    private static void zieh(View v, float dx, float dy) {
        float x = v.getWidth() / 2f, y = v.getHeight() / 2f; long t = 9000;
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, 0, x, y, 0)); for (int i = 1; i <= 10; i++) v.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 16, 2, x + dx * i / 10, y + dy * i / 10, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 200, 1, x + dx, y + dy, 0)); T.idle();
    }

    @Test public void pucks() throws Exception {
        Studio s = atelier(Optik.SKIZZE); s.waehle(s.finde("tusche")); Brush b = s.lw.pinsel; View p = s.marke("groesse"), f = s.marke("farbe");
        float g = b.groesse, k = b.deck; zieh(p, 0, -200); assertTrue(b.groesse > g * 1.3f); assertEquals(k, b.deck, 0); g = b.groesse;
        zieh(p, -200, 0); assertEquals(g, b.groesse, 0); assertTrue(b.deck < k - .2f);
        T.tipp(s, p.getContentDescription().toString()); assertEquals("pinsel", s.offen); s.schliessen();
        s.farbe(0xFF1E6BFF, true); zieh(f, 0, 200); assertTrue(s.lw.farbe != 0xFF1E6BFF); assertEquals(s.lw.farbe, (int) s.zuletzt.get(0)); assertNull(s.offen);
        f.performClick(); assertEquals("farbe", s.offen);
    }

    @Test public void festeTafeln() throws Exception {
        Studio s = atelier(Optik.WERKSTATT); da(s, "+ Pixel-Ebene"); da(s, "Farbrad");
        int n = s.d.ebenen.size(); T.tipp(s, "+ Pixel-Ebene"); assertEquals(n + 1, s.d.ebenen.size()); da(s, "Ebene " + (n + 1)); assertNull(s.offen);
        s.farbe(0xFFC1121F, true); T.idle(); da(s, "#C1121F");
        s.tafel("pinsel"); assertEquals("pinsel", s.offen); da(s, "+ Pixel-Ebene"); s.schliessen();
        T.tipp(s, "Ebenen ein- oder ausklappen"); assertNull(T.finde(s.wurzel, "+ Pixel-Ebene")); s.tafel("ebenen"); da(s, "+ Pixel-Ebene");
        s.kurse.start(0); s.tafel("farbe"); da(s, "Farbrad"); // im Kurs klappt nichts zu, was gebraucht wird
    }

    private static MotionEvent finger(int a, long t0, long t, float... xy) {
        int n = xy.length / 2; MotionEvent.PointerProperties[] p = new MotionEvent.PointerProperties[n]; MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[n];
        for (int i = 0; i < n; i++) { p[i] = new MotionEvent.PointerProperties(); p[i].id = i; p[i].toolType = MotionEvent.TOOL_TYPE_FINGER; c[i] = new MotionEvent.PointerCoords(); c[i].x = xy[2 * i]; c[i].y = xy[2 * i + 1]; c[i].pressure = 1; }
        return MotionEvent.obtain(t0, t, a, n, p, c, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    }

    @Test public void gesten() throws Exception {
        Studio s = atelier(Optik.SKIZZE); CanvasView v = s.lw; Brush b = v.pinsel; float g = b.groesse; int n = s.d.rueck.size(); long t = 50000;
        float[] m0 = new float[9], m1 = new float[9]; v.m.getValues(m0);
        v.dispatchTouchEvent(finger(0, t, t, 800, 900)); v.dispatchTouchEvent(finger(5 | 1 << 8, t, t + 10, 800, 900, 950, 900)); v.dispatchTouchEvent(finger(5 | 2 << 8, t, t + 20, 800, 900, 950, 900, 1100, 900));
        for (int i = 1; i <= 10; i++) v.dispatchTouchEvent(finger(2, t, t + 20 + i * 20, 800, 900 - i * 30, 950, 900 - i * 30, 1100, 900 - i * 30));
        v.dispatchTouchEvent(finger(6 | 2 << 8, t, t + 250, 800, 600, 950, 600, 1100, 600)); v.dispatchTouchEvent(finger(6 | 1 << 8, t, t + 260, 800, 600, 950, 600)); v.dispatchTouchEvent(finger(1, t, t + 270, 800, 600)); T.idle();
        assertTrue(b.groesse > g * 1.3f); v.m.getValues(m1); assertArrayEquals(m0, m1, .01f); assertEquals(n, s.d.rueck.size());
        // Verschoben und vergroessert, dann kurz zusammengekniffen
        v.m.postScale(3, 3); t += 5000;
        v.dispatchTouchEvent(finger(0, t, t, 700, 800)); v.dispatchTouchEvent(finger(5 | 1 << 8, t, t + 10, 700, 800, 1300, 800));
        for (int i = 1; i <= 5; i++) v.dispatchTouchEvent(finger(2, t, t + 10 + i * 20, 700 + i * 40, 800, 1300 - i * 40, 800));
        v.dispatchTouchEvent(finger(6 | 1 << 8, t, t + 130, 900, 800, 1100, 800)); v.dispatchTouchEvent(finger(1, t, t + 140, 900, 800)); T.idle();
        v.m.getValues(m1); assertArrayEquals(m0, m1, .01f); assertEquals(n, s.d.rueck.size());
    }
}

package de.tafkardarso.farbnacht;
import android.app.*; import android.content.*; import android.graphics.*; import android.view.*;
import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*;

/** Graffiti-Modus: Dosen, Farblaeufer, Waende, Kurse. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Spruehen {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    static Engine.Pt pt(float x, float y, float p) { return new Engine.Pt(x, y, p, 0, 0); }
    /** Unterste bemalte Zeile. */
    static int tief(Bitmap b) { int w = b.getWidth(), h = b.getHeight(); int[] z = new int[w * h]; Px.get(b, z, 0, w, 0, 0, w, h); for (int i = w * h - 1; i >= 0; i--) if (z[i] >>> 24 > 200) return i / w; return -1; }

    @Test public void stillhaltenLaeuftUndIstEinSchritt() {
        for (int sym : new int[]{0, 2}) {
            Doc d = Doc.neu(600, 900); Engine e = new Engine(d); e.symmetrie = sym; Brush b = Kern.brush("g_standard"); Bitmap leer = d.flach(true);
            e.start(b, 0xFFE4202C, pt(300, 200, 1)); for (int i = 0; i < 90; i++) e.zeit(.016f);
            assertTrue("tropft", e.getropft()); assertFalse(e.getropft()); assertTrue(e.fliesst()); e.ende(); assertFalse(e.laeuft); assertNotNull(d.laeufer); assertTrue(d.rueck.isEmpty());
            int n = 0; while (e.fliesst() && n++ < 2000) e.zeit(.016f); assertFalse("kommt zur Ruhe", e.fliesst()); assertNull(d.laeufer); assertEquals(1, d.rueck.size());
            assertTrue("laeuft nach unten: " + tief(d.akt().bmp), tief(d.akt().bmp) > 200 + 27 + 40);
            assertTrue(Kern.schirm(d).sameAs(d.flach(true)));
            Bitmap voll = d.flach(true); assertTrue(d.undo()); assertTrue(leer.sameAs(d.flach(true))); assertTrue(d.redo()); assertTrue(voll.sameAs(d.flach(true)));
        }
    }

    @Test public void zuegigerStrichLaeuftNicht() {
        for (String id : new String[]{"g_skinny", "g_standard", "g_fat", "g_flach", "g_nebel", "g_lack"}) {
            Doc d = Doc.neu(900, 700); Engine e = new Engine(d); Brush b = Kern.brush(id); Kern.zug(d, e, b, 0xFF1D4ED8, 150, 300, 750, 330); assertFalse(id, e.fliesst()); assertEquals(1, d.rueck.size()); assertTrue(T.summe(d.akt().bmp) > 0);
        }
        // Ohne Laeufer bleibt auch langes Halten trocken
        Doc d = Doc.neu(400, 600); Engine e = new Engine(d); Brush b = Kern.brush("g_standard"); b.wasser = 0; e.start(b, 0xFF000000, pt(200, 200, 1)); for (int i = 0; i < 300; i++) e.zeit(.016f); assertFalse(e.fliesst()); e.ende(); assertEquals(1, d.rueck.size());
    }

    /** Alles, was waehrend des Laufens kommen kann, schliesst den Strich sauber ab. */
    @Test public void unterbrechen() {
        for (int fall = 0; fall < 5; fall++) {
            Doc d = Doc.neu(500, 700); Engine e = new Engine(d); Brush b = Kern.brush("g_drip"); Bitmap leer = d.flach(true);
            e.start(b, 0xFF16A34A, pt(250, 150, 1)); for (int i = 0; i < 40; i++) e.zeit(.016f); assertTrue(e.fliesst());
            if (fall == 4) { e.abbruch(); assertFalse(e.fliesst()); assertTrue(leer.sameAs(d.flach(true))); assertTrue(d.rueck.isEmpty()); continue; }
            e.ende(); assertTrue(e.fliesst());
            if (fall == 0) { d.undo(); assertTrue(leer.sameAs(d.flach(true))); }
            if (fall == 1) { d.neueEbene(false); assertEquals(2, d.rueck.size()); assertEquals(0, T.summe(d.akt().bmp)); d.undo(); d.undo(); assertTrue(leer.sameAs(d.flach(true))); }
            if (fall == 2) { Kern.zug(d, e, Kern.brush("tusche"), 0xFF000000, 50, 600, 400, 600); assertEquals(2, d.rueck.size()); d.undo(); assertEquals(0xFF16A34A, d.farbeAn(250, 150)); }
            if (fall == 3) { d.trocknen(); assertEquals(1, d.rueck.size()); }
            assertFalse(e.fliesst()); assertNull(d.laeufer); e.zeit(.1f);
        }
    }

    @Test public void auswahlIstSchablone() {
        Doc d = Doc.neu(500, 700); Path p = new Path(); p.addRect(150, 100, 350, 300, Path.Direction.CW); d.auswahl(p); Engine e = new Engine(d);
        e.start(Kern.brush("g_drip"), 0xFF111216, pt(250, 280, 1)); for (int i = 0; i < 60; i++) e.zeit(.016f); e.ende(); d.trocknen(); assertTrue(tief(d.akt().bmp) < 300); assertTrue(T.summe(d.akt().bmp) > 0);
    }

    static Studio wand(Studio s, int n) throws Exception { s.wand(n, false); T.warte(() -> s.hatWand()); return s; }

    @Test public void modusUndWand() throws Exception {
        Studio s = T.studio(new Intent()); s.waehle(s.finde("tusche")); assertFalse(s.graffiti());
        s.tafel("mehr"); T.tipp(s, "Graffiti-Modus"); assertTrue(s.graffiti()); assertEquals("graffiti", s.offen); assertEquals("g_standard", s.lw.pinsel.id); T.shot(s, "g1-tafel");
        T.tipp(s, "Fat Cap"); assertEquals("g_fat", s.lw.pinsel.id); T.tipp(s, "Dose Pink"); assertEquals(0xFFFF3D94, s.lw.farbe);
        T.tipp(s, "Ziegel"); T.warte(() -> s.hatWand()); assertEquals(Arrays.asList("Wand", "Ebene 1", "Wandstruktur"), Arrays.asList(s.d.ebenen.stream().map(l -> l.name).toArray())); assertEquals(1, s.d.aktiv);
        s.schliessen(); T.strich(s.lw, T.linie(500, 500, 1500, 700, .3f, 1), 60, 0, 0); s.d.trocknen(); assertTrue(T.summe(s.d.ebenen.get(1).bmp) > 0);
        // Neue Ebenen bleiben unter der Struktur, eine andere Wand ersetzt die alte
        s.d.neueEbene(false); assertEquals("Wandstruktur", s.d.ebenen.get(3).name); Bitmap alt = s.d.ebenen.get(0).bmp; s.wand(3, false); T.warte(() -> s.d.ebenen.get(0).bmp != alt); assertEquals(4, s.d.ebenen.size()); assertEquals(2, s.d.aktiv); T.shot(s, "g2-rolltor");
        s.aktion(3); assertSame(alt, s.d.ebenen.get(0).bmp); s.wand(-1, false); assertFalse(s.hatWand()); assertEquals(2, s.d.ebenen.size());
        // Beenden bringt den alten Pinsel zurueck
        T.tipp(s, "Dose"); assertEquals("graffiti", s.offen); T.tipp(s, "Graffiti-Modus beenden"); assertFalse(s.graffiti()); assertEquals("tusche", s.lw.pinsel.id); assertNotNull(T.finde(s.leiste, "Pinsel"));
    }

    @Test public void takt() throws Exception {
        Studio s = T.studio(new Intent()); s.waehle(s.finde("g_standard")); CanvasView v = s.lw;
        for (int i = 0; i < 4; i++) v.dispatchTouchEvent(T.ev(i == 0 ? 0 : 2, 900, 500, .9f, 0, 0, 2, 0));
        ShadowLooper.idleMainLooper(1500, java.util.concurrent.TimeUnit.MILLISECONDS); assertTrue("tropft beim Halten", v.en.fliesst() || T.summe(s.d.akt().bmp) > 0); assertTrue(tief(s.d.akt().bmp) > 0);
        v.dispatchTouchEvent(T.ev(1, 900, 500, 0, 0, 0, 2, 0)); ShadowLooper.idleMainLooper(12, java.util.concurrent.TimeUnit.SECONDS); assertFalse(v.en.fliesst()); assertEquals(1, s.d.rueck.size());
        s.aktion(3); assertEquals(0, T.summe(s.d.akt().bmp));
    }

    @Test public void neueWandIstNochKeinBild() throws Exception {
        Studio s = T.studio(new Intent().putExtra("w", 2560).putExtra("h", 1440).putExtra("wand", 0)); T.warte(() -> s.hatWand()); assertTrue(s.graffiti()); assertTrue(s.d.rueck.isEmpty()); assertEquals(2560, s.d.ebenen.get(0).bmp.getWidth()); s.onBackPressed(); assertTrue(s.isFinishing()); assertNull(s.d.id);
    }

    @Test public void spruehKurs() throws Exception {
        int k = 7; assertEquals("ic_dose", Kurse.ALLE[k][0][2]); Studio s = T.studio(new Intent().putExtra("kurs", k)); String[][] a = Kurse.ALLE[k];
        for (int i = 1; i < a.length; i++) {
            final String soll = i + " von " + (a.length - 1); T.idle(); assertNotNull(soll, T.finde(s.wurzel, soll)); String e = a[i][1];
            if (e.isEmpty()) T.tipp(s, "Weiter"); else if (e.startsWith("tafel:")) { s.tafel("mehr"); T.tipp(s, "Graffiti-Modus"); } else if (e.startsWith("wand:")) wand(s, 1); else if (e.startsWith("pinsel:")) { s.waehle(s.finde(e.substring(7))); s.schliessen(); }
            else if (e.equals("undo")) s.aktion(3); else if (e.equals("laeufer")) { s.lw.dispatchTouchEvent(T.ev(0, 900, 500, .95f, 0, 0, 2, 0)); ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS); s.lw.dispatchTouchEvent(T.ev(1, 900, 500, 0, 0, 0, 2, 0)); }
            else T.strich(s.lw, T.linie(500, 600, 1400, 700, .4f, .9f), 40, 0, 0);
            ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
        assertNotNull(T.finde(s.wurzel, "Fertig"));
        for (String[][] x : Kurse.ALLE) for (int i = 1; i < x.length; i++) if (x[i][1].startsWith("pinsel:") && x[i][1].length() > 7) assertEquals(x[i][1].substring(7), s.finde(x[i][1].substring(7)).id);
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void spruehHandy() throws Exception {
        Studio s = T.studio(new Intent().putExtra("w", 1080).putExtra("h", 1440)); s.graffiti(true); wand(s, 4); s.lw.farbe = 0xFFA3E635; T.strich(s.lw, T.linie(300, 500, 900, 700, .3f, 1), 60, 0, 0); s.tafel("graffiti"); T.shot(s, "g3-handy"); s.schliessen(); s.tafel("pinsel"); T.shot(s, "g4-handy-pinsel");
    }

    @Test public void spruehTempo() {
        Doc d = Doc.neu(2176, 1600); Engine e = new Engine(d);
        for (String id : new String[]{"g_fat", "g_nebel"}) { Brush b = Kern.brush(id); long a = System.nanoTime(); e.start(b, 0xFFC026D3, pt(100, 300, .8f)); for (int i = 1; i <= 200; i++) { e.weiter(pt(100 + i * 9, 300 + i * 4, .8f)); e.zeigen(); } e.ende(); System.out.println("TEMPO " + id + " " + (System.nanoTime() - a) / 200e6 + " ms je Punkt"); }
        long a = System.nanoTime(); Graffiti.bauen(1, 2176, 1600); System.out.println("TEMPO Wand " + (System.nanoTime() - a) / 1e6 + " ms");
    }
}

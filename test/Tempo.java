package de.tafkardarso.farbnacht;
import android.content.*; import android.graphics.*;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*;

/** Misst, was man als Warten spuert. Kein Test, laeuft nur auf Wunsch: KLASSE=Tempo tools/testen.sh. Zahlen gelten fuer den Rechner, nicht fuer das Tablet. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Tempo {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    public static void main(String[] a) { JUnitCore c = new JUnitCore(); c.addListener(new org.junit.internal.TextListener(System.out)); System.exit(c.run(Tempo.class).wasSuccessful() ? 0 : 1); }
    interface Lauf { void los() throws Exception; }
    /** Mittlerer von n Laeufen, der erste zaehlt nicht. */
    static void miss(String s, int n, Lauf l) throws Exception {
        l.los(); double[] z = new double[n];
        for (int i = 0; i < n; i++) { long t = System.nanoTime(); l.los(); z[i] = (System.nanoTime() - t) / 1e6; }
        Arrays.sort(z); System.out.printf(Locale.ROOT, "TEMPO %-34s %8.2f ms%n", s, z[n / 2]);
    }

    static Doc werk(int ebenen) {
        Doc d = Doc.neu(2176, 1600); Random r = new Random(5);
        for (int e = 0; e < ebenen; e++) {
            if (e > 0) d.neueEbene(false);
            Canvas c = new Canvas(d.akt().bmp); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 260; i++) { p.setColor(r.nextInt() | 0x60000000); p.setStrokeWidth(2 + r.nextInt(50)); p.setShader(i % 3 == 0 ? new LinearGradient(0, 0, 900, 700, r.nextInt() | 0xFF000000, r.nextInt() | 0xFF000000, Shader.TileMode.MIRROR) : null); float x = r.nextInt(2176), y = r.nextInt(1600); c.drawLine(x, y, x + r.nextInt(500) - 250, y + r.nextInt(500) - 250, p); }
        }
        d.allesUngueltig(); d.auffrischen();
        return d;
    }

    @Test public void oberflaeche() throws Exception {
        Update.quelle = Idee.stelle = "http://127.0.0.1:1/";
        final Studio s = T.studio(new Intent().putExtra("w", 2176).putExtra("h", 1600));
        s.setzen(werk(12)); T.idle();
        miss("Pinsel wechseln", 15, new Lauf() { int i; public void los() { s.waehle(s.finde(i++ % 2 == 0 ? "tusche" : "bleistift")); T.idle(); } });
        miss("Nach einem Strich", 15, () -> { s.zustand(); T.idle(); });
        s.tafel("ebenen"); T.idle();
        miss("Nach einem Strich, Ebenen offen", 15, () -> { s.zustand(); T.idle(); });
        s.schliessen();
        miss("Pinseltafel, Vorschau neu", 5, new Lauf() { float g = 5; public void los() { for (Brush b : s.pinsel) b.groesse = g; g += .5f; s.tafel("pinsel"); T.idle(); s.schliessen(); } });
        T.bilder();
        miss("Fuellen", 5, () -> { s.d.fuellen(5, 5, 0xFF1E6BFF, 24); s.d.undo(); });
        final File o = Store.ordner(s);
        Doc d = werk(3); d.id = "p0"; Store.sichern(s, d);
        for (int i = 1; i < 30; i++) for (String e : new String[]{".ora", ".png"}) java.nio.file.Files.copy(new File(o, "p0" + e).toPath(), new File(o, "p" + i + e).toPath());
        Pen.sp(s).edit().putBoolean("begruesst", true).commit();
        final org.robolectric.android.controller.ActivityController<Galerie> g = Robolectric.buildActivity(Galerie.class); g.setup(); T.bilder();
        miss("Startseite mit 30 Bildern", 7, () -> { g.pause(); g.resume(); Store.HG.submit(() -> { }).get(); T.idle(); });
        final Hilfe h = Robolectric.buildActivity(Hilfe.class).setup().get();
        miss("Handbuch, Kapitel aufschlagen", 7, () -> { h.geh(2); T.idle(); });
    }

    @Test public void dateien() throws Exception {
        final Context c = RuntimeEnvironment.getApplication();
        final Doc d = werk(12); final Signatur sig = new Signatur("Tafkardarso", "Probe");
        final ByteArrayOutputStream b = new ByteArrayOutputStream(1 << 26);
        miss("Speichern, 12 Ebenen", 3, () -> Store.sichern(c, d));
        miss("Laden, 12 Ebenen", 3, () -> Store.laden(Store.datei(c, d.id)));
        for (final Export.Fmt f : Export.Fmt.values()) miss("Export " + f, 3, () -> { b.reset(); Export.schreiben(d, f, true, b); });
        miss("Wasserzeichen", 5, () -> sig.markieren(d.flach(true)));
        miss("Alles verrechnen", 5, () -> d.flach(true));
        final Bitmap a4 = Bitmap.createScaledBitmap(d.flach(true), 3508, 2480, true);
        final Thermo.Auftrag a = new Thermo.Auftrag(); a.sprache = Thermo.Sprache.ESCPOS; a.mmB = 72;
        miss("Druckvorschau Thermo", 5, () -> Drucken.rastern(Drucken.grau(a4, a, false), true, 0, .5f).bild());
        a.dpi = 300; a.mmB = 210;
        miss("Druckvorschau Thermo A4", 5, () -> Drucken.rastern(Drucken.grau(a4, a, false), true, 0, .5f).bild());
        final Raster.Grau g = Drucken.grau(a4, a, false); miss("Druckvorschau, nur Helligkeit", 5, () -> Drucken.rastern(g, true, 0, .4f).bild());
        final Pen p = new Pen(); miss("Kennlinie rechnen", 9, p::bauen);
        miss("Bild pruefen, Zeichen da", 3, new Lauf() { File f; public void los() throws Exception { if (f == null) { f = new File(c.getCacheDir(), "x.png"); try (OutputStream o = new FileOutputStream(f)) { Export.schreiben(d, Export.Fmt.PNG, true, sig, o); } } Assert.assertFalse(Pruefen.pruefen(f, null).zeichen.funde.isEmpty()); } });
    }
}

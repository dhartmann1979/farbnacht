package de.tafkardarso.farbnacht;
import android.content.*; import android.graphics.*; import android.net.Uri; import android.widget.*;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Signatur: Wasserzeichen in den Pixeln, Angaben in den Bildeigenschaften und die Pruefung in der App. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Siegel {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    static final String NAME = "Müller & Söhne";
    static final Signatur SIG = new Signatur(NAME, "Hafen \"Süd\"");

    /** Weisses Blatt mit Strichen, Flaeche und Struktur: das ist fuer das Zeichen der ueblichste Fall. */
    static Doc bild() {
        Doc d = Doc.neu(1700, 1200); Engine e = new Engine(d); int[] f = {0xFF1D1B1A, 0xFF1E6BFF, 0xFFC1121F, 0xFFFFD21E}; String[] p = {"bleistift", "oel_satt", "kreide", "tusche"};
        for (int i = 0; i < 4; i++) { Brush b = Kern.brush(p[i]); b.groesse = 30 + i * 40; Kern.zug(d, e, b, f[i], 100, 200 + i * 230, 1500, 320 + i * 200); }
        return d;
    }
    static byte[] datei(Doc d, Export.Fmt f, boolean papier, Signatur s) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); Export.schreiben(d, f, papier, s, o); return o.toByteArray(); }
    static File ablegen(byte[] b, String n) throws IOException { File f = new File(System.getProperty("ausgabe") + "/exp/" + n); f.getParentFile().mkdirs(); try (OutputStream o = new FileOutputStream(f)) { o.write(b); } return f; }
    static byte[] packen(Bitmap b, Bitmap.CompressFormat f, int q) { ByteArrayOutputStream o = new ByteArrayOutputStream(); assertTrue(b.compress(f, q, o)); return o.toByteArray(); }
    static Pruefen.Befund pruefe(byte[] b, String n) throws IOException { return Pruefen.pruefen(ablegen(b, n), null); }
    static Wasserzeichen.Fund einer(String was, Pruefen.Befund b) { assertNotNull(was, b.zeichen); assertEquals(was + ", Spuren=" + b.zeichen.spuren, 1, b.zeichen.funde.size()); assertEquals(was, NAME, b.zeichen.funde.get(0).name); return b.zeichen.funde.get(0); }

    @Test public void alleFormate() throws Exception {
        Doc d = bild(); int heute = (int) java.time.LocalDate.now().toEpochDay();
        for (Export.Fmt f : Export.Fmt.values()) for (boolean papier : new boolean[]{true, false}) {
            Pruefen.Befund b = null; String n = "sig-" + (papier ? "papier." : "frei.") + f.endung;
            byte[] q = datei(d, f, papier, SIG); File x = ablegen(q, n);
            Signatur.Angaben a = Signatur.lesen(x);
            if (f != Export.Fmt.BMP) { assertEquals(n, NAME, a.urheber); assertEquals(n, SIG.rechte(), a.rechte); assertEquals(n, "Hafen \"Süd\"", a.titel); assertEquals(n, "Farbnacht", a.programm); }
            if (EnumSet.of(Export.Fmt.PNG, Export.Fmt.JPG, Export.Fmt.WEBP, Export.Fmt.GIF, Export.Fmt.BMP, Export.Fmt.ORA).contains(f)) { b = Pruefen.pruefen(x, null); Wasserzeichen.Fund z = einer(n, b); assertEquals(heute, z.tag); assertEquals(1, z.mass, 0); assertEquals(1700, b.w); }
        }
        // Ohne Signatur bleibt jede Datei, wie sie war, und es wird nichts gefunden
        Bitmap ohne = d.flach(true), mit = BitmapFactory.decodeFile(System.getProperty("ausgabe") + "/exp/sig-papier.png"); byte[] png = datei(d, Export.Fmt.PNG, true, null); assertArrayEquals(packen(ohne, Bitmap.CompressFormat.PNG, 100), png);
        Pruefen.Befund b = pruefe(png, "ohne.png"); assertTrue(b.zeichen.funde.isEmpty()); assertFalse(b.zeichen.spuren); assertTrue(b.angaben.leer());
        // Unsichtbar: kein Pixel aendert sich um mehr als sechs von 255 Stufen, auf weissem Papier hoechstens drei
        int w = ohne.getWidth(), h = ohne.getHeight(), max = 0, weiss = 0; int[] p = new int[w * h], q = new int[w * h]; ohne.getPixels(p, 0, w, 0, 0, w, h); mit.getPixels(q, 0, w, 0, 0, w, h);
        for (int i = 0; i < p.length; i++) for (int s = 0; s < 24; s += 8) { int u = Math.abs((p[i] >> s & 255) - (q[i] >> s & 255)); max = Math.max(max, u); if (p[i] == -1 && i % w > 5 && i % w < 60) weiss = Math.max(weiss, u); }
        System.out.println("SIEGEL groesste Aenderung " + max + ", auf Weiss " + weiss); assertTrue(max <= 6); assertTrue(weiss <= 3);
        // Eine geoeffnete ORA traegt das Zeichen nicht in den Ebenen
        assertTrue(ohne.sameAs(Store.laden(new File(System.getProperty("ausgabe") + "/exp/sig-papier.ora")).flach(true)));
    }

    @Test public void haeltAus() throws Exception {
        byte[] q = datei(bild(), Export.Fmt.JPG, true, SIG); Bitmap b = BitmapFactory.decodeByteArray(q, 0, q.length), c;
        einer("JPG 60", pruefe(packen(b, Bitmap.CompressFormat.JPEG, 60), "h1.jpg"));
        einer("WebP 90", pruefe(packen(b, Bitmap.CompressFormat.WEBP_LOSSY, 90), "h2.webp"));
        c = Bitmap.createScaledBitmap(b, 1280, 904, true); assertEquals(.753, einer("Messenger", pruefe(packen(c, Bitmap.CompressFormat.JPEG, 75), "h3.jpg")).mass, .003);
        c = Bitmap.createScaledBitmap(b, 595, 420, true); assertEquals(.35, einer("ein Drittel", pruefe(packen(c, Bitmap.CompressFormat.PNG, 100), "h4.png")).mass, .003);
        c = Bitmap.createScaledBitmap(b, 2400, 1694, true); einer("vergroessert", pruefe(packen(c, Bitmap.CompressFormat.PNG, 100), "h5.png"));
        einer("Ausschnitt", pruefe(packen(Bitmap.createBitmap(b, 611, 333, 500, 420), Bitmap.CompressFormat.JPEG, 85), "h6.jpg"));
        Matrix m = new Matrix(); m.setRotate(90); assertNotEquals(0, einer("gedreht", pruefe(packen(Bitmap.createBitmap(b, 0, 0, 1700, 1200, m, false), Bitmap.CompressFormat.PNG, 100), "h7.png")).drehung);
        // Zweites Zeichen darueber: beide bleiben lesbar
        c = b.copy(Bitmap.Config.ARGB_8888, true); new Signatur("Zweiter", null).markieren(c); assertEquals(2, pruefe(packen(c, Bitmap.CompressFormat.PNG, 100), "h8.png").zeichen.funde.size());
        // Kleinste Groesse: ein Etikett
        c = Px.neu(384, 240); c.eraseColor(-1); SIG.markieren(c); einer("Etikett", pruefe(packen(c, Bitmap.CompressFormat.PNG, 100), "h9.png"));
        c = Px.neu(20, 20); c.eraseColor(-1); SIG.markieren(c); assertTrue(pruefe(packen(c, Bitmap.CompressFormat.PNG, 100), "h10.png").zeichen.funde.isEmpty());
    }

    static Pruefen zeige(byte[] q, String typ) throws Exception {
        Uri u = Uri.parse("content://test/" + UUID.randomUUID()); Shadows.shadowOf(RuntimeEnvironment.getApplication().getContentResolver()).registerInputStream(u, new ByteArrayInputStream(q));
        Pruefen p = Robolectric.buildActivity(Pruefen.class, new Intent(Intent.ACTION_SEND).setType(typ).putExtra(Intent.EXTRA_STREAM, u)).setup().get();
        for (int i = 0; i < 2400 && p.b == null; i++) { Thread.sleep(25); T.idle(); } assertNotNull(p.b); return p;
    }
    static void da(android.app.Activity a, String s) { assertNotNull("fehlt: " + s, T.finde(a.getWindow().getDecorView(), s)); }

    @Test public void oberflaeche() throws Exception {
        Studio s = T.studio(new Intent()); s.tafel("export"); T.tipp(s, "Signatur einrichten"); assertEquals("signatur", Shadows.shadowOf(s).getNextStartedActivity().getStringExtra("seite")); assertNull(Signatur.laden(s, ""));
        Einstellungen e = T.seite("signatur"); List<EditText> f = new ArrayList<>(); T.felder(e.getWindow().getDecorView(), f);
        f.get(0).setText("Eine viel zu lange Künstlergruppe"); assertEquals("Eine viel zu lange Küns", Signatur.name(e));
        f.get(0).setText(NAME); assertEquals(NAME, Signatur.laden(e, "x").name); T.shot(e, "95-signatur");
        s.tafelNeu(); da(s, "Mit Signatur"); T.shot(s, "96-speichern");
        T.tipp(e, "Beim Speichern einbetten"); assertNull(Signatur.laden(e, "x")); T.tipp(e, "Beim Speichern einbetten"); assertNotNull(Signatur.laden(e, "x"));
        T.tipp(e, "Datei prüfen"); assertEquals(Pruefen.class.getName(), Shadows.shadowOf(e).getNextStartedActivity().getComponent().getClassName());
        Pruefen p = Robolectric.buildActivity(Pruefen.class).setup().get(); T.shot(p, "97-pruefen"); T.tipp(p, "Datei wählen"); assertEquals(Intent.ACTION_OPEN_DOCUMENT, Shadows.shadowOf(p).getNextStartedActivity().getAction());
        Doc d = bild(); p = zeige(datei(d, Export.Fmt.JPG, true, SIG), "image/jpeg"); da(p, "Wasserzeichen gefunden"); da(p, NAME); da(p, SIG.rechte()); da(p, "unverändert"); T.shot(p, "98-gefunden");
        Bitmap b = d.flach(true); SIG.markieren(b); p = zeige(packen(b, Bitmap.CompressFormat.PNG, 100), "image/png"); da(p, "Die Angaben fehlen, das Wasserzeichen ist noch da. Viele Dienste entfernen Bildeigenschaften beim Hochladen.");
        p = zeige(datei(d, Export.Fmt.PSD, true, SIG), "image/vnd.adobe.photoshop"); da(p, "Wasserzeichen nicht prüfbar"); da(p, NAME);
        b = Px.neu(300, 300); b.eraseColor(-1); p = zeige(packen(b, Bitmap.CompressFormat.PNG, 100), "image/png"); da(p, "Kein Wasserzeichen gefunden"); T.shot(p, "99-nichts");
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void handy() throws Exception {
        Pen.sp(RuntimeEnvironment.getApplication()).edit().putString("sig.name", NAME).commit(); T.shot(T.seite("signatur"), "95-handy-signatur");
        Bitmap b = Px.neu(600, 400); b.eraseColor(0xFF3060A0); SIG.markieren(b); T.shot(zeige(packen(b, Bitmap.CompressFormat.PNG, 100), "image/png"), "98-handy-gefunden");
    }
}

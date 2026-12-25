package de.tafkardarso.farbnacht;
import android.app.*; import android.content.*; import android.graphics.*; import android.view.*; import android.widget.*;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class T {
    /**
     * Die nachgebaute Android-Laufzeit richtet sich beim ersten Zugriff auf eine Datei ein und stuerzt ab, wenn das zwei Faeden
     * gleichzeitig ausloesen (Startseite mit mehreren Bildern). Ein echtes Geraet macht das schon beim Hochfahren. Deshalb einmal vorab.
     */
    static void nativ() throws Exception { File f = File.createTempFile("leer", ".png"); BitmapFactory.decodeFile(f.getPath()); f.delete(); }
    @Before public void laufzeit() throws Exception { nativ(); }
    static long t = 1000;
    /** Startet alle Tests oder nur die genannten: tools/testen.sh g_update h_idee */
    public static void main(String[] a) {
        org.junit.runner.Request r = org.junit.runner.Request.classes(T.class, Kern.class, Buch.class, Siegel.class, Druck.class, Maus.class, Stile.class, Spruehen.class);
        if (a.length > 0) r = r.filterWith(new org.junit.runner.manipulation.Filter() {
            @Override public boolean shouldRun(Description d) { return d.isSuite() || Arrays.asList(a).contains(d.getMethodName()); }
            @Override public String describe() { return String.join(", ", a); }
        });
        JUnitCore c = new JUnitCore(); c.addListener(new org.junit.internal.TextListener(System.out)); System.exit(c.run(r).wasSuccessful() ? 0 : 1);
    }
    static void idle() { ShadowLooper.idleMainLooper(); }
    /** Wartet, bis alle Vorschaubilder da sind, die im Hintergrund entstehen. */
    static void bilder() throws Exception {
        idle();
        for (int ruhe = 0; ruhe < 2; ruhe = Ui.BILDER.getActiveCount() > 0 || !Ui.BILDER.getQueue().isEmpty() ? 0 : ruhe + 1) Thread.sleep(3);
        idle();
    }
    static void shot(Activity a, String n) throws Exception {
        bilder(); View v = a.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(b));
        try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/shots/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    static MotionEvent ev(int act, float x, float y, float p, float tilt, float ori, int tool, int btn) {
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); pp.id = 0; pp.toolType = tool;
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords(); c.x = x; c.y = y; c.pressure = p; c.size = .1f; c.orientation = ori; c.setAxisValue(MotionEvent.AXIS_TILT, tilt);
        t += 5;
        return MotionEvent.obtain(1000, t, act, 1, new MotionEvent.PointerProperties[]{pp}, new MotionEvent.PointerCoords[]{c}, 0, btn, 1, 1, 0, 0, tool == 2 ? InputDevice.SOURCE_STYLUS : InputDevice.SOURCE_TOUCHSCREEN, 0);
    }
    static float q(float p) { return Math.round(p * 4095) / 4095f; }
    interface F { float[] at(float t); }
    static void strich(View v, F f, int n, float tilt, int btn) {
        for (int i = 0; i <= n; i++) { float[] a = f.at(i / (float) n); v.dispatchTouchEvent(ev(i == 0 ? 0 : 2, a[0], a[1], q(a[2]), tilt, -.6f, 2, btn)); }
        float[] a = f.at(1); v.dispatchTouchEvent(ev(1, a[0], a[1], 0, tilt, -.6f, 2, 0)); idle();
    }
    static F linie(float x0, float y0, float x1, float y1, float p0, float p1) { return t -> new float[]{x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + (float) Math.sin(t * 9) * 10, p0 + (p1 - p0) * (float) Math.sin(t * Math.PI)}; }
    static Studio studio(Intent i) { ActivityController<Studio> c = Robolectric.buildActivity(Studio.class, i); c.setup(); idle(); return c.get(); }
    static View finde(View v, String s) {
        if (s.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription()) || v instanceof TextView && s.contentEquals(((TextView) v).getText())) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = finde(((ViewGroup) v).getChildAt(i), s); if (r != null) return r; }
        return null;
    }
    static void tipp(Activity a, String s) { View v = finde(a.getWindow().getDecorView(), s); assertNotNull("fehlt: " + s, v); while (!v.hasOnClickListeners()) v = (View) v.getParent(); v.performClick(); idle(); }
    static void laeuft(Studio s, int n) { for (int i = 0; i < n; i++) s.lw.draw(new Canvas(Px.neu(4, 4))); }

    @Test public void a_atelier() throws Exception {
        Studio s = studio(new Intent().putExtra("w", 2176).putExtra("h", 1600));
        CanvasView v = s.lw;
        shot(s, "01-leer");
        long[] zeit = new long[2];
        String[] ids = {"bleistift", "tusche", "feder", "marker", "airbrush", "kohle", "kreide", "gouache", "oel_satt", "oel_trocken"};
        int[] f = {0xFF1D1B1A, 0xFF1D1B1A, 0xFF2D5C7F, 0xFFC4862B, 0xFFB02BFF, 0xFF1D1B1A, 0xFFE07A5F, 0xFF5E7348, 0xFFC1121F, 0xFFE9C46A};
        for (int i = 0; i < ids.length; i++) {
            s.waehle(s.finde(ids[i])); v.farbe = f[i];
            long a = System.nanoTime();
            strich(v, linie(370, 225 + i * 121, 1050, 225 + i * 121, .04f, 1), 120, 0, 0);
            System.out.println("ZEIT " + ids[i] + " " + (System.nanoTime() - a) / 1e6 + " ms je 120 Punkte");
        }
        s.waehle(s.finde("bleistift")); v.farbe = 0xFF1D1B1A; for (int i = 0; i < 8; i++) strich(v, linie(1080 + i * 14, 210, 1030 + i * 14, 310, .5f, .6f), 30, 1.1f, 0);
        s.waehle(s.finde("aqua_nass"));
        int[] af = {0xFF1E6BFF, 0xFFFFD21E, 0xFFC1121F};
        for (int i = 0; i < 3; i++) { v.farbe = af[i]; strich(v, linie(1150, 260 + i * 95, 1900, 330 + i * 70, .3f, .9f), 120, 0, 0); laeuft(s, 14); }
        long a = System.nanoTime(); laeuft(s, 40); System.out.println("ZEIT Aquarell-Bild " + (System.nanoTime() - a) / 40e6 + " ms");
        shot(s, "02-nass"); laeuft(s, 500); assertNull("trocknet", s.d.nass);
        s.waehle(s.finde("aqua_lasur")); v.farbe = 0xFF2D5C7F; strich(v, linie(1200, 700, 1850, 720, .2f, 1), 120, 0, 0); laeuft(s, 500);
        s.waehle(s.finde("oel_satt")); v.farbe = 0xFF1E6BFF; strich(v, linie(1200, 900, 1500, 900, .8f, 1), 60, 0, 0); v.farbe = 0xFFFFD21E; strich(v, linie(1850, 910, 1350, 900, .8f, 1), 60, 0, 0);
        s.waehle(s.finde("wischer")); strich(v, linie(400, 1190, 460, 1420, .8f, 1), 40, 0, 0);
        s.waehle(s.finde("v_liner")); v.farbe = 0xFF04051A; strich(v, linie(1200, 1080, 1850, 1080, .02f, 1), 120, 0, 0);
        assertEquals(2, s.d.ebenen.size()); assertEquals(1, s.d.akt().vec.size());
        v.form = CanvasView.Form.ELLIPSE; s.nimm(CanvasView.Werkzeug.FORM); strich(v, linie(1250, 1180, 1500, 1380, 1, 1), 20, 0, 0);
        assertEquals(2, s.d.akt().vec.size());
        s.waehle(s.finde("bleistift")); s.lw.en.symmetrie = 6; v.farbe = 0xFFB02BFF; strich(v, linie(1500, 1250, 1750, 1440, .5f, 1), 60, 0, 0); s.lw.en.symmetrie = 0;
        shot(s, "03-pinsel");
        for (String p : new String[]{"pinsel", "farbe", "ebenen", "hilfen", "export", "lernen", "mehr"}) { s.tafel(p); shot(s, "04-" + p); if (p.equals(s.offen)) s.schliessen(); }
        // Undo bis zum leeren Blatt, dann alles wieder vor
        Bitmap voll = s.d.flach(true); int n = 0; while (s.d.undo()) n++;
        Bitmap leer = s.d.flach(true); int[] z = new int[2176 * 1600]; leer.getPixels(z, 0, 2176, 0, 0, 2176, 1600); for (int c : z) if (c != -1) fail("Undo unvollstaendig");
        while (s.d.redo()) n--; assertEquals(0, n); assertTrue("Redo", voll.sameAs(s.d.flach(true)));
        // Auswahl, Fuellen, Transformieren
        s.d.neueEbene(false); s.zustand(); s.nimm(CanvasView.Werkzeug.AUSWAHL); v.auswahlForm = CanvasView.Form.ELLIPSE; strich(v, linie(1000, 500, 1300, 760, 1, 1), 10, 0, 0); assertNotNull(s.d.sel);
        s.nimm(CanvasView.Werkzeug.FUELLEN); v.toleranz = 120; v.farbe = 0xFFC77DFF; strich(v, linie(1150, 640, 1150, 640, 1, 1), 1, 0, 0);
        shot(s, "05-auswahl"); s.trafo(null, null); assertNotNull(v.trafo); v.trafo.rot = 20; v.trafo.sx = 1.4f; v.invalidate(); shot(s, "06-trafo"); v.trafo.anwenden(); s.waehle(s.finde("bleistift"));
        // Speichern und Laden ist verlustfrei
        s.d.titel = "Test & Ü"; Store.sichern(s, s.d); Doc g = Store.laden(Store.datei(s, s.d.id)); assertTrue("Laden", g.flach(true).sameAs(s.d.flach(true))); assertEquals(s.d.ebenen.size(), g.ebenen.size()); assertEquals("Test & Ü", g.titel);
        new File(System.getProperty("ausgabe") + "/exp").mkdirs();
        s.d.ebenen.get(1).modus = 1; s.d.ebenen.get(2).deckkraft = .7f;
        for (Export.Fmt x : Export.Fmt.values()) for (boolean p : new boolean[]{true, false}) try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/exp/" + (p ? "papier" : "frei") + "." + x.endung)) { a = System.nanoTime(); Export.schreiben(s.d, x, p, o); System.out.println("EXPORT " + x + " " + (System.nanoTime() - a) / 1000000 + " ms"); }
    }

    @Test public void b_kalibrierung() throws Exception {
        ActivityController<Kalibrierung> c = Robolectric.buildActivity(Kalibrierung.class); c.setup(); Kalibrierung k = c.get(); idle();
        shot(k, "10-start"); tipp(k, "Los geht's");
        Random r = new Random(3);
        assertFalse(finde(k.getWindow().getDecorView(), "Weiter").isEnabled());
        for (int i = 0; i < 4; i++) strich(k.feld, linie(200, 150 + i * 120, 1700, 150 + i * 120, .05f, .8f), 150, .5f, 0);
        assertEquals(4096, k.stufen.erkannt()); shot(k, "11-erkennen"); tipp(k, "Weiter");
        for (int i = 0; i < 5; i++) strich(k.feld, linie(200, 150 + i * 120, 1700, 150 + i * 120, .06f, .10f), 40, .5f, 0); shot(k, "12-leicht"); tipp(k, "Weiter");
        for (int i = 0; i < 5; i++) strich(k.feld, linie(200, 150 + i * 120, 1700, 150 + i * 120, .25f, .32f), 40, .5f, 0); tipp(k, "Weiter");
        for (int i = 0; i < 5; i++) strich(k.feld, linie(200, 150 + i * 120, 1700, 150 + i * 120, .55f, .7f), 40, .5f, 0); tipp(k, "Weiter");
        assertEquals(Kalibrierung.KREUZE, k.schritt);
        float m = k.pen.druck(.3f); System.out.println("KENNLINIE lo=" + k.pen.lo + " hi=" + k.pen.hi + " g=" + k.pen.gamma + " normal->" + m); assertTrue(m > .35f && m < .6f); assertEquals(1, k.pen.druck(.72f), .02);
        shot(k, "13-kreuze"); float w = k.feld.getWidth(), h = k.feld.getHeight(); float[][] z = {{.5f, .5f}, {.12f, .15f}, {.88f, .15f}, {.88f, .85f}, {.12f, .85f}};
        for (float[] a : z) strich(k.feld, linie(a[0] * w + 6, a[1] * h - 8, a[0] * w + 6, a[1] * h - 8, .3f, .3f), 1, .5f, 0);
        assertEquals(-6, k.pen.dx, .5); assertEquals(8, k.pen.dy, .5); tipp(k, "Weiter");
        assertEquals(Kalibrierung.NEIGUNG, k.schritt); strich(k.feld, linie(200, 200, 1500, 200, .4f, .5f), 60, .5f, 0); for (int i = 0; i < 4; i++) strich(k.feld, linie(200, 400 + i * 60, 1500, 400 + i * 60, .4f, .5f), 60, 1.05f, 0); shot(k, "14-neigung"); tipp(k, "Weiter");
        assertTrue(k.pen.tiltAn); shot(k, "15-tasten"); tipp(k, "Weiter"); shot(k, "16-ergebnis0"); strich(k.feld, linie(80, 200, 800, 300, .05f, .7f), 100, .5f, 0); shot(k, "16-ergebnis"); tipp(k, "Speichern und fertig");
        Pen p = Pen.laden(k); assertTrue(p.kalibriert); assertEquals(4096, p.gemessen); assertTrue(k.isFinishing());
        TreeSet<Float> aus = new TreeSet<>(); for (int i = 0; i < 4096; i++) aus.add(p.druck(i / 4095f)); System.out.println("STUFEN nach Kennlinie: " + aus.size());
        Pen std = new Pen(); std.lo = 0; std.bauen(); aus.clear(); for (int i = 0; i < 4096; i++) aus.add(std.druck(i / 4095f)); assertEquals(4096, aus.size());
        for (int n : new int[]{1024, 2048, 8192, 16384}) { Pen.Stufen q = new Pen.Stufen(); for (int i = 0; i < 300; i++) q.dazu((1 + r.nextInt(n - 2)) / (float) (n - 1)); assertEquals(n, q.erkannt()); }
    }

    @Test public void c_galerie() throws Exception {
        ActivityController<Galerie> c = Robolectric.buildActivity(Galerie.class); c.setup(); Galerie g = c.get(); idle(); shot(g, "20-galerie");
        Dialog d = ShadowDialog.getLatestDialog(); assertNotNull(d); tipp2(d, "Stift einrichten");
        Set<String> auf = new HashSet<>(); for (int i = 0; i < 2; i++) auf.add(Shadows.shadowOf(g).getNextStartedActivity().getComponent().getClassName());
        assertEquals(new HashSet<>(Arrays.asList(Einstellungen.class.getName(), Kalibrierung.class.getName())), auf);
        for (String n : new String[]{"Stift einrichten", "Stift feinabstimmen"}) assertNull(finde(g.getWindow().getDecorView(), n));
        tipp(g, "Neues Bild"); d = ShadowDialog.getLatestDialog(); View v = d.getWindow().getDecorView(); idle(); Bitmap b = Px.neu(Math.max(1, v.getWidth()), Math.max(1, v.getHeight())); v.draw(new Canvas(b)); try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/shots/21-neu.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    @Before public void ohneNetz() { Update.quelle = Idee.stelle = "http://127.0.0.1:1/"; Update.da = null; Update.lauf = Update.fehler = null; }
    static void warte(java.util.concurrent.Callable<Boolean> b) throws Exception { for (int i = 0; i < 200 && !b.call(); i++) { Thread.sleep(25); idle(); } assertTrue("Zeit abgelaufen, lauf=" + Update.lauf + ", fehler=" + Update.fehler + ", da=" + Update.da, b.call()); }
    static void bild(Dialog d, String n) throws Exception { idle(); View v = d.getWindow().getDecorView(); Bitmap b = Px.neu(v.getWidth(), v.getHeight()); v.draw(new Canvas(b)); try (OutputStream o = new FileOutputStream(System.getProperty("ausgabe") + "/shots/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } }
    static String info(int code, byte[] apk, String url, String neu) throws Exception {
        StringBuilder h = new StringBuilder(); for (byte x : java.security.MessageDigest.getInstance("SHA-256").digest(apk)) h.append(String.format("%02x", x));
        return new org.json.JSONObject().put("versionCode", code).put("versionName", "1.2.0").put("apk", url).put("sha256", h.toString()).put("groesse", apk.length).put("neu", neu).toString();
    }

    @Test public void g_update() throws Exception {
        final byte[] apk = new byte[300000]; new Random(1).nextBytes(apk); final byte[][] antwort = {null, apk};
        com.sun.net.httpserver.HttpServer h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        h.createContext("/", x -> { byte[] b = antwort[x.getRequestURI().getPath().equals("/apk") ? 1 : 0]; x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); });
        h.start(); String u = "http://127.0.0.1:" + h.getAddress().getPort();
        try {
            Update.quelle = u + "/update.json"; antwort[0] = info(99, apk, u + "/apk", "• Neue Pinsel für Kohle und Kreide\n• Aquarell läuft flüssiger").getBytes("UTF-8");
            Context app = org.robolectric.RuntimeEnvironment.getApplication(); Pen.sp(app).edit().putBoolean("begruesst", true).commit();
            // Gleiche oder aeltere Version meldet nichts
            String[] t = new String[1]; antwort[0] = info(Update.eigenerCode(app), apk, u, "").getBytes("UTF-8"); Update.suchen(app, x -> t[0] = x); warte(() -> t[0] != null); assertNull(Update.da); assertEquals("Du hast die neueste Version.", t[0]);
            antwort[0] = info(99, apk, u + "/apk", "• Neue Pinsel für Kohle und Kreide\n• Aquarell läuft flüssiger").getBytes("UTF-8");
            Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); Update.suchen(g, null); warte(() -> Update.da != null); shot(g, "60-update");
            // Ohne Erlaubnis fuehrt der Knopf zur Einstellung, danach laeuft das Update
            tipp(g, "Jetzt aktualisieren"); tipp2(ShadowDialog.getLatestDialog(), "Weiter"); ShadowActivity.IntentForResult f = Shadows.shadowOf(g).getNextStartedActivityForResult(); assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, f.intent.getAction());
            android.content.pm.PackageInstaller pi = g.getPackageManager().getPackageInstaller(); assertTrue(pi.getMySessions().isEmpty());
            Shadows.shadowOf(g.getPackageManager()).setCanRequestPackageInstalls(true); Shadows.shadowOf(g).receiveResult(f.intent, Activity.RESULT_CANCELED, null);
            // Robolectric antwortet nach commit() sofort mit einer Meldung ohne Status, daher steht hier danach ein Fehlertext
            warte(() -> Pen.sp(app).getInt("update.code", 0) == 99 && Update.lauf == null && Update.fehler != null); assertTrue(Update.fehler, Update.fehler.startsWith("Android hat das Update abgelehnt"));
            android.content.pm.PackageInstaller.SessionInfo si = pi.getMySessions().get(0); assertEquals(app.getPackageName(), si.getAppPackageName());
            // Android verlangt doch eine Bestaetigung, danach bricht der Nutzer ab
            new Update.Empfang().onReceive(app, new Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, -1).putExtra(Intent.EXTRA_INTENT, new Intent("frage"))); idle(); assertEquals("frage", Shadows.shadowOf((Application) app).getNextStartedActivity().getAction());
            new Update.Empfang().onReceive(app, new Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, 3)); idle(); assertNull(Update.lauf); assertNotNull(finde(g.getWindow().getDecorView(), "Die Installation wurde abgebrochen."));
            // Veraenderte Datei wird nie installiert
            antwort[1] = apk.clone(); antwort[1][5]++; tipp(g, "Jetzt aktualisieren"); warte(() -> Update.fehler != null); assertTrue(Update.fehler, Update.fehler.contains("nicht installiert")); assertNull(Update.lauf);
            // Nach dem Update einmal zeigen, was neu ist
            Pen.sp(app).edit().putInt("update.code", Update.eigenerCode(app)).putString("update.neu", "Testneuigkeit").commit(); Robolectric.buildActivity(Galerie.class).setup(); idle(); assertNotNull(finde(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "Testneuigkeit")); assertFalse(Pen.sp(app).contains("update.code"));
        } finally { h.stop(0); }
    }

    @Test public void h_idee() throws Exception {
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); tipp(g, "Idee oder Fehler melden"); Dialog d = ShadowDialog.getLatestDialog();
        List<EditText> e = new ArrayList<>(); felder(d.getWindow().getDecorView(), e); e.get(0).setText("Eigene Pinsel & Farben speichern"); e.get(1).setText("Dann muss ich sie nicht\njedes Mal neu einstellen.");
        bild(d, "61-idee"); d.dismiss(); tipp(g, "Idee oder Fehler melden"); d = ShadowDialog.getLatestDialog(); e.clear(); felder(d.getWindow().getDecorView(), e); assertEquals("Eigene Pinsel & Farben speichern", e.get(0).getText().toString());
        // Ohne Netz bleibt der Eintrag liegen und geht spaeter genau einmal raus
        tipp2(d, "Fehler"); tipp2(d, "Senden"); warte(() -> ShadowToast.getTextOfLatestToast().startsWith("Gerade nicht erreichbar")); assertEquals("", Pen.sp(g).getString("idee.titel", ""));
        final List<org.json.JSONObject> an = new java.util.concurrent.CopyOnWriteArrayList<>(); final int[] status = {502};
        com.sun.net.httpserver.HttpServer h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        h.createContext("/", x -> { try { an.add(new org.json.JSONObject(new String(x.getRequestBody().readAllBytes(), "UTF-8"))); } catch (org.json.JSONException f) { throw new IOException(f); } byte[] r = "{\"nummer\":12}".getBytes(); x.sendResponseHeaders(status[0], r.length); x.getResponseBody().write(r); x.close(); });
        h.start(); Idee.stelle = "http://127.0.0.1:" + h.getAddress().getPort() + "/";
        try {
            Idee.nachholen(g); warte(() -> an.size() == 1); Idee.leeren(g, null); warte(() -> an.size() == 2); status[0] = 201;
            Robolectric.buildActivity(Galerie.class).setup(); warte(() -> an.size() == 3 && "[]".equals(Pen.sp(g).getString("idee.post", "")));
            org.json.JSONObject o = an.get(2); assertEquals(an.get(0).getString("id"), o.getString("id")); assertEquals("fehler", o.getString("art")); assertEquals("Eigene Pinsel & Farben speichern", o.getString("titel")); assertEquals("Dann muss ich sie nicht\njedes Mal neu einstellen.", o.getString("text")); assertTrue(o.getString("geraet").startsWith("Farbnacht "));
            // Mit Netz kommt sofort die Bestaetigung
            tipp(g, "Idee oder Fehler melden"); d = ShadowDialog.getLatestDialog(); e.clear(); felder(d.getWindow().getDecorView(), e); e.get(0).setText("Zweite Idee"); tipp2(d, "Senden");
            warte(() -> ShadowToast.getTextOfLatestToast().contains("Nummer 12")); assertEquals(4, an.size()); Idee.nachholen(g); assertEquals("[]", Pen.sp(g).getString("idee.post", ""));
        } finally { h.stop(0); }
    }

    /** Startseite ohne Links und Kursliste, alles liegt im Menue. */
    static void startmenue(String bild) throws Exception {
        Pen.sp(RuntimeEnvironment.getApplication()).edit().putBoolean("begruesst", true).commit();
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); View v = g.getWindow().getDecorView(); idle(); shot(g, bild + "-start");
        for (String n : new String[]{"Updates", "Handbuch", Kurse.ALLE[0][0][0]}) assertNull(n, finde(v, n));
        tipp(g, "Menü"); shot(g, bild + "-menue"); tipp(g, "Kurse"); shot(g, bild + "-kurse");
        g.onBackPressed(); idle(); assertNotNull(finde(v, "Handbuch")); g.onBackPressed(); idle(); assertNull(finde(v, "Handbuch")); assertFalse(g.isFinishing());
        tipp(g, "Neu hier? Starte mit einem Kurs"); g.onBackPressed(); idle(); assertNull(finde(v, "Handbuch"));
        tipp(g, "Menü"); tipp(g, "Kurse"); tipp(g, "Aquarell"); assertEquals(2, Shadows.shadowOf(g).getNextStartedActivity().getIntExtra("kurs", -1));
        tipp(g, "Über Farbnacht"); assertEquals("info", Shadows.shadowOf(g).getNextStartedActivity().getStringExtra("seite"));
        tipp(g, "Menü"); tipp(g, "Updates"); assertEquals("updates", Shadows.shadowOf(g).getNextStartedActivity().getStringExtra("seite")); assertNull(finde(v, "Handbuch"));
        tipp(g, "Menü"); tipp(g, "Bild prüfen"); assertEquals(Pruefen.class.getName(), Shadows.shadowOf(g).getNextStartedActivity().getComponent().getClassName());
    }
    @Test public void m_startmenue() throws Exception { startmenue("63"); }
    @Test @Config(qualifiers = "w360dp-h780dp-port-xxhdpi") public void n_handy_startmenue() throws Exception { startmenue("64-handy"); }
    @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void o_quer_startmenue() throws Exception { startmenue("65-quer"); }

    /** Nimmt wie Drive nur bestimmte Schreibmodi an und faellt auf Wunsch aus. */
    public static class Ablage extends ContentProvider {
        static File ziel; static boolean aus; static List<String> modi = new ArrayList<>();
        @Override public boolean onCreate() { return true; }
        @Override public android.os.ParcelFileDescriptor openFile(android.net.Uri u, String m) throws FileNotFoundException { modi.add(m); if (aus || m.equals("wt")) throw new FileNotFoundException("nein"); return android.os.ParcelFileDescriptor.open(ziel, android.os.ParcelFileDescriptor.parseMode(m)); }
        @Override public android.database.Cursor query(android.net.Uri u, String[] p, String s, String[] a, String o) { return null; }
        @Override public String getType(android.net.Uri u) { return Drive.MIME; }
        @Override public android.net.Uri insert(android.net.Uri u, ContentValues v) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] a) { return 0; }
        @Override public int update(android.net.Uri u, ContentValues v, String s, String[] a) { return 0; }
    }

    @Test public void l_drive() throws Exception {
        Context app = org.robolectric.RuntimeEnvironment.getApplication(); Pen.sp(app).edit().putBoolean("begruesst", true).commit();
        Ablage.ziel = File.createTempFile("drive", ".ora"); Ablage.aus = false; Ablage.modi.clear();
        Robolectric.setupContentProvider(Ablage.class, Drive.PAKET + ".storage"); android.net.Uri u = android.net.Uri.parse("content://" + Drive.PAKET + ".storage/document/1");
        // Ohne Drive-App fragt niemand
        Studio s = studio(new Intent()); s.waehle(s.finde("tusche")); strich(s.lw, linie(500, 500, 1500, 700, .3f, 1), 30, 0, 0); s.onBackPressed(); assertTrue(s.isFinishing());
        android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo(); pi.packageName = Drive.PAKET; Shadows.shadowOf(app.getPackageManager()).installPackage(pi);
        // Unberuehrtes Blatt: keine Frage
        s = studio(new Intent()); s.onBackPressed(); assertTrue(s.isFinishing());
        s = studio(new Intent().putExtra("titel", "Hafen")); s.waehle(s.finde("tusche")); strich(s.lw, linie(500, 500, 1500, 700, .3f, 1), 30, 0, 0); s.onBackPressed(); assertFalse(s.isFinishing());
        Dialog d = ShadowDialog.getLatestDialog(); bild(d, "65-drive-frage"); tipp2(d, "In Google Drive sichern"); ShadowActivity.IntentForResult f = Shadows.shadowOf(s).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, f.intent.getAction()); assertEquals("Hafen.ora", f.intent.getStringExtra(Intent.EXTRA_TITLE));
        // Abbrechen laesst das Bild offen, beim zweiten Mal klappt es
        Shadows.shadowOf(s).receiveResult(f.intent, Activity.RESULT_CANCELED, null); assertFalse(s.isFinishing()); final String id = s.d.id; assertNull(Drive.ziel(s, id));
        s.onBackPressed(); tipp2(ShadowDialog.getLatestDialog(), "In Google Drive sichern"); f = Shadows.shadowOf(s).getNextStartedActivityForResult(); Shadows.shadowOf(s).receiveResult(f.intent, Activity.RESULT_OK, new Intent().setData(u)); assertTrue(s.isFinishing());
        warte(() -> Drive.aktuell(app, id)); assertEquals(Arrays.asList("wt", "rwt"), Ablage.modi); assertArrayEquals(java.nio.file.Files.readAllBytes(Store.datei(app, id).toPath()), java.nio.file.Files.readAllBytes(Ablage.ziel.toPath()));
        assertEquals(1, app.getContentResolver().getPersistedUriPermissions().size());
        // Weitermalen ohne Internet: Drive bleibt ausstehend und wird auf der Startseite nachgeholt
        final Studio z = studio(new Intent().putExtra("id", id)); warte(() -> z.d != null); Ablage.aus = true; Thread.sleep(20); z.waehle(z.finde("tusche")); strich(z.lw, linie(500, 900, 1500, 1100, .3f, 1), 30, 0, 0); Ablage.modi.clear(); z.tafel("export"); shot(z, "66-drive-offen"); tipp(z, "Jetzt sichern: Google Drive"); warte(() -> Ablage.modi.size() >= 3); assertFalse(Drive.aktuell(app, id));
        z.onBackPressed(); z.onBackPressed(); assertTrue("fragt nicht noch einmal", z.isFinishing());
        Ablage.aus = false; Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); warte(() -> Drive.aktuell(app, id)); assertArrayEquals(java.nio.file.Files.readAllBytes(Store.datei(app, id).toPath()), java.nio.file.Files.readAllBytes(Ablage.ziel.toPath())); assertTrue(Store.laden(Ablage.ziel).ebenen.size() > 0); shot(g, "67-drive-galerie");
        final Studio y = studio(new Intent().putExtra("id", id)); warte(() -> y.d != null); y.tafel("export"); shot(y, "68-drive-gesichert"); tipp(y, "Trennen"); assertNull(Drive.ziel(app, id)); assertTrue(app.getContentResolver().getPersistedUriPermissions().isEmpty()); assertTrue(Ablage.ziel.length() > 0); y.onBackPressed(); y.onBackPressed(); assertTrue(y.isFinishing());
        // Loeschen vergisst alles
        Drive.verbinden(app, id, u); Store.loeschen(app, id); assertNull(Drive.ziel(app, id));
    }
    static void felder(View v, List<EditText> l) { if (v instanceof EditText) l.add((EditText) v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) felder(((ViewGroup) v).getChildAt(i), l); }

    static void tipp2(Dialog d, String s) { View v = finde(d.getWindow().getDecorView(), s); assertNotNull(v); v.performClick(); idle(); }

    @Test public void d_kurse_gesten() throws Exception {
        Studio s = studio(new Intent().putExtra("kurs", 0)); CanvasView v = s.lw; shot(s, "30-kurs");
        strich(v, linie(500, 700, 1500, 700, .1f, .9f), 60, 0, 0); ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); assertNotNull(finde(s.wurzel, "2 von 8")); shot(s, "31-kurs2");
        assertTrue(s.pen.stiftGesehen); assertFalse(s.pen.fingerMalt());
        // Finger malt jetzt nicht mehr, schiebt aber die Ansicht
        t += 2000; int n = s.d.rueck.size(); float[] m0 = new float[9], m1 = new float[9]; v.m.getValues(m0);
        v.dispatchTouchEvent(ev(0, 900, 900, 1, 0, 0, 1, 0)); for (int i = 1; i < 10; i++) v.dispatchTouchEvent(ev(2, 900 + i * 20, 900, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(ev(1, 1080, 900, 1, 0, 0, 1, 0)); idle(); v.m.getValues(m1); assertEquals(n, s.d.rueck.size()); assertTrue(m1[2] - m0[2] > 100);
        // Handballen direkt nach dem Stift wird ignoriert
        strich(v, linie(500, 800, 900, 800, .5f, .9f), 20, 0, 0); v.m.getValues(m0); v.dispatchTouchEvent(ev(0, 900, 900, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(ev(2, 1100, 900, 1, 0, 0, 1, 0)); v.dispatchTouchEvent(ev(1, 1100, 900, 1, 0, 0, 1, 0)); v.m.getValues(m1); assertEquals(m0[2], m1[2], .01);
        // Stifttaste radiert
        s.d.neueEbene(false); s.waehle(s.finde("tusche")); strich(v, linie(700, 1000, 1200, 1000, 1, 1), 40, 0, 0); Bitmap a = s.d.akt().bmp.copy(Bitmap.Config.ARGB_8888, false); strich(v, linie(700, 1000, 1200, 1000, 1, 1), 40, 0, MotionEvent.BUTTON_STYLUS_PRIMARY); assertTrue(summe(s.d.akt().bmp) < summe(a) / 10); assertEquals("tusche", s.lw.pinsel.id);
        // Lineal
        s.d.neueEbene(false); v.dispatchTouchEvent(ev(0, 500, 500, .6f, 0, 0, 2, 0)); for (int i = 1; i <= 30; i++) v.dispatchTouchEvent(ev(2, 500 + i * 25, 500 + (float) Math.sin(i) * 60, .6f, 0, 0, 2, 0)); ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); v.dispatchTouchEvent(ev(2, 1250, 500, .6f, 0, 0, 2, 0)); v.dispatchTouchEvent(ev(1, 1250, 500, .6f, 0, 0, 2, 0)); idle(); shot(s, "32-lineal");
        int[] z = new int[s.d.w * s.d.h]; Px.get(s.d.akt().bmp, z, 0, s.d.w, 0, 0, s.d.w, s.d.h); int o = 9999, u = 0; for (int i = 0; i < z.length; i++) if (z[i] != 0) { o = Math.min(o, i / s.d.w); u = Math.max(u, i / s.d.w); } assertTrue("gerade " + (u - o), u - o < 22);
    }
    @Test public void f_nass_in_nass() throws Exception {
        Studio s = studio(new Intent()); CanvasView v = s.lw; Brush b = s.finde("aqua_nass"); b.groesse = 200; s.waehle(b);
        for (int j = 0; j < 4; j++) { v.farbe = 0xFF1E6BFF; strich(v, linie(400, 400 + j * 90, 1150, 400 + j * 90, .7f, .8f), 60, 0, 0); }
        for (int j = 0; j < 4; j++) { v.farbe = 0xFFFFD21E; strich(v, linie(950, 400 + j * 90, 1750, 400 + j * 90, .7f, .8f), 60, 0, 0); }
        long a = System.nanoTime(); laeuft(s, 60); System.out.println("ZEIT Aquarell gross " + (System.nanoTime() - a) / 60e6);
        b.standard(); s.waehle(b); v.farbe = 0xFFC1121F; strich(v, linie(500, 1100, 1700, 1200, .1f, 1), 100, 0, 0); laeuft(s, 900); assertNull(s.d.nass); shot(s, "50-nass");
        int c = s.d.farbeAn((int) (s.d.w * .46f), (int) (s.d.h * .33f)); System.out.println("MISCHUNG " + Integer.toHexString(c));
        s.tafel("pinsel"); assertNotNull(finde(s.wurzel, "Wischer")); s.finde("aqua_nass"); shot(s, "51-live"); s.schliessen(); s.tafel("hilfen"); assertNotNull(finde(s.wurzel, "12 Arme")); shot(s, "52-hilfen");
        for (int i = 0; i < Kurse.ALLE.length; i++) for (int k = 1; k < Kurse.ALLE[i].length; k++) { String m = Kurse.ALLE[i][k][2]; if (!m.isEmpty()) assertNotNull(m, s.marke(m)); }
    }
    static long summe(Bitmap b) { int[] z = new int[b.getWidth() * b.getHeight()]; Px.get(b, z, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight()); long s = 0; for (int c : z) s += c >>> 24; return s; }

    /** Setzt die Optik zurueck, weil sie sonst in andere Tests wirkt. */
    @After public void optikZurueck() { Context c = org.robolectric.RuntimeEnvironment.getApplication(); Pen.sp(c).edit().remove("o.stil").remove("o.ecken").remove("o.ziehen").remove("o.kneifen").remove("o.schnell").remove("o.druck").commit(); for (String k : new String[]{"o.welt", "o.akzent"}) Optik.setze(c, k, 0); Optik.setze(c, "o.umgebung", 1); Optik.setze(c, "o.groesse", 1); Optik.setze(c, "o.namen", true); Optik.setze(c, "linkshand", false); }
    static Ui.Bahn bahn(View v, String s) {
        if (v instanceof Ui.Bahn && s.contentEquals(v.getContentDescription())) return (Ui.Bahn) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { Ui.Bahn r = bahn(((ViewGroup) v).getChildAt(i), s); if (r != null) return r; }
        return null;
    }
    static Einstellungen seite(String s) { return Robolectric.buildActivity(Einstellungen.class, new Intent().putExtra("seite", s)).setup().get(); }

    @Test public void i_einstellungen() throws Exception {
        Einstellungen e = seite("optik"); shot(e, "70-optik");
        tipp(e, "Graphit"); assertEquals(1, Optik.welt); shot(e, "71-optik-graphit"); tipp(e, "Tageslicht"); assertEquals(2, Optik.welt); tipp(e, "Glut"); shot(e, "72-optik-hell");
        tipp(e, "Farbnacht"); tipp(e, "Nachtlicht"); tipp(e, "Stift"); shot(e, "73-stift"); tipp(e, "Nur Stift"); assertEquals(1, Pen.laden(e).finger); tipp(e, "Automatisch");
        tipp(e, "Assistent starten"); assertEquals(Kalibrierung.class.getName(), Shadows.shadowOf(e).getNextStartedActivity().getComponent().getClassName());
        tipp(e, "Updates"); shot(e, "74-updates"); tipp(e, "Über"); assertNotNull(finde(e.getWindow().getDecorView(), Einstellungen.WIDMUNG)); assertNotNull(finde(e.getWindow().getDecorView(), "Daniel Hartmann\ntafkardarso(at)web.de")); Einstellungen.Wandbild w = (Einstellungen.Wandbild) finde(e.getWindow().getDecorView(), "Graffiti: Für Meggy, von Tafkardarso"); assertEquals(1, w.weit, 0); w.leeren(); w.spruehen(.5f); shot(e, "75-widmung-halb"); w.spruehen(1);
        ShadowLooper.idleMainLooper(4, java.util.concurrent.TimeUnit.SECONDS); shot(e, "76-widmung");
    }

    @Test public void j_atelier_optik() throws Exception {
        ActivityController<Studio> c = Robolectric.buildActivity(Studio.class, new Intent()); c.setup(); idle(); Studio s = c.get(); CanvasView v = s.lw;
        s.waehle(s.finde("gouache")); v.farbe = 0xFFE07A5F; strich(v, linie(500, 500, 1700, 700, .2f, 1), 80, 0, 0);
        // Schnellzugriff: Pinsel und Stern
        tipp(s, "Pinsel Tusche"); assertEquals("tusche", v.pinsel.id); s.tafel("pinsel"); tipp(s, "Zeichenkohle in den Schnellzugriff"); assertTrue(s.favorit(s.finde("kohle"))); tipp(s, "Zeichenkohle aus dem Schnellzugriff nehmen"); assertFalse(s.favorit(s.finde("kohle"))); s.schliessen();
        tipp(s, "Farbe #C1121F"); assertEquals(0xFFC1121F, v.farbe);
        // Farbtafel: Regler, eigene Palette, zurueck zur vorherigen Farbe
        s.tafel("farbe"); tipp(s, "Regler"); shot(s, "80-farbregler"); tipp(s, "Aktuelle Farbe in die eigene Palette"); assertEquals("ffc1121f", Pen.sp(s).getString("palette", "")); tipp(s, "Farbe #1E6BFF"); assertEquals(0xFF1E6BFF, v.farbe); tipp(s, "Zurück zur vorherigen Farbe"); assertEquals(0xFFC1121F, v.farbe); tipp(s, "Farbrad"); s.schliessen();
        // Deckkraft einer Ebene laesst sich zuruecknehmen
        s.tafel("ebenen"); Ui.Bahn b = bahn(s.tafelRahmen, "Deckkraft"); assertNotNull(b); int n = s.d.rueck.size(); b.c.accept(.4f); b.c.accept(.3f); b.fertig.run(); assertEquals(n + 1, s.d.rueck.size()); assertEquals(.3f, s.d.akt().deckkraft, .001); s.aktion(3); assertEquals(1, s.d.akt().deckkraft, .001); s.schliessen();
        // Nur Leinwand
        tipp(s, "Nur Leinwand"); assertEquals(View.GONE, s.kopf.getVisibility()); shot(s, "81-frei"); s.onBackPressed(); assertEquals(View.VISIBLE, s.kopf.getVisibility()); assertFalse(s.isFinishing());
        for (int i = 1; i < 3; i++) { c.pause(); Optik.setze(s, "o.welt", i); c.resume(); idle(); s.tafel(i == 1 ? "ebenen" : "pinsel"); shot(s, "82-welt" + i); s.schliessen(); }
        c.pause(); Optik.setze(s, "o.welt", 0); Optik.setze(s, "o.groesse", 2); Optik.setze(s, "linkshand", true); c.resume(); idle(); s.tafel("mehr"); shot(s, "83-gross-links"); s.schliessen();
        c.pause(); Optik.setze(s, "o.groesse", 0); Optik.setze(s, "o.namen", false); Optik.setze(s, "linkshand", false); c.resume(); idle(); shot(s, "84-kompakt");
        for (int i = 0; i < 3; i++) for (String t : new String[]{"pinsel", "farbe", "ebenen", "hilfen", "export", "lernen", "mehr"}) { s.tafel(t); idle(); s.schliessen(); }
        // Mit Bildern zeigt die Galerie die Bilder zuerst
        for (int i = 0; i < 3; i++) { s.d.id = "w" + i; s.d.titel = new String[]{"Hafen bei Nacht", "Skizze", "Meggy"}[i]; Store.sichern(s, s.d); }
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); shot(g, "85-galerie"); tipp(g, "Einstellungen"); assertEquals(Einstellungen.class.getName(), Shadows.shadowOf(g).getNextStartedActivity().getComponent().getClassName());
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void k_handy_einstellungen() throws Exception {
        Einstellungen e = seite("optik"); shot(e, "90-handy-optik"); tipp(e, "Über"); ShadowLooper.idleMainLooper(4, java.util.concurrent.TimeUnit.SECONDS); shot(e, "91-handy-info"); tipp(e, "Stift"); shot(e, "92-handy-stift");
        Studio s = studio(new Intent()); s.tafel("farbe"); shot(s, "93-handy-farbe"); s.schliessen(); s.tafel("mehr"); shot(s, "94-handy-menue");
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void e_handy() throws Exception {
        Studio s = studio(new Intent().putExtra("w", 1080).putExtra("h", 1440)); strich(s.lw, linie(300, 900, 900, 1200, .1f, .9f), 60, 0, 0); shot(s, "40-handy"); s.tafel("pinsel"); shot(s, "41-handy-pinsel"); 
        ActivityController<Galerie> c = Robolectric.buildActivity(Galerie.class); c.setup(); shot(c.get(), "42-handy-galerie");
        ActivityController<Kalibrierung> k = Robolectric.buildActivity(Kalibrierung.class, new Intent().putExtra("fein", true)); k.setup(); shot(k.get(), "43-handy-fein");
    }
}

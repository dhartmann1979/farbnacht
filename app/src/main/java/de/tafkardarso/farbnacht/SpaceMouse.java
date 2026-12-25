package de.tafkardarso.farbnacht;

import android.app.*;
import android.content.*;
import android.hardware.usb.*;
import android.os.*;
import android.view.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.TimeoutException;

/**
 * 3D-Maus von 3Dconnexion: verschiebt, zoomt und dreht das Blatt, die Tasten sind frei belegbar.
 * Am USB-Anschluss (Kabel oder Funkempfaenger) liest Farbnacht die Berichte selbst, weil Android die Achsen der
 * meisten Modelle nicht weitergibt. Ueber Bluetooth kommen sie, falls Android das Geraet als Joystick meldet.
 */
final class SpaceMouse {
    /** Wer die Bewegungen und Tasten bekommt. Alles kommt auf dem UI-Thread. */
    interface Ziel {
        /** Einmal je Bild, solange die Kappe ausgelenkt ist: Weg in dp, Zoomfaktor, Grad im Uhrzeigersinn. */
        void bewegt(float dx, float dy, float zoom, float grad);
        void taste(int nr, boolean unten);
        void lage();
    }

    static final String[][] AKTION = {{"nichts", "Nichts"}, {"werkzeuge", "Werkzeugmenü"}, {"farbe", "Farbmenü"}, {"pinsel", "Pinselmenü"}, {"ebenen", "Ebenen"}, {"mehr", "Menü"},
            {"undo", "Rückgängig"}, {"redo", "Wiederholen"}, {"radierer", "Radierer (halten)"}, {"pipette", "Pipette (halten)"}, {"letzter", "Letzter Pinsel"}, {"groesser", "Pinsel größer"}, {"kleiner", "Pinsel kleiner"},
            {"einpassen", "Ansicht einpassen"}, {"gerade", "Blatt gerade stellen"}, {"drehsperre", "Drehen an/aus"}, {"frei", "Nur Leinwand"}};
    private static final int LOGITECH = 0x046D, DREID = 0x256F;
    /** 3D-Maeuse aus der Zeit, als 3Dconnexion zu Logitech gehoerte. Andere Logitech-Geraete bleiben unberuehrt. */
    private static final List<Integer> ALT = Arrays.asList(0xC603, 0xC605, 0xC606, 0xC621, 0xC623, 0xC625, 0xC626, 0xC627, 0xC628, 0xC629, 0xC62B);
    /** Fuer diese fragt Android beim Einstecken von selbst, siehe res/xml/spacemouse.xml. */
    private static final List<Integer> NEU = Arrays.asList(0xC62E, 0xC62F, 0xC631, 0xC632, 0xC633, 0xC635, 0xC636, 0xC638, 0xC63A, 0xC641, 0xC652, 0xC658);
    private static final String ERLAUBT = "de.tafkardarso.farbnacht.SPACEMOUSE";
    private static final float VOLL = 350, TOT = .08f;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Context app;
    private static Ziel ziel;
    private static Leser leser;
    private static final Set<String> gefragt = new HashSet<>();

    /** Auslenkung -1..1: rechts, zu dir hin, hochgezogen, gekippt vor, gekippt seitlich, gedreht im Uhrzeigersinn. */
    static final float[] achse = new float[6];
    private static long tastenBits, tastenCodes, unten;
    static int akku = -1, letzteTaste = -1;
    /** Name der verbundenen Maus oder leer. */
    static String name = "";

    static float tSchieben = 1, tZoom = 1, tDrehen = 1;
    static boolean drehen = true, einzeln, umSchieben, umZoom, umDrehen;

    private SpaceMouse() { }

    // ---------- Einstellungen ----------
    static void laden(Context c) {
        SharedPreferences s = Pen.sp(c);
        tSchieben = s.getFloat("sm.schieben", 1); tZoom = s.getFloat("sm.zoom", 1); tDrehen = s.getFloat("sm.drehen", 1);
        drehen = s.getBoolean("sm.drehAn", true); einzeln = s.getBoolean("sm.einzeln", false);
        umSchieben = s.getBoolean("sm.umSchieben", false); umZoom = s.getBoolean("sm.umZoom", false); umDrehen = s.getBoolean("sm.umDrehen", false);
    }

    static void setze(Context c, String n, boolean v) { Pen.sp(c).edit().putBoolean(n, v).apply(); laden(c); }
    static void setze(Context c, String n, float v) { Pen.sp(c).edit().putFloat(n, v).apply(); laden(c); }

    static String aktion(Context c, int nr) { return Pen.sp(c).getString("sm.t" + nr, nr == 0 ? "werkzeuge" : nr == 1 ? "farbe" : "nichts"); }
    static void aktion(Context c, int nr, String a) { Pen.sp(c).edit().putString("sm.t" + nr, a).apply(); }
    static String aktionName(String a) { for (String[] x : AKTION) if (x[0].equals(a)) return x[1]; return AKTION[0][1]; }
    static String tastenName(int nr) { return nr == 0 ? "Linke Taste" : nr == 1 ? "Rechte Taste" : "Taste " + (nr + 1); }

    /** Links und rechts gibt es immer, weitere Tasten erscheinen, sobald sie einmal gedrueckt wurden. */
    static TreeSet<Integer> tasten(Context c) {
        TreeSet<Integer> t = new TreeSet<>(Arrays.asList(0, 1));
        long b = Pen.sp(c).getLong("sm.gesehen", 0);
        for (int i = 0; i < 64; i++) if ((b >> i & 1) != 0) t.add(i);
        return t;
    }

    // ---------- An und aus ----------
    private static final Runnable ZU = SpaceMouse::trennen;
    private static BroadcastReceiver empfang;

    /** In onResume. Beim Wechsel zwischen Fenstern bleibt die Verbindung bestehen. */
    static void an(Activity a, Ziel z) {
        app = a.getApplicationContext();
        H.removeCallbacks(ZU);
        laden(app);
        ruhe();
        ziel = z;
        if (empfang == null) {
            empfang = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { gemeldet(i); } };
            IntentFilter f = new IntentFilter(ERLAUBT);
            f.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED); f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(empfang, f, Context.RECEIVER_NOT_EXPORTED); else app.registerReceiver(empfang, f);
        }
        verbinden(false);
    }

    /** In onPause. */
    static void aus(Ziel z) {
        if (ziel != z) return;
        ruhe();
        ziel = null;
        H.removeCallbacks(ZU); H.postDelayed(ZU, 1500);
    }

    private static void trennen() {
        if (empfang != null) { app.unregisterReceiver(empfang); empfang = null; }
        if (leser != null) leser.lauf = false;
        leser = null; name = ""; akku = -1;
    }

    /** Alles loslassen, damit nichts weiterlaeuft oder gedrueckt haengen bleibt. */
    private static void ruhe() {
        Arrays.fill(achse, 0);
        tastenBits = tastenCodes = 0;
        tastenMelden();
    }

    private static void gemeldet(Intent i) {
        UsbDevice g = i.getParcelableExtra(UsbManager.EXTRA_DEVICE);
        if (g == null || !passt(g.getVendorId(), g.getProductId())) return;
        if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(i.getAction())) {
            gefragt.remove(g.getDeviceName());
            if (leser != null && leser.geraet.equals(g.getDeviceName())) weg(leser);
        } else {
            // Bekannte Modelle: Android zeigt beim Einstecken schon seine eigene Frage
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(i.getAction()) && (ALT.contains(g.getProductId()) || NEU.contains(g.getProductId()))) gefragt.add(g.getDeviceName());
            verbinden(false);
        }
        if (ziel != null) ziel.lage();
    }

    private static void weg(Leser l) {
        l.lauf = false;
        if (leser != l) return;
        leser = null; name = ""; akku = -1;
        ruhe();
        if (ziel != null) ziel.lage();
    }

    static boolean passt(int hersteller, int produkt) { return hersteller == DREID || hersteller == LOGITECH && ALT.contains(produkt); }

    private static UsbDevice suchen(UsbManager m) {
        if (m == null) return null;
        for (UsbDevice g : m.getDeviceList().values()) if (passt(g.getVendorId(), g.getProductId()) && !kandidaten(g).isEmpty()) return g;
        return null;
    }

    /** Steckt eine 3D-Maus, die Farbnacht noch nicht lesen darf? */
    static boolean erlaubnisFehlt(Context c) {
        UsbManager m = c.getSystemService(UsbManager.class); UsbDevice g = suchen(m);
        return g != null && !m.hasPermission(g);
    }

    /** Meldet Android selbst eine 3D-Maus, zum Beispiel ueber Bluetooth? */
    static String vonAndroid() {
        for (int id : InputDevice.getDeviceIds()) { InputDevice g = InputDevice.getDevice(id); if (g != null && passt(g.getVendorId(), g.getProductId()) && g.supportsSource(InputDevice.SOURCE_JOYSTICK)) return g.getName(); }
        return null;
    }

    /** nochmal: auch dann um Erlaubnis bitten, wenn sie fuer dieses Einstecken schon abgelehnt wurde. */
    static void verbinden(boolean nochmal) {
        if (leser != null || app == null) return;
        UsbManager m = app.getSystemService(UsbManager.class);
        UsbDevice g = suchen(m);
        if (g == null) return;
        if (!m.hasPermission(g)) {
            if (!gefragt.add(g.getDeviceName()) && !nochmal) return;
            m.requestPermission(g, PendingIntent.getBroadcast(app, 0, new Intent(ERLAUBT).setPackage(app.getPackageName()), Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
            return;
        }
        UsbDeviceConnection c;
        try { c = m.openDevice(g); } catch (RuntimeException e) { c = null; }
        if (c == null) return;
        name = g.getProductName() == null ? "SpaceMouse" : g.getProductName();
        leser = new Leser(g, c);
        leser.start();
        H.post(() -> { if (ziel != null) ziel.lage(); });
    }

    /** Nur HID ohne Boot-Protokoll: Tastatur- und Mausteil eines Empfaengers bleiben bei Android. */
    private static List<UsbInterface> kandidaten(UsbDevice g) {
        List<UsbInterface> l = new ArrayList<>();
        for (int i = 0; i < g.getInterfaceCount(); i++) { UsbInterface f = g.getInterface(i); if (f.getInterfaceClass() == UsbConstants.USB_CLASS_HID && f.getInterfaceProtocol() == 0 && eingang(f) != null) l.add(f); }
        return l;
    }

    private static UsbEndpoint eingang(UsbInterface f) {
        for (int i = 0; i < f.getEndpointCount(); i++) { UsbEndpoint e = f.getEndpoint(i); if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_INT && e.getDirection() == UsbConstants.USB_DIR_IN) return e; }
        return null;
    }

    /** Beschreibt der HID-Deskriptor einen Multi-axis Controller (Seite 1, Verwendung 8)? */
    static boolean mehrachsig(byte[] b, int n) {
        int seite = 0, art = 0;
        for (int i = 0; i < n; ) {
            int k = b[i] & 255, g = (k & 3) == 3 ? 4 : k & 3, w = 0;
            if (k == 0xFE) { i += 3 + (i + 1 < n ? b[i + 1] & 255 : 0); continue; }
            for (int j = 0; j < g && i + 1 + j < n; j++) w |= (b[i + 1 + j] & 255) << 8 * j;
            if ((k & 0xFC) == 0x04) seite = w;
            else if ((k & 0xFC) == 0x08) art = w;
            else if ((k & 0xFC) == 0xA0) { if (seite == 1 && art == 8) return true; art = 0; }
            i += 1 + g;
        }
        return false;
    }

    private static final class Leser extends Thread {
        final String geraet; private final UsbDevice g; private final UsbDeviceConnection c;
        volatile boolean lauf = true;
        Leser(UsbDevice g, UsbDeviceConnection c) { super("SpaceMouse"); this.g = g; this.c = c; geraet = g.getDeviceName(); setDaemon(true); }

        @Override public void run() {
            List<UsbInterface> belegt = new ArrayList<>(); List<UsbRequest> anfragen = new ArrayList<>();
            try {
                for (UsbInterface f : kandidaten(g)) {
                    // Eine gerade beendete Verbindung gibt den Anschluss erst nach einem Augenblick frei
                    boolean mein = c.claimInterface(f, true);
                    for (int i = 0; !mein && lauf && i < 5; i++) { SystemClock.sleep(120); mein = c.claimInterface(f, true); }
                    if (!mein) continue;
                    byte[] b = new byte[1024];
                    int n = c.controlTransfer(0x81, 6, 0x2200, f.getId(), b, b.length, 500); // GET_DESCRIPTOR, HID-Bericht
                    if (n > 0 && !mehrachsig(b, n)) { c.releaseInterface(f); continue; }
                    belegt.add(f);
                    UsbEndpoint e = eingang(f);
                    ByteBuffer p = ByteBuffer.allocate(e.getMaxPacketSize());
                    UsbRequest r = new UsbRequest();
                    if (!r.initialize(c, e)) continue;
                    r.setClientData(p); anfragen.add(r);
                    r.queue(p);
                }
                long zuletzt = SystemClock.uptimeMillis();
                while (lauf && !anfragen.isEmpty()) {
                    UsbRequest r;
                    try { r = c.requestWait(300); }
                    catch (TimeoutException e) {
                        // Ausgelenkt sendet die Maus laufend. Bleibt das aus, ging der letzte Bericht verloren.
                        if (zuletzt != 0 && SystemClock.uptimeMillis() - zuletzt > 900) { zuletzt = 0; H.post(() -> { if (leser == this) Arrays.fill(achse, 0); }); }
                        continue;
                    }
                    if (r == null) break;
                    ByteBuffer p = (ByteBuffer) r.getClientData();
                    final byte[] b = Arrays.copyOf(p.array(), p.position());
                    zuletzt = SystemClock.uptimeMillis();
                    H.post(() -> { if (leser == this) bericht(b); });
                    p.clear();
                    if (!r.queue(p)) break;
                }
            } catch (RuntimeException e) { // beim Abziehen mitten im Lesen
            } finally {
                for (UsbRequest r : anfragen) { r.cancel(); r.close(); }
                for (UsbInterface f : belegt) c.releaseInterface(f);
                c.close();
                H.post(() -> weg(this));
            }
        }
    }

    // ---------- Berichte ----------
    private static float wert(byte[] b, int i) { return Px.clamp((short) (b[i] & 255 | b[i + 1] << 8) / VOLL, -1, 1); }

    /** Ein HID-Bericht: 1 Verschiebung (bei Funkmodellen samt Drehung), 2 Drehung, 3 Tasten als Bits, 28 Tasten als Nummern, 23 Akku. */
    static void bericht(byte[] b) {
        if (b.length < 2) return;
        switch (b[0]) {
            case 1:
                if (b.length < 7) return;
                achse[0] = wert(b, 1); achse[1] = wert(b, 3); achse[2] = -wert(b, 5);
                if (b.length >= 13) for (int i = 0; i < 3; i++) achse[3 + i] = wert(b, 7 + 2 * i);
                los(); break;
            case 2:
                if (b.length < 7) return;
                for (int i = 0; i < 3; i++) achse[3 + i] = wert(b, 1 + 2 * i);
                los(); break;
            case 3:
                tastenBits = 0;
                for (int i = 1; i < Math.min(b.length, 9); i++) tastenBits |= (b[i] & 255L) << 8 * (i - 1);
                tastenMelden(); break;
            case 28:
                tastenCodes = 0;
                for (int i = 1; i + 1 < b.length; i += 2) { int k = b[i] & 255 | (b[i + 1] & 255) << 8; if (k > 0 && k <= 64) tastenCodes |= 1L << k - 1; }
                tastenMelden(); break;
            case 23:
                int a = b[1] & 255;
                if (a <= 100 && a != akku) { akku = a; if (ziel != null) ziel.lage(); }
        }
    }

    private static void tastenMelden() {
        long neu = tastenBits | tastenCodes, um = neu ^ unten;
        unten = neu;
        if (ziel == null || um == 0) return;
        for (int i = 0; i < 64; i++) if ((um >> i & 1) != 0) {
            boolean an = (neu >> i & 1) != 0;
            if (an) {
                letzteTaste = i;
                SharedPreferences s = Pen.sp(app); long g = s.getLong("sm.gesehen", 0);
                if ((g >> i & 1) == 0) s.edit().putLong("sm.gesehen", g | 1L << i).apply();
            }
            ziel.taste(i, an);
        }
    }

    // ---------- Was Android selbst meldet ----------
    private static boolean unsere(InputEvent e) { InputDevice g = e.getDevice(); return g != null && passt(g.getVendorId(), g.getProductId()); }

    /** Aus dispatchGenericMotionEvent. */
    static boolean bewegung(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || !unsere(e)) return false;
        joystick(e);
        return true;
    }

    static void joystick(MotionEvent e) {
        int[] a = {MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RX, MotionEvent.AXIS_RY, MotionEvent.AXIS_RZ};
        for (int i = 0; i < 6; i++) achse[i] = Px.clamp(e.getAxisValue(a[i]), -1, 1) * (i == 2 ? -1 : 1);
        los();
    }

    /** Aus dispatchKeyEvent. */
    static boolean taste(KeyEvent e) {
        int nr = e.getKeyCode() - KeyEvent.KEYCODE_BUTTON_1;
        if (nr < 0 || nr > 15 || !unsere(e)) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) tastenBits |= 1L << nr; else tastenBits &= ~(1L << nr);
        tastenMelden();
        return true;
    }

    // ---------- Bewegung ----------
    private static boolean laeuft;
    private static long letztesBild;

    private static void los() {
        if (laeuft || ziel == null) return;
        laeuft = true; letztesBild = 0;
        Choreographer.getInstance().postFrameCallback(SpaceMouse::bild);
    }

    private static void bild(long ns) {
        float dt = letztesBild == 0 ? 1 / 60f : Math.min(.05f, (ns - letztesBild) / 1e9f);
        letztesBild = ns;
        float[] w = weg(achse, dt);
        if (ziel == null || w == null) { laeuft = false; return; }
        ziel.bewegt(w[0], w[1], w[2], w[3]);
        Choreographer.getInstance().postFrameCallback(SpaceMouse::bild);
    }

    /** Kleine Auslenkung fein, grosse schnell. Das Zittern um die Mitte zaehlt nicht. */
    static float kurve(float v, float tot) { float a = Math.abs(v); return a <= tot ? 0 : Math.signum(v) * (float) Math.pow((a - tot) / (1 - tot), 1.7); }

    /** Bewegung in dt Sekunden: Weg x, Weg y, Zoomfaktor, Grad. Null in Ruhe. */
    static float[] weg(float[] a, float dt) {
        float x = kurve(a[0], TOT), y = kurve(a[1], TOT), z = kurve(a[2], TOT + .04f), r = drehen ? kurve(a[5], TOT + .06f) : 0;
        if (einzeln) {
            float s = Math.max(Math.abs(x), Math.abs(y)), m = Math.max(s, Math.max(Math.abs(z), Math.abs(r)));
            if (s < m) x = y = 0;
            if (Math.abs(z) < m) z = 0;
            if (Math.abs(r) < m) r = 0;
        }
        if (x == 0 && y == 0 && z == 0 && r == 0) return null;
        float s = 1500 * tSchieben * dt * (umSchieben ? -1 : 1);
        return new float[]{x * s, y * s, (float) Math.exp(z * 2.4f * tZoom * dt * (umZoom ? -1 : 1)), r * 130 * tDrehen * dt * (umDrehen ? -1 : 1)};
    }

    /**
     * Startet Android beim Einstecken einer 3D-Maus und merkt sich so die Erlaubnis. Zeigt selbst nichts:
     * Laeuft Farbnacht schon, kommt das offene Fenster zurueck, sonst oeffnet sich die Startseite.
     */
    public static final class Tor extends Activity {
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            finish();
            for (ActivityManager.AppTask t : getSystemService(ActivityManager.class).getAppTasks()) if (t.getTaskInfo().taskId != getTaskId()) { t.moveToFront(); return; }
            startActivity(new Intent(this, Galerie.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }
}

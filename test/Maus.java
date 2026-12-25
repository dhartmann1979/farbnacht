package de.tafkardarso.farbnacht;
import android.content.*; import android.graphics.*; import android.hardware.usb.*; import android.view.*;
import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*;

/** SpaceMouse: Berichte, Bewegung, Tasten und Einstellungen. Die Berichte sind nachgebildet, ein echtes Geraet ist nicht beteiligt. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Maus {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    @Before public void ohneNetz() { Update.quelle = Idee.stelle = "http://127.0.0.1:1/"; Update.da = null; Update.lauf = Update.fehler = null; SpaceMouse.letzteTaste = SpaceMouse.akku = -1; }

    static byte[] b(int art, int... w) { byte[] r = new byte[1 + 2 * w.length]; r[0] = (byte) art; for (int i = 0; i < w.length; i++) { r[1 + 2 * i] = (byte) w[i]; r[2 + 2 * i] = (byte) (w[i] >> 8); } return r; }
    /** Laesst n Millisekunden vergehen, mit einem Bild alle 16 ms. Ohne das bliebe die Uhr zwischen den Bildern stehen. */
    static void ms(int n) { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16)); for (int i = 0; i < n; i += 16) ShadowLooper.idleMainLooper(16, java.util.concurrent.TimeUnit.MILLISECONDS); ShadowChoreographer.setPaused(false); }
    static float[] m(CanvasView v) { float[] f = new float[9]; v.m.getValues(f); return f; }
    static float winkel(CanvasView v) { float[] f = m(v); return (float) Math.toDegrees(Math.atan2(f[3], f[0])); }
    /** Taste nr druecken und loslassen, wie es die Maus als Bits schickt. */
    static void druck(int nr) { byte[] d = new byte[5]; d[0] = 3; d[1 + nr / 8] = (byte) (1 << nr % 8); SpaceMouse.bericht(d); SpaceMouse.bericht(new byte[]{3, 0, 0, 0, 0}); T.idle(); }

    @Test public void m_maus_bewegt() {
        Studio s = T.studio(new Intent()); CanvasView v = s.lw; v.einpassen();
        float[] a = m(v); float z = v.zoom();
        // Zittern um die Mitte bewegt nichts
        SpaceMouse.bericht(b(1, 15, -20, 25)); SpaceMouse.bericht(b(2, 0, 0, 30)); ms(200); assertArrayEquals(a, m(v), 0);
        // Nach rechts und zu dir hin: das Blatt geht nach rechts und nach unten
        SpaceMouse.bericht(b(1, 200, 0, 0)); ms(150); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50); float[] c = m(v); assertTrue(c[2] > a[2] + 20); assertEquals(a[5], c[5], .01);
        ms(300); assertArrayEquals("steht nach dem Loslassen", c, m(v), 0);
        SpaceMouse.bericht(b(1, 0, 200, 0)); ms(150); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50); assertTrue(m(v)[5] > c[5] + 20);
        // Hochziehen vergroessert, Herunterdruecken verkleinert
        SpaceMouse.bericht(b(1, 0, 0, -300)); ms(300); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50); float gross = v.zoom(); assertTrue(z + " -> " + gross, gross > z * 1.2f);
        SpaceMouse.bericht(b(1, 0, 0, 300)); ms(300); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50); assertTrue(v.zoom() < gross);
        // Drehen im eigenen Bericht (Kabelmodelle) und im langen Bericht (Funkmodelle)
        SpaceMouse.bericht(b(2, 0, 0, 300)); ms(200); SpaceMouse.bericht(b(2, 0, 0, 0)); ms(50); float w = winkel(v); assertTrue("" + w, w > 5);
        SpaceMouse.bericht(b(1, 0, 0, 0, 0, 0, -300)); ms(200); SpaceMouse.bericht(b(1, 0, 0, 0, 0, 0, 0)); ms(50); assertTrue(winkel(v) < w - 5);
        // Das Blatt geht nie ganz verloren und die Zoomgrenzen halten
        SpaceMouse.bericht(b(1, 350, 350, 0)); ms(8000); RectF r = new RectF(0, 0, s.d.w, s.d.h); v.m.mapRect(r); assertTrue(r.left < v.getWidth() && r.top < v.getHeight());
        SpaceMouse.bericht(b(1, 0, 0, -350)); ms(9000); assertTrue(v.zoom() <= 40); SpaceMouse.bericht(b(1, 0, 0, 350)); ms(9000); assertTrue(v.zoom() >= .04f); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50);
        // Beim Malen bleibt das Blatt stehen
        v.einpassen(); a = m(v); v.dispatchTouchEvent(T.ev(0, 900, 700, .5f, 0, 0, 2, 0)); SpaceMouse.bericht(b(1, 350, 0, 0)); ms(200); assertArrayEquals(a, m(v), 0); v.dispatchTouchEvent(T.ev(1, 900, 700, 0, 0, 0, 2, 0)); ms(200); assertTrue(m(v)[2] > a[2]); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50);
        // Joystick-Weg fuer Bluetooth
        v.einpassen(); a = m(v); MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); MotionEvent.PointerCoords pc = new MotionEvent.PointerCoords(); pc.setAxisValue(MotionEvent.AXIS_X, -.8f);
        MotionEvent e = MotionEvent.obtain(1, 1, 2, 1, new MotionEvent.PointerProperties[]{pp}, new MotionEvent.PointerCoords[]{pc}, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_JOYSTICK, 0);
        assertFalse("fremde Gamepads bleiben unberuehrt", SpaceMouse.bewegung(e)); SpaceMouse.joystick(e); ms(150); assertTrue(m(v)[2] < a[2] - 20); SpaceMouse.bericht(b(1, 0, 0, 0)); ms(50);
    }

    @Test public void n_maus_rechnung() {
        SpaceMouse.laden(RuntimeEnvironment.getApplication());
        float[] a = {.9f, 0, .5f, 0, 0, .4f}, w = SpaceMouse.weg(a, .01f); assertTrue(w[0] > 0 && w[2] > 1 && w[3] > 0);
        SpaceMouse.einzeln = true; w = SpaceMouse.weg(a, .01f); assertTrue(w[0] > 0); assertEquals(1, w[2], 0); assertEquals(0, w[3], 0); SpaceMouse.einzeln = false;
        SpaceMouse.drehen = false; assertNull(SpaceMouse.weg(new float[]{0, 0, 0, 0, 0, 1}, .01f)); SpaceMouse.drehen = true;
        SpaceMouse.umZoom = true; assertTrue(SpaceMouse.weg(new float[]{0, 0, 1, 0, 0, 0}, .01f)[2] < 1); SpaceMouse.umZoom = false;
        assertTrue(SpaceMouse.passt(0x256F, 0xC63A)); assertTrue(SpaceMouse.passt(0x046D, 0xC626)); assertFalse("Logitech-Maus", SpaceMouse.passt(0x046D, 0xC52B));
        byte[] maus = {5, 1, 9, 2, (byte) 0xA1, 1, 9, 8, (byte) 0xC0}, dreid = {5, 1, 9, 8, (byte) 0xA1, 1, 9, 1, (byte) 0xC0};
        assertFalse(SpaceMouse.mehrachsig(maus, maus.length)); assertTrue(SpaceMouse.mehrachsig(dreid, dreid.length));
    }

    @Test public void o_maus_tasten() throws Exception {
        ActivityController<Studio> c = Robolectric.buildActivity(Studio.class, new Intent()).setup(); T.idle(); Studio s = c.get(); CanvasView v = s.lw;
        druck(0); assertEquals("werkzeuge", s.offen); T.shot(s, "95-werkzeugmenue"); T.finde(s.tafelRahmen, "Füllen").performClick(); T.idle(); assertEquals(CanvasView.Werkzeug.FUELLEN, v.werkzeug); assertNull(s.offen);
        druck(1); assertEquals("farbe", s.offen); druck(1); assertNull(s.offen);
        // Dieselbe Taste als Bit und als Nummer gemeldet zaehlt nur einmal
        SpaceMouse.bericht(new byte[]{3, 1, 0}); SpaceMouse.bericht(new byte[]{28, 1, 0, 0, 0}); assertEquals("werkzeuge", s.offen); SpaceMouse.bericht(new byte[]{3, 0, 0}); SpaceMouse.bericht(new byte[]{28, 0, 0, 0, 0}); assertEquals("werkzeuge", s.offen); s.schliessen();
        // Radierer, solange gedrueckt
        SpaceMouse.aktion(s, 0, "radierer"); s.waehle(s.finde("tusche")); T.strich(v, T.linie(700, 700, 1200, 700, 1, 1), 40, 0, 0); long voll = T.summe(s.d.akt().bmp);
        SpaceMouse.bericht(new byte[]{3, 1, 0}); T.strich(v, T.linie(700, 700, 1200, 700, 1, 1), 40, 0, 0); SpaceMouse.bericht(new byte[]{3, 0, 0}); assertTrue(T.summe(s.d.akt().bmp) < voll / 10); assertEquals(0, v.gehalten);
        SpaceMouse.aktion(s, 0, "undo"); druck(0); assertEquals(voll, T.summe(s.d.akt().bmp)); SpaceMouse.aktion(s, 0, "redo"); druck(0); assertTrue(T.summe(s.d.akt().bmp) < voll / 10);
        SpaceMouse.bericht(b(2, 0, 0, 300)); ms(200); SpaceMouse.bericht(b(2, 0, 0, 0)); ms(50); assertTrue(winkel(v) > 5); SpaceMouse.aktion(s, 0, "gerade"); druck(0); assertEquals(0, winkel(v), .01);
        float g = v.pinsel.groesse; SpaceMouse.aktion(s, 0, "groesser"); druck(0); assertTrue(v.pinsel.groesse > g);
        // Gehaltene Taste haengt nach dem Verlassen nicht
        SpaceMouse.aktion(s, 0, "radierer"); SpaceMouse.bericht(new byte[]{3, 1, 0}); assertEquals(1, v.gehalten); c.pause(); assertEquals(0, v.gehalten);
        for (String[] a : SpaceMouse.AKTION) assertEquals(a[1], SpaceMouse.aktionName(a[0]));
    }

    @Test public void p_maus_einstellungen() throws Exception {
        Einstellungen e = T.seite("maus"); assertNotNull(T.finde(e.getWindow().getDecorView(), "Keine SpaceMouse verbunden")); assertNull(T.finde(e.getWindow().getDecorView(), "Taste 13"));
        druck(12); assertNotNull(T.finde(e.getWindow().getDecorView(), "Taste 13")); assertNotNull(T.finde(e.getWindow().getDecorView(), "Zuletzt gedrückt: Taste 13"));
        T.tipp(e, "Werkzeugmenü"); android.app.Dialog d = ShadowDialog.getLatestDialog(); T.bild(d, "97-maus-belegen"); T.tipp2(d, "Ebenen"); assertEquals("ebenen", SpaceMouse.aktion(e, 0)); assertNotNull(T.finde(e.getWindow().getDecorView(), "Ebenen"));
        SpaceMouse.bericht(b(1, 120, 60, -200, 0, 0, 200)); ms(250); T.shot(e, "96-maus"); SpaceMouse.bericht(b(1, 0, 0, 0, 0, 0, 0)); SpaceMouse.bericht(new byte[]{23, 80, 0}); assertEquals(80, SpaceMouse.akku);
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void q_maus_handy() throws Exception { T.shot(T.seite("maus"), "98-handy-maus"); Studio s = T.studio(new Intent()); druck(0); T.shot(s, "99-handy-werkzeuge"); }

    static Object neu(String k, Object... a) throws Exception { for (java.lang.reflect.Constructor<?> c : Class.forName(k).getDeclaredConstructors()) if (c.getParameterCount() == a.length && a.length > 0 && c.getParameterTypes()[0] != android.os.Parcel.class) { c.setAccessible(true); return c.newInstance(a); } throw new AssertionError(k); }
    static void ruf(Object o, String n, Object a) throws Exception { for (java.lang.reflect.Method m : o.getClass().getDeclaredMethods()) if (m.getName().equals(n)) { m.setAccessible(true); m.invoke(o, a); return; } throw new AssertionError(n); }
    /** Nachgebildetes USB-Geraet mit einer HID-Schnittstelle. */
    static UsbDevice geraet(int hersteller, int produkt, int protokoll) throws Exception {
        Object e = neu("android.hardware.usb.UsbEndpoint", 0x81, 3, 32, 8), f = neu("android.hardware.usb.UsbInterface", 0, 0, "", 3, 0, protokoll), k = neu("android.hardware.usb.UsbConfiguration", 1, "", 0x80, 50);
        ruf(f, "setEndpoints", new android.os.Parcelable[]{(UsbEndpoint) e}); ruf(k, "setInterfaces", new android.os.Parcelable[]{(UsbInterface) f});
        java.lang.reflect.Constructor<?> c = null; for (java.lang.reflect.Constructor<?> x : UsbDevice.class.getDeclaredConstructors()) if (x.getParameterCount() > 0 && x.getParameterTypes()[0] == String.class) c = x;
        Class<?>[] p = c.getParameterTypes(); Object[] a = new Object[p.length]; int z = 0, s = 0;
        for (int i = 0; i < p.length; i++) a[i] = p[i] == int.class ? new int[]{hersteller, produkt, 0, 0, 0}[z++] : p[i] == boolean.class ? (Object) false : p[i] == String.class ? new String[]{"/dev/bus/usb/001/00" + protokoll, "3Dconnexion", "SpaceMouse Wireless", "1", "1"}[s++] : p[i].isArray() ? new UsbConfiguration[]{(UsbConfiguration) k} : java.lang.reflect.Proxy.newProxyInstance(p[i].getClassLoader(), new Class<?>[]{p[i]}, (o, q, r) -> null);
        c.setAccessible(true); return (UsbDevice) c.newInstance(a);
    }
    /** Eingesteckt ohne Erlaubnis: Hinweis mit Knopf. Tastatur, Maus und fremde Geraete bleiben in Ruhe. */
    @Test public void r_maus_erlaubnis() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); ShadowUsbManager m = Shadows.shadowOf(c.getSystemService(UsbManager.class));
        m.addOrUpdateUsbDevice(geraet(0x256F, 0xC650, 2), false); assertFalse(SpaceMouse.erlaubnisFehlt(c));
        UsbDevice g = geraet(0x256F, 0xC63A, 0); m.addOrUpdateUsbDevice(g, false); assertTrue(SpaceMouse.erlaubnisFehlt(c));
        Einstellungen e = T.seite("maus"); T.idle(); assertNotNull(T.finde(e.getWindow().getDecorView(), "SpaceMouse gefunden")); T.shot(e, "96-maus-erlaubnis"); T.tipp(e, "Verbinden");
        m.addOrUpdateUsbDevice(g, true); assertFalse(SpaceMouse.erlaubnisFehlt(c));
        ActivityController<SpaceMouse.Tor> t = Robolectric.buildActivity(SpaceMouse.Tor.class).create(); assertTrue(t.get().isFinishing());
    }
}

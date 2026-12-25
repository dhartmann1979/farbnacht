package de.tafkardarso.farbnacht;
import android.app.*; import android.bluetooth.*; import android.bluetooth.le.*; import android.content.*; import android.graphics.*; import android.print.*; import android.view.*;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*;

/** Drucken: Umrechnung in Schwarzweiss, Sprachen der Thermodrucker gegen nachgebaute Drucker, Bluetooth-Ablauf und Druckmenue. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Druck {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    static byte[] hex(String s) { s = s.replace(" ", ""); byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16); return b; }
    static Raster muster(int w, int h) { Raster r = new Raster(w, h); Random z = new Random(w * 31 + h); for (int y = 0; y < h; y++) if (y % 9 < 6) for (int x = 0; x < w; x++) if (z.nextInt(y % 9 == 1 ? w / 3 : 3) == 0) r.setze(x, y); return r; }
    static Thermo.Auftrag auftrag(Thermo.Sprache s, Raster r) { Thermo.Auftrag a = new Thermo.Auftrag(); a.sprache = s; a.bild = r; a.mmB = r.w / 8; a.mmH = r.h / 8; return a; }
    static byte[] alles(List<byte[]> p) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] b : p) o.write(b); return o.toByteArray(); }

    @Test public void raster() throws Exception {
        Bitmap b = Px.neu(960, 480); Canvas c = new Canvas(b); c.drawColor(-1); Paint p = new Paint(); p.setColor(0xFF000000); c.drawRect(0, 0, 480, 480, p);
        Raster r = Raster.aus(new Raster.Grau(b, 384, 0), Raster.STRICH, .5f); assertEquals(192, r.h); assertTrue(r.an(0, 0)); assertTrue(r.an(191, 191)); assertFalse(r.an(192, 0));
        // Grau 128 ergibt etwa halb schwarze Punkte, heller gestellt weniger, reines Weiss keinen einzigen
        b.eraseColor(0xFF808080);
        for (int art : new int[]{Raster.FOTO, Raster.PUNKTE}) { int[] n = new int[3]; for (int k = 0; k < 3; k++) { r = Raster.aus(new Raster.Grau(b, 384, 0), art, k * .5f); for (byte x : r.d) n[k] += Integer.bitCount(x & 255); } assertEquals(.5, n[1] / (384.0 * 192), .02); assertTrue(n[0] > n[1] && n[1] > n[2]); }
        b.eraseColor(-1); r = Raster.aus(new Raster.Grau(b, 100, 300), Raster.FOTO, 0); assertEquals(300, r.h); assertEquals(13, r.zeile); for (byte x : r.d) assertEquals(0, x);
        // Hochformat auf querem Etikett liegt mittig
        Bitmap s = Px.neu(100, 200); s.eraseColor(0xFF000000); r = Raster.aus(new Raster.Grau(s, 320, 240), Raster.FOTO, .5f); assertFalse(r.an(99, 5)); assertTrue(r.an(100, 5)); assertTrue(r.an(219, 5)); assertFalse(r.an(220, 5));
        r = muster(50, 30); Raster g = r.gedreht(); assertEquals(30, g.w); assertEquals(r.an(3, 0), g.an(29, 3)); g = g.gedreht().gedreht().gedreht(); assertArrayEquals(r.d, g.d);
        Raster e = new Raster(16, 40); e.setze(3, 10); e.setze(5, 19); assertEquals(10, e.ohneRand().h); assertTrue(e.ohneRand().an(5, 9)); assertTrue(e.breite(24).an(7, 10)); assertTrue(e.breite(8).an(1, 19));
    }

    @Test public void sprachen() throws Exception {
        for (String[] x : new String[][]{{"GB02", "MINI"}, {"MX06-1234", "MINI"}, {"Mr.in_M02", "PHOMEMO_ROLLE"}, {"M110", "PHOMEMO_ETIKETT"}, {"B1-G121130251", "NIIMBOT"}, {"D110-F325060427", "NIIMBOT"}, {"D110_M-H512345", "NIIMBOT"}, {"B21_Pro-H1234567", "NIIMBOT"}}) assertEquals(x[0], x[1], "" + Thermo.nachName(x[0]));
        for (String x : new String[]{"JBL Flip 5", "T-Pen", "P1 Kopfhörer", "MTP-II", null}) assertNull(x, Thermo.nachName(x));
        assertEquals(300, Thermo.dpi("B21_Pro-H1234567")); assertEquals(203, Thermo.dpi("B21-H1234567")); assertEquals(203, Thermo.dpi(null));
        // ESC/POS: Streifen wieder zusammensetzen
        Raster r = muster(384, 300); Thermo.Auftrag a = auftrag(Thermo.Sprache.ESCPOS, r); a.anzahl = 2;
        byte[] d = alles(Thermo.pakete(a)); int i = 0, blatt = 0; ByteArrayOutputStream bild = new ByteArrayOutputStream();
        while (i < d.length) {
            if (d[i] == 0x1D && d[i + 1] == 0x76) { int n = ((d[i + 4] & 255) | (d[i + 5] & 255) << 8) * ((d[i + 6] & 255) | (d[i + 7] & 255) << 8); bild.write(d, i + 8, n); i += 8 + n; }
            else if (d[i] == 0x1B && d[i + 1] == 0x40) i += 2; else if (d[i] == 0x1B) i += 3; else if (d[i] == 0x1D && d[i + 1] == 0x56) { i += 4; blatt++; } else fail("Unbekannt bei " + i);
        }
        assertEquals(2, blatt); assertArrayEquals(r.d, Arrays.copyOf(bild.toByteArray(), r.d.length)); assertEquals(2 * r.d.length, bild.size());
        // Mini-Drucker: Pruefsummen gegen bekannte Mitschnitte aus rbaron/catprinter
        assertArrayEquals(hex("5178a4000100329eff"), Thermo.mini(0xA4, (byte) 50)); assertArrayEquals(hex("5178be0001000107ff"), Thermo.mini(0xBE, (byte) 1));
        assertArrayEquals(hex("5178a6000b00aa551738445f5f5f44382ca1ff"), Thermo.mini(0xA6, hex("aa551738445f5f5f44382c")));
        d = alles(Thermo.pakete(auftrag(Thermo.Sprache.MINI, r))); i = 0; int zeilen = 0;
        while (i < d.length) { assertEquals(0x51, d[i]); int n = d[i + 4] & 255; if ((d[i + 2] & 255) == 0xA2) { if (zeilen < r.h) for (int x = 0; x < 384; x++) assertEquals(r.an(x, zeilen), (d[i + 6 + x / 8] >> x % 8 & 1) != 0); zeilen++; } i += 8 + n; }
        assertEquals(r.h + 96, zeilen);
        // TSPL: Mass, umgekehrte Bits, Anzahl
        r = muster(320, 240); a = auftrag(Thermo.Sprache.TSPL, r); a.etikett = true; a.anzahl = 3; List<byte[]> p = Thermo.pakete(a);
        String k = new String(p.get(0), StandardCharsets.US_ASCII); assertTrue(k, k.startsWith("SIZE 40 mm,30 mm\r\nGAP 2 mm,0 mm\r\n") && k.endsWith("CLS\r\nBITMAP 0,0,40,240,0,")); for (int x = 0; x < r.d.length; x++) assertEquals((byte) ~r.d[x], p.get(1)[x]); assertEquals("\r\nPRINT 1,3\r\n", new String(p.get(2), StandardCharsets.US_ASCII));
        d = alles(Thermo.pakete(auftrag(Thermo.Sprache.PHOMEMO_ETIKETT, r))); assertArrayEquals(hex("1b4e0d03 1b4e0409 1f110b 1d763000 2800 f000"), Arrays.copyOf(d, 19));
        // NIIMBOT: bekannte Zeile mit vier Punkten aus niimbluelib
        byte[] z = new byte[48]; for (int x = 0x27; x <= 0x2A; x++) z[x / 8] |= (byte) (0x80 >> x % 8);
        assertArrayEquals(hex("5555 83 0e 007e 000400 01 0027 0028 0029 002a fa aaaa"), Thermo.Niimbot.zeile(z, 0x7E, 1, 0));
    }

    /** Nachgebauter NIIMBOT-Drucker: antwortet wie das Original, in unguenstig zerteilten Stuecken, und setzt das Bild zusammen. */
    static final class Niim implements Thermo.Leitung {
        final int id, version; Raster bild; int hoehe, breite = -1, seiten, fragen, dichte; boolean start, ende, stumm; final ArrayDeque<byte[]> post = new ArrayDeque<>(); final StringBuilder folge = new StringBuilder();
        Niim(int id, int version) { this.id = id; this.version = version; }
        void antwort(int b, int... d) { byte[] p = Thermo.Niimbot.paket(b, d); post.add(Arrays.copyOf(p, 3)); post.add(Arrays.copyOfRange(p, 3, p.length)); }
        @Override public void senden(byte[] b) {
            if (stumm) return;
            if (b[0] == 3) b = Arrays.copyOfRange(b, 1, b.length);
            int c = b[2] & 255, n = b[3] & 255; int[] d = new int[n]; int x = c ^ n; for (int i = 0; i < n; i++) { d[i] = b[4 + i] & 255; x ^= d[i]; }
            assertEquals("Prüfsumme", (byte) x, b[4 + n]); assertEquals(n + 7, b.length);
            if (c != 0x83 && c != 0x84 && c != 0x85 && c != 0xA3) folge.append(String.format("%02x ", c));
            switch (c) {
                case 0xC1: antwort(0xC2, version >= 3 ? 3 : version == 1 ? 2 : 1); break;
                case 0xA5: antwort(0xB5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, version == 5 ? 3 : version == 4 ? 3 : 2, version == 5 ? 2 : version == 4 ? 0 : 4); break;
                case 0x40: assertEquals(8, d[0]); antwort(0x48, id >> 8, id & 255); break;
                case 0x21: dichte = d[0]; antwort(0x31, 1); break;
                case 0x23: antwort(0x33, 1); break;
                case 0x01: start = true; antwort(0x02, 1); break;
                case 0x20: antwort(0x30, 1); break;
                case 0x03: assertTrue(start); antwort(0x04, 1); break;
                case 0x15: antwort(0x16, 1); break;
                case 0x13: hoehe = d[0] << 8 | d[1]; if (n > 2) breite = d[2] << 8 | d[3]; bild = new Raster(n > 2 ? breite : 96, hoehe); antwort(0x14, 1); break;
                case 0x86: antwort(0xD3, d[0], d[1], 1); break;
                case 0x84: break;
                case 0x83: { int y = d[0] << 8 | d[1]; for (int m = 0; m < d[5]; m++) for (int i = 6; i < n; i += 2) bild.setze(d[i] << 8 | d[i + 1], y + m); break; }
                case 0x85: { int y = d[0] << 8 | d[1]; assertEquals(bild.zeile, n - 6); for (int m = 0; m < d[5]; m++) for (int i = 0; i < n - 6; i++) bild.d[(y + m) * bild.zeile + i] = (byte) d[6 + i]; break; }
                case 0xE3: seiten++; antwort(0xE4, 1); if (id == 514) antwort(0xE0, 0, 1); break;
                case 0xA3: antwort(0xB3, 0, ++fragen > 3 ? 1 : 0, 50, 50); break;
                case 0xF3: ende = true; antwort(0xF4, ++fragen > 2 ? 1 : 0); break;
                case 0xDC: break;
                default: fail("Befehl " + Integer.toHexString(c));
            }
        }
        @Override public byte[] empfangen(long ms) { return post.poll(); }
    }

    @Test public void niimbot() throws Exception {
        Object[][] m = {{4096, 1, false, "c1 40 21 23 01 03 13 e3 f3 "}, {2304, 1, true, "c1 40 21 23 01 20 03 13 15 e3 f3 "}, {514, 0, true, "c1 40 21 23 01 20 03 13 15 e3 f3 "}, {768, 0, false, "c1 40 21 23 01 03 13 86 e3 f3 f3 f3 "}, {785, 5, false, "c1 a5 40 21 23 01 13 e3 f3 dc "}, {4352, 0, true, "c1 40 21 23 01 03 13 e3 f3 "}, {2320, 4, true, "c1 a5 40 21 23 01 13 e3 f3 dc "}};
        for (Object[] x : m) {
            boolean laengs = (boolean) x[2]; Raster r = laengs ? muster(320, 96) : muster(384, 240); Thermo.Auftrag a = auftrag(Thermo.Sprache.NIIMBOT, r); a.etikett = true; a.staerke = 5;
            Niim n = new Niim((int) x[0], (int) x[1]); float[] f = new float[1]; Thermo.drucken(a, n, t -> { assertTrue(t >= f[0]); f[0] = t; });
            Raster soll = laengs ? r.gedreht() : r; assertEquals("" + x[0], x[3], n.folge.toString()); assertEquals(soll.h, n.hoehe); assertArrayEquals("Bild " + x[0], soll.d, n.bild.d); assertEquals(1, n.seiten); assertTrue(n.ende); assertEquals(1f, f[0], 0); assertTrue(n.dichte <= 5);
        }
        Niim tot = new Niim(4096, 1); tot.stumm = true;
        try { Thermo.Auftrag a = auftrag(Thermo.Sprache.NIIMBOT, muster(384, 10)); long t = System.nanoTime(); Thermo.drucken(a, new Thermo.Leitung() { public void senden(byte[] b) { } public byte[] empfangen(long ms) throws IOException { throw new IOException("weg"); } }, x -> { }); fail(); } catch (IOException e) { assertEquals("weg", e.getMessage()); }
    }

    /** Ganzer Weg ueber die Bluetooth-Klassen von Android, der Drucker dahinter ist nachgebaut. */
    @Test public void funk() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Shadows.shadowOf(c.getPackageManager()).setSystemFeature(android.content.pm.PackageManager.FEATURE_BLUETOOTH_LE, true); Shadows.shadowOf((Application) c).grantPermissions(Funk.rechte());
        BluetoothAdapter a = Funk.adapter(c); Shadows.shadowOf(a).setEnabled(true); Shadows.shadowOf(a).setState(BluetoothAdapter.STATE_ON);
        final String adr = "AA:BB:CC:DD:EE:01"; BluetoothDevice d = a.getRemoteDevice(adr); Shadows.shadowOf(d).setName("GB02");
        BluetoothGattService s = new BluetoothGattService(UUID.fromString("0000ae30-0000-1000-8000-00805f9b34fb"), 0);
        BluetoothGattCharacteristic tx = new BluetoothGattCharacteristic(UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb"), BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, 16), rx = new BluetoothGattCharacteristic(UUID.fromString("0000ae02-0000-1000-8000-00805f9b34fb"), BluetoothGattCharacteristic.PROPERTY_NOTIFY, 0);
        rx.addDescriptor(new BluetoothGattDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"), 16)); s.addCharacteristic(tx); s.addCharacteristic(rx);
        final Funk f = new Funk(c, true); final Throwable[] fehler = new Throwable[1]; final ByteArrayOutputStream da = new ByteArrayOutputStream();
        Raster r = muster(384, 20); final byte[] soll = alles(Thermo.pakete(auftrag(Thermo.Sprache.MINI, r)));
        Thread t = new Thread(() -> { try { f.verbinden(adr); f.senden(soll); } catch (Throwable e) { fehler[0] = e; } }); t.start();
        ShadowBluetoothLeScanner sc = Shadows.shadowOf(a.getBluetoothLeScanner()); for (int i = 0; i < 200 && sc.getScanCallbacks().isEmpty(); i++) Thread.sleep(10);
        for (ScanCallback x : new ArrayList<>(sc.getScanCallbacks())) x.onScanResult(1, new ScanResult(d, 0, 1, 0, 0, 0, -50, 0, null, 0));
        for (int i = 0; i < 200 && Shadows.shadowOf(d).getBluetoothGatts().isEmpty(); i++) Thread.sleep(10);
        BluetoothGatt g = Shadows.shadowOf(d).getBluetoothGatts().get(0); ShadowBluetoothGatt sg = Shadows.shadowOf(g); sg.addDiscoverableService(s); sg.allowCharacteristicNotification(rx);
        sg.setGattCallback(new BluetoothGattCallback() { // mitschreiben, was ankommt
            public void onConnectionStateChange(BluetoothGatt x, int st, int n) { f.onConnectionStateChange(x, st, n); } public void onMtuChanged(BluetoothGatt x, int m, int st) { f.onMtuChanged(x, m, st); } public void onServicesDiscovered(BluetoothGatt x, int st) { f.onServicesDiscovered(x, st); }
            public void onDescriptorWrite(BluetoothGatt x, BluetoothGattDescriptor m, int st) { f.onDescriptorWrite(x, m, st); } public void onCharacteristicWrite(BluetoothGatt x, BluetoothGattCharacteristic k, int st) { byte[] b = sg.getLatestWrittenBytes(); assertTrue(b.length <= 244); da.write(b, 0, b.length); f.onCharacteristicWrite(x, k, st); }
        });
        sg.notifyConnection(adr); t.join(60000); assertFalse("haengt", t.isAlive()); if (fehler[0] != null) throw new AssertionError(fehler[0]); assertArrayEquals(soll, da.toByteArray());
        // Pausenwunsch des Druckers und Abriss der Verbindung
        f.angekommen(hex("5178ae0101001070ff")); assertTrue(f.pausiert()); f.angekommen(hex("5178ae0101000000ff")); assertFalse(f.pausiert()); f.angekommen(new byte[]{1, 2}); assertArrayEquals(new byte[]{1, 2}, f.empfangen(10));
        f.onConnectionStateChange(g, 8, BluetoothProfile.STATE_DISCONNECTED); try { f.senden(new byte[]{1}); fail(); } catch (IOException e) { assertTrue(e.getMessage().contains("abgerissen")); } f.schliessen();
    }

    static Drucken menue(Studio s) throws Exception {
        s.tafel("mehr"); T.tipp(s, "Drucken"); Intent[] i = new Intent[1]; T.warte(() -> Shadows.shadowOf(s).peekNextStartedActivity() != null); i[0] = Shadows.shadowOf(s).getNextStartedActivity(); assertEquals(Drucken.class.getName(), i[0].getComponent().getClassName()); s.schliessen();
        Drucken d = Robolectric.buildActivity(Drucken.class, i[0]).setup().get(); T.warte(() -> d.bild != null && (!d.thermo || d.raster != null)); return d;
    }

    static Thermo.Auftrag auftrag(Drucken d) { Thermo.Auftrag a = new Thermo.Auftrag(); a.sprache = d.spricht(); a.mmB = d.mmB(); a.mmH = d.mmH(); a.dpi = d.punkte(); return a; }

    @Test public void menue() throws Exception {
        Studio s = T.studio(new Intent().putExtra("w", 768).putExtra("h", 1600)); s.waehle(s.finde("tusche")); s.lw.farbe = 0xFF1D1B1A; T.strich(s.lw, T.linie(900, 500, 1250, 900, .6f, 1), 60, 0, 0); s.d.papier = 0xFFF6EFDF;
        // Das Bild stammt aus der Bon-Vorlage, also gleich Thermodrucker mit 58 mm
        Drucken d = menue(s); assertTrue(d.thermo); assertEquals(Neu.Papier.ROLLE58, d.papier); assertEquals(384, d.raster.w); assertTrue("" + d.raster.h, d.raster.h < 790); T.shot(d, "100-drucken-bon");
        assertEquals("Weisses Papier trotz Naturweiss", -1, d.bild.getPixel(2, 2)); T.tipp(d, "Papierfarbe mitdrucken"); T.warte(() -> d.bild.getPixel(2, 2) == 0xFFF6EFDF && d.raster != null); T.tipp(d, "Papierfarbe mitdrucken"); T.warte(() -> d.bild.getPixel(2, 2) == -1 && d.raster != null);
        T.tipp(d, "Etikett"); T.warte(() -> d.raster != null); assertEquals(320, d.raster.w); assertEquals(240, d.raster.h); T.tipp(d, "A4"); T.warte(() -> d.raster != null); assertEquals(1680, d.raster.w); T.shot(d, "101-drucken-a4-thermo");
        // Schnell hintereinander verstellt: Am Ende zaehlt der letzte Wert, und er gleicht einer frischen Rechnung
        for (int i = 0; i <= 10; i++) { d.hell = i / 10f; d.rechnen(); } T.warte(() -> d.raster != null); assertArrayEquals(Drucken.rastern(Drucken.grau(d.bild, auftrag(d), d.drehen), d.sparen && d.papier.rolle(), d.art, 1).d, d.raster.d); d.hell = .5f; d.rechnen(); T.warte(() -> d.raster != null);
        T.tipp(d, "Sprache: Bondrucker"); T.bild(ShadowDialog.getLatestDialog(), "102-sprache"); T.tipp2(ShadowDialog.getLatestDialog(), "Schließen");
        android.widget.LinearLayout l = new android.widget.LinearLayout(d); l.setOrientation(1); Dialog dl = new Dialog(d); d.zeigen(l, Arrays.asList(new Funk.Geraet("1", "JBL", false, -20), new Funk.Geraet("2", "B1-G121130251", true, -60)), dl); View v = T.finde(l, "NIIMBOT"); assertNotNull(v); assertNotNull(T.finde(l, "Andere Geräte")); ((View) v.getParent().getParent()).performClick(); T.idle(); assertEquals("B1-G121130251", d.name); assertEquals(Thermo.Sprache.NIIMBOT, d.spricht());
        T.tipp(d, "Etikett"); T.warte(() -> d.raster != null); Niim n = new Niim(4096, 1); Thermo.Auftrag a = auftrag(d.spricht(), d.raster); a.etikett = true; d.drucken(a, n); assertArrayEquals(d.raster.d, n.bild.d);
        Bitmap p = d.probe(); assertEquals(320, p.getWidth());
        // Normaler Drucker: PDF in der gewaehlten Groesse
        T.tipp(d, "Drucker"); assertFalse(d.thermo); T.tipp(d, "A5"); T.shot(d, "103-drucken-a5"); ByteArrayOutputStream o = new ByteArrayOutputStream(); d.pdf(new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A5).setMinMargins(new PrintAttributes.Margins(100, 100, 100, 100)).setResolution(new PrintAttributes.Resolution("a", "a", 300, 300)).build(), o);
        try (OutputStream x = new FileOutputStream(System.getProperty("ausgabe") + "/exp/druck.pdf")) { x.write(o.toByteArray()); } assertEquals("%PDF", new String(o.toByteArray(), 0, 4)); assertTrue(o.toString("ISO-8859-1").contains("MediaBox[0 0 419.76 595.44"));
        d.groesse = 0; d.rand = 10; RectF r = d.lage(148, 210, 1, d.rand); assertEquals(190, r.height(), .01); d.groesse = 1; r = d.lage(148, 210, 1, d.rand); assertEquals(128, r.width(), .01); d.groesse = 2; r = d.lage(148, 210, 1, d.rand); assertEquals(48, r.width(), .01);
        d.onPause(); d.finish();
    }

    @Test public void neuUndOeffnen() throws Exception {
        for (Neu.Vorlage[] g : new Neu.Vorlage[][]{Neu.BLATT, Neu.THERMO}) for (Neu.Vorlage v : g) { assertSame(v, Neu.zu(v.w, v.h)); assertTrue(v.w <= 8000 && v.h <= 8000); }
        assertEquals(2480, Neu.BLATT[0].w); assertEquals(3508, Neu.BLATT[0].h); assertNull(Neu.zu(2176, 1600));
        Studio s = T.studio(new Intent()); s.tafel("mehr"); T.shot(s, "104-menue"); T.tipp(s, "Neues Bild"); T.bild(ShadowDialog.getLatestDialog(), "105-neu"); T.tipp2(ShadowDialog.getLatestDialog(), "Etikett 40 × 30 mm\n640 × 480"); Intent i = Shadows.shadowOf(s).getNextStartedActivity(); assertEquals(Studio.class.getName(), i.getComponent().getClassName()); assertEquals(640, i.getIntExtra("w", 0)); assertTrue(s.isFinishing());
        Studio q = T.studio(new Intent()); q.tafel("mehr"); T.tipp(q, "Bild öffnen"); ShadowActivity.IntentForResult f = Shadows.shadowOf(q).getNextStartedActivityForResult(); assertEquals(Intent.ACTION_OPEN_DOCUMENT, f.intent.getAction()); Shadows.shadowOf(q).receiveResult(f.intent, Activity.RESULT_OK, new Intent().setData(android.net.Uri.parse("content://x/y"))); i = Shadows.shadowOf(q).getNextStartedActivity(); assertEquals("content://x/y", "" + i.getData()); assertTrue(q.isFinishing());
        q = T.studio(new Intent()); q.tafel("mehr"); T.tipp(q, "Handbuch"); assertEquals(Hilfe.class.getName(), Shadows.shadowOf(q).getNextStartedActivity().getComponent().getClassName());
    }

    /** Auch der Weg ueber das Menue verlaesst das Bild, also erst nach Drive fragen und dann weitermachen. */
    @Test public void neuNachDrive() throws Exception {
        Context app = RuntimeEnvironment.getApplication(); android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo(); pi.packageName = Drive.PAKET; Shadows.shadowOf(app.getPackageManager()).installPackage(pi);
        Studio s = T.studio(new Intent()); s.waehle(s.finde("tusche")); T.strich(s.lw, T.linie(500, 500, 1500, 700, .3f, 1), 30, 0, 0); s.tafel("mehr"); T.tipp(s, "Neues Bild"); T.tipp2(ShadowDialog.getLatestDialog(), "Nur auf diesem Gerät"); assertFalse(s.isFinishing());
        T.tipp2(ShadowDialog.getLatestDialog(), "A5 hoch\n1748 × 2480"); assertEquals(1748, Shadows.shadowOf(s).getNextStartedActivity().getIntExtra("w", 0)); assertTrue(s.isFinishing());
        s = T.studio(new Intent()); s.waehle(s.finde("tusche")); T.strich(s.lw, T.linie(500, 500, 1500, 700, .3f, 1), 30, 0, 0); s.tafel("mehr"); T.tipp(s, "Bild öffnen"); T.tipp2(ShadowDialog.getLatestDialog(), "In Google Drive sichern"); ShadowActivity.IntentForResult f = Shadows.shadowOf(s).getNextStartedActivityForResult(); assertEquals(Intent.ACTION_CREATE_DOCUMENT, f.intent.getAction());
        Shadows.shadowOf(s).receiveResult(f.intent, Activity.RESULT_OK, new Intent().setData(android.net.Uri.parse("content://x/y"))); assertFalse(s.isFinishing()); assertEquals(Intent.ACTION_OPEN_DOCUMENT, Shadows.shadowOf(s).getNextStartedActivityForResult().intent.getAction());
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void handy() throws Exception {
        Studio s = T.studio(new Intent().putExtra("w", 640).putExtra("h", 480)); s.waehle(s.finde("tusche")); T.strich(s.lw, T.linie(300, 900, 900, 1200, .5f, .9f), 60, 0, 0); Drucken d = menue(s); assertEquals(Neu.Papier.ETIKETT, d.papier); assertEquals(40, d.etB); T.shot(d, "106-handy-etikett"); T.tipp(d, "Drucker"); T.shot(d, "107-handy-drucker");
    }
}

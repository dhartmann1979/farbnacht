package de.tafkardarso.farbnacht;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** Bluetooth LE: Drucker suchen, verbinden und Daten in kleinen Stuecken senden. Alles ausser der Suche laeuft im Hintergrund. */
@SuppressLint("MissingPermission")
final class Funk extends BluetoothGattCallback implements Thermo.Leitung {
    static final class Geraet {
        final String adresse, name; final boolean drucker; int pegel;
        Geraet(String a, String n, boolean d, int p) { adresse = a; name = n; drucker = d; pegel = p; }
    }

    private static final UUID MELDUNG = kurz("2902");
    /** Bekannte Schreibkanaele, der beste zuerst: Mini-Drucker, Phomemo, Bondrucker, NIIMBOT und Funkmodule. */
    private static final UUID[] KANAELE = {kurz("ae01"), kurz("ff02"), kurz("2af1"), UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"), UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3"), kurz("ffe1"), kurz("fff2")};
    private static final Set<UUID> DIENSTE = new HashSet<>(Arrays.asList(kurz("ae30"), kurz("af30"), kurz("ff00"), kurz("18f0"), UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"), UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")));
    private static UUID kurz(String s) { return UUID.fromString("0000" + s + "-0000-1000-8000-00805f9b34fb"); }

    // ---------- Voraussetzungen ----------
    static String[] rechte() { return Build.VERSION.SDK_INT >= 31 ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT} : new String[]{Manifest.permission.ACCESS_FINE_LOCATION}; }
    static boolean erlaubt(Context c) { for (String r : rechte()) if (c.checkSelfPermission(r) != PackageManager.PERMISSION_GRANTED) return false; return true; }
    static BluetoothAdapter adapter(Context c) { BluetoothManager m = c.getSystemService(BluetoothManager.class); return m == null || !c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) ? null : m.getAdapter(); }

    // ---------- Suchen ----------
    interface Fund { void neu(Collection<Geraet> alle); }

    static final class Suche extends ScanCallback {
        private final Map<String, Geraet> da = new LinkedHashMap<>();
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Fund f; private final Runnable ende; private BluetoothLeScanner s;

        /** f und ende laufen im Haupt-Thread. */
        Suche(Fund f, Runnable ende) { this.f = f; this.ende = ende; }

        boolean start(Context c) {
            s = adapter(c) == null ? null : adapter(c).getBluetoothLeScanner();
            if (s == null) return false;
            s.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), this);
            h.postDelayed(this::stopp, 12000);
            return true;
        }

        void stopp() {
            if (s == null) return;
            h.removeCallbacksAndMessages(null);
            try { s.stopScan(this); } catch (RuntimeException e) { /* Bluetooth ist inzwischen aus */ }
            s = null;
            ende.run();
        }

        @Override public void onScanResult(int typ, ScanResult r) {
            ScanRecord a = r.getScanRecord();
            String n = a == null || a.getDeviceName() == null ? r.getDevice().getName() : a.getDeviceName();
            if (n == null || n.trim().isEmpty()) return;
            boolean d = Thermo.nachName(n) != null || n.toUpperCase(Locale.ROOT).matches(".*(PRINT|POS|LABEL|THERMAL|MTP|RPP|PT-|XP-|MPT).*");
            if (a != null && a.getServiceUuids() != null) for (ParcelUuid u : a.getServiceUuids()) d |= DIENSTE.contains(u.getUuid());
            Geraet alt = da.put(r.getDevice().getAddress(), new Geraet(r.getDevice().getAddress(), n.trim(), d, r.getRssi()));
            if (alt == null || !alt.name.equals(n.trim()) || alt.drucker != d) f.neu(da.values());
        }

        @Override public void onScanFailed(int fehler) { h.post(this::stopp); }
    }

    // ---------- Verbinden ----------
    private final Context c;
    private final boolean zuegig;
    private final BlockingQueue<Integer> fertig = new LinkedBlockingQueue<>();
    private final BlockingQueue<byte[]> post = new LinkedBlockingQueue<>();
    private BluetoothGatt g;
    private BluetoothGattCharacteristic raus;
    private volatile boolean weg, pause;
    private volatile int stueck = 20;
    private int art;

    /** zuegig sendet ohne Bestaetigung, so erwarten es Mini-Drucker und NIIMBOT. */
    Funk(Context c, boolean zuegig) { this.c = c.getApplicationContext(); this.zuegig = zuegig; }

    void verbinden(String adresse) throws IOException {
        BluetoothAdapter a = adapter(c);
        if (a == null || !a.isEnabled()) throw new IOException("Bluetooth ist ausgeschaltet.");
        BluetoothDevice d = finden(a, adresse);
        for (int i = 0; ; i++) {
            weg = false; fertig.clear();
            g = d.connectGatt(c, false, this, BluetoothDevice.TRANSPORT_LE);
            if (g != null && wartet(12000)) break;
            schliessen();
            if (i == 2) throw new IOException("Der Drucker nimmt keine Verbindung an. Ist er noch mit einem anderen Gerät verbunden?");
            SystemClock.sleep(600); // der erste Versuch scheitert bei Android oft ohne Grund
        }
        fertig.clear();
        if (g.requestMtu(247)) wartet(4000);
        fertig.clear();
        if (!g.discoverServices() || !wartet(12000)) throw new IOException("Der Drucker verrät seine Dienste nicht.");
        waehlen();
        SystemClock.sleep(150);
    }

    /** Wartet auf die Werbung des Druckers. So klappt es auch mit wechselnden Adressarten, und ein ausgeschalteter Drucker faellt gleich auf. */
    private BluetoothDevice finden(BluetoothAdapter a, String adresse) throws IOException {
        BluetoothLeScanner s = a.getBluetoothLeScanner();
        if (s == null) throw new IOException("Bluetooth ist ausgeschaltet.");
        final BlockingQueue<BluetoothDevice> da = new LinkedBlockingQueue<>();
        ScanCallback r = new ScanCallback() { @Override public void onScanResult(int typ, ScanResult x) { if (x.getDevice().getAddress().equals(adresse)) da.offer(x.getDevice()); } };
        s.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), r);
        try {
            BluetoothDevice d = da.poll(10, TimeUnit.SECONDS);
            if (d == null) throw new IOException("Der Drucker ist nicht zu finden. Ist er eingeschaltet und in der Nähe?");
            return d;
        } catch (InterruptedException e) { throw new IOException("Abgebrochen"); }
        finally { try { s.stopScan(r); } catch (RuntimeException e) { /* Bluetooth ist inzwischen aus */ } }
    }

    private static final int SCHREIBBAR = BluetoothGattCharacteristic.PROPERTY_WRITE | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, MELDET = BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_INDICATE;

    private void waehlen() throws IOException {
        int best = Integer.MAX_VALUE;
        for (BluetoothGattService s : g.getServices()) {
            String u = s.getUuid().toString();
            if (u.startsWith("00001800-") || u.startsWith("00001801-") || u.startsWith("0000180a-") || u.startsWith("0000180f-")) continue;
            for (BluetoothGattCharacteristic k : s.getCharacteristics()) {
                if ((k.getProperties() & SCHREIBBAR) == 0) continue;
                int rang = Arrays.asList(KANAELE).indexOf(k.getUuid());
                if (rang < 0) rang = KANAELE.length;
                if (rang < best) { best = rang; raus = k; }
            }
        }
        if (raus == null) throw new IOException("Dieses Gerät nimmt keine Druckdaten an.");
        boolean ohne = (raus.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0, mit = (raus.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0;
        art = ohne && (zuegig || !mit) ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
        BluetoothGattCharacteristic rein = (raus.getProperties() & MELDET) != 0 ? raus : null;
        if (rein == null) for (BluetoothGattCharacteristic k : raus.getService().getCharacteristics()) if ((k.getProperties() & MELDET) != 0) { rein = k; break; }
        if (rein != null && g.setCharacteristicNotification(rein, true)) {
            BluetoothGattDescriptor m = rein.getDescriptor(MELDUNG);
            byte[] w = (rein.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
            if (m != null) { fertig.clear(); if (meldenAn(m, w)) wartet(4000); }
        }
    }

    @SuppressWarnings("deprecation")
    private boolean meldenAn(BluetoothGattDescriptor m, byte[] w) {
        if (Build.VERSION.SDK_INT >= 33) return g.writeDescriptor(m, w) == BluetoothStatusCodes.SUCCESS;
        m.setValue(w);
        return g.writeDescriptor(m);
    }

    /** Ergebnis des laufenden Auftrags: true bei Erfolg, false bei Fehler oder nach Ablauf der Zeit. */
    private boolean wartet(long ms) throws IOException {
        try { Integer r = fertig.poll(ms, TimeUnit.MILLISECONDS); return r != null && r == BluetoothGatt.GATT_SUCCESS; }
        catch (InterruptedException e) { throw new IOException("Abgebrochen"); }
    }

    private void steht() throws IOException { if (weg) throw new IOException("Die Verbindung zum Drucker ist abgerissen."); }

    // ---------- Senden ----------
    @Override public void senden(byte[] b) throws IOException {
        for (int i = 0; i < b.length; i += stueck) {
            long bis = SystemClock.elapsedRealtime() + 60000;
            while (pause) { steht(); if (SystemClock.elapsedRealtime() > bis) throw new IOException("Der Drucker macht Pause. Ist noch Papier da?"); SystemClock.sleep(20); }
            byte[] t = Arrays.copyOfRange(b, i, Math.min(b.length, i + stueck));
            fertig.clear();
            for (int n = 0; !schreiben(t); n++) { steht(); if (n == 200) throw new IOException("Der Drucker nimmt keine Daten mehr an."); SystemClock.sleep(10); }
            boolean ok = wartet(15000);
            steht();
            if (!ok) throw new IOException("Der Drucker nimmt keine Daten mehr an.");
            if (art == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) SystemClock.sleep(10);
        }
    }

    @SuppressWarnings("deprecation")
    private boolean schreiben(byte[] t) {
        if (Build.VERSION.SDK_INT >= 33) return g.writeCharacteristic(raus, t, art) == BluetoothStatusCodes.SUCCESS;
        raus.setWriteType(art); raus.setValue(t);
        return g.writeCharacteristic(raus);
    }

    @Override public byte[] empfangen(long ms) throws IOException {
        steht();
        try { return post.poll(ms, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { throw new IOException("Abgebrochen"); }
    }

    void schliessen() { BluetoothGatt x = g; g = null; if (x != null) { x.disconnect(); x.close(); } }

    // ---------- Antworten von Android ----------
    @Override public void onConnectionStateChange(BluetoothGatt x, int status, int neu) {
        if (neu == BluetoothProfile.STATE_CONNECTED) fertig.offer(status);
        else if (neu == BluetoothProfile.STATE_DISCONNECTED) { weg = true; fertig.offer(BluetoothGatt.GATT_FAILURE); }
    }
    @Override public void onMtuChanged(BluetoothGatt x, int mtu, int status) { if (status == BluetoothGatt.GATT_SUCCESS) stueck = Px.clamp(mtu - 3, 20, 244); fertig.offer(status); }
    @Override public void onServicesDiscovered(BluetoothGatt x, int status) { fertig.offer(status); }
    @Override public void onDescriptorWrite(BluetoothGatt x, BluetoothGattDescriptor m, int status) { fertig.offer(status); }
    @Override public void onCharacteristicWrite(BluetoothGatt x, BluetoothGattCharacteristic k, int status) { fertig.offer(status); }
    @Override public void onCharacteristicChanged(BluetoothGatt x, BluetoothGattCharacteristic k, byte[] b) { angekommen(b); }
    @SuppressWarnings("deprecation") @Override public void onCharacteristicChanged(BluetoothGatt x, BluetoothGattCharacteristic k) { angekommen(k.getValue()); }

    void angekommen(byte[] b) {
        if (b == null) return;
        b = b.clone();
        // Mini-Drucker bitten so um eine Pause, wenn ihr Speicher voll ist
        if (b.length == 9 && b[0] == 0x51 && b[1] == 0x78 && (b[2] & 255) == 0xAE) { pause = b[6] == 0x10; return; }
        post.offer(b);
    }
    boolean pausiert() { return pause; }
}

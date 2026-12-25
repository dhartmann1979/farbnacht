package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.print.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Druckmenue: links die Vorschau, rechts Papier und Drucker. Normale Drucker laufen ueber Android, Thermodrucker direkt ueber Bluetooth. */
public final class Drucken extends Activity {
    static final PrintAttributes.MediaSize[] BLATT = {PrintAttributes.MediaSize.ISO_A4, PrintAttributes.MediaSize.ISO_A5, PrintAttributes.MediaSize.ISO_A6, PrintAttributes.MediaSize.NA_INDEX_4X6};
    private static final String[] BLATT_NAME = {"A4", "A5", "A6", "10 × 15"};
    private static final int RECHTE = 7, EINSCHALTEN = 8;
    private static final ExecutorService FUNK = Executors.newSingleThreadExecutor();

    private Ui ui;
    private FrameLayout wurzel;
    private LinearLayout l;
    private ScrollView rolle;
    private TextView status, knopf;
    private Vorschau vorschau;

    Bitmap bild;
    private Bitmap klein;
    private String titel = "Farbnacht";
    private Neu.Vorlage vorlage;
    // Einstellungen, bleiben fuer das naechste Mal gespeichert
    boolean thermo, farbig, drehen, sparen;
    int blatt, lage, groesse, rand;
    Neu.Papier papier;
    int etB, etH, art, staerke, anzahl = 1, dpi;
    float hell;
    String adresse, name;
    Thermo.Sprache sprache;

    Raster raster;
    private Bitmap rasterBild;
    private volatile int stand;
    private volatile boolean abbruch;
    private Thread verbindet; // nur unter FUNK
    boolean laeuft;
    private Funk.Suche suche;
    private Runnable nachRecht;

    private boolean breit() { return Ui.breit(this); }

    // ---------- Uebergabe aus dem Atelier ----------
    private static File ablage(Context c, boolean farbig) { return new File(c.getCacheDir(), farbig ? "druck-papier.png" : "druck.png"); }

    /** Legt das Bild auf weissem Grund ab, bei farbigem Papier zusaetzlich mit Papierfarbe. Im Hintergrund aufrufen. */
    static void ablegen(Context c, Doc g) throws IOException {
        ablage(c, true).delete();
        if (g.papierAn && (g.papier | 0xFF000000) != -1) schreiben(g, ablage(c, true));
        g.papier = -1;
        schreiben(g, ablage(c, false));
    }

    private static void schreiben(Doc g, File f) throws IOException {
        Bitmap b = g.flach(true);
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(f))) { if (!b.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("Bild konnte nicht gepackt werden"); }
        b.recycle();
    }

    // ---------- Aufbau ----------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent().getStringExtra("titel") != null) titel = getIntent().getStringExtra("titel");
        laden();
        bauen(0);
        bildLaden(b == null);
    }

    private void laden() {
        SharedPreferences s = Pen.sp(this);
        thermo = s.getBoolean("d.thermo", false); drehen = false; sparen = s.getBoolean("d.sparen", true);
        blatt = Px.clamp(s.getInt("d.blatt", 0), 0, 3); lage = 0; groesse = Px.clamp(s.getInt("d.groesse", 0), 0, 2); rand = Px.clamp(s.getInt("d.rand", 5), 0, 30);
        papier = wert(Neu.Papier.values(), s.getString("d.papier", ""), Neu.Papier.ROLLE58);
        etB = Px.clamp(s.getInt("d.etB", 40), 5, 220); etH = Px.clamp(s.getInt("d.etH", 30), 5, 300);
        art = Px.clamp(s.getInt("d.art", 0), 0, 2); staerke = Px.clamp(s.getInt("d.staerke", 3), 1, 5); hell = Px.clamp(s.getFloat("d.hell", .5f), 0, 1); dpi = s.getInt("d.dpi", 0);
        adresse = s.getString("d.adresse", null); name = s.getString("d.name", null);
        sprache = wert(Thermo.Sprache.values(), s.getString("d.sprache", ""), null);
    }

    private static <E extends Enum<E>> E wert(E[] alle, String n, E sonst) { for (E e : alle) if (e.name().equals(n)) return e; return sonst; }

    private void sichern() {
        Pen.sp(this).edit().putBoolean("d.thermo", thermo).putBoolean("d.sparen", sparen).putInt("d.blatt", blatt).putInt("d.groesse", groesse).putInt("d.rand", rand).putString("d.papier", papier.name()).putInt("d.etB", etB).putInt("d.etH", etH)
                .putInt("d.art", art).putInt("d.staerke", staerke).putFloat("d.hell", hell).putInt("d.dpi", dpi).putString("d.adresse", adresse).putString("d.name", name).putString("d.sprache", sprache == null ? "" : sprache.name()).apply();
    }

    /** Beim ersten Mal stellt sich das Papier auf die Vorlage ein, aus der das Bild stammt. */
    private void bildLaden(boolean erstes) {
        final boolean f = farbig;
        Store.HG.execute(() -> {
            Bitmap b = null;
            try { b = BitmapFactory.decodeFile(ablage(this, f).getPath()); } catch (OutOfMemoryError e) { /* gleich gemeldet */ }
            final Bitmap x = b, k = b == null ? null : Store.klein(b, 1400);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (x == null) { ui.toast("Das Bild konnte nicht geladen werden."); finish(); return; }
                bild = x; klein = k;
                klein.setHasMipMap(true);
                vorlage = Neu.zu(x.getWidth(), x.getHeight());
                if (erstes && vorlage != null) passend();
                neu();
            });
        });
    }

    private void passend() {
        if (vorlage.papier.ordinal() <= Neu.Papier.ROLLE80.ordinal() || vorlage.papier == Neu.Papier.ETIKETT) {
            thermo = true; papier = vorlage.papier;
            if (papier == Neu.Papier.ETIKETT) { etB = Math.round(vorlage.mmB); etH = Math.round(vorlage.mmH); }
        } else {
            blatt = vorlage.papier == Neu.Papier.A4 ? 0 : vorlage.papier == Neu.Papier.A5 ? 1 : 2;
            if (thermo) { papier = vorlage.papier; drehen = vorlage.mmB > vorlage.mmH; }
        }
    }

    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(rolle.getScrollY()); rechnen(); }
    @Override protected void onPause() { super.onPause(); sichern(); if (suche != null) suche.stopp(); }
    @Override protected void onDestroy() { super.onDestroy(); stand++; abbrechen(); }

    /** Bricht auch das Verbinden ab, das sonst bis zu einer Minute weiterversucht. Beim Senden haelt drucken() an einer sauberen Stelle. */
    private void abbrechen() { synchronized (FUNK) { abbruch = true; if (verbindet != null) verbindet.interrupt(); } }

    private void verbinden(Funk f, String ziel) throws IOException {
        synchronized (FUNK) { if (abbruch) throw new IOException("Abgebrochen."); verbindet = Thread.currentThread(); }
        try { f.verbinden(ziel); }
        catch (IOException e) { throw abbruch ? new IOException("Abgebrochen.") : e; }
        finally { synchronized (FUNK) { verbindet = null; Thread.interrupted(); } }
    }

    private void neu() { bauen(rolle.getScrollY()); rechnen(); }

    private void bauen(int y) {
        ui = new Ui(this);
        final boolean br = breit();
        FrameLayout aussen = new FrameLayout(this);
        ui.hintergrund(aussen);
        wurzel = new FrameLayout(this);
        aussen.addView(wurzel);
        LinearLayout ganz = ui.spalte();
        wurzel.addView(ganz, new FrameLayout.LayoutParams(-1, -1));
        ganz.addView(ui.seitenkopf("Drucken"));

        LinearLayout mitte = br ? ui.zeile() : ui.spalte();
        mitte.setGravity(Gravity.TOP);
        ganz.addView(mitte, ui.lp(-1, 0, 1));
        vorschau = new Vorschau();
        mitte.addView(vorschau, br ? ui.rand(ui.lp(0, -1, 1), 22, 4, 12, 22) : ui.rand(ui.lp(-1, 0, .7f), 12, 0, 12, 8));
        LinearLayout rechts = ui.spalte();
        mitte.addView(rechts, br ? ui.rand(ui.lp(412, -1), 0, 4, 22, 14) : ui.rand(ui.lp(-1, 0, 1), 12, 0, 12, 8));
        View[] v = {ui.wahl("Drucker", !thermo, () -> { thermo = false; neu(); }), ui.wahl("Thermodrucker", thermo, () -> { thermo = true; neu(); })};
        rechts.addView(ui.raster(2, v));
        rolle = new ScrollView(this);
        l = ui.spalte();
        l.setPadding(0, 0, ui.px(10), 0);
        rolle.addView(l);
        rechts.addView(rolle, ui.lp(-1, 0, 1));
        if (thermo) thermoSeite(); else blattSeite();
        status = ui.text(laeuft ? "Druck läuft …" : "", 14, Ui.LEISE);
        rechts.addView(status, ui.rand(ui.lp(-1, -2), 2, 6, 0, 6));
        knopf = ui.knopf(laeuft ? "Abbrechen" : "Drucken", !laeuft, () -> { if (laeuft) { abbrechen(); status.setText("Wird abgebrochen …"); } else if (bild == null) ui.toast("Das Bild wird noch geladen."); else if (thermo) thermoDrucken(null); else blattDrucken(); });
        rechts.addView(knopf, ui.lp(-1, 54));
        setContentView(aussen);
        ui.vollbild(wurzel, false);
        if (y > 0) rolle.post(() -> rolle.scrollTo(0, y));
    }

    private void kopf(String t) { l.addView(ui.titel(t, 16), ui.rand(ui.lp(-1, -2), 0, 10, 0, 6)); }
    private void dazu(View v) { l.addView(v, ui.rand(ui.lp(-1, -2), 0, 0, 0, 2)); }

    private interface Setzen { void auf(int i); }
    private void auswahl(int spalten, int an, Setzen s, String... n) {
        View[] v = new View[n.length];
        for (int i = 0; i < n.length; i++) { final int k = i; v[i] = ui.wahl(n[i], i == an, () -> { s.auf(k); neu(); }); v[i].setPadding(ui.px(4), 0, ui.px(4), 0); }
        dazu(ui.raster(spalten, v));
    }

    private void papierfarbe() {
        if (ablage(this, true).exists()) dazu(ui.schalter("Papierfarbe mitdrucken", "Aus: weißer Grund, spart Farbe", farbig, an -> { farbig = an; bildLaden(false); }));
    }

    // ---------- Normale Drucker ----------
    private void blattSeite() {
        kopf("Papier");
        auswahl(4, blatt, i -> blatt = i, BLATT_NAME);
        auswahl(3, lage, i -> lage = i, "Automatisch", "Hochformat", "Querformat");
        kopf("Größe");
        auswahl(3, groesse, i -> groesse = i, "Einpassen", "Seite füllen", "Original");
        dazu(ui.text(new String[]{"Das ganze Bild ist zu sehen.", "Ohne freie Fläche, am Rand kann etwas wegfallen.", vorlage != null && !vorlage.papier.rolle() ? "So groß wie die Vorlage „" + vorlage.name + "“." : "300 Pixel ergeben einen Zoll, das sind 2,54 cm."}[groesse], 13, Ui.LEISE));
        dazu(ui.regler("Rand", 0, 30, rand, false, x -> Math.round(x) + " mm", x -> { rand = Math.round(x); vorschau.invalidate(); }));
        papierfarbe();
        dazu(ui.text("Den Drucker, die Anzahl und Farbe oder Schwarzweiß wählst du im nächsten Fenster. Dort gibt es auch „Als PDF speichern“. Fehlt dein Drucker, installiere die Druck-App des Herstellers.", 13, Ui.LEISE));
    }

    /** Seitenverhaeltnis und Lage, wie sie an Android gehen. */
    private PrintAttributes.MediaSize seite() {
        boolean quer = lage == 2 || lage == 0 && bild != null && bild.getWidth() > bild.getHeight();
        return quer ? BLATT[blatt].asLandscape() : BLATT[blatt].asPortrait();
    }

    /** Wo das Bild auf der Seite liegt. Alle Werte in derselben Einheit, einheit ist deren Zahl je Millimeter. */
    RectF lage(float w, float h, float einheit, float randMm) {
        RectF i = innen(w, h, einheit, randMm);
        float bw = bild.getWidth(), bh = bild.getHeight(), k = groesse == 1 ? Math.max(i.width() / bw, i.height() / bh) : Math.min(i.width() / bw, i.height() / bh);
        if (groesse == 2) k = (vorlage != null ? vorlage.mmB / vorlage.w : 25.4f / 300) * einheit;
        return new RectF((w - bw * k) / 2, (h - bh * k) / 2, (w + bw * k) / 2, (h + bh * k) / 2);
    }

    private static RectF innen(float w, float h, float einheit, float randMm) { float r = Math.min(randMm * einheit, Math.min(w, h) * .4f); return new RectF(r, r, w - r, h - r); }

    private void blattDrucken() {
        PrintManager m = getSystemService(PrintManager.class);
        if (m == null || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_PRINTING)) { ui.toast("Dieses Gerät kann nicht drucken. Speichere das Bild als PDF."); return; }
        sichern();
        try { m.print(titel, new Seite(), new PrintAttributes.Builder().setMediaSize(seite()).setColorMode(PrintAttributes.COLOR_MODE_COLOR).build()); }
        catch (RuntimeException e) { ui.toast("Der Druckdienst startet nicht: " + e.getMessage()); }
    }

    /** Liefert Android die fertige Seite. Aendert jemand im Druckfenster das Papier, wird neu gezeichnet. */
    final class Seite extends PrintDocumentAdapter {
        private PrintAttributes a;
        @Override public void onLayout(PrintAttributes alt, PrintAttributes neu, CancellationSignal s, LayoutResultCallback r, Bundle b) {
            a = neu;
            if (s != null && s.isCanceled()) { r.onLayoutCancelled(); return; }
            r.onLayoutFinished(new PrintDocumentInfo.Builder(titel + ".pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO).setPageCount(1).build(), !neu.equals(alt));
        }
        @Override public void onWrite(PageRange[] seiten, ParcelFileDescriptor ziel, CancellationSignal s, WriteResultCallback r) {
            Store.HG.execute(() -> {
                String fehler = null;
                try (OutputStream o = new FileOutputStream(ziel.getFileDescriptor())) { pdf(a, o); }
                catch (IOException | RuntimeException | OutOfMemoryError e) { fehler = "Seite konnte nicht erstellt werden"; }
                final String f = fehler;
                runOnUiThread(() -> { if (s != null && s.isCanceled()) r.onWriteCancelled(); else if (f != null) r.onWriteFailed(f); else r.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES}); });
            });
        }
    }

    /** Der Rand ist mindestens so breit, wie der Drucker ihn braucht. */
    void pdf(PrintAttributes a, OutputStream o) throws IOException {
        PrintAttributes.MediaSize m = a.getMediaSize() == null ? seite() : a.getMediaSize();
        PrintAttributes.Margins k = a.getMinMargins();
        float w = m.getWidthMils() * .072f, h = m.getHeightMils() * .072f, r = Math.max(rand, k == null ? 0 : .0254f * Math.max(Math.max(k.getLeftMils(), k.getRightMils()), Math.max(k.getTopMils(), k.getBottomMils())));
        Export.pdf(bild, w, h, lage(w, h, 72 / 25.4f, r), innen(w, h, 72 / 25.4f, r), null, o);
    }

    // ---------- Thermodrucker ----------
    boolean etikett() { return papier == Neu.Papier.ETIKETT; }
    int mmB() { return etikett() ? etB : papier.b; }
    int mmH() { return etikett() ? etH : papier.h; }
    Thermo.Sprache spricht() { return sprache != null ? sprache : Thermo.raten(name, etikett()); }
    int punkte() { return dpi > 0 ? dpi : Thermo.dpi(name); }

    private void thermoSeite() {
        kopf("Drucker");
        dazu(ui.eintrag(R.drawable.ic_funk, name == null ? "Drucker suchen" : name, name == null ? "Drucker einschalten und in die Nähe legen" : "Antippen, um einen anderen zu wählen", true, () -> mitRecht(this::suchen)));
        dazu(ui.eintrag(R.drawable.ic_einstellen, "Sprache: " + spricht().name, sprache != null ? "Von dir gewählt" : name == null ? "Farbnacht erkennt sie am Namen des Druckers" : Thermo.nachName(name) != null ? "Am Namen erkannt" : "Vermutet. Druckt er Unsinn, wähle eine andere", true, this::spracheWaehlen));
        kopf("Papier");
        String[] n = new String[Neu.Papier.values().length];
        for (int i = 0; i < n.length; i++) n[i] = Neu.Papier.values()[i].name;
        auswahl(3, papier.ordinal(), i -> papier = Neu.Papier.values()[i], n);
        if (etikett()) {
            dazu(ui.eintrag(R.drawable.ic_trafo, etB + " × " + etH + " mm", "Breite und Höhe des Etiketts ändern", true, this::etikettMass));
        } else if (papier.rolle()) dazu(ui.schalter("Papier sparen", "Leere Streifen oben und unten weglassen", sparen, an -> { sparen = an; rechnen(); }));
        dazu(ui.schalter("Um 90 Grad drehen", null, drehen, an -> { drehen = an; rechnen(); }));
        kopf("Umsetzung in Schwarz und Weiß");
        auswahl(3, art, i -> art = i, "Foto", "Punktraster", "Strich");
        dazu(ui.regler("Helligkeit", 0, 1, hell, false, x -> (x >= .5f ? "+" : "−") + Math.abs(Math.round(x * 100) - 50), x -> hell = x, this::rechnen));
        if (spricht() != Thermo.Sprache.ESCPOS) dazu(ui.regler("Druckstärke", 1, 5, staerke, false, x -> Math.round(x) + " von 5", x -> staerke = Math.round(x)));
        dazu(ui.regler("Anzahl", 1, 20, anzahl, false, x -> "" + Math.round(x), x -> anzahl = Math.round(x)));
        papierfarbe();
        kopf("Druckkopf");
        auswahl(3, dpi == 203 ? 1 : dpi == 300 ? 2 : 0, i -> dpi = new int[]{0, 203, 300}[i], "Automatisch", "203 dpi", "300 dpi");
        dazu(ui.knopf("Probestreifen drucken", false, () -> { if (!laeuft) thermoDrucken(probe()); }));
    }

    private void etikettMass() {
        LinearLayout s = ui.spalte();
        final android.app.Dialog[] d = new android.app.Dialog[1];
        List<View> v = new ArrayList<>();
        for (Neu.Vorlage x : Neu.THERMO) if (x.papier == Neu.Papier.ETIKETT) { int b = Math.round(x.mmB), h = Math.round(x.mmH); v.add(ui.wahl(b + " × " + h, b == etB && h == etH, () -> { etB = b; etH = h; d[0].dismiss(); neu(); })); }
        s.addView(ui.raster(3, v.toArray(new View[0])));
        s.addView(ui.fett("Eigenes Maß, Breite × Höhe in mm", 15, Ui.TEXT), ui.rand(ui.lp(-1, -2), 0, 8, 0, 6));
        EditText b = ui.eingabe("" + etB, "Breite"), h = ui.eingabe("" + etH, "Höhe");
        b.setInputType(InputType.TYPE_CLASS_NUMBER); h.setInputType(InputType.TYPE_CLASS_NUMBER);
        s.addView(ui.raster(2, b, h));
        d[0] = ui.dialog("Etikett", s, "Übernehmen", () -> {
            try {
                int x = Integer.parseInt(b.getText().toString()), y = Integer.parseInt(h.getText().toString());
                if (x < 5 || y < 5 || x > 220 || y > 300) throw new NumberFormatException();
                etB = x; etH = y; neu();
            } catch (NumberFormatException e) { ui.toast("Bitte 5 bis 220 mm Breite und 5 bis 300 mm Höhe."); }
        }, "Abbrechen");
    }

    private void spracheWaehlen() {
        LinearLayout s = ui.spalte();
        final android.app.Dialog[] d = new android.app.Dialog[1];
        s.addView(ui.text("Jeder Hersteller spricht anders. Kommen Buchstabensalat oder leeres Papier, probiere eine andere Sprache mit dem Probestreifen.", 14, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        Thermo.Sprache[] w = Thermo.Sprache.values();
        for (int i = -1; i < w.length; i++) {
            final Thermo.Sprache x = i < 0 ? null : w[i];
            LinearLayout z = ui.eintrag(R.drawable.ic_drucken, x == null ? "Automatisch" : x.name, x == null ? "Am Namen des Druckers erkennen" : x.info, false, () -> { sprache = x; d[0].dismiss(); neu(); });
            z.setBackground(ui.feld(sprache == x));
            s.addView(z, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
        }
        d[0] = ui.dialog("Sprache des Druckers", s, null, null, "Schließen");
    }

    // Nur im Hintergrund benutzt: Bei neuer Helligkeit oder Umsetzung muss das Bild nicht noch einmal verkleinert werden
    private Raster.Grau grau;
    private String grauMass;

    /** Rechnet die Vorschau im Hintergrund. Nur das juengste Ergebnis zaehlt. */
    void rechnen() {
        final int n = ++stand;
        raster = null; rasterBild = null;
        if (!thermo || bild == null) { vorschau.zeige(null); return; }
        final Bitmap q = bild; final Thermo.Auftrag a = auftrag(); final boolean dr = drehen, sp = sparen && papier.rolle(); final int kunst = art; final float he = hell;
        final String mass = System.identityHashCode(q) + " " + a.mmB + " " + a.mmH + " " + a.dpi + (a.sprache == Thermo.Sprache.MINI) + dr;
        Store.HG.execute(() -> {
            if (n != stand) return; // inzwischen ueberholt
            Raster r = null;
            try {
                if (!mass.equals(grauMass)) { grau = null; grau = grau(q, a, dr); grauMass = mass; }
                r = rastern(grau, sp, kunst, he);
            } catch (OutOfMemoryError e) { /* ohne Vorschau, gleich gemeldet */ }
            final Raster x = r; final Bitmap b = r == null ? null : r.bild();
            runOnUiThread(() -> {
                if (n != stand || isDestroyed()) return;
                raster = x; rasterBild = b;
                if (x == null) status.setText("Auf dieser Breite wird der Ausdruck länger als zwei Meter. Drehe das Bild oder nimm breiteres Papier.");
                else if (!laeuft) status.setText(a.mmB + " × " + Math.round(x.h / Thermo.punkteJeMm(a.dpi)) + " mm, " + x.w + " × " + x.h + " Punkte");
                vorschau.zeige(b);
            });
        });
    }

    private Thermo.Auftrag auftrag() {
        Thermo.Auftrag a = new Thermo.Auftrag();
        a.sprache = spricht(); a.etikett = etikett(); a.mmB = mmB(); a.mmH = mmH(); a.dpi = punkte(); a.staerke = staerke; a.anzahl = anzahl;
        return a;
    }

    /** null, wenn die Rolle laenger als zwei Meter wuerde. */
    static Raster.Grau grau(Bitmap b, Thermo.Auftrag a, boolean drehen) {
        if (drehen) { Matrix m = new Matrix(); m.postRotate(90); b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, false); }
        float k = Thermo.punkteJeMm(a.dpi);
        int w = Math.round(a.mmB * k), h = Math.round(a.mmH * k);
        if (a.sprache == Thermo.Sprache.MINI) w = Math.min(w, 384); // mehr hat deren Druckkopf nicht
        if (h == 0 && w * (float) b.getHeight() / b.getWidth() > 2000 * k) return null;
        return new Raster.Grau(b, w, h);
    }

    static Raster rastern(Raster.Grau g, boolean sparen, int art, float hell) {
        if (g == null) return null;
        Raster r = Raster.aus(g, art, hell);
        return sparen ? r.ohneRand() : r;
    }

    /** Kleines Muster zum Ausprobieren: Rahmen, Schrift und Graustufen. */
    Bitmap probe() {
        int w = mmB() * 8, h = etikett() ? mmH() * 8 : 200;
        Bitmap b = Px.neu(w, h);
        Canvas c = new Canvas(b);
        c.drawColor(-1);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); c.drawRect(4, 4, w - 4, h - 4, p);
        p.setStyle(Paint.Style.FILL); p.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Exo2-800-italic.ttf")); p.setTextSize(Math.min(h * .34f, w * .17f));
        c.drawText("Farbnacht", w * .06f, h * .44f, p);
        for (int i = 0; i < 8; i++) { p.setColor(Color.rgb(i * 32, i * 32, i * 32)); c.drawRect(w * (.06f + i * .11f), h * .58f, w * (.06f + (i + 1) * .11f), h * .86f, p); }
        return b;
    }

    // ---------- Berechtigung und Suche ----------
    private void mitRecht(Runnable r) {
        BluetoothAdapter a = Funk.adapter(this);
        if (a == null) { ui.toast("Dieses Gerät hat kein Bluetooth LE."); return; }
        nachRecht = r;
        if (!Funk.erlaubt(this)) { requestPermissions(Funk.rechte(), RECHTE); return; }
        if (!a.isEnabled()) {
            try { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), EINSCHALTEN); } catch (ActivityNotFoundException | SecurityException e) { ui.toast("Bitte schalte Bluetooth ein."); }
            return;
        }
        if (Build.VERSION.SDK_INT < 31 && !getSystemService(android.location.LocationManager.class).isLocationEnabled()) { ui.toast("Auf dieser Android-Version muss der Standort eingeschaltet sein, damit die Suche Drucker findet."); return; }
        nachRecht = null;
        r.run();
    }

    @Override public void onRequestPermissionsResult(int rq, String[] n, int[] e) {
        if (rq != RECHTE || nachRecht == null) return;
        if (Funk.erlaubt(this)) { mitRecht(nachRecht); return; }
        nachRecht = null;
        ui.dialog("Bluetooth ist nicht erlaubt", ui.text(Build.VERSION.SDK_INT >= 31 ? "Farbnacht braucht „Geräte in der Nähe“, um deinen Drucker zu finden. Dein Standort wird nicht ermittelt." : "Android verlangt für die Suche nach Bluetooth-Geräten die Standortfreigabe. Farbnacht ermittelt deinen Standort nicht.", 15, Ui.LEISE),
                "App-Einstellungen", () -> startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))), "Abbrechen");
    }

    @Override protected void onActivityResult(int rq, int rs, Intent i) { super.onActivityResult(rq, rs, i); if (rq == EINSCHALTEN && rs == RESULT_OK && nachRecht != null) mitRecht(nachRecht); }

    private void suchen() {
        if (laeuft) return;
        final LinearLayout s = ui.spalte();
        final TextView t = ui.text("Suche läuft …", 14, Ui.LEISE);
        final LinearLayout liste = ui.spalte();
        s.addView(t, ui.rand(ui.lp(-1, -2), 0, 0, 0, 8)); s.addView(liste);
        final android.app.Dialog d = ui.dialog("Drucker suchen", s, null, null, "Schließen");
        suche = new Funk.Suche(alle -> zeigen(liste, alle, d), () -> t.setText(liste.getChildCount() == 0 ? "Nichts gefunden. Schalte den Drucker ein und trenne ihn von anderen Geräten. Drucker, die nur klassisches Bluetooth können, erscheinen hier nicht." : "Suche beendet."));
        d.setOnDismissListener(x -> { if (suche != null) suche.stopp(); suche = null; });
        try { if (!suche.start(this)) { t.setText("Bluetooth ist ausgeschaltet."); suche = null; } }
        catch (SecurityException e) { t.setText("Android erlaubt die Suche nicht."); suche = null; }
    }

    void zeigen(LinearLayout liste, Collection<Funk.Geraet> alle, android.app.Dialog d) {
        List<Funk.Geraet> g = new ArrayList<>(alle);
        g.sort((x, y) -> x.drucker != y.drucker ? x.drucker ? -1 : 1 : y.pegel - x.pegel);
        liste.removeAllViews();
        boolean andere = false;
        for (Funk.Geraet x : g) {
            if (!x.drucker && !andere) { andere = true; liste.addView(ui.fett("Andere Geräte", 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 6, 0, 6)); }
            Thermo.Sprache p = Thermo.nachName(x.name);
            liste.addView(ui.eintrag(x.drucker ? R.drawable.ic_drucken : R.drawable.ic_funk, x.name, p != null ? p.name : x.drucker ? "Drucker" : null, false, () -> { name = x.name; adresse = x.adresse; sprache = null; sichern(); d.dismiss(); neu(); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
        }
    }

    // ---------- Thermodruck ----------
    /** probe = null druckt das Bild. */
    private void thermoDrucken(Bitmap probe) {
        if (adresse == null) { mitRecht(this::suchen); return; }
        if (!Funk.erlaubt(this) || !Funk.adapter(this).isEnabled()) { mitRecht(() -> thermoDrucken(probe)); return; }
        final Thermo.Auftrag a = auftrag();
        if (probe != null) { a.anzahl = 1; if (!a.etikett) a.mmH = 0; a.bild = rastern(grau(probe, a, false), false, Raster.FOTO, .5f); }
        else if ((a.bild = raster) == null) { ui.toast("Die Vorschau ist noch nicht fertig."); return; }
        sichern();
        abbruch = false;
        lauf(true, "Verbinde mit " + name + " …");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final String ziel = adresse;
        FUNK.execute(() -> {
            Funk f = new Funk(this, a.sprache == Thermo.Sprache.NIIMBOT || a.sprache == Thermo.Sprache.MINI);
            String ergebnis;
            try {
                verbinden(f, ziel);
                drucken(a, f);
                if (a.sprache != Thermo.Sprache.NIIMBOT) SystemClock.sleep(2000 + Math.min(8000L, 4L * a.bild.h * a.anzahl)); // erst trennen, wenn der Drucker alles verarbeitet hat
                ergebnis = "Fertig gesendet.";
            } catch (IOException e) { ergebnis = e.getMessage(); }
            catch (SecurityException e) { ergebnis = "Android erlaubt die Verbindung nicht."; }
            catch (RuntimeException | OutOfMemoryError e) { ergebnis = "Drucken fehlgeschlagen: " + e; }
            finally { f.schliessen(); }
            melden(false, ergebnis);
        });
    }

    void drucken(Thermo.Auftrag a, Thermo.Leitung l) throws IOException {
        final int[] zuletzt = {-1};
        Thermo.drucken(a, l, t -> {
            if (abbruch) throw new IOException("Abgebrochen.");
            int p = (int) (t * 100);
            if (p != zuletzt[0]) { zuletzt[0] = p; melden(true, p < 100 ? "Überträgt " + p + " %" : "Druckt …"); }
        });
    }

    private void melden(boolean an, String t) { runOnUiThread(() -> { if (!isDestroyed()) lauf(an, t); }); }

    private void lauf(boolean an, String t) {
        if (an != laeuft) { laeuft = an; bauen(rolle.getScrollY()); vorschau.zeige(rasterBild); if (!an) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
        status.setText(t);
    }

    // ---------- Vorschau ----------
    private final class Vorschau extends View {
        private Bitmap b;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Vorschau() { super(Drucken.this); setContentDescription("Vorschau des Ausdrucks"); }
        void zeige(Bitmap b) { this.b = b; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = 10 * ui.dp;
            if (klein == null || thermo && b == null) return;
            float bw, bh;
            if (thermo) { bw = b.getWidth(); bh = b.getHeight(); }
            else { bw = seite().getWidthMils() * .0254f; bh = seite().getHeightMils() * .0254f; }
            float k = Math.min((w - 2 * r) / bw, (h - 2 * r) / bh);
            if (thermo) k = Math.min(k, 3 * ui.dp); // kleine Etiketten nicht aufblasen
            c.translate((w - bw * k) / 2, (h - bh * k) / 2);
            p.setColor(0x40000000); c.drawRect(3 * ui.dp, 4 * ui.dp, bw * k + 3 * ui.dp, bh * k + 4 * ui.dp, p);
            p.setColor(-1); c.drawRect(0, 0, bw * k, bh * k, p);
            if (thermo) c.drawBitmap(b, null, new RectF(0, 0, bw * k, bh * k), p);
            else { c.clipRect(innen(bw * k, bh * k, k, rand)); c.drawBitmap(klein, null, lage(bw * k, bh * k, k, rand), p); }
        }
    }
}

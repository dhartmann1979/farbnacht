package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Prueft eine Bilddatei auf das unsichtbare Wasserzeichen und zeigt den Urheber aus den Bildeigenschaften. Alles laeuft auf dem Geraet. */
public final class Pruefen extends Activity {
    private static final ExecutorService HG = Executors.newSingleThreadExecutor();
    private static final double PIXEL = 20e6;

    /** Ergebnis einer Pruefung. bild fehlt, wenn Android das Format nicht darstellen kann. */
    static final class Befund { Bitmap bild; int w, h; Wasserzeichen.Ergebnis zeichen; Signatur.Angaben angaben; }

    private Ui ui;
    private FrameLayout aussen, wurzel;
    private TextView stand;
    private volatile int lauf;
    private boolean sucht;
    private String fehler;
    Befund b;

    private boolean breit() { return getResources().getConfiguration().screenWidthDp >= 720; }

    @SuppressWarnings("deprecation")
    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        ui = new Ui(this);
        aussen = new FrameLayout(this); wurzel = new FrameLayout(this);
        aussen.addView(wurzel); setContentView(aussen);
        ui.vollbild(wurzel, false);
        Uri u = Intent.ACTION_SEND.equals(getIntent().getAction()) ? getIntent().getParcelableExtra(Intent.EXTRA_STREAM) : getIntent().getData();
        if (u != null) start(u); else bauen();
    }

    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }
    @Override protected void onDestroy() { lauf++; super.onDestroy(); }

    @Override protected void onActivityResult(int rq, int rs, Intent i) {
        super.onActivityResult(rq, rs, i);
        if (rq == 1 && rs == RESULT_OK && i != null && i.getData() != null) start(i.getData());
    }

    private void waehlen() {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf", "application/zip", "application/octet-stream"}), 1); }
        catch (ActivityNotFoundException e) { ui.toast("Auf diesem Gerät fehlt eine Dateiauswahl."); }
    }

    private void start(Uri u) {
        final int nr = ++lauf;
        sucht = true; fehler = null; b = null; bauen();
        HG.execute(() -> {
            Befund f = null; String x = null;
            File t = new File(getCacheDir(), "pruefen.tmp");
            try {
                // Nur Dateien, die ein anderes Programm freigibt; eigene Pfade nimmt die Pruefung nicht an
                if (!"content".equals(u.getScheme())) throw new IOException("nur Dateien aus der Auswahl");
                try (InputStream i = getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(t)) {
                    if (i == null) throw new IOException("nicht lesbar");
                    byte[] p = new byte[1 << 16]; int n;
                    while ((n = i.read(p)) > 0) o.write(p, 0, n);
                }
                f = pruefen(t, p -> { runOnUiThread(() -> { if (nr == lauf && stand != null) stand.setText("Suche läuft, " + p + " %"); }); return nr == lauf; });
            } catch (IOException | RuntimeException | OutOfMemoryError e) { x = "Die Datei konnte nicht geprüft werden: " + e.getMessage(); }
            finally { t.delete(); }
            final Befund g = f; final String y = x;
            runOnUiThread(() -> { if (nr != lauf || isDestroyed()) return; sucht = false; b = g; fehler = y; bauen(); });
        });
    }

    static Befund pruefen(File f, java.util.function.IntPredicate weit) throws IOException {
        Befund b = new Befund();
        b.angaben = Signatur.lesen(f);
        final double[] k = {1};
        try {
            Bitmap m = ImageDecoder.decodeBitmap(quelle(f), (de, info, q) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                b.w = w; b.h = h;
                k[0] = Math.min(1, Math.sqrt(PIXEL / ((double) w * h)));
                if (k[0] < 1) de.setTargetSize((int) Math.round(w * k[0]), (int) Math.round(h * k[0]));
                de.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); de.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            int w = m.getWidth(), h = m.getHeight(), s = 256;
            byte[] l = new byte[w * h];
            int[] p = new int[w * Math.min(s, h)];
            for (int y = 0; y < h; y += s) { int n = Math.min(s, h - y); m.getPixels(p, 0, w, 0, y, w, n); System.arraycopy(Wasserzeichen.hell(p, w, n), 0, l, y * w, w * n); }
            b.bild = Store.klein(m, 900);
            if (b.bild != m) m.recycle();
            b.zeichen = Wasserzeichen.suchen(l, w, h, weit);
            for (Wasserzeichen.Fund x : b.zeichen.funde) x.mass /= k[0];
        } catch (IOException e) { if (b.angaben.leer()) throw new IOException("Dieses Format kann Farbnacht nicht öffnen."); }
        return b;
    }

    /** Bei ORA steckt das Zeichen im Gesamtbild. */
    private static ImageDecoder.Source quelle(File f) throws IOException {
        try (InputStream i = new FileInputStream(f)) { if (i.read() != 'P' || i.read() != 'K') return bytes(new FileInputStream(f)); }
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry e = z.getEntry("mergedimage.png");
            if (e == null) throw new IOException("kein Bild");
            return bytes(z.getInputStream(e));
        }
    }

    private static ImageDecoder.Source bytes(InputStream q) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] p = new byte[1 << 16]; int n;
        try (InputStream i = q) { while ((n = i.read(p)) > 0) o.write(p, 0, n); }
        return ImageDecoder.createSource(java.nio.ByteBuffer.wrap(o.toByteArray()));
    }

    // ---------- Anzeige ----------
    private void bauen() {
        ui = new Ui(this);
        boolean br = breit();
        ui.hintergrund(aussen); wurzel.removeAllViews(); stand = null;
        LinearLayout ganz = ui.spalte(), kopf = ui.zeile(), l = ui.spalte();
        wurzel.addView(ganz, new FrameLayout.LayoutParams(-1, -1));
        kopf.setPadding(ui.px(br ? 14 : 8), ui.px(8), ui.px(16), ui.px(4));
        kopf.addView(ui.icon(R.drawable.ic_zurueck, "Zurück", this::finish), ui.lp(48, 48));
        kopf.addView(ui.titel("Bild prüfen", br ? 24 : 20), ui.rand(ui.lp(0, -2, 1), 6, 0, 0, 0));
        ganz.addView(kopf);
        ScrollView r = new ScrollView(this);
        r.setClipToPadding(false); r.setPadding(ui.px(br ? 28 : 12), ui.px(8), ui.px(br ? 28 : 12), ui.px(28));
        FrameLayout h = new FrameLayout(this);
        h.addView(l, new FrameLayout.LayoutParams(br ? Math.min(ui.px(920), ui.px(ui.breite() - 56)) : -1, -2, Gravity.CENTER_HORIZONTAL));
        r.addView(h); ganz.addView(r, ui.lp(-1, 0, 1));

        if (sucht) {
            LinearLayout k = karte(l, "Bild wird geprüft", Ui.TEXT);
            stand = ui.text("Suche läuft …", 15, Ui.TEXT); k.addView(stand);
            k.addView(ui.text("Wurde das Bild verkleinert oder zugeschnitten, probiert Farbnacht viele Größen durch. Das kann bis zu einer Minute dauern.", 14, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
            return;
        }
        if (b == null) {
            LinearLayout k = karte(l, fehler == null ? "Steckt ein Wasserzeichen im Bild?" : "Das hat nicht geklappt", Ui.TEXT);
            k.addView(ui.text(fehler != null ? fehler : "Wähle eine Bilddatei. Farbnacht sucht das unsichtbare Zeichen und liest, wer in den Bildeigenschaften als Urheber steht. Das Bild bleibt auf deinem Gerät.", 15, Ui.LEISE));
            k.addView(ui.knopf("Datei wählen", true, this::waehlen), ui.rand(ui.lp(-1, -2), 0, 14, 0, 0));
            return;
        }
        LinearLayout z = br && b.bild != null ? ui.zeile() : ui.spalte(), t = ui.spalte();
        z.setGravity(Gravity.TOP);
        if (b.bild != null) {
            ImageView v = new ImageView(this);
            v.setImageBitmap(b.bild); v.setAdjustViewBounds(true); v.setMaxHeight(ui.px(br ? 520 : 260)); v.setContentDescription("Geprüftes Bild");
            z.addView(v, br ? ui.rand(ui.lp(0, -2, 1), 0, 0, 16, 0) : ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        }
        z.addView(t, br && b.bild != null ? ui.lp(0, -2, 1.2f) : ui.lp(-1, -2));
        l.addView(z);
        zeichen(t); eigenschaften(t);
        t.addView(ui.knopf("Andere Datei prüfen", true, this::waehlen), ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        t.addView(ui.text("Ein Fund ist ein Hinweis, kein Beweis: In Farbnacht kann jeder jeden Namen eintragen. Fehlt das Zeichen, kann es auch entfernt worden sein.", 13, Ui.LEISE));
    }

    private void zeichen(LinearLayout l) {
        if (b.zeichen == null) {
            karte(l, "Wasserzeichen nicht prüfbar", Ui.TEXT).addView(ui.text("Dieses Format kann Android nicht anzeigen, deshalb liest Farbnacht hier nur die Bildeigenschaften. Speichere das Bild in einem anderen Programm als PNG und prüfe es noch einmal.", 15, Ui.LEISE));
        } else if (!b.zeichen.funde.isEmpty()) {
            LinearLayout k = karte(l, "Wasserzeichen gefunden", Ui.GUT);
            for (Wasserzeichen.Fund f : b.zeichen.funde) {
                k.addView(ui.titel(f.name, 26), ui.rand(ui.lp(-1, -2), 0, 4, 0, 4));
                wert(k, "Eingebettet am", f.datum());
                wert(k, "Größe seitdem", Math.abs(f.mass - 1) < .004f ? "unverändert" : Math.round(f.mass * 100) + " %");
                if (f.gespiegelt) wert(k, "Lage", "gespiegelt"); else if (f.drehung != 0) wert(k, "Lage", "gedreht");
            }
        } else if (b.zeichen.spuren) {
            karte(l, "Zeichen erkannt, Name unlesbar", Ui.WARN).addView(ui.text("Im Bild steckt sehr wahrscheinlich ein Wasserzeichen aus Farbnacht. Es ist aber zu stark verändert oder zu stark gepackt, um den Namen zu lesen.", 15, Ui.LEISE));
        } else {
            karte(l, "Kein Wasserzeichen gefunden", Ui.TEXT).addView(ui.text("Entweder kommt das Bild nicht mit Signatur aus Farbnacht, oder es wurde zu stark verändert. Sehr kleine Ausschnitte lassen sich nicht prüfen.", 15, Ui.LEISE));
        }
    }

    private void eigenschaften(LinearLayout l) {
        LinearLayout k = karte(l, "Bildeigenschaften", Ui.TEXT);
        Signatur.Angaben a = b.angaben;
        wert(k, "Urheber", a.urheber.isEmpty() ? "keine Angabe" : a.urheber);
        wert(k, "Copyright", a.rechte.isEmpty() ? "keine Angabe" : a.rechte);
        if (!a.titel.isEmpty()) wert(k, "Titel", a.titel);
        if (!a.programm.isEmpty()) wert(k, "Programm", a.programm);
        if (b.w > 0) wert(k, "Maße", b.w + " × " + b.h + " Pixel");
        if (b.zeichen == null || b.zeichen.funde.isEmpty()) return;
        boolean gleich = false;
        for (Wasserzeichen.Fund f : b.zeichen.funde) gleich |= f.name.equals(a.urheber);
        if (!gleich) k.addView(ui.text(a.leer() ? "Die Angaben fehlen, das Wasserzeichen ist noch da. Viele Dienste entfernen Bildeigenschaften beim Hochladen." : "Der Urheber in den Bildeigenschaften passt nicht zum Wasserzeichen. Eines von beiden wurde nachträglich geändert.", 14, Ui.WARN), ui.rand(ui.lp(-1, -2), 0, 8, 0, 0));
    }

    private LinearLayout karte(LinearLayout l, String titel, int farbe) {
        LinearLayout k = ui.spalte();
        k.setBackground(ui.karte()); k.setPadding(ui.px(18), ui.px(14), ui.px(18), ui.px(14));
        TextView t = ui.titel(titel, 18); t.setTextColor(farbe);
        k.addView(t, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
        l.addView(k, ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        return k;
    }

    private void wert(LinearLayout l, String n, String w) {
        LinearLayout z = ui.zeile(); z.setGravity(Gravity.TOP);
        z.addView(ui.text(n, 14, Ui.LEISE), ui.lp(120, -2)); z.addView(ui.fett(w, 14, Ui.TEXT), ui.lp(0, -2, 1));
        l.addView(z, ui.rand(ui.lp(-1, -2), 0, 4, 0, 4));
    }
}

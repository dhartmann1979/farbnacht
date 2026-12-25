package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Startseite: eigene Bilder, neues Blatt, Stift-Assistent und Kurse. */
public final class Galerie extends Activity {
    private Ui ui;
    private LinearLayout l;
    private FrameLayout wurzel, aussen;

    private boolean breit() { return getResources().getConfiguration().screenWidthDp >= 720; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        aussen = new FrameLayout(this);
        wurzel = new FrameLayout(this);
        aussen.addView(wurzel);
        setContentView(aussen);
        ui.vollbild(wurzel, false);
        ScrollView v = new ScrollView(this);
        v.setFillViewport(true); v.setClipToPadding(false);
        l = ui.spalte();
        v.addView(l);
        wurzel.addView(v);
        if (b == null && !Pen.sp(this).getBoolean("eingerichtet", false) && !Pen.sp(this).getBoolean("begruesst", false)) willkommen();
        else if (b == null) wurzel.post(() -> { if (!isFinishing()) Update.neuigkeiten(this, ui); });
    }

    private void willkommen() {
        Pen.sp(this).edit().putBoolean("begruesst", true).apply();
        wurzel.post(() -> {
            if (isFinishing()) return;
            ui.dialog("Willkommen bei Farbnacht", ui.text("Richte zuerst deinen Stift ein, damit jeder Strich zu deinem Druck passt. Das dauert etwa zwei Minuten. Du kannst es jederzeit nachholen.", 16, Ui.LEISE), "Stift einrichten", () -> startActivity(new Intent(this, Kalibrierung.class)), "Später");
        });
    }

    @Override protected void onResume() { super.onResume(); bauen(); Update.vonSelbst(this); Drive.nachholen(this); Store.HG.execute(() -> runOnUiThread(() -> { if (!isDestroyed()) bauen(); })); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }

    private void bauen() {
        ui = new Ui(this);
        ui.hintergrund(aussen);
        l.removeAllViews();
        boolean br = breit();
        int r = br ? 28 : 16;
        l.setPadding(ui.px(r), ui.px(br ? 18 : 10), ui.px(r), ui.px(24));
        Pen pen = Pen.laden(this);
        List<String> w = Store.liste(this);

        LinearLayout oben = ui.zeile();
        ImageView logo = new ImageView(this); logo.setImageResource(R.mipmap.ic_launcher);
        oben.addView(logo, ui.lp(40, 40));
        oben.addView(ui.titel("Farbnacht", br ? 26 : 22), ui.rand(ui.lp(0, -2, 1), 12, 0, 0, 0));
        oben.addView(ui.icon(R.drawable.ic_idee, "Idee oder Fehler melden", () -> Idee.zeigen(this, ui)), ui.lp(48, 48));
        oben.addView(ui.icon(R.drawable.ic_hilfe, "Hilfe", () -> Hilfe.zeigen(this, null)), ui.lp(48, 48));
        oben.addView(ui.icon(R.drawable.ic_einstellen, "Einstellungen", () -> einstellungen("optik")), ui.lp(48, 48));
        l.addView(oben, ui.rand(ui.lp(-1, -2), 0, 0, 0, 10));

        String st = pen.kalibriert ? "Stift feinabstimmen" : "Stift einrichten";
        TextView neu = ui.knopf("Neues Bild", true, this::neu), auf = ui.knopf("Datei öffnen", false, this::oeffnen),
                stift = ui.knopf(st, false, () -> startActivity(new Intent(this, Kalibrierung.class).putExtra("fein", pen.kalibriert)));
        if (w.isEmpty()) {
            // Erster Start: grosses Banner. Sobald es Bilder gibt, haben sie den Platz.
            LinearLayout b = br ? ui.zeile() : ui.spalte(), k = ui.spalte();
            k.addView(neu, ui.rand(ui.lp(-1, 56), 0, 0, 0, 8)); k.addView(auf, ui.rand(ui.lp(-1, 48), 0, 0, 0, 8)); k.addView(stift, ui.lp(-1, 48));
            if (br) { b.addView(banner(), ui.rand(ui.lp(0, -2, 2.3f), 0, 0, 18, 0)); b.addView(k, ui.lp(0, -2, 1)); }
            else { b.addView(banner(), ui.rand(ui.lp(-1, -2), 0, 0, 0, 14)); b.addView(k); }
            l.addView(b);
        } else l.addView(ui.raster(br ? 3 : 1, neu, auf, stift));
        l.addView(Update.karte(this, ui), ui.rand(ui.lp(-1, -2), 0, 16, 0, 0));

        l.addView(ui.titel("Deine Bilder", 21), ui.rand(ui.lp(-1, -2), 0, 18, 0, 8));
        if (w.isEmpty()) l.addView(ui.text("Hier erscheinen deine Bilder. Sie werden beim Verlassen automatisch gesichert.", 15, Ui.LEISE));
        else {
            int sp = Math.max(2, (ui.breite() - 2 * r) / 230);
            View[] v = new View[w.size()];
            for (int i = 0; i < v.length; i++) v[i] = bild(w.get(i));
            l.addView(ui.raster(sp, v));
        }
        l.addView(ui.titel("Lernen", 21), ui.rand(ui.lp(-1, -2), 0, 20, 0, 8));
        View[] v = new View[Kurse.ALLE.length];
        for (int i = 0; i < v.length; i++) { final int n = i; v[i] = Kurse.karte(this, ui, i, () -> startActivity(new Intent(this, Studio.class).putExtra("w", 2176).putExtra("h", 1600).putExtra("kurs", n).putExtra("titel", "Übung " + Kurse.ALLE[n][0][0]))); }
        l.addView(ui.raster(br ? 3 : 1, v));
        TextView pr = ui.fett("Bild auf Wasserzeichen prüfen", 14, Ui.EIS);
        pr.setPadding(0, ui.px(14), 0, ui.px(14));
        pr.setOnClickListener(x -> startActivity(new Intent(this, Pruefen.class)));
        l.addView(pr);
        TextView u = ui.fett("Über Farbnacht, Impressum und Datenschutz", 14, Ui.EIS);
        u.setPadding(0, ui.px(14), 0, ui.px(14));
        u.setOnClickListener(x -> einstellungen("info"));
        l.addView(u);
        TextView n = ui.fett("Updates", 14, Ui.EIS);
        n.setPadding(0, ui.px(14), 0, ui.px(14));
        n.setOnClickListener(x -> Update.fenster(this, ui));
        l.addView(n);
    }

    private void einstellungen(String seite) { startActivity(new Intent(this, Einstellungen.class).putExtra("seite", seite)); }

    private void oeffnen() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/zip", "application/octet-stream"}), 1); }

    private View banner() {
        ImageView banner = new ImageView(this) {
            @Override protected void onMeasure(int w, int h) { int b = MeasureSpec.getSize(w); setMeasuredDimension(b, b * 500 / 1600); }
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight(), e = 18 * ui.dp;
                Path p = new Path(); p.moveTo(e, 0); p.lineTo(w, 0); p.lineTo(w, h - e); p.lineTo(w - e, h); p.lineTo(0, h); p.lineTo(0, e); p.close();
                c.save(); c.clipPath(p); super.onDraw(c); c.restore();
            }
        };
        banner.setImageResource(R.drawable.banner); banner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.setContentDescription("Farbnacht von Tafkardarso. Malen mit Stift, Aquarell, Öl und Vektoren.");
        return banner;
    }

    private static String wann(long t) {
        long m = (System.currentTimeMillis() - t) / 60000;
        return m < 2 ? "gerade eben" : m < 60 ? "vor " + m + " Minuten" : m < 120 ? "vor einer Stunde" : m < 1440 ? "vor " + m / 60 + " Stunden" : new java.text.SimpleDateFormat("d. MMMM yyyy", Locale.GERMANY).format(new Date(t));
    }

    private String drive(String id) {
        android.net.Uri u = Drive.ziel(this, id);
        return u == null ? "" : (Drive.ort(u).equals("Google Drive") ? " · Drive" : " · Kopie") + (Drive.aktuell(this, id) ? "" : " ausstehend");
    }

    private View bild(final String id) {
        LinearLayout k = ui.spalte();
        k.setBackground(ui.feld(false)); k.setPadding(ui.px(8), ui.px(8), ui.px(2), ui.px(4));
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setImageBitmap(BitmapFactory.decodeFile(Store.vorschau(this, id).getPath()));
        final String t = Pen.sp(this).getString("titel." + id, "Ohne Titel");
        k.addView(v, ui.rand(ui.lp(-1, 156), 0, 0, 6, 0));
        LinearLayout z = ui.zeile();
        LinearLayout n = ui.spalte();
        n.addView(ui.einzeilig(ui.fett(t, 14, Ui.TEXT)));
        long zeit = Store.datei(this, id).lastModified();
        if (zeit > 0) n.addView(ui.einzeilig(ui.text(wann(zeit) + drive(id), 12, Ui.LEISE)));
        z.addView(n, ui.rand(ui.lp(0, -2, 1), 4, 0, 0, 0));
        z.addView(ui.icon(R.drawable.ic_loeschen, t + " löschen", () -> ui.dialog("Bild löschen?", ui.text("„" + t + "“ wird endgültig aus Farbnacht entfernt. Exportierte Dateien und die Kopie in Google Drive bleiben erhalten.", 15, Ui.LEISE), "Löschen", () -> { Store.loeschen(this, id); bauen(); }, "Behalten")), ui.lp(44, 44));
        k.addView(z);
        k.setContentDescription(t);
        k.setOnClickListener(x -> startActivity(new Intent(this, Studio.class).putExtra("id", id)));
        return k;
    }

    private void neu() {
        Point p = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(p);
        int max = Math.max(p.x, p.y), min = Math.min(p.x, p.y);
        final Object[][] g = {{"ArtPad Pro quer", 2176, 1600}, {"ArtPad Pro hoch", 1600, 2176}, {"Dieses Display quer", max, min}, {"Dieses Display hoch", min, max}, {"Quadrat", 2048, 2048}, {"A4 hoch, 200 dpi", 1654, 2339}, {"A4 quer, 200 dpi", 2339, 1654}, {"A4 hoch, 300 dpi", 2480, 3508}, {"Full HD", 1920, 1080}, {"4K", 3840, 2160}};
        LinearLayout s = ui.spalte();
        final android.app.Dialog[] d = new android.app.Dialog[1];
        List<View> v = new ArrayList<>();
        Set<String> da = new HashSet<>();
        for (final Object[] x : g) {
            if (!da.add(x[1] + "x" + x[2])) continue;
            v.add(ui.wahl(x[0] + "\n" + x[1] + " × " + x[2], false, () -> { d[0].dismiss(); los((int) x[1], (int) x[2]); }));
        }
        s.addView(ui.raster(2, v.toArray(new View[0])));
        s.addView(ui.fett("Eigene Größe in Pixel", 15, Ui.TEXT), ui.rand(ui.lp(-1, -2), 0, 8, 0, 6));
        EditText b = ui.eingabe("2176", "Breite"), h = ui.eingabe("1600", "Höhe");
        b.setInputType(InputType.TYPE_CLASS_NUMBER); h.setInputType(InputType.TYPE_CLASS_NUMBER);
        s.addView(ui.raster(2, b, h));
        d[0] = ui.dialog("Neues Bild", s, "Eigene Größe", () -> {
            try {
                int bw = Integer.parseInt(b.getText().toString()), bh = Integer.parseInt(h.getText().toString());
                if (bw < 16 || bh < 16 || bw > 8000 || bh > 8000 || (long) bw * bh > 24_000_000L) throw new NumberFormatException();
                los(bw, bh);
            } catch (NumberFormatException e) { ui.toast("Bitte 16 bis 8000 Pixel je Seite, zusammen höchstens 24 Megapixel."); }
        }, "Abbrechen");
    }

    private void los(int w, int h) { startActivity(new Intent(this, Studio.class).putExtra("w", w).putExtra("h", h)); }

    @Override protected void onActivityResult(int rq, int rs, Intent i) {
        super.onActivityResult(rq, rs, i);
        if (rq == Update.ERLAUBNIS && getPackageManager().canRequestPackageInstalls()) Update.installieren(this, ui);
        if (rq == 1 && rs == RESULT_OK && i != null && i.getData() != null) startActivity(new Intent(this, Studio.class).setData(i.getData()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }
}

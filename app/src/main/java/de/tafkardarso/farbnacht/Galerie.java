package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Startseite: eigene Bilder, neues Blatt und Menue. */
public final class Galerie extends Activity {
    private Ui ui;
    private LinearLayout l;
    private FrameLayout wurzel, aussen;

    private boolean breit() { return Ui.breit(this); }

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
            ui.dialog("Willkommen bei Farbnacht", ui.text("Richte zuerst deinen Stift ein, damit jeder Strich zu deinem Druck passt. Das dauert etwa zwei Minuten. Später findest du das in den Einstellungen unter „Stift“.", 16, Ui.LEISE), "Stift einrichten", this::stiftEinrichten, "Später");
        });
    }

    /** Legt die Einstellungen unter den Assistenten: Danach steht dort das Ergebnis, und man kennt den Ort. */
    private void stiftEinrichten() {
        startActivities(new Intent[]{new Intent(this, Einstellungen.class).putExtra("seite", "stift"), new Intent(this, Kalibrierung.class)});
    }

    @Override protected void onResume() { super.onResume(); bauen(); Update.vonSelbst(this); Drive.nachholen(this, this::auffrischen); Idee.nachholen(this); Store.HG.execute(() -> runOnUiThread(this::auffrischen)); }

    private String stand;

    /** Baut nur neu, wenn sich an den Bildern etwas getan hat, zum Beispiel weil das Speichern erst jetzt fertig ist. */
    private void auffrischen() { if (!isDestroyed() && !stand().equals(stand)) bauen(); }

    private String stand() {
        StringBuilder b = new StringBuilder();
        for (String id : Store.liste(this)) b.append(id).append(' ').append(Store.datei(this, id).lastModified()).append(' ').append(Store.vorschau(this, id).lastModified()).append(drive(id)).append('\n');
        return b.toString();
    }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }

    private void bauen() {
        ui = new Ui(this);
        ui.hintergrund(aussen);
        l.removeAllViews();
        boolean br = breit();
        int r = br ? 28 : 16;
        l.setPadding(ui.px(r), ui.px(br ? 18 : 10), ui.px(r), ui.px(24));
        List<String> w = Store.liste(this);
        stand = stand();

        LinearLayout oben = ui.zeile();
        ImageView logo = new ImageView(this); logo.setImageResource(R.mipmap.ic_launcher);
        oben.addView(logo, ui.lp(40, 40));
        oben.addView(ui.titel("Farbnacht", br ? 26 : 22), ui.rand(ui.lp(0, -2, 1), 12, 0, 0, 0));
        oben.addView(ui.icon(R.drawable.ic_idee, "Idee oder Fehler melden", () -> Idee.zeigen(this, ui)), ui.lp(48, 48));
        oben.addView(ui.icon(R.drawable.ic_einstellen, "Einstellungen", () -> einstellungen("optik")), ui.lp(48, 48));
        oben.addView(ui.icon(R.drawable.ic_mehr, "Menü", () -> menue("menue")), ui.lp(48, 48));
        l.addView(oben, ui.rand(ui.lp(-1, -2), 0, 0, 0, 10));

        TextView neu = ui.knopf("Neues Bild", true, this::neu), auf = ui.knopf("Datei öffnen", false, this::oeffnen);
        if (w.isEmpty()) {
            // Erster Start: grosses Banner. Sobald es Bilder gibt, haben sie den Platz.
            LinearLayout b = br ? ui.zeile() : ui.spalte(), k = ui.spalte();
            k.addView(neu, ui.rand(ui.lp(-1, 56), 0, 0, 0, 8)); k.addView(auf, ui.lp(-1, 48));
            if (br) { b.addView(banner(), ui.rand(ui.lp(0, -2, 2.3f), 0, 0, 18, 0)); b.addView(k, ui.lp(0, -2, 1)); }
            else { b.addView(banner(), ui.rand(ui.lp(-1, -2), 0, 0, 0, 14)); b.addView(k); }
            l.addView(b);
        } else l.addView(ui.raster(br ? 2 : 1, neu, auf));
        l.addView(Update.karte(this, ui), ui.rand(ui.lp(-1, -2), 0, 16, 0, 0));

        l.addView(ui.titel("Deine Bilder", 21), ui.rand(ui.lp(-1, -2), 0, 18, 0, 8));
        if (w.isEmpty()) {
            l.addView(ui.text("Hier erscheinen deine Bilder. Sie werden beim Verlassen automatisch gesichert.", 15, Ui.LEISE));
            View kurse = ui.eintrag(R.drawable.ic_schule, "Neu hier? Starte mit einem Kurs", "Schritt für Schritt direkt auf der Leinwand", true, () -> { direkt = true; menue("kurse"); });
            l.addView(kurse, ui.rand(ui.lp(-1, -2), 0, 14, 0, 0));
        } else {
            int sp = Math.max(2, (ui.breite() - 2 * r) / 230);
            View[] v = new View[w.size()];
            for (int i = 0; i < v.length; i++) v[i] = bild(w.get(i));
            l.addView(ui.raster(sp, v));
        }
        // Steht immer ganz unten: unter den Bildern, bei wenigen Bildern am unteren Rand.
        l.addView(new Space(this), ui.lp(-1, 0, 1));
        l.addView(ui.eintrag(R.drawable.ic_herz, "Über Farbnacht", "Impressum, Datenschutz, Widmung", true, () -> einstellungen("info")), ui.rand(ui.lp(-1, -2), 0, 20, 0, 0));
        zeigeMenue();
    }

    // ---------- Menue ----------
    /** Offene Seite des Menues: "menue", "kurse" oder null. */
    private String offen;
    private boolean direkt;
    private View schleier, tafel;

    private void menue(String seite) { offen = seite; zeigeMenue(); }

    @Override public void onBackPressed() { if (offen == null) super.onBackPressed(); else zurueck(); }
    private void zurueck() { menue("kurse".equals(offen) && !direkt ? "menue" : null); }

    /** Breit klappt das Menue unter seinem Knopf auf, am Handy liegt es unten in Reichweite des Daumens. */
    private void zeigeMenue() {
        if (schleier != null) { wurzel.removeView(schleier); wurzel.removeView(tafel); schleier = tafel = null; }
        if (offen == null) return;
        boolean kurse = offen.equals("kurse");
        schleier = new View(this);
        schleier.setBackgroundColor(0x99000000); schleier.setContentDescription("Menü schließen");
        schleier.setOnClickListener(x -> menue(null));
        wurzel.addView(schleier, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout s = ui.spalte(), k = ui.zeile(), in = ui.spalte();
        s.setBackground(ui.tafel()); s.setClickable(true); s.setPadding(ui.px(16), ui.px(10), ui.px(6), ui.px(12));
        if (kurse && !direkt) k.addView(ui.icon(R.drawable.ic_zurueck, "Zurück zum Menü", this::zurueck), ui.lp(44, 48));
        k.addView(ui.titel(kurse ? "Kurse" : "Menü", 21), ui.lp(0, -2, 1));
        k.addView(ui.icon(R.drawable.ic_zu, "Schließen", () -> menue(null)), ui.lp(48, 48));
        s.addView(k);
        s.addView(ui.rolle(in), ui.lp(-1, -2, 1));
        if (kurse) {
            dazu(in, ui.text("Jeder Kurs führt dich Schritt für Schritt direkt auf der Leinwand.", 14, Ui.LEISE));
            for (int i = 0; i < Kurse.ALLE.length; i++) { final int n = i; dazu(in, Kurse.karte(this, ui, i, () -> kurs(n))); }
        } else {
            dazu(in, ui.eintrag(R.drawable.ic_schule, "Kurse", "Tutorials direkt auf der Leinwand", true, () -> { direkt = false; menue("kurse"); }));
            dazu(in, ui.eintrag(R.drawable.ic_buch, "Handbuch", "Alles erklärt, mit Bildern", true, () -> { menue(null); Hilfe.zeigen(this, null); }));
            dazu(in, ui.eintrag(R.drawable.ic_pruefen, "Bild prüfen", "Steckt ein Wasserzeichen darin?", true, () -> { menue(null); startActivity(new Intent(this, Pruefen.class)); }));
            dazu(in, ui.eintrag(R.drawable.ic_laden, "Updates", "Neue Versionen suchen", true, () -> { menue(null); einstellungen("updates"); }));
        }
        boolean br = breit();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(br ? ui.px(376) : -1, -2, br ? Gravity.TOP | Gravity.RIGHT : Gravity.BOTTOM);
        p.setMargins(ui.px(br ? 10 : 6), ui.px(br ? 70 : 60), ui.px(br ? 22 : 6), ui.px(10));
        wurzel.addView(tafel = s, p);
    }

    private void dazu(LinearLayout l, View v) { l.addView(v, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6)); }

    private void kurs(int n) {
        menue(null);
        startActivity(new Intent(this, Studio.class).putExtra("w", 2176).putExtra("h", 1600).putExtra("kurs", n).putExtra("titel", "Übung " + Kurse.ALLE[n][0][0]));
    }

    private void einstellungen(String seite) { startActivity(new Intent(this, Einstellungen.class).putExtra("seite", seite)); }

    private void oeffnen() { startActivityForResult(dateiwahl(), 1); }

    /** Auswahl fuer Bilder und ORA-Dateien, auch fuer das Atelier. */
    static Intent dateiwahl() { return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/zip", "application/octet-stream"}); }

    private View banner() {
        ImageView banner = new ImageView(this) {
            @Override protected void onMeasure(int w, int h) { int b = MeasureSpec.getSize(w); setMeasuredDimension(b, b * 500 / 1600); }
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight(), e = 18 * ui.dp;
                c.save(); c.clipPath(Ui.schnitt(new Path(), 0, 0, w, h, e)); super.onDraw(c); c.restore();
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
        final java.io.File klein = Store.vorschau(this, id);
        Ui.nachladen(v, klein.getName() + klein.lastModified(), () -> BitmapFactory.decodeFile(klein.getPath()));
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

    private void neu() { Neu.zeigen(this, ui, null); }

    @Override protected void onActivityResult(int rq, int rs, Intent i) {
        super.onActivityResult(rq, rs, i);
        if (rq == Update.ERLAUBNIS && getPackageManager().canRequestPackageInstalls()) Update.installieren(this, ui);
        if (rq == 1 && rs == RESULT_OK && i != null && i.getData() != null) startActivity(new Intent(this, Studio.class).setData(i.getData()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }
}

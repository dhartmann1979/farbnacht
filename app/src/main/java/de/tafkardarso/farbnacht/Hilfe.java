package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.os.Bundle;
import android.text.*;
import android.text.style.TypefaceSpan;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Handbuch in der App, ohne Internet lesbar. Text und Bilder liegen in assets/handbuch und sind dieselben wie auf GitHub.
 * Verstanden wird nur, was das Handbuch braucht: ## Kapitel, ### Abschnitt, Absatz, - und 1. Listen, | Tabellen |, ![Bild](datei) und **fett**.
 */
public final class Hilfe extends Activity {
    static final String ORDNER = "handbuch/";

    static final class Kapitel {
        final String titel; final List<String> zeilen = new ArrayList<>();
        Kapitel(String t) { titel = t; }
    }

    private Ui ui;
    private FrameLayout wurzel;
    private List<Kapitel> buch;
    /** -1 zeigt auf schmalen Geraeten das Inhaltsverzeichnis. */
    int kapitel = -1;

    /** Oeffnet das Handbuch, auf Wunsch gleich beim Kapitel mit diesem Titel. */
    static void zeigen(Activity a, String kapitel) { a.startActivity(new Intent(a, Hilfe.class).putExtra("kapitel", kapitel)); }

    private boolean breit() { return Ui.breit(this); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        try { buch = lesen(this); }
        catch (IOException e) { ui.toast("Das Handbuch fehlt in dieser App."); finish(); return; }
        String k = getIntent().getStringExtra("kapitel");
        for (int i = 0; i < buch.size(); i++) if (buch.get(i).titel.equals(k)) kapitel = i;
        if (b != null) kapitel = b.getInt("kapitel", kapitel);
        FrameLayout aussen = new FrameLayout(this);
        ui.hintergrund(aussen);
        wurzel = new FrameLayout(this);
        aussen.addView(wurzel);
        setContentView(aussen);
        ui.vollbild(wurzel, false);
        bauen();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("kapitel", kapitel); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }
    @Override public void onBackPressed() { if (!breit() && kapitel >= 0 && !getIntent().hasExtra("kapitel")) geh(-1); else finish(); }

    /** Alles vor dem ersten Kapitel ist nur fuer GitHub. */
    static List<Kapitel> lesen(Context c) throws IOException {
        List<Kapitel> l = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(ORDNER + "README.md"), StandardCharsets.UTF_8))) {
            for (String z; (z = r.readLine()) != null; ) {
                if (z.startsWith("## ")) l.add(new Kapitel(z.substring(3).trim()));
                else if (!l.isEmpty() && !z.trim().isEmpty()) l.get(l.size() - 1).zeilen.add(z.trim());
            }
        }
        return l;
    }

    void geh(int k) { kapitel = k; bauen(); }

    private void bauen() {
        wurzel.removeAllViews();
        boolean br = breit();
        LinearLayout s = ui.spalte();
        s.setPadding(ui.px(br ? 18 : 10), ui.px(8), ui.px(br ? 18 : 10), 0);
        LinearLayout k = ui.zeile();
        k.addView(ui.icon(R.drawable.ic_zurueck, "Zurück", this::onBackPressed), ui.lp(46, 48));
        k.addView(ui.titel("Handbuch", br ? 26 : 21), ui.rand(ui.lp(0, -2, 1), 6, 0, 0, 0));
        s.addView(k, ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        if (br) {
            LinearLayout z = ui.zeile();
            z.setGravity(Gravity.TOP);
            z.addView(rolle(verzeichnis()), ui.rand(ui.lp(270, -1), 0, 0, 18, 0));
            z.addView(rolle(seite(Math.max(0, kapitel))), ui.lp(0, -1, 1));
            s.addView(z, ui.lp(-1, 0, 1));
        } else s.addView(rolle(kapitel < 0 ? verzeichnis() : seite(kapitel)), ui.lp(-1, 0, 1));
        wurzel.addView(s);
    }

    private ScrollView rolle(View v) {
        ScrollView r = new ScrollView(this);
        r.setClipToPadding(false); r.setPadding(0, 0, ui.px(8), ui.px(24)); r.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        r.addView(v);
        return r;
    }

    private View verzeichnis() {
        LinearLayout l = ui.spalte();
        for (int i = 0; i < buch.size(); i++) {
            final int n = i;
            TextView t = ui.wahl(buch.get(i).titel, breit() && i == Math.max(0, kapitel), () -> geh(n));
            t.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            l.addView(t, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
        }
        return l;
    }

    private View seite(int nr) {
        LinearLayout l = ui.spalte();
        Kapitel k = buch.get(nr);
        l.addView(ui.titel(k.titel, breit() ? 28 : 24), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        boolean kopfzeile = true;
        for (String z : k.zeilen) {
            if (z.startsWith("|")) {
                if (z.startsWith("|--") || z.startsWith("| --")) continue;
                l.addView(tabelle(z, kopfzeile), ui.lp(-1, -2));
                kopfzeile = false;
                continue;
            }
            kopfzeile = true;
            if (z.startsWith("### ")) l.addView(ui.titel(z.substring(4), 19), ui.rand(ui.lp(-1, -2), 0, 18, 0, 6));
            else if (z.startsWith("![")) bild(l, z);
            else if (z.startsWith("- ")) l.addView(punkt("•", z.substring(2)), ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
            else if (z.matches("\\d+\\. .*")) { int p = z.indexOf(' '); l.addView(punkt(z.substring(0, p), z.substring(p + 1)), ui.rand(ui.lp(-1, -2), 0, 0, 0, 6)); }
            else l.addView(text(z), ui.rand(ui.lp(-1, -2), 0, 0, 0, 10));
        }
        if (nr + 1 < buch.size()) l.addView(ui.knopf("Weiter: " + buch.get(nr + 1).titel, true, () -> geh(nr + 1)), ui.rand(ui.lp(-1, -2), 0, 20, 0, 0));
        return l;
    }

    private TextView text(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String[] t = s.split("\\*\\*", -1);
        for (int i = 0; i < t.length; i++) {
            int a = b.length();
            b.append(t[i]);
            if (i % 2 == 1) b.setSpan(new TypefaceSpan(ui.fett("", 1, 0).getTypeface()), a, b.length(), 0);
        }
        TextView v = ui.text("", 16, Ui.TEXT);
        v.setText(b); v.setLineSpacing(0, 1.2f);
        return v;
    }

    private View punkt(String zeichen, String s) {
        LinearLayout z = ui.zeile();
        z.setGravity(Gravity.TOP);
        z.addView(ui.fett(zeichen, 16, Ui.EIS), ui.lp(26, -2));
        z.addView(text(s), ui.lp(0, -2, 1));
        return z;
    }

    private View tabelle(String s, boolean kopfzeile) {
        String[] t = s.substring(1, s.endsWith("|") ? s.length() - 1 : s.length()).split("\\|");
        LinearLayout z = ui.zeile();
        z.setPadding(0, ui.px(7), 0, ui.px(7));
        for (int i = 0; i < t.length; i++) {
            TextView v = text(t[i].trim());
            v.setTextSize(15);
            if (kopfzeile) { v.setTypeface(ui.fett("", 1, 0).getTypeface()); v.setTextColor(Ui.EIS); }
            z.addView(v, ui.rand(ui.lp(0, -2, i == 0 ? 1 : 2), 0, 0, 10, 0));
        }
        return z;
    }

    private void bild(LinearLayout l, String z) {
        String info = z.substring(2, z.indexOf("](")), datei = z.substring(z.indexOf("](") + 2, z.lastIndexOf(')'));
        // Erst nur die Masse lesen: Die Seite steht sofort richtig, das Bild kommt nach
        final BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        try (InputStream i = getAssets().open(ORDNER + datei)) { BitmapFactory.decodeStream(i, null, o); }
        catch (IOException e) { return; }
        ImageView v = new ImageView(this) {
            @Override protected void onMeasure(int w, int h) { int b = MeasureSpec.getSize(w); setMeasuredDimension(b, Math.round(b * (float) o.outHeight / Math.max(1, o.outWidth))); }
        };
        final AssetManager quelle = getAssets();
        Ui.nachladen(v, ORDNER + datei, () -> { try (InputStream i = quelle.open(ORDNER + datei)) { return BitmapFactory.decodeStream(i); } });
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setContentDescription(info);
        l.addView(v, ui.rand(ui.lp(-1, -2), 0, 6, 0, 4));
        TextView t = ui.text(info, 13, Ui.LEISE);
        l.addView(t, ui.rand(ui.lp(-1, -2), 0, 0, 0, 14));
    }
}

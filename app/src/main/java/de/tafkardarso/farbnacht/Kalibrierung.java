package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Stift-Assistent: erkennen, Druck messen, Genauigkeit, Neigung, Tasten, Feinabstimmung. */
public final class Kalibrierung extends Activity {
    static final int START = 0, ERKENNEN = 1, LEICHT = 2, NORMAL = 3, FEST = 4, KREUZE = 5, NEIGUNG = 6, TASTEN = 7, ERGEBNIS = 8;
    private static final String[] NAMEN = {"Vorbereitung", "Stift erkennen", "Leichter Druck", "Normaler Druck", "Kräftiger Druck", "Genauigkeit", "Neigung", "Tasten und Hand", "Feinabstimmung"};
    Ui ui;
    Pen pen;
    int schritt;
    final List<Float> leicht = new ArrayList<>(), normal = new ArrayList<>(), fest = new ArrayList<>(), tilt = new ArrayList<>(), flach = new ArrayList<>();
    final Pen.Stufen stufen = new Pen.Stufen();
    boolean erkannt, hatNeigung, versatzOk, ohneStift;
    float kdx, kdy;
    int gedrueckt;
    private FrameLayout wurzel;
    private LinearLayout inhalt;
    private TextView weiter, info, messung;
    Feld feld;

    boolean breit() { Configuration c = getResources().getConfiguration(); return c.screenWidthDp >= 720; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        pen = Pen.laden(this);
        if (getIntent().getBooleanExtra("fein", false)) schritt = ERGEBNIS;
        wurzel = new FrameLayout(this);
        FrameLayout aussen = new FrameLayout(this);
        ui.hintergrund(aussen);
        aussen.addView(wurzel);
        setContentView(aussen);
        ui.vollbild(wurzel, false);
        bauen();
    }

    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }

    void geh(int s) {
        if (s == NEIGUNG && !hatNeigung) s = s > schritt ? TASTEN : KREUZE;
        if (s > FEST && schritt == FEST && !ohneStift) {
            String f = pen.berechnen(leicht, normal, fest);
            if (f != null) { leicht.clear(); normal.clear(); fest.clear(); schritt = LEICHT; bauen(); ui.dialog("Bitte noch einmal", ui.text(f, 15, Ui.LEISE), "Neu messen", null, null); return; }
            pen.gemessen = stufen.erkannt();
        }
        if (s == LEICHT && schritt == ERKENNEN) { leicht.clear(); normal.clear(); fest.clear(); }
        schritt = Px.clamp(s, START, ERGEBNIS);
        bauen();
    }

    @Override public void onBackPressed() { if (schritt > START && !getIntent().getBooleanExtra("fein", false)) geh(schritt - 1); else finish(); }

    private void bauen() {
        wurzel.removeAllViews();
        feld = null; info = null; messung = null;
        LinearLayout s = ui.spalte();
        s.setPadding(ui.px(18), ui.px(10), ui.px(18), ui.px(14));
        wurzel.addView(s, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout k = ui.zeile();
        k.addView(ui.icon(R.drawable.ic_zurueck, "Zurück", this::onBackPressed), ui.lp(44, 48));
        k.addView(ui.titel(NAMEN[schritt], breit() ? 26 : 21), ui.rand(ui.lp(0, -2, 1), 6, 0, 0, 0));
        k.addView(ui.text("Schritt " + (schritt + 1) + " von 9", 13, Ui.LEISE));
        s.addView(k);
        View balken = new View(this) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float b = getWidth() / 9f;
                p.setStrokeWidth(getHeight());
                for (int i = 0; i < 9; i++) { p.setColor(i > schritt ? Ui.BAHN : i == schritt ? Ui.VIOLETT : Ui.EIS); c.drawLine(i * b + 3 * ui.dp, getHeight() / 2f, (i + 1) * b - 3 * ui.dp, getHeight() / 2f, p); }
            }
        };
        s.addView(balken, ui.rand(ui.lp(-1, 4), 0, 4, 0, 12));
        inhalt = ui.spalte();
        LinearLayout u = ui.zeile();
        weiter = ui.knopf("Weiter", true, () -> geh(schritt + 1));
        switch (schritt) {
            case START: vorbereitung(); break;
            case ERKENNEN: feldSeite("Tippe und male mit dem Stift ein paar Striche in das Feld.", 0); break;
            case LEICHT: feldSeite("Male fünf Striche, so sanft du kannst. Der Stift soll das Glas nur streifen.", 1); break;
            case NORMAL: feldSeite("Schreib oder kritzle, wie du es immer tust. Nicht extra drücken, nicht extra schonen.", 1); break;
            case FEST: feldSeite("Male fünf Striche mit dem kräftigsten Druck, der sich noch angenehm anfühlt.", 1); break;
            case KREUZE: feldSeite("Tippe genau in die Mitte jedes Kreuzes. Halte den Stift dabei wie beim Zeichnen.", 2); break;
            case NEIGUNG: feldSeite("Halte den Stift erst normal und male ein paar Striche. Leg ihn dann flach und schraffiere mit der Seite.", 3); break;
            case TASTEN: tasten(); break;
            default: ergebnis();
        }
        if (inhalt.getParent() == null) {
            if (feld != null) s.addView(inhalt, ui.lp(-1, 0, 1));
            else { ScrollView v = new ScrollView(this); v.setPadding(0, 0, ui.px(10), 0); v.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY); v.addView(inhalt); s.addView(v, ui.lp(-1, 0, 1)); }
        }
        if (schritt >= ERKENNEN && schritt <= NEIGUNG) u.addView(ui.knopf(schritt == ERKENNEN ? "Ohne Stift weiter" : "Nochmal", false, () -> {
            if (schritt == ERKENNEN) { ohneStift = true; pen.finger = 2; schritt = TASTEN; bauen(); return; }
            (schritt == LEICHT ? leicht : schritt == NORMAL ? normal : schritt == FEST ? fest : tilt).clear();
            if (schritt == NEIGUNG) flach.clear();
            if (schritt == KREUZE) { kdx = kdy = 0; versatzOk = false; }
            bauen();
        }), ui.rand(ui.lp(0, 52, 1), 0, 0, 5, 0));
        if (schritt == ERGEBNIS) u.addView(ui.knopf("Neu messen", false, () -> { getIntent().removeExtra("fein"); ohneStift = false; pen = Pen.laden(this); schritt = ERKENNEN; erkannt = false; bauen(); }), ui.rand(ui.lp(0, 52, 1), 0, 0, 5, 0));
        u.addView(weiter, ui.rand(ui.lp(0, 52, 1), 5, 0, 0, 0));
        s.addView(u, ui.rand(ui.lp(-1, -2), 0, 12, 0, 0));
        pruefen();
    }

    private void absatz(String t, String x) {
        LinearLayout z = ui.spalte();
        z.setBackground(ui.feld(false)); z.setPadding(ui.px(16), ui.px(12), ui.px(16), ui.px(12));
        z.addView(ui.fett(t, 16, Ui.TEXT)); z.addView(ui.text(x, 15, Ui.LEISE));
        inhalt.addView(z, ui.rand(ui.lp(-1, -2), 0, 0, 0, 10));
    }

    private void vorbereitung() {
        inhalt.addView(ui.text("In etwa zwei Minuten lernt Farbnacht deinen Stift kennen: wie leicht du aufsetzt, wie fest du drückst und wie du ihn hältst.", 16, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 0, 0, 14));
        String g = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL;
        if (g.toLowerCase(Locale.ROOT).contains("teclast")) absatz("Teclast mit T-Pen", "Der T-Pen ist ein aktiver Stift nach USI 2.0 mit 4096 Druckstufen. Lade ihn auf und setz ihn auf das Display. Eine Kopplung über Bluetooth ist zum Malen meist nicht nötig. Reagiert er nicht, schalte in den Tablet-Einstellungen die Stiftfunktion ein, falls es dort einen Schalter gibt.");
        else absatz("Stift im Tablet", "Teclast T-Pen und andere USI-Stifte, Samsung S Pen, Xiaomi, Lenovo, OnePlus: Akku laden, bei Bedarf in den Tablet-Einstellungen aktivieren, dann einfach aufsetzen.");
        absatz("Grafiktablett am USB-Anschluss", "Wacom, XP-Pen, Huion oder Gaomon mit Android-Unterstützung per USB-C oder OTG-Adapter anstecken und, falls vorhanden, den Android-Modus am Tablett einschalten.");
        absatz("Vorher prüfen", "Spitze fest eingedreht, Display sauber, dicke Schutzfolie möglichst ab. Ein Eingabestift aus Gummi hat keine Drucksensoren.");
        weiter.setText("Los geht's");
    }

    private void feldSeite(String t, int art) {
        if (breit() && schritt >= LEICHT && schritt != KREUZE) {
            LinearLayout z = ui.zeile();
            z.addView(ui.text(t, 18, Ui.TEXT), ui.lp(0, -2, 1));
            z.addView(new Haltung(ui, schritt), ui.rand(ui.lp(210, 88), 20, 0, 0, 0));
            inhalt.addView(z);
        } else inhalt.addView(ui.text(t, breit() ? 18 : 16, Ui.TEXT));
        info = ui.fett(" ", 15, Ui.EIS);
        inhalt.addView(info, ui.rand(ui.lp(-1, -2), 0, 4, 0, 8));
        feld = new Feld(this, art);
        inhalt.addView(feld, ui.lp(-1, 0, 1));
        messung = ui.text(" ", 13, Ui.LEISE);
        inhalt.addView(messung, ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
    }

    private List<Float> liste() { return schritt == LEICHT ? leicht : schritt == NORMAL ? normal : fest; }

    /** Status und Freigabe des Weiter-Knopfs. */
    void pruefen() {
        boolean ok = true;
        String t = " ";
        if (schritt == ERKENNEN) {
            ok = erkannt;
            int n = stufen.erkannt();
            t = !erkannt ? "Warte auf den Stift …" : n == 0 ? "Stift erkannt. Male weiter mit wechselndem Druck, dann messe ich die Stufen."
                    : n >= 4096 ? "Stift erkannt, volle Auflösung: " + n + " Druckstufen" : "Stift erkannt. Das Tablet liefert " + n + " Druckstufen.";
        } else if (schritt >= LEICHT && schritt <= FEST) {
            int n = liste().size();
            ok = n >= 60;
            t = ok ? "Genug gemessen. Du kannst weitergehen." : n == 0 ? "Noch keine Messwerte" : "Weiter so … " + Math.min(99, n * 100 / 60) + " %";
        } else if (schritt == KREUZE) { ok = versatzOk; t = versatzOk ? (kdx == 0 && kdy == 0 ? "Der Stift trifft genau. Keine Korrektur nötig." : String.format(Locale.GERMANY, "Abweichung ausgeglichen: %.1f × %.1f Pixel", kdx, kdy)) : feld == null ? "" : "Kreuz " + (feld.ziel + 1) + " von 5"; }
        else if (schritt == NEIGUNG) { ok = tilt.size() > 30; t = !ok ? "Zuerst in normaler Haltung malen" : flach.size() > 20 ? "Neigung funktioniert" : "Jetzt flach legen und schraffieren. Klappt es nicht, geh einfach weiter."; }
        if (info != null) { info.setText(t); info.setTextColor(ok ? Ui.GUT : Ui.EIS); }
        weiter.setEnabled(ok); weiter.setAlpha(ok ? 1 : .4f);
    }

    void messwert(MotionEvent e, int i, float p, float ti) {
        erkannt = true;
        pen.stiftGesehen = true;
        InputDevice dv = e.getDevice();
        if (dv != null) pen.geraet = dv.getName();
        stufen.dazu(p);
        if (schritt >= LEICHT && schritt <= FEST && p > 0) liste().add(p);
        if (ti > .02f) hatNeigung = true;
        if (schritt == NORMAL) tilt.add(ti);
        if (schritt == NEIGUNG) { if (tilt.size() < 40) tilt.add(ti); else if (ti > Pen.quantil(tilt, .5f) + .25f) flach.add(ti); }
        if (messung != null) messung.setText(String.format(Locale.GERMANY, "Druck roh %.4f  ·  Stufe %d  ·  %d verschiedene Werte  ·  Neigung %d°", p, Math.round(p * 4096), stufen.werte.size(), Math.round(Math.toDegrees(ti))));
    }

    void kreuzFertig(float x, float y) {
        kdx = x; kdy = y; versatzOk = true;
        pen.dx = x; pen.dy = y;
    }

    // ---------- Tasten ----------
    private TextView tastenInfo;

    private void tasten() {
        if (hatNeigung && tilt.size() > 10) { pen.tiltNull = Pen.quantil(tilt, .7f); }
        if (!ohneStift) pen.tiltAn = hatNeigung && flach.size() > 20;
        if (ohneStift) inhalt.addView(ui.text("Du malst mit dem Finger. Sobald du einen Stift hast, starte den Assistenten einfach noch einmal.", 16, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        else {
            inhalt.addView(ui.text("Drück die Tasten an deinem Stift, während die Spitze über dem Display schwebt oder es berührt. So siehst du, welche welche ist.", 16, Ui.LEISE));
            tastenInfo = ui.fett(gedrueckt == 0 ? "Noch keine Taste gedrückt" : "Taste " + gedrueckt + " erkannt", 15, gedrueckt == 0 ? Ui.EIS : Ui.GUT);
            inhalt.addView(tastenInfo, ui.rand(ui.lp(-1, -2), 0, 6, 0, 10));
            taste("Untere Taste", pen.taste1, v -> pen.taste1 = v);
            taste("Obere Taste", pen.taste2, v -> pen.taste2 = v);
            taste("Radierer-Ende", pen.ende, v -> pen.ende = v);
        }
        String[] n = {"Automatisch", "Nur Stift", "Auch Finger"};
        View[] w = new View[3];
        for (int i = 0; i < 3; i++) { final int k = i; w[i] = ui.wahl(n[i], pen.finger == k, () -> { pen.finger = k; bauen(); }); w[i].setPadding(0, 0, 0, 0); }
        inhalt.addView(ui.titel("Wer darf malen?", 17), ui.rand(ui.lp(-1, -2), 0, 12, 0, 6));
        inhalt.addView(ui.raster(3, w));
        inhalt.addView(ui.schalter("Handballen ignorieren", "Du kannst die Hand beim Malen ablegen", pen.ballen, v -> pen.ballen = v));
        inhalt.addView(ui.schalter("Ich bin Linkshänder", "Werkzeuge rechts, Tafeln links", Optik.linkshand, v -> Optik.setze(this, "linkshand", v)));
    }

    /** Zeile mit der Belegung einer Stifttaste, auch fuer die Einstellungen. */
    static View taste(Activity a, Ui ui, String n, int wert, java.util.function.IntConsumer c) {
        LinearLayout z = ui.zeile();
        z.addView(ui.fett(n, 15, Ui.TEXT), ui.lp(0, -2, 1));
        z.addView(ui.knopf(Pen.AKTION[wert], false, () -> {
            LinearLayout l = ui.spalte();
            final android.app.Dialog[] d = new android.app.Dialog[1];
            for (int i = 0; i < Pen.AKTION.length; i++) { final int k = i; l.addView(ui.wahl(Pen.AKTION[i], i == wert, () -> { d[0].dismiss(); c.accept(k); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 6)); }
            d[0] = ui.dialog(n, l, null, null, "Schließen");
        }), ui.lp(0, -2, 1.5f));
        return z;
    }

    private void taste(String n, int wert, java.util.function.IntConsumer c) { inhalt.addView(taste(this, ui, n, wert, v -> { c.accept(v); bauen(); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8)); }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { tastePruefen(e); return super.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { tastePruefen(e); return super.dispatchTouchEvent(e); }

    private void tastePruefen(MotionEvent e) {
        if (!Pen.stift(e, 0)) return;
        int b = e.getButtonState();
        int g = (b & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ? 1 : (b & MotionEvent.BUTTON_STYLUS_SECONDARY) != 0 ? 2 : e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER ? 3 : 0;
        if (g == 0) return;
        gedrueckt = g;
        if (schritt == TASTEN && tastenInfo != null) { tastenInfo.setText(g == 1 ? "Untere Taste erkannt" : g == 2 ? "Obere Taste erkannt" : "Radierer-Ende erkannt"); tastenInfo.setTextColor(Ui.GUT); }
    }

    // ---------- Ergebnis ----------
    private void ergebnis() {
        LinearLayout reihe = ui.spalte();
        if (breit()) reihe.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout a = ui.spalte();
        int n = pen.gemessen;
        String t = ohneStift ? "Ohne Stift eingerichtet" : n >= 4096 ? "Dein Stift nutzt " + n + " Druckstufen" : n > 0 ? "Gemessen: " + n + " Druckstufen" : "Kennlinie mit 4096 Stufen";
        a.addView(ui.fett(t, 17, n >= 4096 ? Ui.GUT : Ui.EIS));
        a.addView(ui.text("Zieh am Punkt auf der Linie: nach oben reagiert der Stift weicher, nach unten braucht er mehr Kraft.", 15, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 2, 0, 8));
        Kurve k = new Kurve(this);
        LinearLayout.LayoutParams kp = ui.lp(-1, breit() ? 290 : 230);
        a.addView(k, kp);
        String[] m = {"Weich", "Mittel", "Hart"};
        float[] g = {.6f, 1, 1.7f};
        View[] w = new View[3];
        final Runnable neu = () -> { k.invalidate(); feld.invalidate(); };
        for (int i = 0; i < 3; i++) { final float x = g[i]; w[i] = ui.wahl(m[i], false, () -> { pen.gamma = x; pen.bauen(); neu.run(); }); }
        a.addView(ui.raster(3, w), ui.rand(ui.lp(-1, -2), 0, 10, 0, 0));
        a.addView(ui.regler("Druck ab dem der Strich beginnt", 0, .4f, pen.lo, true, x -> Math.round(x * 4096) + " / 4096", x -> { pen.lo = Math.min(x, pen.hi - .05f); pen.bauen(); neu.run(); }));
        a.addView(ui.regler("Druck für volle Stärke", .2f, 1, pen.hi, false, x -> Math.round(x * 4096) + " / 4096", x -> { pen.hi = Math.max(x, pen.lo + .05f); pen.bauen(); neu.run(); }));
        a.addView(ui.schalter("Neigung nutzen", "Flach gelegt wird der Strich breit und weich", pen.tiltAn, x -> pen.tiltAn = x));
        if (pen.dx != 0 || pen.dy != 0) a.addView(ui.knopf("Versatz-Korrektur entfernen", false, () -> { pen.dx = pen.dy = 0; bauen(); }), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        LinearLayout r = ui.spalte();
        r.addView(ui.fett("Probiere es aus", 17, Ui.TEXT));
        r.addView(ui.text("Dünn bei leichtem, dick bei festem Druck.", 15, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 2, 0, 8));
        feld = new Feld(this, 4);
        feld.kurve = k;
        r.addView(feld, ui.lp(-1, breit() ? 470 : 260));
        r.addView(ui.knopf("Feld leeren", false, () -> feld.leeren()), ui.rand(ui.lp(-1, -2), 0, 8, 0, 0));
        reihe.addView(a, breit() ? ui.rand(ui.lp(0, -2, 1), 0, 0, 12, 0) : ui.lp(-1, -2));
        reihe.addView(r, breit() ? ui.rand(ui.lp(0, -2, 1), 12, 0, 0, 0) : ui.rand(ui.lp(-1, -2), 0, 16, 0, 0));
        inhalt.addView(reihe);
        ScrollView v = new ScrollView(this);
        v.setPadding(0, 0, ui.px(10), 0); v.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        v.addView(inhalt);
        ((LinearLayout) wurzel.getChildAt(0)).addView(v, ui.lp(-1, 0, 1));
        weiter.setText("Speichern und fertig");
        weiter.setOnClickListener(x -> fertig());
    }

    private void fertig() {
        pen.kalibriert = !ohneStift || pen.kalibriert;
        pen.sichern(this);
        Pen.sp(this).edit().putBoolean("eingerichtet", true).apply();
        ui.toast("Stift-Einstellungen gespeichert");
        setResult(RESULT_OK);
        finish();
    }

    /** Zeigt, wie fest und wie flach der Stift gehalten werden soll. */
    static final class Haltung extends View {
        private final Ui ui; private final int schritt; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Haltung(Ui ui, int schritt) { super(ui.a); this.ui = ui; this.schritt = schritt; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        @Override protected void onDraw(Canvas c) {
            float d = ui.dp, x = getWidth() * .56f, y = getHeight() - 14 * d;
            boolean flach = schritt == NEIGUNG;
            float dick = schritt == LEICHT ? 1.5f : schritt == NORMAL ? 4 : schritt == FEST ? 9 : 15;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(dick * d); p.setShader(new LinearGradient(0, 0, x, 0, Ui.EIS & 0xFFFFFF, Ui.EIS, Shader.TileMode.CLAMP));
            c.drawLine(12 * d, y, x - dick * d / 2, y, p); p.setShader(null);
            c.save(); c.rotate(flach ? 68 : 34, x, y);
            Path q = new Path();
            q.moveTo(x, y); q.lineTo(x - 6 * d, y - 15 * d); q.lineTo(x - 6 * d, y - 92 * d); q.lineTo(x + 6 * d, y - 92 * d); q.lineTo(x + 6 * d, y - 15 * d); q.close();
            p.setStyle(Paint.Style.FILL); p.setColor(Ui.mix(Ui.FELD, Ui.TEXT, .82f)); c.drawPath(q, p);
            q.rewind(); q.moveTo(x, y); q.lineTo(x - 6 * d, y - 15 * d); q.lineTo(x + 6 * d, y - 15 * d); q.close();
            p.setColor(Ui.BLAU); c.drawPath(q, p);
            p.setColor(Ui.LINIE); c.drawRect(x - 2.2f * d, y - 46 * d, x + 2.2f * d, y - 24 * d, p);
            c.restore();
            // Pfeile nach unten: mehr Pfeile, mehr Druck
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f * d); p.setColor(Ui.VIOLETT);
            int n = schritt == LEICHT ? 1 : schritt == NORMAL ? 2 : schritt == FEST ? 3 : 0;
            for (int i = 0; i < n; i++) { float px = x - 34 * d, py = 14 * d + i * 13 * d; q.rewind(); q.moveTo(px - 8 * d, py); q.lineTo(px, py + 8 * d); q.lineTo(px + 8 * d, py); c.drawPath(q, p); }
        }
    }

    /** Messfeld: 0 frei, 1 Druck messen, 2 Zielkreuze, 3 Neigung, 4 Probe mit Kennlinie. */
    static final class Feld extends View {
        private final Kalibrierung k;
        final int art;
        int ziel;
        Kurve kurve;
        private Bitmap bild; private Canvas cv;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float lx, ly, lp;
        private final List<Float> fx = new ArrayList<>(), fy = new ArrayList<>();
        private static final float[][] Z = {{.5f, .5f}, {.12f, .15f}, {.88f, .15f}, {.88f, .85f}, {.12f, .85f}};

        Feld(Kalibrierung k, int art) { super(k); this.k = k; this.art = art; setContentDescription("Feld zum Malen"); }

        void leeren() { if (bild != null) bild.eraseColor(0); invalidate(); }

        @Override protected void onSizeChanged(int w, int h, int a, int b) { if (w > 0 && h > 0) { bild = Px.neu(w, h); cv = new Canvas(bild); } }

        @Override protected void onDraw(Canvas c) {
            float dp = k.ui.dp, w = getWidth(), h = getHeight(), e = 18 * dp;
            Path q = new Path(); q.moveTo(e, 0); q.lineTo(w, 0); q.lineTo(w, h - e); q.lineTo(w - e, h); q.lineTo(0, h); q.lineTo(0, e); q.close();
            c.save(); c.clipPath(q);
            c.drawColor(0xFFF7F8FC);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFD5DBEC);
            for (float y = 28 * dp; y < h; y += 28 * dp) for (float x = 28 * dp; x < w; x += 28 * dp) c.drawCircle(x, y, 1.3f * dp, p);
            if (bild != null) c.drawBitmap(bild, 0, 0, null);
            if (art == 2 && ziel < 5) {
                float x = Z[ziel][0] * w, y = Z[ziel][1] * h;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * dp); p.setColor(Ui.BLAU);
                c.drawLine(x - 22 * dp, y, x + 22 * dp, y, p); c.drawLine(x, y - 22 * dp, x, y + 22 * dp, p);
                p.setColor(Ui.MAGENTA); c.drawCircle(x, y, 13 * dp, p);
            }
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * dp); p.setColor(Ui.LINIE); c.drawPath(q, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean st = Pen.stift(e, 0), maus = e.isFromSource(InputDevice.SOURCE_MOUSE);
            int a = e.getActionMasked();
            if (!st && !(art == 4 && (k.ohneStift || k.pen.fingerMalt() || maus))) {
                if (a == MotionEvent.ACTION_DOWN && art != 4) k.info.setText("Das war der Finger. Bitte nimm den Stift.");
                return art != 4;
            }
            getParent().requestDisallowInterceptTouchEvent(true);
            if (a == MotionEvent.ACTION_DOWN) { requestUnbufferedDispatch(e); lx = e.getX(); ly = e.getY(); lp = 0; if (art == 2) { kreuz(e.getX(), e.getY()); return true; } }
            if (art == 2) return true;
            if (a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_DOWN) {
                for (int i = 0; i < e.getHistorySize(); i++) punkt(e, st, e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalPressure(0, i), e.getHistoricalAxisValue(MotionEvent.AXIS_TILT, 0, i));
                punkt(e, st, e.getX(), e.getY(), e.getPressure(), e.getAxisValue(MotionEvent.AXIS_TILT));
                k.pruefen(); invalidate();
            }
            return true;
        }

        private void punkt(MotionEvent e, boolean st, float x, float y, float d, float t) {
            if (st) k.messwert(e, 0, d, t); else d = .6f;
            float s = art == 4 && st ? k.pen.druck(d) : d, n = art == 3 ? Px.clamp(t / 1.2f, 0, 1) : art == 4 ? k.pen.neigung(t) : 0;
            float g = (1 + s * 15 + n * 26) * k.ui.dp;
            if (bild != null) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(n > .3f ? 0xFFCB9BF2 : 0xFF143A9E);
                p.setStrokeWidth((g + (lp == 0 ? g : lp)) / 2);
                cv.drawLine(lx, ly, x + .01f, y, p);
                p.setStrokeCap(Paint.Cap.BUTT);
            }
            lx = x; ly = y; lp = g;
            if (kurve != null) { kurve.jetzt = d; kurve.invalidate(); }
        }

        private void kreuz(float x, float y) {
            if (ziel >= 5) return;
            float dx = Z[ziel][0] * getWidth() - x, dy = Z[ziel][1] * getHeight() - y;
            if (Math.hypot(dx, dy) > 60 * k.ui.dp) { k.info.setText("Das war weit daneben. Tippe bitte in das Kreuz."); return; }
            fx.add(dx); fy.add(dy);
            if (++ziel == 5) {
                // Median ist unempfindlich gegen einen einzelnen Ausrutscher; unter 1,5 dp lohnt keine Korrektur
                float mx = Pen.quantil(fx, .5f), my = Pen.quantil(fy, .5f), max = 12 * k.ui.dp;
                if (Math.hypot(mx, my) < 1.5f * k.ui.dp) mx = my = 0;
                k.kreuzFertig(Px.clamp(mx, -max, max), Px.clamp(my, -max, max));
            }
            k.pruefen(); invalidate();
        }
    }

    /** Kennlinie mit verschiebbarem Mittelpunkt und laufender Anzeige. */
    static final class Kurve extends View {
        private final Kalibrierung k; float jetzt = -1;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Kurve(Kalibrierung k) { super(k); this.k = k; setContentDescription("Druckkennlinie"); }

        @Override protected void onDraw(Canvas c) {
            float dp = k.ui.dp, l = 14 * dp, o = 12 * dp, w = getWidth() - 2 * l, h = getHeight() - o - 28 * dp;
            Pen q = k.pen;
            p.setStyle(Paint.Style.FILL); p.setColor(Ui.FELD); c.drawRect(l, o, l + w, o + h, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1 * dp); p.setColor(Ui.mix(Ui.FELD, Ui.LINIE, .6f));
            for (int i = 0; i <= 4; i++) { c.drawLine(l + w * i / 4, o, l + w * i / 4, o + h, p); c.drawLine(l, o + h * i / 4, l + w, o + h * i / 4, p); }
            Path f = new Path(); f.moveTo(l, o + h);
            for (int i = 0; i <= 160; i++) f.lineTo(l + w * i / 160, o + h * (1 - q.druck(i / 160f)));
            p.setStrokeWidth(3 * dp); p.setShader(new LinearGradient(l, 0, l + w, 0, Ui.EIS, Ui.MAGENTA, Shader.TileMode.CLAMP)); c.drawPath(f, p); p.setShader(null);
            if (jetzt >= 0) {
                float x = l + w * jetzt, y = o + h * (1 - q.druck(jetzt));
                p.setStrokeWidth(1.4f * dp); p.setColor(Ui.WARN); c.drawLine(x, o + h, x, y, p); c.drawLine(l, y, x, y, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(x, y, 5 * dp, p);
            }
            float mx = l + w * (q.lo + q.hi) / 2, my = o + h * (1 - (float) Math.pow(.5, q.gamma));
            p.setStyle(Paint.Style.FILL); p.setColor(Ui.TEXT); c.drawCircle(mx, my, 10 * dp, p); p.setColor(Ui.BLAU); c.drawCircle(mx, my, 6 * dp, p);
            p.setColor(Ui.LEISE); p.setTextSize(12 * dp); p.setTypeface(k.ui.text("", 1, 0).getTypeface());
            c.drawText("leicht", l, o + h + 18 * dp, p);
            p.setTextAlign(Paint.Align.RIGHT); c.drawText(jetzt < 0 ? "fest" : "Stufe " + Math.round(jetzt * 4096) + " → " + Math.round(q.druck(jetzt) * 4096), l + w, o + h + 18 * dp, p); p.setTextAlign(Paint.Align.LEFT);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float o = 12 * k.ui.dp, h = getHeight() - o - 28 * k.ui.dp, v = Px.clamp(1 - (e.getY() - o) / h, .08f, .92f);
            k.pen.gamma = Px.clamp((float) (Math.log(v) / Math.log(.5)), .2f, 3.6f);
            k.pen.bauen(); invalidate();
            return true;
        }
    }
}

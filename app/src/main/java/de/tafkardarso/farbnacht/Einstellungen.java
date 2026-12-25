package de.tafkardarso.farbnacht;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.*;
import java.util.*;

/** Einstellungen: Optik und Bedienung, Stift und Kalibrierung, Updates und Ideen, Ueber Farbnacht mit der Widmung. */
public final class Einstellungen extends Activity implements SpaceMouse.Ziel {
    private static final String[][] SEITEN = {{"optik", "Optik", "Bedienart, Farbwelt, Gesten"}, {"stift", "Stift", "Kalibrierung, Tasten, Hand"}, {"maus", "3D-Maus", "SpaceMouse, Tasten, Tempo"}, {"signatur", "Signatur", "Wasserzeichen und Prüfung"}, {"updates", "Updates", "Neue Versionen und Ideen"}, {"info", "Über", "Widmung, Impressum"}};
    private static final int[] BILDER = {R.drawable.ic_optik, R.drawable.ic_stufen, R.drawable.ic_spacemouse, R.drawable.ic_signatur, R.drawable.ic_laden, R.drawable.ic_herz};

    static final String WIDMUNG = "Weil es nix Vernünftiges gibt,\ngibt es jetzt Farbnacht.";

    private Ui ui;
    private String seite = "optik";
    private LinearLayout l;
    private ScrollView rolle;
    private FrameLayout wurzel;

    private boolean breit() { return Ui.breit(this); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String s = b != null ? b.getString("seite") : getIntent().getStringExtra("seite");
        if (s != null) seite = s;
        bauen(0);
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("seite", seite); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(rolle.getScrollY()); }

    private boolean schonDa;
    @Override protected void onResume() { super.onResume(); SpaceMouse.an(this, this); if (schonDa) bauen(rolle.getScrollY()); schonDa = true; }

    @Override protected void onActivityResult(int rq, int rs, Intent i) {
        super.onActivityResult(rq, rs, i);
        if (rq == Update.ERLAUBNIS && getPackageManager().canRequestPackageInstalls()) Update.installieren(this, ui);
    }

    private void neu() { bauen(rolle.getScrollY()); }

    private void bauen(int y) {
        ui = new Ui(this);
        final boolean br = breit();
        FrameLayout aussen = new FrameLayout(this);
        ui.hintergrund(aussen);
        wurzel = new FrameLayout(this);
        aussen.addView(wurzel);
        LinearLayout ganz = ui.spalte();
        wurzel.addView(ganz, new FrameLayout.LayoutParams(-1, -1));

        ganz.addView(ui.seitenkopf("Einstellungen"));

        LinearLayout mitte = br ? ui.zeile() : ui.spalte();
        mitte.setGravity(Gravity.TOP);
        ganz.addView(mitte, ui.lp(-1, 0, 1));
        View[] n = new View[SEITEN.length];
        for (int i = 0; i < n.length; i++) n[i] = reiter(i, br);
        if (br) {
            LinearLayout nav = ui.spalte();
            nav.setPadding(ui.px(18), ui.px(8), ui.px(6), ui.px(8));
            for (View v : n) nav.addView(v, ui.rand(ui.lp(-1, 64), 0, 0, 0, 8));
            mitte.addView(nav, ui.lp(264, -1));
        } else {
            LinearLayout nav = ui.raster(3, n);
            nav.setPadding(ui.px(12), ui.px(4), ui.px(12), 0);
            mitte.addView(nav, ui.lp(-1, -2));
        }
        rolle = new ScrollView(this);
        rolle.setClipToPadding(false);
        rolle.setPadding(ui.px(br ? 14 : 12), ui.px(8), ui.px(br ? 22 : 12), ui.px(28));
        l = ui.spalte();
        FrameLayout h = new FrameLayout(this);
        // Lange Zeilen liest niemand gern, deshalb nicht breiter als noetig
        h.addView(l, new FrameLayout.LayoutParams(Math.min(ui.px(760), br ? ui.px(ui.breite() - 300) : Integer.MAX_VALUE), -2));
        if (!br) ((FrameLayout.LayoutParams) l.getLayoutParams()).width = -1;
        rolle.addView(h);
        mitte.addView(rolle, br ? ui.lp(0, -1, 1) : ui.lp(-1, 0, 1));
        switch (seite) {
            case "stift": stift(); break;
            case "maus": maus(); break;
            case "signatur": signatur(); break;
            case "updates": updates(); break;
            case "info": info(); break;
            default: optik();
        }
        setContentView(aussen);
        ui.vollbild(wurzel, false);
        if (y > 0) rolle.post(() -> rolle.scrollTo(0, y));
    }

    private View reiter(int i, boolean br) {
        final boolean an = SEITEN[i][0].equals(seite);
        LinearLayout z = br ? ui.zeile() : ui.spalte();
        z.setGravity(br ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
        z.setBackground(an ? ui.feld(true) : ui.iconGrund());
        z.setPadding(ui.px(br ? 14 : 2), ui.px(8), ui.px(br ? 10 : 2), ui.px(8));
        ImageView v = new ImageView(this); v.setImageResource(BILDER[i]); v.setColorFilter(an ? Ui.EIS : Ui.LEISE);
        z.addView(v, ui.lp(24, 24));
        LinearLayout t = ui.spalte();
        if (!br) t.setGravity(Gravity.CENTER);
        t.addView(ui.fett(SEITEN[i][1], br ? 16 : 12, an ? Ui.TEXT : Ui.LEISE));
        if (br) t.addView(ui.einzeilig(ui.text(SEITEN[i][2], 12.5f, Ui.LEISE)));
        z.addView(t, br ? ui.rand(ui.lp(0, -2, 1), 14, 0, 0, 0) : ui.lp(-2, -2));
        z.setSelected(an); z.setContentDescription(SEITEN[i][1]);
        ui.klick(z, () -> { seite = SEITEN[i][0]; bauen(0); });
        return z;
    }

    /** Karte mit Ueberschrift; gibt die Spalte fuer den Inhalt zurueck. */
    private LinearLayout karte(String titel, String info) {
        LinearLayout k = ui.kasten();
        k.addView(ui.titel(titel, 18));
        if (info != null) k.addView(ui.text(info, 14, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 2, 0, 0));
        l.addView(k, ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        LinearLayout in = ui.spalte();
        k.addView(in, ui.rand(ui.lp(-1, -2), 0, 10, 0, 0));
        return in;
    }

    // ---------- Optik ----------
    private void optik() {
        final int stil = Optik.stil;
        LinearLayout k = karte("Bedienart", "Stellt Aufbau, Aussehen und Gesten um, wie du es von anderen Zeichenprogrammen kennst. Alles darunter kannst du danach weiter anpassen, jede Bedienart merkt sich ihre Einstellungen.");
        View[] v = new View[Optik.STILE.length];
        for (int i = 0; i < v.length; i++) { final int n = i; v[i] = kachel(Optik.STILE[i], null, stil == i, new Aufbau(i, Optik.weltVon(this, i)), breit() ? 82 : 92, () -> { Optik.stil(this, n); neu(); }); }
        k.addView(ui.raster(breit() ? 5 : 2, v));
        k.addView(ui.fett(Optik.VORBILD[stil], 14, Ui.EIS), ui.rand(ui.lp(-1, -2), 2, 4, 0, 0));
        k.addView(ui.text(Optik.STIL_INFO[stil], 14, Ui.TEXT), ui.rand(ui.lp(-1, -2), 2, 2, 0, 0));
        k.addView(ui.text("Farbnacht gehört zu keinem dieser Programme. Die Namen gehören ihren Inhabern.", 12, Ui.LEISE), ui.rand(ui.lp(-1, -2), 2, 8, 0, 0));

        k = karte("Farbwelt", "Gilt für alle Menüs und Tafeln, dein Bild bleibt unverändert.");
        v = new View[3];
        for (int i = 0; i < 3; i++) { final int n = i; v[i] = kachel(Optik.WELTEN[i], breit() ? Optik.WELT_INFO[i] : null, Optik.welt == i, new Atelier(i, -1), 84, () -> setze("o.welt", n)); }
        k.addView(ui.raster(3, v));

        k = karte("Akzentfarbe", null);
        v = new View[4];
        for (int i = 0; i < 4; i++) {
            final int n = i; final int[] f = Optik.FARBEN[i + (Optik.welt == 2 ? 4 : 0)];
            View q = new View(this); q.setBackground(new Ui.Schnitt(8 * ui.dp, 0, new int[]{f[0], f[1], f[3]}, new int[]{0}));
            v[i] = kachel(Optik.AKZENTE[i], null, Optik.akzent == i, q, 30, () -> setze("o.akzent", n));
        }
        k.addView(ui.raster(breit() ? 4 : 2, v));

        k = karte("Rund um die Leinwand", "Ein neutrales Grau hilft, Farben und Helligkeit richtig einzuschätzen.");
        v = new View[4];
        for (int i = 0; i < 4; i++) { final int n = i; v[i] = kachel(Optik.UMGEBUNGEN[i], null, Optik.umgebung == i, new Atelier(Optik.welt, i), breit() ? 64 : 48, () -> setze("o.umgebung", n)); }
        k.addView(ui.raster(breit() ? 4 : 2, v));

        k = karte("Ecken", null);
        v = new View[3];
        for (int i = 0; i < 3; i++) { final int n = i; v[i] = ui.wahl(Optik.ECKEN[i], Optik.ecken == i, () -> setze("o.ecken", n)); v[i].setPadding(0, 0, 0, 0); }
        k.addView(ui.raster(3, v));

        k = karte("Größe der Bedienung", null);
        v = new View[3];
        for (int i = 0; i < 3; i++) { final int n = i; v[i] = ui.wahl(Optik.GROESSEN[i], Optik.groesse == i, () -> setze("o.groesse", n)); }
        k.addView(ui.raster(3, v));

        k = karte("Im Atelier", null);
        boolean kopfleiste = stil == Optik.KLAR || stil == Optik.SKIZZE;
        if (!kopfleiste) k.addView(ui.schalter("Namen unter den Werkzeugen", "Aus: nur Symbole und mehr Platz fürs Bild", Optik.namen, x -> Optik.setze(this, "o.namen", x)));
        if (breit() && stil != Optik.KLAR) {
            k.addView(ui.schalter("Schnellzugriff", stil == Optik.SKIZZE ? "Pinselpalette mit letzten Farben am Rand" : "Lieblingspinsel und letzte Farben oben im Kopf", Optik.schnell, x -> Optik.setze(this, "o.schnell", x)));
            if (!kopfleiste) k.addView(ui.schalter("Druckanzeige", "Zeigt beim Malen den gemessenen Stiftdruck", Optik.druck, x -> Optik.setze(this, "o.druck", x)));
        }
        k.addView(ui.schalter("Für Linkshänder", "Werkzeuge rechts, Tafeln links", Optik.linkshand, x -> Optik.setze(this, "linkshand", x)));

        k = karte("Gesten", "Immer dabei: zwei Finger tippen macht rückgängig, drei wiederholen, vier zeigen nur die Leinwand.");
        k.addView(ui.schalter("Drei Finger ziehen", "Hoch und runter ändert die Größe, links und rechts die Deckkraft", Optik.ziehen, x -> Optik.setze(this, "o.ziehen", x)));
        k.addView(ui.schalter("Schnell zusammenkneifen", "Passt das ganze Blatt in die Ansicht ein", Optik.kneifen, x -> Optik.setze(this, "o.kneifen", x)));
    }

    /** Schema einer Bedienart: wo Leisten, Tafeln und Regler liegen. */
    private final class Aufbau extends View {
        private final int stil, welt;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Canvas c; private float d;
        Aufbau(int stil, int welt) { super(Einstellungen.this); this.stil = stil; this.welt = welt; }
        private void feld(int farbe, float l, float t, float r, float u) { p.setColor(farbe); c.drawRect(l, t, r, u, p); }
        private void punkte(int farbe, int n, float x, float y, float dx, float dy) { for (int i = 0; i < n; i++) feld(farbe, x + i * dx, y + i * dy, x + i * dx + 4 * d, y + i * dy + 4 * d); }
        @Override protected void onDraw(Canvas k) {
            c = k; d = ui.dp;
            float w = getWidth(), h = getHeight(), o = 10 * d;
            int[] f = Ui.WELT[welt]; int an = Optik.FARBEN[welt == 2 ? 4 : 0][0], leiste = f[1] | 0xFF000000, zeichen = f[7];
            c.drawColor(stil == Optik.WERKSTATT ? 0xFF777777 : stil == Optik.SKIZZE ? 0xFFD2D3D6 : 0xFF1A1B1E);
            float l = 16 * d, r = w - 8 * d, u = h - 6 * d;
            if (stil == Optik.WERKSTATT) r = w - w * .32f - 6 * d;
            if (stil == Optik.DAUMEN) { l = 8 * d; u = h - 26 * d; }
            if (stil == Optik.EIGEN) l = 24 * d;
            feld(-1, l, o + 5 * d, r, u);
            feld(leiste, 0, 0, w, o);
            float y = 3 * d;
            if (stil == Optik.KLAR) {
                punkte(zeichen, 4, 4 * d, y, 7 * d, 0); punkte(an, 1, w - 36 * d, y, 0, 0); punkte(zeichen, 4, w - 29 * d, y, 7 * d, 0);
                feld(leiste, 3 * d, o + 10 * d, 12 * d, h - 8 * d); feld(an, 7 * d, o + 14 * d, 8.5f * d, h - 12 * d);
            } else if (stil == Optik.SKIZZE) {
                punkte(zeichen, 7, w / 2 - 24 * d, y, 7 * d, 0);
                feld(leiste, 3 * d, o + 6 * d, 13 * d, h - 10 * d); punkte(zeichen, 5, 6 * d, o + 10 * d, 0, 8 * d);
                p.setColor(leiste); c.drawCircle(w / 2 - 8 * d, h - 12 * d, 8 * d, p); c.drawCircle(w / 2 + 11 * d, h - 12 * d, 8 * d, p);
                p.setColor(an); c.drawCircle(w / 2 + 11 * d, h - 12 * d, 5 * d, p); c.drawCircle(w / 2 - 8 * d, h - 12 * d, 2.5f * d, p);
            } else if (stil == Optik.DAUMEN) {
                punkte(zeichen, 3, w - 24 * d, y, 7 * d, 0);
                feld(leiste, 0, h - 21 * d, w, h);
                feld(an, 8 * d, h - 17 * d, w / 2 - 5 * d, h - 15.5f * d); feld(an, w / 2 + 5 * d, h - 17 * d, w - 8 * d, h - 15.5f * d);
                punkte(zeichen, 7, w / 2 - 29 * d, h - 9 * d, 9 * d, 0);
            } else {
                punkte(zeichen, 3, w - 24 * d, y, 7 * d, 0);
                feld(leiste, 0, o, 10 * d, h); punkte(an, 1, 3 * d, o + 4 * d, 0, 0); punkte(zeichen, 6, 3 * d, o + 12 * d, 0, 8 * d);
                if (stil == Optik.EIGEN) { feld(leiste, 13 * d, o + 12 * d, 20 * d, h - 10 * d); punkte(0xFFE0357F, 1, w / 2, y, 0, 0); punkte(an, 1, w / 2 + 7 * d, y, 0, 0); }
                else {
                    float x = w - w * .32f, m = (o + h) / 2;
                    feld(leiste, x, o, w, h); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f * d); p.setColor(an); c.drawCircle((x + w) / 2, (o + m) / 2, 10 * d, p); p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 3; i++) feld(i == 0 ? an : f[3], x + 4 * d, m + (3 + i * 9) * d, w - 4 * d, m + (9 + i * 9) * d);
                }
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(3 * d); p.setColor(0xFF1E6BFF);
            float m = (o + 5 * d + u) / 2; Path q = new Path(); q.moveTo(l + (r - l) * .2f, m); q.cubicTo(l + (r - l) * .4f, m - 12 * d, l + (r - l) * .6f, m + 12 * d, l + (r - l) * .8f, m); c.drawPath(q, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void setze(String n, int v) { Optik.setze(this, n, v); neu(); }

    private View kachel(String n, String info, boolean an, View bild, int h, Runnable r) {
        LinearLayout z = ui.spalte();
        z.setBackground(ui.feld(an)); z.setPadding(ui.px(8), ui.px(8), ui.px(8), ui.px(8));
        z.addView(bild, ui.lp(-1, h));
        TextView t = ui.einzeilig(ui.fett(n, breit() ? 14 : 13, an ? Ui.TEXT : Ui.LEISE));
        z.addView(t, ui.rand(ui.lp(-1, -2), 2, 7, 0, 0));
        if (info != null) z.addView(ui.text(info, 12.5f, Ui.LEISE), ui.rand(ui.lp(-1, -2), 2, 1, 0, 0));
        z.setContentDescription(n); z.setSelected(an);
        ui.klick(z, r);
        return z;
    }

    /** Kleines Atelier als Vorschau. */
    private final class Atelier extends View {
        private final int welt, umgebung;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Atelier(int welt, int umgebung) { super(Einstellungen.this); this.welt = welt; this.umgebung = umgebung; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = ui.dp;
            int[] f = Ui.WELT[welt], a = Optik.FARBEN[Optik.akzent + (welt == 2 ? 4 : 0)];
            int u = umgebung <= 0 ? f[0] : Optik.umgebungsFarbe(umgebung);
            c.drawColor(u);
            float kopf = umgebung < 0 ? 11 * d : 0, seite = umgebung < 0 ? 13 * d : 0;
            if (umgebung < 0) {
                p.setColor(f[1]); c.drawRect(0, 0, w, kopf, p); c.drawRect(0, 0, seite, h, p);
                p.setColor(f[7]); for (int i = 0; i < 5; i++) c.drawRect(4 * d, kopf + (5 + i * 11) * d, 9 * d, kopf + (10 + i * 11) * d, p);
                p.setColor(a[0]); c.drawRect(3 * d, kopf + 4 * d, 10 * d, kopf + 11 * d, p);
                p.setColor(f[2]); c.drawRect(w - 38 * d, kopf + 5 * d, w - 4 * d, h - 5 * d, p);
                p.setShader(new LinearGradient(w - 34 * d, 0, w - 8 * d, 0, a[1], a[3], Shader.TileMode.CLAMP)); c.drawRect(w - 34 * d, kopf + 9 * d, w - 8 * d, kopf + 17 * d, p); p.setShader(null);
            }
            float l = seite + 8 * d, t = kopf + 7 * d, r = w - (umgebung < 0 ? 44 : 8) * d, b = h - 7 * d;
            p.setColor(Color.WHITE); c.drawRect(l, t, r, b, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(4 * d);
            int[] s = {0xFF1E6BFF, 0xFFE07A5F, 0xFFE9C46A};
            for (int i = 0; i < 3; i++) {
                p.setColor(s[i]); Path q = new Path(); float y = t + (b - t) * (.28f + i * .22f);
                q.moveTo(l + (r - l) * .16f, y); q.cubicTo(l + (r - l) * .4f, y - 9 * d, l + (r - l) * .6f, y + 9 * d, l + (r - l) * .84f, y); c.drawPath(q, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
    }

    // ---------- Stift ----------
    private void stift() {
        final Pen pen = Pen.laden(this);
        LinearLayout k = karte(pen.kalibriert ? "Dein Stift ist eingestellt" : "Stift einrichten", pen.kalibriert ? null : "Der Assistent misst in etwa zwei Minuten, wie leicht du aufsetzt, wie fest du drückst und wie du den Stift hältst.");
        LinearLayout z = breit() ? ui.zeile() : ui.spalte();
        z.setGravity(Gravity.TOP);
        z.addView(new Linie(pen), breit() ? ui.rand(ui.lp(0, 176, 1), 0, 0, 16, 0) : ui.rand(ui.lp(-1, 150), 0, 0, 0, 10));
        LinearLayout w = ui.spalte();
        wert(w, "Druckstufen", pen.gemessen > 0 ? "" + pen.gemessen : "noch nicht gemessen");
        wert(w, "Beginnt ab", Math.round(pen.lo * 4096) + " von 4096");
        wert(w, "Volle Stärke bei", Math.round(pen.hi * 4096) + " von 4096");
        wert(w, "Neigung", pen.tiltAn ? "an" : "aus");
        wert(w, "Versatz", pen.dx == 0 && pen.dy == 0 ? "keiner" : String.format(Locale.GERMANY, "%.1f × %.1f Pixel", pen.dx, pen.dy));
        if (!pen.geraet.isEmpty()) wert(w, "Gerät", pen.geraet);
        z.addView(w, breit() ? ui.lp(0, -2, 1) : ui.lp(-1, -2));
        k.addView(z);
        TextView neu = ui.knopf(pen.kalibriert ? "Neu messen" : "Assistent starten", !pen.kalibriert, () -> startActivity(new Intent(this, Kalibrierung.class)));
        TextView fein = ui.knopf("Kennlinie feinabstimmen", pen.kalibriert, () -> startActivity(new Intent(this, Kalibrierung.class).putExtra("fein", true)));
        k.addView(ui.raster(breit() ? 2 : 1, fein, neu), ui.rand(ui.lp(-1, -2), 0, 12, 0, 0));

        k = karte("Tasten am Stift", null);
        k.addView(Kalibrierung.taste(this, ui, "Untere Taste", pen.taste1, v -> { pen.taste1 = v; pen.sichern(this); neu(); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        k.addView(Kalibrierung.taste(this, ui, "Obere Taste", pen.taste2, v -> { pen.taste2 = v; pen.sichern(this); neu(); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        k.addView(Kalibrierung.taste(this, ui, "Radierer-Ende", pen.ende, v -> { pen.ende = v; pen.sichern(this); neu(); }));

        k = karte("Finger und Hand", null);
        String[] f = {"Automatisch", "Nur Stift", "Auch Finger"}, e = {"Finger malen nur, solange noch kein Stift erkannt wurde.", "Finger verschieben, zoomen und drehen das Blatt.", "Finger malen immer, das Blatt bewegst du mit zwei Fingern."};
        View[] v = new View[3];
        for (int i = 0; i < 3; i++) { final int n = i; v[i] = ui.wahl(f[i], pen.finger == i, () -> { pen.finger = n; pen.sichern(this); neu(); }); v[i].setPadding(0, 0, 0, 0); }
        k.addView(ui.raster(3, v));
        k.addView(ui.text(e[Px.clamp(pen.finger, 0, 2)], 13, Ui.LEISE));
        k.addView(ui.schalter("Handballen ignorieren", "Du kannst die Hand beim Malen ablegen", pen.ballen, x -> { pen.ballen = x; pen.sichern(this); }));
        k.addView(ui.schalter("Neigung nutzen", "Flach gelegt wird der Strich breit und weich", pen.tiltAn, x -> { pen.tiltAn = x; pen.sichern(this); }));
    }

    private void wert(LinearLayout l, String n, String w) {
        LinearLayout z = ui.zeile();
        z.addView(ui.text(n, 14, Ui.LEISE), ui.lp(0, -2, 1)); z.addView(ui.einzeilig(ui.fett(w, 14, Ui.TEXT)));
        l.addView(z, ui.rand(ui.lp(-1, -2), 0, 4, 0, 4));
    }

    /** Druckkennlinie zum Ansehen. */
    private final class Linie extends View {
        private final Pen pen; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Linie(Pen pen) { super(Einstellungen.this); this.pen = pen; setContentDescription("Druckkennlinie"); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = ui.dp;
            p.setStyle(Paint.Style.FILL); p.setColor(Ui.FELD); c.drawRect(0, 0, w, h, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Ui.mix(Ui.FELD, Ui.LINIE, .6f));
            for (int i = 1; i < 4; i++) { c.drawLine(w * i / 4, 0, w * i / 4, h, p); c.drawLine(0, h * i / 4, w, h * i / 4, p); }
            Path q = new Path(); float r = 4 * d;
            for (int i = 0; i <= 120; i++) { float y = h - r - (h - 2 * r) * pen.druck(i / 120f); if (i == 0) q.moveTo(0, y); else q.lineTo(w * i / 120, y); }
            p.setStrokeWidth(3 * d); p.setShader(new LinearGradient(0, 0, w, 0, Ui.EIS, Ui.MAGENTA, Shader.TileMode.CLAMP)); c.drawPath(q, p); p.setShader(null);
        }
    }

    // ---------- 3D-Maus ----------
    private Probe probe;
    private TextView gedrueckt;
    private Set<Integer> tasten;

    private void maus() {
        String andere = SpaceMouse.vonAndroid();
        boolean da = !SpaceMouse.name.isEmpty(), fehlt = !da && SpaceMouse.erlaubnisFehlt(this);
        LinearLayout k = karte(da ? "Verbunden: " + SpaceMouse.name : fehlt ? "SpaceMouse gefunden" : andere != null ? "Verbunden: " + andere : "Keine SpaceMouse verbunden",
                da || andere != null ? (SpaceMouse.akku >= 0 ? "Akku " + SpaceMouse.akku + " %. " : "") + "Beweg die Kappe, das Blatt folgt ihr." : fehlt ? "Farbnacht braucht noch deine Erlaubnis, sie zu lesen." : "Steck das Kabel oder den Funkempfänger in den USB-Anschluss, bei Bedarf mit Adapter.");
        if (fehlt) k.addView(ui.knopf("Verbinden", true, () -> SpaceMouse.verbinden(true)), ui.rand(ui.lp(-1, -2), 0, 0, 0, 10));
        probe = new Probe();
        k.addView(probe, ui.lp(-1, breit() ? 170 : 140));
        k.addView(ui.text("Schieben bewegt das Blatt, Hochziehen vergrößert, Herunterdrücken verkleinert, Drehen dreht.", 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 8, 0, 0));

        k = karte("Tasten", "Hat deine SpaceMouse mehr Tasten? Drück sie einmal, dann erscheinen sie hier.");
        tasten = SpaceMouse.tasten(this);
        for (final int nr : tasten) {
            LinearLayout z = ui.zeile();
            z.addView(ui.fett(SpaceMouse.tastenName(nr), 15, Ui.TEXT), ui.lp(0, -2, 1));
            z.addView(ui.knopf(SpaceMouse.aktionName(SpaceMouse.aktion(this, nr)), false, () -> belegen(nr)), ui.lp(0, -2, 1.5f));
            k.addView(z, ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        }
        gedrueckt = ui.text("", 13, Ui.LEISE);
        k.addView(gedrueckt);
        gedruecktZeigen();

        k = karte("Tempo", null);
        tempo(k, "Verschieben", "sm.schieben", SpaceMouse.tSchieben);
        tempo(k, "Zoomen", "sm.zoom", SpaceMouse.tZoom);
        tempo(k, "Drehen", "sm.drehen", SpaceMouse.tDrehen);

        k = karte("Verhalten", null);
        k.addView(ui.schalter("Blatt drehen", "Aus: Die Kappe verschiebt und zoomt nur", SpaceMouse.drehen, x -> SpaceMouse.setze(this, "sm.drehAn", x)));
        k.addView(ui.schalter("Nur eine Bewegung auf einmal", "Verhindert, dass du beim Zoomen aus Versehen drehst", SpaceMouse.einzeln, x -> SpaceMouse.setze(this, "sm.einzeln", x)));
        k.addView(ui.schalter("Verschieben umkehren", null, SpaceMouse.umSchieben, x -> SpaceMouse.setze(this, "sm.umSchieben", x)));
        k.addView(ui.schalter("Zoomen umkehren", null, SpaceMouse.umZoom, x -> SpaceMouse.setze(this, "sm.umZoom", x)));
        k.addView(ui.schalter("Drehen umkehren", null, SpaceMouse.umDrehen, x -> SpaceMouse.setze(this, "sm.umDrehen", x)));
    }

    private void tempo(LinearLayout k, String n, String s, float v) { k.addView(ui.regler(n, .2f, 3, v, false, Ui::proz, x -> SpaceMouse.setze(this, s, x)), ui.lp(-1, -2)); }

    private void belegen(int nr) {
        final android.app.Dialog[] f = new android.app.Dialog[1];
        String a = SpaceMouse.aktion(this, nr);
        View[] v = new View[SpaceMouse.AKTION.length];
        for (int i = 0; i < v.length; i++) { final String[] x = SpaceMouse.AKTION[i]; v[i] = ui.wahl(x[1], x[0].equals(a), () -> { f[0].dismiss(); SpaceMouse.aktion(this, nr, x[0]); neu(); }); }
        f[0] = ui.dialog(SpaceMouse.tastenName(nr), ui.raster(2, v), null, null, "Schließen");
    }

    private void gedruecktZeigen() { gedrueckt.setText(SpaceMouse.letzteTaste < 0 ? "" : "Zuletzt gedrückt: " + SpaceMouse.tastenName(SpaceMouse.letzteTaste)); }

    @Override protected void onPause() { super.onPause(); SpaceMouse.aus(this); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return SpaceMouse.bewegung(e) || super.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { return SpaceMouse.taste(e) || super.dispatchKeyEvent(e); }
    @Override public void bewegt(float dx, float dy, float zoom, float grad) { if (seite.equals("maus")) probe.bewegen(dx, dy, zoom, grad); }
    @Override public void lage() { if (seite.equals("maus")) neu(); }
    @Override public void taste(int nr, boolean unten) {
        if (!unten || !seite.equals("maus")) return;
        if (tasten.contains(nr)) gedruecktZeigen(); else neu();
    }

    /** Kleines Blatt zum Ausprobieren. Es kommt in die Mitte zurueck, sobald die Kappe ruht. */
    private final class Probe extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float x, y, z = 1, w;
        private final Runnable heim = () -> { x = y = w = 0; z = 1; invalidate(); };
        Probe() { super(Einstellungen.this); setContentDescription("Blatt zum Ausprobieren"); }
        void bewegen(float dx, float dy, float k, float grad) {
            float gx = getWidth() / 2f / ui.dp, gy = getHeight() / 2f / ui.dp;
            x = Px.clamp(x + dx * .4f, -gx, gx); y = Px.clamp(y + dy * .4f, -gy, gy); z = Px.clamp(z * k, .3f, 4); w += grad;
            removeCallbacks(heim); postDelayed(heim, 900);
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float d = ui.dp, h = getHeight() * .29f, b = h * 1.36f;
            p.setStyle(Paint.Style.FILL); p.setColor(Ui.FELD); c.drawRect(0, 0, getWidth(), getHeight(), p);
            c.save(); c.clipRect(0, 0, getWidth(), getHeight());
            c.translate(getWidth() / 2f + x * d, getHeight() / 2f + y * d); c.rotate(w); c.scale(z, z);
            p.setColor(Color.WHITE); c.drawRect(-b, -h, b, h, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * d); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(0xFF1E6BFF);
            Path q = new Path(); q.moveTo(-b * .65f, h * .3f); q.cubicTo(-b * .2f, -h * 1.1f, b * .1f, h * 1.1f, b * .65f, -h * .35f); c.drawPath(q, p);
            c.restore();
        }
    }

    // ---------- Signatur ----------
    private void signatur() {
        LinearLayout k = karte("Deine Signatur", "Dein Name kommt unsichtbar in jedes Bild, das du exportierst oder teilst. Zusätzlich steht er lesbar in den Bildeigenschaften.");
        EditText e = ui.eingabe(Signatur.name(this), "Name oder Künstlername");
        e.setSingleLine(true); e.setSelectAllOnFocus(false);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setFilters(new android.text.InputFilter[]{(q, a, b, z, von, bis) -> {
            int frei = Wasserzeichen.NAME - Signatur.utf(z.subSequence(0, von).toString() + z.subSequence(bis, z.length())).length;
            String n = q.subSequence(a, b).toString();
            if (Signatur.utf(n).length <= frei) return null;
            while (Signatur.utf(n).length > frei) n = n.substring(0, n.offsetByCodePoints(n.length(), -1));
            return n;
        }});
        k.addView(e, ui.lp(-1, -2));
        final TextView t = ui.text("", 13, Ui.LEISE);
        k.addView(t, ui.rand(ui.lp(-1, -2), 0, 6, 0, 4));
        final Runnable zeigen = () -> { String n = Signatur.name(this); t.setText(n.isEmpty() ? "Ohne Namen wird nichts eingebettet. Es passen 24 Zeichen, Umlaute zählen doppelt." : "In den Bildeigenschaften steht: " + new Signatur(n, null).rechte()); };
        zeigen.run();
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int i, int j, int n) { }
            @Override public void onTextChanged(CharSequence c, int i, int j, int n) { }
            @Override public void afterTextChanged(android.text.Editable x) { Pen.sp(Einstellungen.this).edit().putString("sig.name", x.toString()).apply(); zeigen.run(); }
        });
        k.addView(ui.schalter("Beim Speichern einbetten", "Aus: Bilder werden ohne Namen gespeichert", Signatur.an(this), x -> Pen.sp(this).edit().putBoolean("sig.an", x).apply()));

        k = karte("Bild prüfen", "Zeigt, ob in einer Bilddatei ein Wasserzeichen aus Farbnacht steckt und welcher Name darin steht.");
        k.addView(ui.eintrag(R.drawable.ic_pruefen, "Datei prüfen", "PNG, JPG, WebP und andere", true, () -> startActivity(new Intent(this, Pruefen.class))));

        absatz("Was das Zeichen aushält", "In unseren Tests übersteht es JPG, Verkleinern auf etwa ein Drittel, Zuschneiden und Drehen um 90 Grad. Damit sollte es auch Messenger und Bildschirmfotos aushalten. Starkes Packen kann den Namen unlesbar machen, vor allem bei fast leeren Blättern. Ein Foto vom Bildschirm oder ein Ausdruck reicht nicht.\n\nWer es gezielt entfernen will, kann das schaffen, und jeder kann in Farbnacht jeden Namen eintragen. Das Zeichen ist deshalb ein guter Hinweis auf dich, aber kein Beweis vor Gericht.");
    }

    // ---------- Updates ----------
    private void updates() {
        l.addView(Update.karte(this, ui), ui.rand(ui.lp(-1, -2), 0, 0, 0, 12));
        LinearLayout k = karte("Neue Versionen", "Installiert ist " + version() + ".");
        k.addView(ui.schalter("Automatisch suchen", "Farbnacht fragt beim Öffnen bei GitHub nach einer neuen Version.", Update.automatisch(this), an -> Pen.sp(this).edit().putBoolean("update.auto", an).apply()));
        final TextView t = ui.text("", 14, Ui.LEISE);
        k.addView(ui.knopf("Jetzt suchen", true, () -> { t.setText("Suche läuft …"); Update.suchen(this, x -> { if (!isDestroyed()) t.setText(x); }); }), ui.rand(ui.lp(-1, -2), 0, 8, 0, 8));
        k.addView(t);
        k = karte("Mitreden", "Dir fehlt etwas, oder etwas klappt nicht?");
        k.addView(ui.eintrag(R.drawable.ic_idee, "Idee oder Fehler melden", "Direkt aus der App, ohne Konto", false, () -> Idee.zeigen(this, ui)));
    }

    // ---------- Ueber ----------
    String version() {
        return ("Farbnacht " + Update.version(this)).trim();
    }

    private void info() {
        l.addView(new Wandbild(), ui.lp(-1, -2));
        TextView w = ui.text(WIDMUNG, breit() ? 30 : 23, Ui.TEXT);
        w.setTypeface(ui.tag()); w.setGravity(Gravity.CENTER); w.setLineSpacing(0, 1.08f);
        l.addView(w, ui.rand(ui.lp(-1, -2), 0, 16, 0, 20));

        LinearLayout k = karte(version(), "Mal-App von Tafkardarso. Eigenständig entwickelt, nicht mit Adobe verbunden.");
        k.addView(ui.eintrag(R.drawable.ic_teilen, "Quellcode auf GitHub", "dhartmann1979/farbnacht", true, () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Update.REPO))); } catch (ActivityNotFoundException e) { ui.toast("Kein Browser gefunden."); }
        }));
        absatz("Impressum", "Daniel Hartmann\ntafkardarso(at)web.de");
        absatz("Datenschutz", "Bilder, Farben und Stift-Einstellungen liegen auf diesem Gerät. Farbnacht überträgt sie nur, wenn du es auslöst.\n\nTrägst du eine Signatur ein, stehen dein Name und das Datum in jedem Bild, das du exportierst oder teilst. Wer das Bild bekommt, kann beides auslesen.\n\nSicherst du ein Bild in Google Drive, übergibt Farbnacht die Datei über die Dateiauswahl von Android an die Drive-App, danach bei jedem Speichern dieses Bildes erneut. Die Drive-App lädt sie in dein Google-Konto (Google Ireland Limited, Irland). Farbnacht bekommt weder dein Passwort noch Zugriff auf andere Dateien. Unter „Speichern“ kannst du die Verbindung trennen, die Datei in Drive löschst du dort selbst.\n\nFür Updates fragt Farbnacht beim Öffnen bei GitHub (GitHub, Inc., USA) nach der neuesten Version und lädt sie auf deinen Wunsch von dort. Dabei erfährt GitHub deine IP-Adresse. Die automatische Suche kannst du unter „Updates“ abschalten.\n\nIdeen und Fehler sendet Farbnacht erst, wenn du auf „Senden“ tippst: deinen Text und, wenn du es lässt, App-Version, Android-Version, Gerätemodell und Stufenzahl des Stifts. Sie gehen über Cloudflare (Cloudflare, Inc., USA) an GitHub und sind dort öffentlich sichtbar, ohne deinen Namen. Cloudflare erfährt dabei deine IP-Adresse und nutzt sie auch, um zu viele Einträge auf einmal zu bremsen. In den Eintrag kommt sie nicht. Ohne Internet wartet der Eintrag auf diesem Gerät und geht beim nächsten Öffnen raus.\n\nBeim Drucken geht das Bild an den Druckdienst, den du in Android auswählst. Manche Druckdienste nutzen das Internet, dafür gilt der Datenschutz des Anbieters. Thermodrucker verbindet Farbnacht direkt über Bluetooth und nur, wenn du suchst oder druckst. Dein Standort wird dabei nicht ermittelt. Name und Adresse des gewählten Druckers bleiben auf diesem Gerät gespeichert.\n\nBeim Deinstallieren werden deine Bilder in Farbnacht gelöscht, exportierte Dateien und Kopien in Google Drive bleiben erhalten.");
        absatz("Schriften", "Exo 2, IBM Plex Sans und Sedgwick Ave Display, alle unter der SIL Open Font License 1.1.");
    }

    private void absatz(String t, String x) { karte(t, null).addView(ui.text(x, 15, Ui.LEISE)); }

    /** Das Graffiti fuer Meggy. Es sprueht sich beim Oeffnen selbst an die Wand, Antippen wiederholt es. */
    final class Wandbild extends View {
        private final Bitmap wand, bild, maske = Bitmap.createBitmap(200, 105, Bitmap.Config.ARGB_8888);
        private final Canvas mc = new Canvas(maske);
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), dose = new Paint(), schnitt = new Paint(Paint.FILTER_BITMAP_FLAG);
        final ValueAnimator lauf = ValueAnimator.ofFloat(0, 1);
        float weit;

        Wandbild() {
            super(Einstellungen.this);
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false;
            wand = BitmapFactory.decodeResource(getResources(), R.drawable.meggy_wand, o); bild = BitmapFactory.decodeResource(getResources(), R.drawable.meggy, o);
            schnitt.setBlendMode(BlendMode.DST_IN);
            dose.setShader(new RadialGradient(0, 0, 26, new int[]{0xFF000000, 0xD0000000, 0}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
            setContentDescription("Graffiti: Für Meggy, von Tafkardarso");
            lauf.setDuration(2100); lauf.setInterpolator(new LinearInterpolator());
            lauf.addUpdateListener(a -> { spruehen((float) a.getAnimatedValue()); invalidate(); });
            setOnClickListener(v -> start());
        }

        void leeren() { lauf.cancel(); maske.eraseColor(0); weit = 0; }
        private void start() { leeren(); lauf.start(); }

        /** Fuehrt die Dose in Bahnen auf und ab von links nach rechts. */
        void spruehen(float bis) {
            for (; weit < bis; weit += .0022f) {
                float s = (float) Math.sin(weit * Math.PI * 15);
                mc.save(); mc.translate(-14 + 228 * weit, 52 + 50 * s); mc.drawCircle(0, 0, 26, dose); mc.restore();
            }
            if (bis >= 1) weit = 1;
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(); }
        @Override protected void onDetachedFromWindow() { lauf.cancel(); super.onDetachedFromWindow(); }
        @Override protected void onMeasure(int w, int h) { int b = MeasureSpec.getSize(w); setMeasuredDimension(b, b * 840 / 1600); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), e = 18 * ui.dp;
            RectF f = new RectF(0, 0, w, h);
            c.save(); c.clipPath(Ui.schnitt(new Path(), 0, 0, w, h, e));
            if (weit >= 1) c.drawBitmap(bild, null, f, p);
            else {
                c.drawBitmap(wand, null, f, p);
                int n = c.saveLayer(f, null);
                c.drawBitmap(bild, null, f, p);
                c.drawBitmap(maske, null, f, schnitt);
                c.restoreToCount(n);
            }
            c.restore();
        }
    }
}

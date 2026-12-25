package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

/** Inhalte der Seitentafeln im Studio. */
final class Tafeln {
    private final Studio s;
    private final Ui ui;
    private final LinearLayout l;
    private ImageView probe;

    /** dock: steht dauerhaft neben dem Blatt und ist schmaler. */
    private final boolean dock;

    Tafeln(Studio s, LinearLayout l, boolean dock) { this.s = s; ui = s.ui; this.l = l; this.dock = dock; }

    String bau(String n) {
        switch (n) {
            case "pinsel": return pinsel();
            case "werkzeuge": return werkzeuge();
            case "graffiti": return graffiti();
            case "farbe": return farbe();
            case "ebenen": return ebenen();
            case "hilfen": return hilfen();
            case "export": return export();
            case "lernen": return lernen();
            default: return mehr();
        }
    }

    private void dazu(View v) { l.addView(v, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6)); }
    private void kopf(String t) { TextView v = ui.titel(t, 16); l.addView(v, ui.rand(ui.lp(-1, -2), 0, 12, 0, 6)); }

    // ---------- Werkzeuge ----------
    /** Alle Werkzeuge und Lieblingspinsel auf einen Blick, gedacht fuer die Taste an der SpaceMouse. */
    private String werkzeuge() {
        CanvasView.Werkzeug w = s.lw.werkzeug;
        boolean p = w == CanvasView.Werkzeug.PINSEL; String g = s.lw.pinsel.gruppe;
        dazu(ui.raster(3,
                werkzeug(R.drawable.ic_pinsel, "Pinsel", p && s.lw.pinsel == s.lw.letzter, () -> s.waehle(s.lw.letzter)),
                werkzeug(R.drawable.ic_radierer, "Radierer", p && g.equals("Radierer"), () -> s.waehle(s.lw.radierer)),
                werkzeug(R.drawable.ic_wischer, "Wischer", p && g.equals("Wischer"), () -> s.waehle(s.finde("wischer"))),
                werkzeug(R.drawable.ic_fuellen, "Füllen", w == CanvasView.Werkzeug.FUELLEN, () -> s.nimm(CanvasView.Werkzeug.FUELLEN)),
                werkzeug(R.drawable.ic_form, "Formen", w == CanvasView.Werkzeug.FORM, () -> s.nimm(CanvasView.Werkzeug.FORM)),
                werkzeug(R.drawable.ic_auswahl, "Auswahl", w == CanvasView.Werkzeug.AUSWAHL, () -> s.nimm(CanvasView.Werkzeug.AUSWAHL)),
                werkzeug(R.drawable.ic_trafo, "Transformieren", false, () -> s.trafo(null, null)),
                werkzeug(R.drawable.ic_pipette, "Pipette", w == CanvasView.Werkzeug.PIPETTE, () -> s.nimm(CanvasView.Werkzeug.PIPETTE)),
                werkzeug(R.drawable.ic_hand, "Hand", w == CanvasView.Werkzeug.HAND, () -> s.nimm(CanvasView.Werkzeug.HAND))));
        kopf("Lieblingspinsel");
        for (final Brush x : s.pinsel) if (s.favorit(x)) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(p && x == s.lw.pinsel)); z.setPadding(ui.px(12), ui.px(3), ui.px(10), ui.px(3));
            z.addView(ui.fett(x.name, 14, Ui.TEXT), ui.lp(0, -2, 1));
            ImageView v = new ImageView(s); s.probeZeigen(v, x); z.addView(v, ui.lp(154, 42));
            z.setContentDescription(x.name);
            ui.klick(z, () -> { s.schliessen(); s.waehle(x); });
            dazu(z);
        }
        dazu(ui.eintrag(R.drawable.ic_pinsel, "Alle Pinsel", "Mit Einstellungen", true, () -> s.tafel("pinsel")));
        return "Werkzeuge";
    }

    private View werkzeug(int bild, String n, boolean an, Runnable r) {
        LinearLayout z = ui.spalte();
        z.setGravity(Gravity.CENTER); z.setBackground(ui.feld(an)); z.setPadding(ui.px(2), ui.px(12), ui.px(2), ui.px(10));
        ImageView v = new ImageView(s); v.setImageResource(bild); v.setColorFilter(an ? Ui.EIS : Ui.TEXT);
        z.addView(v, ui.lp(28, 28));
        z.addView(ui.einzeilig(ui.fett(n, 12, an ? Ui.TEXT : Ui.LEISE)), ui.rand(ui.lp(-2, -2), 0, 5, 0, 0));
        z.setContentDescription(n); z.setSelected(an);
        ui.klick(z, () -> { s.schliessen(); r.run(); });
        return z;
    }

    // ---------- Pinsel ----------
    private String pinsel() {
        final Brush b = s.lw.pinsel;
        String[] g = {"Live", "Pixel", "Vektor", Graffiti.GRUPPE, "Radierer", "Wischer"};
        View[] w = new View[g.length];
        for (int i = 0; i < g.length; i++) {
            final String n = g[i];
            w[i] = ui.wahl(n, b.gruppe.equals(n), () -> { for (Brush x : s.pinsel) if (x.gruppe.equals(n)) { s.waehle(x); s.tafelNeu(); return; } });
            w[i].setPadding(0, 0, 0, 0);
            ui.schrift((TextView) w[i], 12.5f); ui.einzeilig((TextView) w[i]).setMinHeight(ui.px(44));
        }
        dazu(ui.raster(3, w));
        if (b.gruppe.equals(Graffiti.GRUPPE)) dazu(ui.eintrag(R.drawable.ic_dose, "Dosen und Wände", "Alles für Graffiti auf einer Tafel", true, () -> s.tafel("graffiti")));
        for (final Brush x : s.pinsel) if (x.gruppe.equals(b.gruppe)) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(x == b));
            z.setPadding(ui.px(12), ui.px(3), 0, ui.px(3));
            z.addView(ui.fett(x.name, 14, x == b ? Ui.TEXT : Ui.LEISE), ui.lp(0, -2, 1));
            ImageView v = new ImageView(s);
            s.probeZeigen(v, x);
            if (x == b) probe = v;
            z.addView(v, ui.lp(154, 42));
            boolean malt = x.malt(), lieb = s.favorit(x);
            if (malt && s.breit()) {
                ImageView st = ui.icon(R.drawable.ic_stern, x.name + (lieb ? " aus dem Schnellzugriff nehmen" : " in den Schnellzugriff"), () -> { s.favoritUm(x); s.tafelNeu(); });
                st.setColorFilter(lieb ? Ui.WARN : Ui.mix(Ui.FELD, Ui.LEISE, .5f));
                z.addView(st, ui.lp(42, 44));
            } else z.addView(new Space(s), ui.lp(10, 44));
            z.setContentDescription(x.name); z.setSelected(x == b);
            z.setOnClickListener(q -> { s.waehle(x); s.tafelNeu(); });
            dazu(z);
        }
        kopf("Einstellungen");
        boolean aq = b.art == Brush.Art.AQUARELL, oel = b.art == Brush.Art.OEL, wi = b.art == Brush.Art.WISCH, vek = b.art == Brush.Art.VEKTOR, spr = b.art == Brush.Art.SPRUEH;
        r("Größe", 1, b.maxGroesse, b.groesse, true, "px", v -> b.groesse = v);
        if (aq) { r("Wassermenge", 0, 1, b.wasser, v -> b.wasser = v); if (!b.id.equals("wasser")) r("Pigment", 0, 1, b.fluss, v -> b.fluss = v); }
        else if (oel) { r("Farbauftrag", .05f, 1, b.fluss, v -> b.fluss = v); r("Farbvorrat (wenig = mischt mehr)", 0, 1, b.farbmenge, v -> b.farbmenge = v); r("Trockene Borsten", 0, 1, b.korn, v -> b.korn = v); }
        else if (wi) r("Wischstärke", .05f, 1, b.fluss, v -> b.fluss = v);
        else if (!vek) { r("Deckkraft", .02f, 1, b.deck, v -> b.deck = v); r("Farbfluss", .02f, 1, b.fluss, v -> b.fluss = v); r(spr ? "Körnung" : "Papierkorn", 0, 1, b.korn, v -> b.korn = v); }
        if (spr) dosenRegler(b);
        if (!vek) r("Härte", 0, 1, b.haerte, v -> b.haerte = v);
        r("Strich glätten", 0, 1, b.glatt, v -> b.glatt = v);
        if (b.rund < 1) r("Winkel", 0, 180, b.winkel, false, "°", v -> b.winkel = v);
        kopf("Stift");
        r("Druck steuert Größe", 0, 1, b.pGroesse, v -> b.pGroesse = v);
        if (!vek) r("Druck steuert Deckung", 0, 1, b.pDeck, v -> b.pDeck = v);
        if (!vek && !aq && !oel && !wi && !spr) r("Neigung verbreitert", 0, 1, b.neigung, v -> b.neigung = v);
        dazu(ui.knopf("Auf Standard zurücksetzen", false, () -> { b.standard(); b.sichern(Pen.sp(s)); s.waehle(b); s.tafelNeu(); }));
        return "Pinsel";
    }

    private void dosenRegler(Brush b) {
        r("Nebel am Rand", 0, 1, b.farbmenge, v -> b.farbmenge = v);
        r("Farbe läuft", 0, 1, b.wasser, v -> b.wasser = v);
    }

    // ---------- Graffiti ----------
    private String graffiti() {
        final Brush b = s.lw.pinsel;
        dazu(ui.text("Dose wählen, sprühen. Hältst du still, wird die Farbe dichter und läuft irgendwann herunter.", 14, Ui.LEISE));
        kopf("Dose und Stift");
        List<View> v = new ArrayList<>();
        for (final Brush x : s.pinsel) if (x.gruppe.equals(Graffiti.GRUPPE)) {
            ImageView p = new ImageView(s); s.probeZeigen(p, x);
            if (x == b) probe = p;
            v.add(kachel(p, 34, x.name, x == b, () -> { s.waehle(x); s.tafelNeu(); }));
        }
        dazu(ui.raster(2, v.toArray(new View[0])));
        if (b.art == Brush.Art.SPRUEH) dosenRegler(b);
        kopf("Dosenfarben");
        v.clear();
        for (int i = 0; i < Graffiti.DOSEN.length; i++) v.add(dose(Graffiti.DOSEN[i], Graffiti.NAMEN[i]));
        dazu(ui.raster(7, v.toArray(new View[0])));
        kopf("Wand");
        v.clear();
        for (int i = 0; i < Graffiti.WAENDE.length; i++) {
            final int k = i;
            ImageView p = new ImageView(s); Ui.nachladen(p, "wand " + i, () -> Graffiti.vorschau(k)); p.setScaleType(ImageView.ScaleType.CENTER_CROP);
            v.add(kachel(p, 52, Graffiti.WAENDE[i], false, () -> s.wand(k, false)));
        }
        ImageView ohne = new ImageView(s); ohne.setImageResource(R.drawable.ic_zu); ohne.setColorFilter(Ui.LEISE); ohne.setScaleType(ImageView.ScaleType.CENTER);
        v.add(kachel(ohne, 52, "Ohne Wand", !s.hatWand(), () -> s.wand(-1, false)));
        dazu(ui.raster(3, v.toArray(new View[0])));
        dazu(ui.text("Die Wand liegt auf eigenen Ebenen unter und über deinem Bild. Der Radierer trifft nur deine Farbe.", 13, Ui.LEISE));
        kopf("Mehr");
        for (int i = 0; i < Kurse.ALLE.length; i++) if (Kurse.ALLE[i][0][2].equals("ic_dose")) { final int k = i; dazu(Kurse.karte(s, ui, i, () -> { s.schliessen(); s.kurse.start(k); })); }
        dazu(ui.eintrag(R.drawable.ic_buch, "Graffiti im Handbuch", "Caps, Technik, Aufbau eines Bildes", true, () -> Hilfe.zeigen(s, "Graffiti")));
        dazu(ui.eintrag(R.drawable.ic_pinsel, "Alle Pinsel", "Mit allen Einstellungen", true, () -> s.tafel("pinsel")));
        dazu(ui.knopf("Graffiti-Modus beenden", false, () -> { s.schliessen(); s.graffiti(false); }));
        return "Graffiti";
    }

    private View kachel(ImageView bild, int hoehe, String n, boolean an, Runnable r) {
        LinearLayout z = ui.spalte();
        z.setGravity(Gravity.CENTER_HORIZONTAL); z.setBackground(ui.feld(an)); z.setPadding(ui.px(6), ui.px(6), ui.px(6), ui.px(6));
        z.addView(bild, ui.lp(-1, hoehe));
        z.addView(ui.einzeilig(ui.fett(n, 12, an ? Ui.TEXT : Ui.LEISE)), ui.rand(ui.lp(-2, -2), 0, 4, 0, 0));
        z.setContentDescription(n); z.setSelected(an);
        ui.klick(z, r);
        return z;
    }

    /** Spruehdose in ihrer Farbe. */
    private View dose(final int c, String n) {
        final boolean an = c == s.lw.farbe;
        View v = new View(s) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas k) {
                float x = getWidth() / 2f, h = getHeight(), b = Math.min(getWidth() * .34f, h * .27f), o = h * .32f, u = h - 3 * ui.dp;
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.mix(Ui.FELD, Ui.TEXT, .75f)); k.drawRect(x - b * .3f, h * .08f, x + b * .3f, h * .2f, p);
                Path q = new Path(); q.moveTo(x - b, o + b * .4f); q.lineTo(x - b * .55f, h * .2f); q.lineTo(x + b * .55f, h * .2f); q.lineTo(x + b, o + b * .4f); q.close();
                p.setColor(Ui.mix(Ui.FELD, Ui.TEXT, .45f)); k.drawPath(q, p);
                p.setColor(c); k.drawRect(x - b, o + b * .4f, x + b, u, p);
                p.setColor(0x40FFFFFF); k.drawRect(x - b * .65f, o + b * .4f, x - b * .3f, u, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((an ? 2.4f : 1) * ui.dp); p.setColor(an ? Ui.EIS : Ui.LINIE); k.drawRect(x - b, o + b * .4f, x + b, u, p);
            }
        };
        v.setMinimumHeight(ui.px(56));
        v.setContentDescription("Dose " + n); v.setTooltipText(n); v.setSelected(an);
        ui.klick(v, () -> { s.tafelFarbe(c, true); s.tafelNeu(); });
        return v;
    }

    private void r(String n, float a, float b, float v, Consumer<Float> c) { r(n, a, b, v, false, "%", c); }

    private void r(String n, float a, float b, float v, boolean quad, String einheit, Consumer<Float> c) {
        l.addView(ui.regler(n, a, b, v, quad, x -> einheit.equals("%") ? Ui.proz(x) : Math.round(x) + " " + einheit, x -> {
            c.accept(x);
            s.lw.pinsel.sichern(Pen.sp(s));
            s.pinselZeigen();
        }, () -> { if (probe != null) s.probeZeigen(probe, s.lw.pinsel); s.schnellZeigen(); }), ui.lp(-1, -2));
    }

    // ---------- Farbe ----------
    private static final int[][] PALETTEN = {
            {0xFF04051A, 0xFF1E6BFF, 0xFF38C6FF, 0xFF5B7BFF, 0xFFC77DFF, 0xFFB02BFF, 0xFFF4F8FF},
            {0xFF1D1B1A, 0xFF7A3B1E, 0xFFC4862B, 0xFFE9C46A, 0xFF5E7348, 0xFF2D5C7F, 0xFFFFFFFF},
            {0xFFF2C6A0, 0xFFD99A6C, 0xFFA8683F, 0xFF6B3E26, 0xFFE07A5F, 0xFFC1121F, 0xFF3D405B}};

    private static boolean regler;

    private String farbe() {
        final int alt = s.farbeAlt;
        final FarbFeld f = new FarbFeld(s);
        final float[] hsv = new float[3];
        final EditText hex = ui.eingabe("", "#RRGGBB");
        final Ui.Bahn[] bahn = new Ui.Bahn[3];
        final TextView[] zahl = new TextView[3];
        final LinearLayout dazu = ui.spalte();
        final View neuFeld = new View(s);
        final Runnable[] zeig = new Runnable[1];

        View[] t = {ui.wahl("Farbrad", !regler, () -> { regler = false; s.tafelNeu(); }), ui.wahl("Regler", regler, () -> { regler = true; s.tafelNeu(); })};
        dazu(ui.raster(2, t));

        zeig[0] = () -> {
            int c = s.lw.farbe;
            hex.setText(String.format("#%06X", c & 0xFFFFFF));
            neuFeld.setBackgroundColor(c);
            if (bahn[0] == null) return;
            int[] ton = new int[7];
            for (int i = 0; i < 7; i++) ton[i] = Color.HSVToColor(new float[]{i * 60 % 360, 1, 1});
            bahn[0].verlauf = ton;
            bahn[1].verlauf = new int[]{Color.HSVToColor(new float[]{hsv[0], 0, hsv[2]}), Color.HSVToColor(new float[]{hsv[0], 1, hsv[2]})};
            bahn[2].verlauf = new int[]{0xFF000000, Color.HSVToColor(new float[]{hsv[0], hsv[1], 1})};
            for (int i = 0; i < 3; i++) { bahn[i].setze(hsv[i]); zahl[i].setText(i == 0 ? Math.round(hsv[0]) + "°" : Ui.proz(hsv[i])); }
        };
        final C wahl = (c, fertig) -> {
            float h = hsv[0]; Color.colorToHSV(c, hsv); if (hsv[1] == 0 || hsv[2] == 0) hsv[0] = h;
            f.setze(c); s.tafelFarbe(c, fertig); zeig[0].run();
            if (fertig) farbReihen(dazu);
        };
        this.wahl = wahl;
        Color.colorToHSV(s.lw.farbe, hsv);

        if (regler) {
            String[] n = {"Farbton", "Sättigung", "Helligkeit"};
            for (int i = 0; i < 3; i++) {
                final int k = i;
                LinearLayout z = ui.zeile();
                z.addView(ui.text(n[i], 14, Ui.LEISE), ui.lp(0, -2, 1));
                z.addView(zahl[i] = ui.fett("", 14, Ui.TEXT));
                l.addView(z, ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
                Ui.Bahn b = bahn[i] = new Ui.Bahn(s, false, 0, i == 0 ? 359.9f : 1, 0, false, ui.dp);
                b.setContentDescription(n[i]);
                b.c = v -> { hsv[k] = v; s.tafelFarbe(Color.HSVToColor(hsv), false); zeig[0].run(); };
                b.fertig = () -> { s.tafelFarbe(Color.HSVToColor(hsv), true); farbReihen(dazu); };
                l.addView(b, ui.lp(-1, 40));
            }
        } else {
            f.setze(s.lw.farbe);
            f.c = (v, fertig) -> { s.tafelFarbe(v, fertig); zeig[0].run(); if (fertig) farbReihen(dazu); };
            dazuMitte(f, dock ? 200 : s.breit() ? 300 : 236);
        }

        // Vorher und jetzt nebeneinander, dazu der Farbwert
        LinearLayout z = ui.zeile();
        LinearLayout v = new LinearLayout(s);
        v.setBackground(ui.feld(false)); v.setPadding(ui.px(4), ui.px(4), ui.px(4), ui.px(4));
        View altFeld = new View(s); altFeld.setBackgroundColor(alt);
        altFeld.setContentDescription("Zurück zur vorherigen Farbe"); altFeld.setOnClickListener(x -> wahl.farbe(alt, true));
        neuFeld.setContentDescription("Aktuelle Farbe");
        v.addView(altFeld, ui.lp(0, -1, 1)); v.addView(neuFeld, ui.lp(0, -1, 1));
        z.addView(v, ui.rand(ui.lp(0, 48, 1), 0, 0, 8, 0));
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
        hex.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        hex.setOnEditorActionListener((q, a, e) -> {
            try { wahl.farbe(Color.parseColor((q.getText().toString().startsWith("#") ? "" : "#") + q.getText()), true); }
            catch (IllegalArgumentException x) { s.hinweis("Bitte sechs Stellen eingeben, zum Beispiel #1E6BFF"); }
            return false;
        });
        z.addView(hex, ui.lp(0, 48, 1));
        dazu(z);
        zeig[0].run();
        l.addView(dazu, ui.lp(-1, -2));
        farbReihen(dazu);
        return "Farbe";
    }

    private C wahl;

    /** Alles unter dem Farbrad: Abstufungen, passende Farben, zuletzt benutzte und Paletten. */
    private void farbReihen(LinearLayout z) {
        z.removeAllViews();
        float[] h = new float[3];
        Color.colorToHSV(s.lw.farbe, h);
        List<Integer> stufen = new ArrayList<>(), passt = new ArrayList<>();
        for (int i = 0; i < 7; i++) stufen.add(i < 3 ? Ui.mix(0xFF000000, s.lw.farbe, .28f + i * .22f) : i == 3 ? s.lw.farbe : Ui.mix(s.lw.farbe, -1, (i - 3) * .22f));
        for (int g : new int[]{-60, -30, 30, 60, 120, 180, 240}) passt.add(Color.HSVToColor(new float[]{(h[0] + g + 360) % 360, h[1], h[2]}));
        reihe(z, "Abstufungen", stufen);
        if (h[1] > .04f && h[2] > .04f) reihe(z, "Passt dazu", passt);
        if (!s.zuletzt.isEmpty()) reihe(z, "Zuletzt benutzt", s.zuletzt);
        final List<Integer> eigen = eigene();
        List<View> v = new ArrayList<>();
        for (int c : eigen) v.add(feld(c, () -> { eigen.remove((Integer) c); eigeneSichern(eigen); farbReihen(z); }));
        ImageView plus = ui.icon(R.drawable.ic_plus, "Aktuelle Farbe in die eigene Palette", () -> {
            if (eigen.contains(s.lw.farbe)) { s.hinweis("Diese Farbe ist schon in deiner Palette."); return; }
            if (eigen.size() >= 34) { s.hinweis("Deine Palette ist voll. Halte eine Farbe gedrückt, um sie zu entfernen."); return; }
            eigen.add(s.lw.farbe); eigeneSichern(eigen); farbReihen(z);
        });
        plus.setBackground(ui.feld(false)); plus.setMinimumHeight(ui.px(40));
        v.add(plus);
        ueber(z, "Eigene Palette");
        z.addView(ui.raster(7, v.toArray(new View[0])));
        z.addView(ui.text("Mit Plus merkst du dir die aktuelle Farbe, langes Drücken entfernt sie.", 12.5f, Ui.LEISE));
        String[] n = {"Farbnacht", "Landschaft", "Haut und Wärme"};
        for (int i = 0; i < PALETTEN.length; i++) { List<Integer> q = new ArrayList<>(); for (int x : PALETTEN[i]) q.add(x); reihe(z, n[i], q); }
    }

    private void ueber(LinearLayout z, String t) { z.addView(ui.fett(t, 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 10, 0, 5)); }

    private void reihe(LinearLayout z, String t, List<Integer> f) {
        ueber(z, t);
        View[] v = new View[f.size()];
        for (int i = 0; i < v.length; i++) v[i] = feld(f.get(i), null);
        z.addView(ui.raster(7, v));
    }

    private View feld(final int c, Runnable lang) {
        View v = new View(s);
        v.setMinimumHeight(ui.px(40));
        v.setBackground(new Ui.Schnitt(8 * ui.dp, (c == s.lw.farbe ? 2.4f : 1) * ui.dp, new int[]{c}, new int[]{c == s.lw.farbe ? Ui.EIS : Ui.LINIE}));
        v.setContentDescription(String.format("Farbe #%06X", c & 0xFFFFFF));
        v.setOnClickListener(x -> wahl.farbe(c, true));
        if (lang != null) v.setOnLongClickListener(x -> { lang.run(); return true; });
        return v;
    }

    private List<Integer> eigene() {
        List<Integer> l = new ArrayList<>();
        for (String x : Pen.sp(s).getString("palette", "").split(" ")) if (!x.isEmpty()) l.add((int) Long.parseLong(x, 16));
        return l;
    }

    private void eigeneSichern(List<Integer> l) {
        StringBuilder b = new StringBuilder();
        for (int x : l) b.append(Integer.toHexString(x)).append(' ');
        Pen.sp(s).edit().putString("palette", b.toString().trim()).apply();
    }

    private void dazuMitte(View v, int g) { LinearLayout.LayoutParams p = ui.lp(g, g); p.gravity = Gravity.CENTER_HORIZONTAL; p.topMargin = ui.px(4); p.bottomMargin = ui.px(12); l.addView(v, p); }

    interface C { void farbe(int f, boolean fertig); }

    /** Achteckiger Farbtonring mit Feld fuer Saettigung und Helligkeit. */
    static final class FarbFeld extends View {
        C c;
        private final float[] hsv = {0, 0, 0};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int griff;

        FarbFeld(Context x) { super(x); setContentDescription("Farbton und Helligkeit"); }

        void setze(int f) { float h = hsv[0]; Color.colorToHSV(f, hsv); if (hsv[1] == 0 || hsv[2] == 0) hsv[0] = h; invalidate(); }

        @Override protected void onDraw(Canvas k) {
            float g = getWidth() / 2f, d = g * .15f, r = g - d / 2 - 4;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d);
            int[] a = new int[13];
            for (int i = 0; i < 13; i++) a[i] = Color.HSVToColor(new float[]{i * 30 % 360, 1, 1});
            p.setShader(new SweepGradient(g, g, a, null));
            k.drawCircle(g, g, r, p);
            float q = q();
            RectF f = new RectF(g - q, g - q, g + q, g + q);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(f.left, 0, f.right, 0, -1, Color.HSVToColor(new float[]{hsv[0], 1, 1}), Shader.TileMode.CLAMP));
            k.drawRect(f, p);
            p.setShader(new LinearGradient(0, f.top, 0, f.bottom, 0, 0xFF000000, Shader.TileMode.CLAMP));
            k.drawRect(f, p);
            p.setShader(null);
            double w = Math.toRadians(hsv[0]);
            punkt(k, g + (float) Math.cos(w) * r, g + (float) Math.sin(w) * r, d * .5f, Color.HSVToColor(new float[]{hsv[0], 1, 1}));
            punkt(k, f.left + hsv[1] * 2 * q, f.top + (1 - hsv[2]) * 2 * q, d * .42f, Color.HSVToColor(hsv));
        }

        private float q() { return getWidth() / 2f * .555f; }

        private void punkt(Canvas k, float x, float y, float r, int f) {
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF04051A); k.drawCircle(x, y, r + 5, p);
            p.setColor(-1); k.drawCircle(x, y, r + 3, p);
            p.setColor(f); k.drawCircle(x, y, r, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float g = getWidth() / 2f, x = e.getX() - g, y = e.getY() - g, q = q();
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                griff = Math.abs(x) <= q + 8 && Math.abs(y) <= q + 8 ? 1 : Math.hypot(x, y) > g * .75f ? 2 : 0;
                if (griff == 0) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (griff == 1) { hsv[1] = Px.clamp((x / q + 1) / 2, 0, 1); hsv[2] = Px.clamp(1 - (y / q + 1) / 2, 0, 1); }
            else hsv[0] = (float) (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
            invalidate();
            c.farbe(Color.HSVToColor(hsv), a == MotionEvent.ACTION_UP);
            return true;
        }
    }

    // ---------- Ebenen ----------
    /** Vorschaubild je Ebene und welcher Bildstand darin zu sehen ist. */
    private final Map<Layer, ImageView> klein = new HashMap<>();
    private String ebenenStand;

    private static String stand(Doc d) {
        StringBuilder b = new StringBuilder().append(d.aktiv).append(' ').append(d.papier).append(d.papierAn);
        for (Layer l : d.ebenen) b.append('\n').append(System.identityHashCode(l)).append(l.name).append(' ').append(l.sichtbar).append(l.alphaSperre).append(l.schnitt).append(l.vec != null).append(l.modus).append(' ').append(l.deckkraft);
        return b.toString();
    }

    /** Nach einem Strich aendern sich nur Vorschaubilder. Falsch, wenn die Tafel neu gebaut werden muss. */
    boolean ebenenNurBilder() {
        if (!stand(s.d).equals(ebenenStand)) return false;
        for (Layer l : s.d.ebenen) {
            ImageView v = klein.get(l);
            String n = System.identityHashCode(l.bmp) + " " + l.bmp.getGenerationId();
            if (v == null || n.equals(v.getTag())) continue;
            v.setTag(n); v.setImageBitmap(Store.klein(l.bmp, 120));
        }
        return true;
    }

    private String ebenen() {
        final Doc d = s.d;
        dazu(ui.raster(2, ui.knopf("+ Pixel-Ebene", true, () -> { if (!s.voll()) { d.neueEbene(false); neu("ebene:neu"); } }), ui.knopf("+ Vektor-Ebene", false, () -> { if (!s.voll()) { d.neueEbene(true); neu("ebene:neu"); } })));
        for (int i = d.ebenen.size() - 1; i >= 0; i--) {
            final int k = i;
            final Layer e = d.ebenen.get(i);
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(i == d.aktiv)); z.setPadding(ui.px(e.schnitt ? 26 : 8), ui.px(5), ui.px(2), ui.px(5));
            ImageView v = new ImageView(s);
            klein.put(e, v); v.setBackgroundColor(d.papierAn ? d.papier : 0xFFE9EDF8); v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            z.addView(v, ui.lp(58, 44));
            LinearLayout t = ui.spalte();
            t.addView(ui.einzeilig(ui.fett(e.name, 15, i == d.aktiv ? Ui.TEXT : Ui.LEISE)));
            String art = (e.vec != null ? "Vektor" : "Pixel") + (e.modus > 0 ? " · " + Layer.MODUS[e.modus] : "") + (e.deckkraft < .995f ? " · " + Ui.proz(e.deckkraft) : "") + (e.schnitt ? " · Schnittmaske" : "") + (e.alphaSperre ? " · gesperrt" : "");
            t.addView(ui.einzeilig(ui.text(art, 12, Ui.LEISE)));
            z.addView(t, ui.rand(ui.lp(0, -2, 1), 10, 0, 4, 0));
            ImageView a = ui.icon(e.sichtbar ? R.drawable.ic_auge : R.drawable.ic_augezu, e.sichtbar ? "Ausblenden" : "Einblenden", () -> { d.struktur(() -> e.sichtbar = !e.sichtbar); neu("ebene:sicht"); });
            a.setAlpha(e.sichtbar ? 1 : .5f);
            z.addView(a, ui.lp(46, 46));
            z.setOnClickListener(x -> { d.trocknen(); d.aktiv = k; neu("ebene:wahl"); });
            dazu(z);
        }
        LinearLayout pz = ui.zeile();
        pz.setBackground(ui.feld(false)); pz.setPadding(ui.px(8), ui.px(5), ui.px(2), ui.px(5));
        View pf = new View(s); pf.setBackgroundColor(d.papier);
        pz.addView(pf, ui.lp(58, 34));
        pz.addView(ui.fett("Papier", 15, Ui.LEISE), ui.rand(ui.lp(0, -2, 1), 10, 0, 4, 0));
        pz.setContentDescription("Papierfarbe ändern");
        pz.setOnClickListener(x -> {
            final android.app.Dialog[] dl = new android.app.Dialog[1];
            int[] f = {-1, 0xFFF6EFDF, 0xFFD9DCE2, 0xFF1D1B1A, s.lw.farbe};
            String[] n = {"Weiß", "Naturweiß", "Hellgrau", "Schwarz", "Aktuelle Farbe"};
            LinearLayout v = ui.spalte();
            for (int i = 0; i < f.length; i++) {
                final int c = f[i];
                LinearLayout r = ui.zeile();
                r.setBackground(ui.feld(d.papier == c)); r.setPadding(ui.px(12), ui.px(8), ui.px(12), ui.px(8));
                View q = new View(s); q.setBackground(new Ui.Schnitt(7 * ui.dp, ui.dp, new int[]{c}, new int[]{Ui.LINIE}));
                r.addView(q, ui.lp(44, 32)); r.addView(ui.fett(n[i], 15, Ui.TEXT), ui.rand(ui.lp(0, -2, 1), 14, 0, 0, 0));
                ui.klick(r, () -> { d.struktur(() -> { d.papier = c; d.papierAn = true; }); dl[0].dismiss(); neu(""); });
                v.addView(r, ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
            }
            dl[0] = ui.dialog("Papierfarbe", v, null, null, "Schließen");
        });
        ImageView pa = ui.icon(d.papierAn ? R.drawable.ic_auge : R.drawable.ic_augezu, d.papierAn ? "Papier ausblenden" : "Papier einblenden", () -> { d.struktur(() -> d.papierAn = !d.papierAn); neu(""); });
        pz.addView(pa, ui.lp(46, 46));
        dazu(pz);

        ebenenStand = stand(d);
        ebenenNurBilder();
        final Layer e = d.akt();
        kopf(e.name);
        // Erst beim Anfassen festhalten: Seit dem Aufbau der Tafel kann schon gemalt worden sein
        final Doc.Stand[] vorher = new Doc.Stand[1];
        dazu(ui.regler("Deckkraft", 0, 1, e.deckkraft, false, Ui::proz, v -> {
            if (vorher[0] == null) { d.trocknen(); vorher[0] = new Doc.Stand(d); }
            e.deckkraft = v; d.allesUngueltig(); s.lw.invalidate();
        }, () -> { if (vorher[0] != null) d.merkeStruktur(vorher[0]); vorher[0] = null; neu(""); }));
        dazu(ui.knopf("Füllmethode: " + Layer.MODUS[e.modus], false, () -> modus(e)));
        dazu(ui.raster(6,
                ui.icon(R.drawable.ic_hoch, "Nach oben", () -> { d.schieben(1); neu(""); }), ui.icon(R.drawable.ic_runter, "Nach unten", () -> { d.schieben(-1); neu(""); }),
                ui.icon(R.drawable.ic_doppeln, "Duplizieren", () -> { if (!s.voll()) { d.doppeln(); neu(""); } }), ui.icon(R.drawable.ic_vereinen, "Mit Ebene darunter vereinen", () -> { if (!d.vereinen()) s.hinweis(d.aktiv == 0 ? "Darunter liegt keine Ebene." : "Blende beide Ebenen ein, um sie zu vereinen."); neu(""); }),
                ui.icon(R.drawable.ic_stift, "Umbenennen", () -> { EditText t = ui.eingabe(e.name, "Name"); ui.dialog("Ebene benennen", t, "Übernehmen", () -> { String n = t.getText().toString().trim(); if (!n.isEmpty()) d.struktur(() -> e.name = n); neu(""); }, "Abbrechen"); }),
                ui.icon(R.drawable.ic_loeschen, "Ebene löschen", () -> { if (d.ebenen.size() < 2) s.hinweis("Mindestens eine Ebene muss bleiben."); else { d.loeschen(); s.ui.toast("Ebene gelöscht. Rückgängig holt sie zurück."); neu(""); } })));
        dazu(ui.schalter("Transparenz sperren", "Malt nur, wo schon Farbe ist", e.alphaSperre, v -> { d.struktur(() -> e.alphaSperre = v); neu(""); }));
        dazu(ui.schalter("Schnittmaske", "Nur innerhalb der Ebene darunter sichtbar", e.schnitt, v -> { d.struktur(() -> e.schnitt = v); neu(""); }));
        dazu(ui.raster(2, ui.knopf("Leeren", false, () -> { d.leeren(); neu(""); }), e.vec != null ? ui.knopf("In Pixel wandeln", false, () -> { d.rastern(); neu(""); }) : new Space(s)));
        return "Ebenen";
    }

    private void neu(String ev) { s.lw.invalidate(); s.zustand(); if (!ev.isEmpty()) s.ereignis(ev); }

    private void modus(Layer e) {
        LinearLayout v = ui.spalte();
        final android.app.Dialog[] dl = new android.app.Dialog[1];
        View[] w = new View[Layer.MODUS.length];
        for (int i = 0; i < w.length; i++) { final int k = i; w[i] = ui.wahl(Layer.MODUS[i], e.modus == i, () -> { s.d.struktur(() -> e.modus = k); dl[0].dismiss(); neu("ebene:modus"); }); }
        v.addView(ui.raster(2, w));
        dl[0] = ui.dialog("Füllmethode", v, null, null, "Schließen");
    }

    // ---------- Symmetrie und Hilfen ----------
    private String hilfen() {
        String[] n = {"Aus", "Links/rechts", "Oben/unten", "Vierfach", "6 Arme", "8 Arme", "12 Arme"};
        int[] w = {0, 1, 2, 3, 6, 8, 12};
        View[] v = new View[7];
        dazu(ui.text("Spiegelt jeden Strich beim Malen.", 14, Ui.LEISE));
        for (int i = 0; i < 7; i++) v[i] = symmetrie(n[i], w[i]);
        dazu(ui.raster(4, v));
        kopf("Lineal");
        dazu(ui.text("Halte den Stift am Ende eines Strichs kurz still. Der Strich wird gerade und du kannst das Ende noch ziehen.", 14, Ui.LEISE));
        kopf("Formen");
        dazu(ui.eintrag(R.drawable.ic_form, "Linie, Rechteck, Ellipse", "Aufziehen mit dem aktuellen Pinsel", false, () -> { s.schliessen(); s.nimm(CanvasView.Werkzeug.FORM); }));
        return "Hilfen";
    }

    /** Knopf mit den Spiegelachsen als Bild. */
    private View symmetrie(String n, final int k) {
        final boolean an = s.lw.en.symmetrie == k;
        LinearLayout z = ui.spalte();
        z.setGravity(Gravity.CENTER); z.setBackground(ui.feld(an)); z.setPadding(ui.px(2), ui.px(8), ui.px(2), ui.px(8));
        z.addView(new View(s) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float x = getWidth() / 2f, y = getHeight() / 2f, r = y - ui.dp;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * ui.dp); p.setColor(an ? Ui.EIS : Ui.LEISE);
                if (k == 0) { c.drawRect(x - r, y - r, x + r, y + r, p); return; }
                if (k == 1 || k == 3) c.drawLine(x, y - r, x, y + r, p);
                if (k == 2 || k == 3) c.drawLine(x - r, y, x + r, y, p);
                if (k > 3) for (int i = 0; i < k; i++) { double a = 2 * Math.PI * i / k - Math.PI / 2; c.drawLine(x, y, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, p); }
            }
        }, ui.lp(30, 30));
        z.addView(ui.einzeilig(ui.fett(n, 11, an ? Ui.TEXT : Ui.LEISE)), ui.rand(ui.lp(-2, -2), 0, 5, 0, 0));
        z.setContentDescription(n); z.setSelected(an);
        ui.klick(z, () -> { s.lw.en.symmetrie = k; s.lw.invalidate(); s.tafelNeu(); s.ereignis("symmetrie"); });
        return z;
    }

    // ---------- Export ----------
    private static boolean papier = true;

    /** Sicherung mit allen Ebenen in Google Drive. */
    private void drive() {
        final String id = s.d.id;
        final android.net.Uri u = Drive.ziel(s, id);
        kopf("Google Drive");
        if (u == null) {
            dazu(ui.knopf("In Google Drive sichern", true, () -> s.driveWaehlen(false)));
            dazu(ui.text("Mit allen Ebenen. Wähle einmal den Ordner, danach bleibt die Datei bei jedem Speichern aktuell.", 13, Ui.LEISE));
        } else {
            boolean neu = Drive.aktuell(s, id) && !s.d.geaendert;
            dazu(ui.eintrag(neu ? R.drawable.ic_haken : R.drawable.ic_wolke, neu ? "Gesichert: " + Drive.ort(u) : "Jetzt sichern: " + Drive.ort(u), neu ? "Bleibt bei jedem Speichern aktuell" : "Sonst automatisch, wenn du das Bild verlässt", false, () -> {
                s.sichern();
                Store.HG.execute(() -> Drive.hoch(s, id, x -> { if (s.isDestroyed()) return; s.hinweis(x == null ? "Gesichert: " + Drive.ort(u) : "Sicherung fehlgeschlagen: " + x + " Wähle den Ort bei Bedarf neu."); if ("export".equals(s.offen)) s.tafelNeu(); }));
            }));
            dazu(ui.raster(2, ui.knopf("Ort neu wählen", false, () -> s.driveWaehlen(false)), ui.knopf("Trennen", false, () -> { Drive.loesen(s, id); Drive.nurHier(s, id); s.tafelNeu(); })));
        }
        dazu(ui.schalter("Bei neuen Bildern nachfragen", "Beim ersten Verlassen den Platz in Drive wählen", Drive.bevorzugt(s), v -> Pen.sp(s).edit().putBoolean("drive.an", v).apply()));
    }

    private String export() {
        drive();
        kopf("Als Bild");
        dazu(ui.schalter("Papier mitspeichern", "Aus: Hintergrund bleibt durchsichtig", papier, v -> papier = v));
        String sig = Signatur.name(s);
        if (sig.isEmpty()) dazu(ui.eintrag(R.drawable.ic_signatur, "Signatur einrichten", "Dein Name als unsichtbares Wasserzeichen", true, () -> s.einstellungen("signatur")));
        else dazu(ui.schalter("Mit Signatur", sig + ", unsichtbar im Bild", Signatur.an(s), v -> Pen.sp(s).edit().putBoolean("sig.an", v).apply()));
        dazu(ui.raster(2, ui.knopf("In die Galerie", false, () -> s.galerie(papier, false)), ui.knopf("Teilen", false, () -> s.galerie(papier, true))));
        dazu(ui.eintrag(R.drawable.ic_drucken, "Drucken", "Drucker oder Thermodrucker", true, s::drucken));
        gruppe("Zum Zeigen", Export.Fmt.PNG, Export.Fmt.JPG, Export.Fmt.WEBP, Export.Fmt.GIF);
        gruppe("Zum Weiterarbeiten", Export.Fmt.PSD, Export.Fmt.ORA, Export.Fmt.SVG);
        gruppe("Zum Drucken und Archivieren", Export.Fmt.PDF, Export.Fmt.TIFF, Export.Fmt.BMP);
        return "Speichern";
    }

    private void gruppe(String t, Export.Fmt... fmt) {
        kopf(t);
        for (final Export.Fmt f : fmt) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(false)); z.setMinimumHeight(ui.px(50)); z.setPadding(ui.px(14), ui.px(6), ui.px(12), ui.px(6));
            z.addView(ui.titel(f.name, 16), ui.lp(64, -2));
            z.addView(ui.text(f.info, 13, Ui.LEISE), ui.lp(0, -2, 1));
            z.setContentDescription("Als " + f.name + " speichern. " + f.info);
            z.setOnClickListener(v -> s.exportieren(f, papier));
            dazu(z);
        }
    }

    // ---------- Lernen ----------
    private String lernen() {
        dazu(ui.eintrag(R.drawable.ic_hilfe, "Handbuch", "Alles erklärt, mit Bildern und ohne Internet", true, () -> Hilfe.zeigen(s, null)));
        kopf("Kurse");
        dazu(ui.text("Jeder Kurs führt dich direkt auf der Leinwand. Er geht weiter, sobald du den Schritt gemacht hast.", 14, Ui.LEISE));
        for (int i = 0; i < Kurse.ALLE.length; i++) {
            final int k = i;
            dazu(Kurse.karte(s, ui, i, () -> { s.schliessen(); s.kurse.start(k); }));
        }
        kopf("Gesten");
        String[][] g = {{"1 Finger", "Verschieben, sobald ein Stift erkannt ist"}, {"2 Finger", "Verschieben, zoomen, drehen"}, {"2 Finger tippen", "Rückgängig"}, {"3 Finger tippen", "Wiederholen"}, {"4 Finger tippen", "Nur Leinwand"}, {"Finger halten", "Pipette"}, {"Stift stillhalten", "Strich wird gerade"}};
        for (String[] x : g) { LinearLayout z = ui.zeile(); z.addView(ui.fett(x[0], 14, Ui.EIS), ui.lp(128, -2)); z.addView(ui.text(x[1], 14, Ui.LEISE), ui.lp(0, -2, 1)); dazu(z); }
        return "Kurse und Gesten";
    }

    // ---------- Mehr ----------
    private String mehr() {
        dazu(ui.eintrag(R.drawable.ic_plus, "Neues Bild", "Bildschirm, A4, A5, A6, Bon oder Etikett", true, s::neuesBild));
        dazu(ui.eintrag(R.drawable.ic_oeffnen, "Bild öffnen", "PNG, JPG, WebP oder ORA", true, s::oeffnen));
        dazu(ui.eintrag(R.drawable.ic_drucken, "Drucken", "Drucker oder Thermodrucker", true, s::drucken));
        dazu(ui.eintrag(R.drawable.ic_dose, "Graffiti-Modus", "Sprühdosen, Farbläufer und Wände", true, () -> { s.graffiti(true); s.tafel("graffiti"); }));
        if (!s.hat("export")) dazu(ui.eintrag(R.drawable.ic_export, "Speichern und teilen", "PNG, PSD, PDF und mehr", true, () -> s.tafel("export")));
        if (!s.hat("hilfen")) dazu(ui.eintrag(R.drawable.ic_symmetrie, "Symmetrie und Lineal", "Spiegeln beim Malen", true, () -> s.tafel("hilfen")));
        kopf("Bild");
        dazu(ui.eintrag(R.drawable.ic_bild, "Bild einfügen", "Foto oder Vorlage auf eine neue Ebene", false, s::bildWaehlen));
        dazu(ui.eintrag(R.drawable.ic_text, "Text einfügen", "In der aktuellen Farbe", false, this::text));
        dazu(ui.eintrag(R.drawable.ic_stift, "Bild umbenennen", s.d.titel, false, s::umbenennen));
        kopf("Ansicht");
        dazu(ui.eintrag(R.drawable.ic_trafo, "Ansicht einpassen", null, false, () -> { s.lw.einpassen(); s.zoomZeigen(); s.schliessen(); }));
        dazu(ui.eintrag(R.drawable.ic_vollbild, "Nur Leinwand", "Alles ausblenden, auch mit vier Fingern", false, () -> s.freieLeinwand(true)));
        kopf("Einstellungen");
        dazu(ui.eintrag(R.drawable.ic_optik, "Optik und Bedienung", "Bedienart, Farbwelt, Größe, Gesten", true, () -> s.einstellungen("optik")));
        dazu(ui.eintrag(R.drawable.ic_stufen, "Stift und Kalibrierung", "Kennlinie, Tasten, Handballen", true, () -> s.einstellungen("stift")));
        dazu(ui.eintrag(R.drawable.ic_spacemouse, "3D-Maus", "SpaceMouse: Tasten und Tempo", true, () -> s.einstellungen("maus")));
        dazu(ui.eintrag(R.drawable.ic_signatur, "Signatur und Wasserzeichen", "Name einbetten, Bilder prüfen", true, () -> s.einstellungen("signatur")));
        kopf("Farbnacht");
        dazu(ui.eintrag(R.drawable.ic_buch, "Handbuch", "Alles erklärt, mit Bildern", true, () -> Hilfe.zeigen(s, null)));
        dazu(ui.eintrag(R.drawable.ic_schule, "Kurse und Gesten", "Tutorials direkt auf der Leinwand", true, () -> s.tafel("lernen")));
        dazu(ui.eintrag(R.drawable.ic_idee, "Idee oder Fehler melden", null, false, () -> Idee.zeigen(s, ui)));
        dazu(ui.eintrag(R.drawable.ic_laden, "Updates", null, true, () -> s.einstellungen("updates")));
        dazu(ui.eintrag(R.drawable.ic_herz, "Über Farbnacht", "Widmung, Impressum, Datenschutz", true, () -> s.einstellungen("info")));
        dazu(ui.text(s.d.w + " × " + s.d.h + " Pixel, " + s.d.ebenen.size() + " von " + s.d.maxEbenen() + " Ebenen", 13, Ui.LEISE));
        return "Menü";
    }

    private void text() {
        EditText e = ui.eingabe("", "Dein Text");
        e.setMinLines(2);
        ui.dialog("Text einfügen", e, "Einfügen", () -> {
            String t = e.getText().toString();
            if (t.trim().isEmpty()) return;
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(Typeface.createFromAsset(s.getAssets(), "fonts/IBMPlexSans-700.ttf"));
            p.setTextSize(s.d.h / 9f); p.setColor(s.lw.farbe);
            int b = 1;
            for (String z : t.split("\n")) b = Math.max(b, (int) Math.ceil(p.measureText(z)) + 8);
            b = Math.min(b, s.d.w);
            StaticLayout sl = StaticLayout.Builder.obtain(t, 0, t.length(), p, b).build();
            Bitmap m = Px.neu(b, Math.min(Math.max(1, sl.getHeight()), s.d.h * 2));
            sl.draw(new Canvas(m));
            s.einsetzen("Text", m);
        }, "Abbrechen");
    }
}

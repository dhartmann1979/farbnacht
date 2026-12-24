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

    Tafeln(Studio s, LinearLayout l) { this.s = s; ui = s.ui; this.l = l; }

    String bau(String n) {
        switch (n) {
            case "pinsel": return pinsel();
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

    // ---------- Pinsel ----------
    private String pinsel() {
        final Brush b = s.lw.pinsel;
        String[] g = {"Live", "Pixel", "Vektor", "Radierer", "Wischer"};
        View[] w = new View[5];
        for (int i = 0; i < 5; i++) {
            final String n = g[i];
            w[i] = ui.wahl(n, b.gruppe.equals(n), () -> { for (Brush x : s.pinsel) if (x.gruppe.equals(n)) { s.waehle(x); s.tafelNeu(); return; } });
            w[i].setPadding(0, 0, 0, 0);
            ((TextView) w[i]).setTextSize(13);
        }
        dazu(ui.raster(3, w));
        for (final Brush x : s.pinsel) if (x.gruppe.equals(b.gruppe)) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(x == b));
            z.setPadding(ui.px(12), ui.px(4), ui.px(8), ui.px(4));
            z.addView(ui.fett(x.name, 14, x == b ? Ui.TEXT : Ui.LEISE), ui.lp(0, -2, 1));
            ImageView v = new ImageView(s);
            v.setImageBitmap(s.probe(x));
            z.addView(v, ui.lp(170, 42));
            z.setContentDescription(x.name); z.setSelected(x == b);
            z.setOnClickListener(q -> { s.waehle(x); s.tafelNeu(); });
            dazu(z);
        }
        kopf("Einstellungen");
        boolean aq = b.art == Brush.Art.AQUARELL, oel = b.art == Brush.Art.OEL, wi = b.art == Brush.Art.WISCH, vek = b.art == Brush.Art.VEKTOR;
        r("Größe", 1, b.maxGroesse, b.groesse, true, "px", v -> b.groesse = v);
        if (aq) { r("Wassermenge", 0, 1, b.wasser, v -> b.wasser = v); if (!b.id.equals("wasser")) r("Pigment", 0, 1, b.fluss, v -> b.fluss = v); }
        else if (oel) { r("Farbauftrag", .05f, 1, b.fluss, v -> b.fluss = v); r("Farbvorrat (wenig = mischt mehr)", 0, 1, b.farbmenge, v -> b.farbmenge = v); r("Trockene Borsten", 0, 1, b.korn, v -> b.korn = v); }
        else if (wi) r("Wischstärke", .05f, 1, b.fluss, v -> b.fluss = v);
        else if (!vek) { r("Deckkraft", .02f, 1, b.deck, v -> b.deck = v); r("Farbfluss", .02f, 1, b.fluss, v -> b.fluss = v); r("Papierkorn", 0, 1, b.korn, v -> b.korn = v); }
        if (!vek) r("Härte", 0, 1, b.haerte, v -> b.haerte = v);
        r("Strich glätten", 0, 1, b.glatt, v -> b.glatt = v);
        if (b.rund < 1) r("Winkel", 0, 180, b.winkel, false, "°", v -> b.winkel = v);
        kopf("Stift");
        r("Druck steuert Größe", 0, 1, b.pGroesse, v -> b.pGroesse = v);
        if (!vek) r("Druck steuert Deckung", 0, 1, b.pDeck, v -> b.pDeck = v);
        if (!vek && !aq && !oel && !wi) r("Neigung verbreitert", 0, 1, b.neigung, v -> b.neigung = v);
        dazu(ui.knopf("Auf Standard zurücksetzen", false, () -> { b.standard(); b.sichern(Pen.sp(s)); s.waehle(b); s.tafelNeu(); }));
        return "Pinsel";
    }

    private void r(String n, float a, float b, float v, Consumer<Float> c) { r(n, a, b, v, false, "%", c); }

    private void r(String n, float a, float b, float v, boolean quad, String einheit, Consumer<Float> c) {
        l.addView(ui.regler(n, a, b, v, quad, x -> einheit.equals("%") ? Ui.proz(x) : Math.round(x) + " " + einheit, x -> {
            c.accept(x);
            s.lw.pinsel.sichern(Pen.sp(s));
            s.bGroesse.setze(s.lw.pinsel.groesse);
        }), ui.lp(-1, -2));
    }

    // ---------- Farbe ----------
    private static final int[][] PALETTEN = {
            {0xFF04051A, 0xFF1E6BFF, 0xFF38C6FF, 0xFF5B7BFF, 0xFFC77DFF, 0xFFB02BFF, 0xFFF4F8FF},
            {0xFF1D1B1A, 0xFF7A3B1E, 0xFFC4862B, 0xFFE9C46A, 0xFF5E7348, 0xFF2D5C7F, 0xFFFFFFFF},
            {0xFFF2C6A0, 0xFFD99A6C, 0xFFA8683F, 0xFF6B3E26, 0xFFE07A5F, 0xFFC1121F, 0xFF3D405B}};

    private String farbe() {
        FarbFeld f = new FarbFeld(s);
        EditText hex = ui.eingabe(String.format("#%06X", s.lw.farbe & 0xFFFFFF), "#RRGGBB");
        f.setze(s.lw.farbe);
        f.c = (v, fertig) -> { s.farbe(v, fertig); hex.setText(String.format("#%06X", v & 0xFFFFFF)); };
        dazuMitte(f, s.breit() ? 320 : 250);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
        hex.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        hex.setOnEditorActionListener((v, a, e) -> {
            try { int c = Color.parseColor((v.getText().toString().startsWith("#") ? "" : "#") + v.getText()); f.setze(c); s.farbe(c, true); }
            catch (IllegalArgumentException x) { s.hinweis("Bitte sechs Stellen eingeben, zum Beispiel #1E6BFF"); }
            return false;
        });
        dazu(hex);
        if (!s.zuletzt.isEmpty()) { kopf("Zuletzt benutzt"); felder(s.zuletzt, f); }
        kopf("Paletten");
        for (int[] p : PALETTEN) { List<Integer> q = new ArrayList<>(); for (int x : p) q.add(x); felder(q, f); }
        return "Farbe";
    }

    private void dazuMitte(View v, int g) { LinearLayout.LayoutParams p = ui.lp(g, g); p.gravity = Gravity.CENTER_HORIZONTAL; p.bottomMargin = ui.px(10); l.addView(v, p); }

    private void felder(List<Integer> f, FarbFeld ziel) {
        View[] v = new View[f.size()];
        for (int i = 0; i < v.length; i++) {
            final int c = f.get(i);
            v[i] = new View(s);
            v[i].setMinimumHeight(ui.px(40));
            v[i].setBackground(new Ui.Schnitt(8 * ui.dp, 1.2f * ui.dp, new int[]{c}, new int[]{0xFF5B6FB8}));
            v[i].setContentDescription(String.format("Farbe #%06X", c & 0xFFFFFF));
            v[i].setOnClickListener(x -> { ziel.setze(c); ziel.c.farbe(c, true); });
        }
        dazu(ui.raster(7, v));
    }

    /** Achteckiger Farbtonring mit Feld fuer Saettigung und Helligkeit. */
    static final class FarbFeld extends View {
        interface C { void farbe(int f, boolean fertig); }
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
    private String ebenen() {
        final Doc d = s.d;
        dazu(ui.raster(2, ui.knopf("+ Pixel-Ebene", true, () -> { if (!s.voll()) { d.neueEbene(false); neu("ebene:neu"); } }), ui.knopf("+ Vektor-Ebene", false, () -> { if (!s.voll()) { d.neueEbene(true); neu("ebene:neu"); } })));
        for (int i = d.ebenen.size() - 1; i >= 0; i--) {
            final int k = i;
            final Layer e = d.ebenen.get(i);
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(i == d.aktiv)); z.setPadding(ui.px(e.schnitt ? 26 : 8), ui.px(5), ui.px(2), ui.px(5));
            ImageView v = new ImageView(s);
            v.setImageBitmap(Store.klein(e.bmp, 120)); v.setBackgroundColor(0xFFE9EDF8); v.setScaleType(ImageView.ScaleType.FIT_CENTER);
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
        pz.setContentDescription("Papierfarbe auf aktuelle Farbe setzen");
        pz.setOnClickListener(x -> ui.dialog("Papierfarbe", ui.text("Papier in der gerade gewählten Farbe einfärben oder wieder weiß machen?", 15, Ui.LEISE), "Aktuelle Farbe", () -> { d.struktur(() -> { d.papier = s.lw.farbe; d.papierAn = true; }); neu(""); }, "Abbrechen"));
        pz.addView(ui.icon(R.drawable.ic_redo, "Papier wieder weiß", () -> { d.struktur(() -> d.papier = -1); neu(""); }), ui.lp(46, 46));
        ImageView pa = ui.icon(d.papierAn ? R.drawable.ic_auge : R.drawable.ic_augezu, d.papierAn ? "Papier ausblenden" : "Papier einblenden", () -> { d.struktur(() -> d.papierAn = !d.papierAn); neu(""); });
        pz.addView(pa, ui.lp(46, 46));
        dazu(pz);

        final Layer e = d.akt();
        kopf(e.name);
        final float[] vor = {e.deckkraft};
        dazu(ui.regler("Deckkraft", 0, 1, e.deckkraft, false, Ui::proz, v -> { e.deckkraft = v; d.allesUngueltig(); s.lw.invalidate(); }));
        dazu(ui.knopf("Füllmethode: " + Layer.MODUS[e.modus], false, () -> modus(e)));
        dazu(ui.raster(6,
                ui.icon(R.drawable.ic_hoch, "Nach oben", () -> { d.schieben(1); neu(""); }), ui.icon(R.drawable.ic_runter, "Nach unten", () -> { d.schieben(-1); neu(""); }),
                ui.icon(R.drawable.ic_doppeln, "Duplizieren", () -> { if (!s.voll()) { d.doppeln(); neu(""); } }), ui.icon(R.drawable.ic_vereinen, "Mit Ebene darunter vereinen", () -> { if (!d.vereinen()) s.hinweis("Darunter liegt keine Ebene."); neu(""); }),
                ui.icon(R.drawable.ic_text, "Umbenennen", () -> { EditText t = ui.eingabe(e.name, "Name"); ui.dialog("Ebene benennen", t, "Übernehmen", () -> { String n = t.getText().toString().trim(); if (!n.isEmpty()) d.struktur(() -> e.name = n); neu(""); }, "Abbrechen"); }),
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
        for (int i = 0; i < 7; i++) { final int k = w[i]; v[i] = ui.wahl(n[i], s.lw.en.symmetrie == k, () -> { s.lw.en.symmetrie = k; s.lw.invalidate(); s.tafelNeu(); s.ereignis("symmetrie"); }); }
        dazu(ui.text("Spiegelt jeden Strich beim Malen.", 14, Ui.LEISE));
        dazu(ui.raster(2, v));
        kopf("Lineal");
        dazu(ui.text("Halte den Stift am Ende eines Strichs kurz still. Der Strich wird gerade und du kannst das Ende noch ziehen.", 14, Ui.LEISE));
        kopf("Eingabe");
        String[] f = {"Automatisch", "Nur Stift", "Auch Finger"};
        View[] z = new View[3];
        for (int i = 0; i < 3; i++) { final int k = i; z[i] = ui.wahl(f[i], s.pen.finger == k, () -> { s.pen.finger = k; s.pen.sichern(s); s.tafelNeu(); }); z[i].setPadding(0, 0, 0, 0); }
        dazu(ui.raster(3, z));
        dazu(ui.schalter("Handballen ignorieren", "Finger zählen nicht, solange der Stift nah ist", s.pen.ballen, x -> { s.pen.ballen = x; s.pen.sichern(s); }));
        dazu(ui.schalter("Linkshänder", "Werkzeuge rechts, Tafeln links", Pen.sp(s).getBoolean("linkshand", false), x -> { Pen.sp(s).edit().putBoolean("linkshand", x).apply(); s.lw.post(s::bauen); }));
        dazu(ui.knopf("Stift kalibrieren", true, () -> s.startActivity(new Intent(s, Kalibrierung.class))));
        return "Hilfen";
    }

    // ---------- Export ----------
    private static boolean papier = true;

    private String export() {
        dazu(ui.schalter("Papier mitspeichern", "Aus: Hintergrund bleibt durchsichtig", papier, v -> papier = v));
        dazu(ui.raster(2, ui.knopf("In die Galerie", true, () -> s.galerie(papier, false)), ui.knopf("Teilen", false, () -> s.galerie(papier, true))));
        kopf("Als Datei speichern");
        for (final Export.Fmt f : Export.Fmt.values()) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.feld(false)); z.setMinimumHeight(ui.px(54)); z.setPadding(ui.px(14), ui.px(6), ui.px(12), ui.px(6));
            z.addView(ui.titel(f.name, 16), ui.lp(64, -2));
            z.addView(ui.text(f.info, 13, Ui.LEISE), ui.lp(0, -2, 1));
            z.setContentDescription("Als " + f.name + " speichern. " + f.info);
            z.setOnClickListener(v -> s.exportieren(f, papier));
            dazu(z);
        }
        return "Speichern";
    }

    // ---------- Lernen ----------
    private String lernen() {
        dazu(ui.text("Jeder Kurs führt dich direkt auf der Leinwand. Er geht weiter, sobald du den Schritt gemacht hast.", 14, Ui.LEISE));
        for (int i = 0; i < Kurse.ALLE.length; i++) {
            final int k = i;
            dazu(Kurse.karte(s, ui, i, () -> { s.schliessen(); s.kurse.start(k); }));
        }
        kopf("Gesten");
        String[][] g = {{"1 Finger", "Verschieben, sobald ein Stift erkannt ist"}, {"2 Finger", "Verschieben, zoomen, drehen"}, {"2 Finger tippen", "Rückgängig"}, {"3 Finger tippen", "Wiederholen"}, {"Finger halten", "Pipette"}, {"Stift stillhalten", "Strich wird gerade"}};
        for (String[] x : g) { LinearLayout z = ui.zeile(); z.addView(ui.fett(x[0], 14, Ui.EIS), ui.lp(128, -2)); z.addView(ui.text(x[1], 14, Ui.LEISE), ui.lp(0, -2, 1)); dazu(z); }
        dazu(ui.knopf("Stift-Assistent öffnen", true, () -> s.startActivity(new Intent(s, Kalibrierung.class))));
        return "Lernen";
    }

    // ---------- Mehr ----------
    private String mehr() {
        dazu(ui.knopf("Bild einfügen", false, s::bildWaehlen));
        dazu(ui.knopf("Text einfügen", false, this::text));
        dazu(ui.knopf("Bild umbenennen", false, s::umbenennen));
        dazu(ui.knopf("Ansicht einpassen", false, () -> { s.lw.einpassen(); s.schliessen(); }));
        dazu(ui.knopf("Stift kalibrieren", false, () -> s.startActivity(new Intent(s, Kalibrierung.class))));
        dazu(ui.knopf("Idee oder Fehler melden", false, () -> Idee.zeigen(s, ui)));
        dazu(ui.text(s.d.w + " × " + s.d.h + " Pixel, " + s.d.ebenen.size() + " von " + s.d.maxEbenen() + " Ebenen", 13, Ui.LEISE));
        return "Mehr";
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

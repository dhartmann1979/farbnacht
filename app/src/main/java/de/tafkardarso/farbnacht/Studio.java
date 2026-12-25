package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;

/** Das Atelier: Leinwand, Werkzeuge und Tafeln. */
public final class Studio extends Activity implements CanvasView.Wirt, SpaceMouse.Ziel {
    Ui ui;
    Doc d;
    CanvasView lw;
    Pen pen;
    List<Brush> pinsel;
    FrameLayout wurzel, tafelRahmen, kontext, freiRahmen, leisteRahmen;
    LinearLayout kopf, leiste, schnell, regler;
    TextView titel, wGroesse, wDeck, nDeck, wZoom;
    private Druckfeld druckAnzeige;
    private int gebaut;
    boolean frei;
    int farbeAlt;
    ImageView bUndo, bRedo;
    View farbknopf;
    Ui.Bahn bGroesse, bDeck;
    Kurse kurse;
    String offen;
    private Runnable neuBauen;
    private boolean laedt;
    private Export.Fmt exFmt;
    private boolean exPapier = true;
    private Runnable spaeter;
    private final Map<String, View> marken = new HashMap<>();
    List<Integer> zuletzt = new ArrayList<>();
    private static final int BILD = 1, SPEICHERN = 2, DRIVE = 3, OEFFNEN = 4;
    private boolean driveDannZu;
    /** Wie es nach der Frage zu Drive weitergeht, sonst schliesst das Atelier. */
    private Runnable driveDanach;

    boolean breit() { Configuration c = getResources().getConfiguration(); return c.screenWidthDp >= 720 && c.screenHeightDp >= 480; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        pen = Pen.laden(this);
        pinsel = Brush.alle();
        SharedPreferences sp = Pen.sp(this);
        for (Brush x : pinsel) x.laden(sp);
        for (String s : sp.getString("farben", "").split(" ")) if (!s.isEmpty()) zuletzt.add((int) Long.parseLong(s, 16));
        lw = new CanvasView(this);
        lw.wirt = this; lw.pen = pen;
        lw.addOnLayoutChangeListener((v, l, t, r, u, a, x, y, z) -> v.post(this::zoomZeigen));
        lw.farbe = sp.getInt("farbe", 0xFF1E6BFF);
        lw.pinsel = finde(sp.getString("pinsel", "bleistift"));
        lw.letzter = lw.pinsel.malt() ? lw.pinsel : finde("bleistift");
        lw.radierer = finde("radierer");
        kurse = new Kurse(this);
        if (b != null && b.getString("exFmt") != null) { exFmt = Export.Fmt.valueOf(b.getString("exFmt")); exPapier = b.getBoolean("exPapier"); }
        driveDannZu = b != null && b.getBoolean("driveDannZu");
        bauen();
        final String id = b != null && b.getString("id") != null ? b.getString("id") : getIntent().getStringExtra("id");
        final int kurs = b == null ? getIntent().getIntExtra("kurs", -1) : -1;
        final Uri quelle = getIntent().getData();
        if (id != null || quelle != null) {
            laedt = true;
            Store.HG.execute(() -> {
                try {
                    Doc g = id != null ? Store.laden(Store.datei(this, id)) : ausUri(quelle);
                    g.id = id;
                    runOnUiThread(() -> { laedt = false; if (!isDestroyed()) setzen(g); });
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    runOnUiThread(() -> { laedt = false; if (isDestroyed()) return; ui.toast("Datei konnte nicht geöffnet werden: " + e.getMessage()); finish(); });
                }
            });
        } else {
            int w = Px.clamp(getIntent().getIntExtra("w", 2176), 16, 8000), h = Px.clamp(getIntent().getIntExtra("h", 1600), 16, 8000);
            Doc g = Doc.neu(w, h);
            g.titel = getIntent().getStringExtra("titel") == null ? "Ohne Titel" : getIntent().getStringExtra("titel");
            setzen(g);
            if (getIntent().hasExtra("wand")) { graffiti(true); wand(Px.clamp(getIntent().getIntExtra("wand", 0), 0, Graffiti.WAENDE.length - 1), true); }
            if (kurs >= 0) kurse.start(kurs);
        }
    }

    private Doc ausUri(Uri u) throws IOException {
        File t = new File(getCacheDir(), "import.tmp");
        try {
            try (InputStream i = getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(t)) {
                if (i == null) throw new IOException("Datei nicht lesbar");
                Strom.kopieren(i, o);
            }
            byte[] k = new byte[2];
            try (InputStream i = new FileInputStream(t)) { if (i.read(k) < 2) throw new IOException("Datei ist leer"); }
            if (k[0] == 'P' && k[1] == 'K') return Store.laden(t);
            Bitmap b = bild(ImageDecoder.createSource(t), 4096);
            Doc g = new Doc(b.getWidth(), b.getHeight());
            g.ebenen.add(new Layer("Bild", b));
            g.ebenen.add(new Layer("Ebene 1", Px.neu(g.w, g.h)));
            g.aktiv = 1;
            return g;
        } finally { t.delete(); }
    }

    static Bitmap bild(ImageDecoder.Source s, int max) throws IOException {
        Bitmap b = ImageDecoder.decodeBitmap(s, (de, info, q) -> {
            de.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); de.setMutableRequired(true);
            de.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            float f = Math.min(1, max / (float) Math.max(w, h));
            if (f < 1) de.setTargetSize(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)));
        });
        if (b.getConfig() != Bitmap.Config.ARGB_8888) b = b.copy(Bitmap.Config.ARGB_8888, true); // 16 Bit je Kanal
        b.setHasAlpha(true); // auf einer Ebene darf man radieren
        return b;
    }

    void setzen(Doc g) { d = g; lw.setze(g); titel.setText(g.titel); farbeAlt = lw.farbe; for (Dock k : dock) k.bauen(); zustand(); zoomZeigen(); if (spaeter != null) { Runnable r = spaeter; spaeter = null; r.run(); } }

    Brush finde(String id) { for (Brush b : pinsel) if (b.id.equals(id)) return b; return pinsel.get(6); }

    // ---------- Aufbau ----------
    /** Neue Farbwelt oder Groesse uebernehmen. */
    private void neuAussehen() { ui = new Ui(this); bauen(); }

    void bauen() {
        gebaut = Optik.stand;
        marken.clear(); kontextStand = null; dock.clear(); puck = null;
        if (lw.getParent() != null) ((ViewGroup) lw.getParent()).removeView(lw);
        FrameLayout aussen = new FrameLayout(this);
        if (Optik.umgebungsFarbe() == 0) ui.hintergrund(aussen); else aussen.setBackgroundColor(Optik.umgebungsFarbe());
        wurzel = new FrameLayout(this);
        aussen.addView(lw, new FrameLayout.LayoutParams(-1, -1));
        aussen.addView(wurzel, new FrameLayout.LayoutParams(-1, -1));
        final boolean br = breit(), links = Optik.linkshand;
        rand.clear();
        kopfBauen(br, hKopf());
        wurzel.addView(kopf, new FrameLayout.LayoutParams(-1, ui.px(hKopf()), Gravity.TOP));
        if (!leisteImKopf()) leisteBauen(links);
        werkzeuge();
        if (docks()) { docksBauen(links); offeneZeigen(); }
        reglerBauen(br, links);

        kontext = new FrameLayout(this);
        FrameLayout.LayoutParams k = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        int neben = docks() ? DOCK : 0;
        k.setMargins(ui.px(8 + (links ? neben : 0)), 0, ui.px(8 + (links ? 0 : neben)), ui.px(unten() + (Optik.stil == Optik.SKIZZE ? PUCK + 14 : br ? 14 : 8)));
        wurzel.addView(kontext, k);
        tafelRahmen = new FrameLayout(this);
        wurzel.addView(tafelRahmen, new FrameLayout.LayoutParams(-1, -1));
        freiRahmen = new FrameLayout(this);
        wurzel.addView(freiRahmen, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | (links ? Gravity.LEFT : Gravity.RIGHT)));
        kurse.anbringen();
        setContentView(aussen);
        ui.vollbild(wurzel, true);
        raender();
        lw.einpassen();
        pinselZeigen();
        kontextZeigen();
        if (d != null) zustand();
        if (offen != null) { String o = offen; offen = null; if (dock(o) == null) tafel(o); }
        if (frei) freieLeinwand(true);
        zoomZeigen();
    }

    // ---------- Masse der Bedienarten ----------
    private static final int DOCK = 320, PUCK = 78, REGLER = 50, PALETTE = 86;
    /** Alles, was ausser Kopf, Leiste und Reglern am Rand liegt. */
    private final List<View> rand = new ArrayList<>();

    private int hKopf() { return breit() ? 56 : 50; }
    /** Malwerkzeuge stehen oben im Kopf statt in einer eigenen Leiste. */
    private boolean leisteImKopf() { return Optik.stil == Optik.KLAR || Optik.stil == Optik.SKIZZE && breit(); }
    /** Am Handy bekommt das Skizzenbuch eine zweite Zeile unter dem Kopf. */
    private boolean zweiteZeile() { return Optik.stil == Optik.SKIZZE && !breit(); }
    private boolean leisteSenkrecht() { return breit() && (Optik.stil == Optik.EIGEN || Optik.stil == Optik.WERKSTATT); }
    private boolean leisteNamen() { return Optik.namen && !leisteImKopf() && !zweiteZeile(); }
    private boolean docks() { return Optik.stil == Optik.WERKSTATT && breit(); }
    private boolean palette() { return Optik.stil == Optik.SKIZZE && breit() && Optik.schnell; }
    private int bLeiste() { return leisteSenkrecht() ? leisteNamen() ? 72 : 60 : 0; }
    /** Hoehe aller Leisten am unteren Rand. */
    private int unten() { return leisteSenkrecht() || leisteImKopf() || zweiteZeile() ? 0 : (leisteNamen() ? 62 : 56) + (Optik.stil == Optik.DAUMEN ? REGLER : 0); }
    /** Unterkante der Leisten am oberen Rand, in Pixeln. */
    int oben() { return ui.px(hKopf() + (zweiteZeile() ? 46 : 0)); }

    /** Das Blatt liegt neben Werkzeugen und Reglern, nicht darunter. */
    private void raender() {
        boolean br = breit(), links = Optik.linkshand;
        int s = Optik.stil, seite = !br || frei || s == Optik.DAUMEN ? 0 : s == Optik.SKIZZE ? palette() ? PALETTE + 10 : 0 : bLeiste() + 72, drueben = docks() && !frei ? DOCK : 0;
        lw.randO = frei ? 0 : oben(); lw.randU = frei ? 0 : ui.px(unten() + (s == Optik.SKIZZE ? PUCK + 12 : 0));
        lw.randL = ui.px(links ? drueben : seite); lw.randR = ui.px(links ? seite : drueben);
    }

    private void leisteBauen(boolean links) {
        leiste = ui.spalte();
        leiste.setGravity(Gravity.CENTER);
        FrameLayout roller;
        FrameLayout.LayoutParams p;
        if (leisteSenkrecht()) {
            ScrollView v = new ScrollView(this); v.setVerticalScrollBarEnabled(false); v.setFillViewport(true); roller = v;
            leiste.setPadding(0, ui.px(6), 0, ui.px(6));
            v.addView(leiste, new FrameLayout.LayoutParams(-1, -2));
            p = new FrameLayout.LayoutParams(ui.px(bLeiste()), -1, links ? Gravity.RIGHT : Gravity.LEFT);
            p.topMargin = ui.px(hKopf());
        } else {
            roller = quer();
            p = new FrameLayout.LayoutParams(-1, ui.px(zweiteZeile() ? 46 : leisteNamen() ? 62 : 56), zweiteZeile() ? Gravity.TOP : Gravity.BOTTOM);
            if (zweiteZeile()) p.topMargin = ui.px(hKopf());
        }
        roller.setBackgroundColor(Ui.LEISTE); roller.setClickable(true);
        leisteRahmen = roller;
        wurzel.addView(roller, p);
    }

    /** Waagerechte Werkzeugleiste, die bei Platzmangel rollt. */
    private FrameLayout quer() {
        leiste = ui.spalte(); leiste.setGravity(Gravity.CENTER); leiste.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView h = new HorizontalScrollView(this); h.setHorizontalScrollBarEnabled(false); h.setFillViewport(true);
        h.addView(leiste, new FrameLayout.LayoutParams(-2, -1));
        return h;
    }

    private void kopfBauen(boolean br, int h) {
        kopf = ui.zeile();
        kopf.setPadding(ui.px(6), 0, ui.px(6), 0);
        kopf.setBackgroundColor(Ui.LEISTE);
        kopf.setClickable(true);
        int b = br ? 46 : 42;
        schnell = null; druckAnzeige = null;
        if (Optik.stil == Optik.KLAR) { kopfKlar(br, h); return; }
        if (Optik.stil == Optik.SKIZZE) { kopfSkizze(br, h); return; }
        kopf.addView(ui.icon(R.drawable.ic_zurueck, "Speichern und zur Galerie", this::onBackPressed), ui.lp(b, h));
        titelBauen(br);
        kopf.addView(titel, ui.rand(ui.lp(0, -1, 1), 4, 0, 8, 0));
        if (br) {
            // Was neben Titel und Knoepfen uebrig bleibt, teilen sich Lieblingspinsel und letzte Farben
            int platz = ui.breite() - 14 - 8 * b - 150 - (Optik.druck ? 118 : 0);
            nPinsel = Math.min(4, platz / 76); nFarben = Math.min(6, (platz - nPinsel * 76 - 12) / 34);
            if (Optik.schnell && nPinsel > 0) { schnell = ui.zeile(); kopf.addView(schnell, ui.lp(-2, -1)); schnellZeigen(); }
            if (Optik.druck) {
                druckAnzeige = new Druckfeld();
                druckAnzeige.setOnClickListener(v -> einstellungen("stift"));
                druckText();
                kopf.addView(druckAnzeige, ui.rand(ui.lp(108, 38), 6, 0, 4, 0));
            }
        }
        zurueckBauen();
        if (Optik.stil != Optik.DAUMEN) { kopf.addView(bUndo, ui.lp(b, h)); kopf.addView(bRedo, ui.lp(b, h)); }
        kopf.addView(marke("hilfen", ui.icon(R.drawable.ic_symmetrie, "Symmetrie und Lineal", () -> tafel("hilfen"))), ui.lp(b, h));
        if (br) kopf.addView(ui.icon(R.drawable.ic_vollbild, "Nur Leinwand", () -> freieLeinwand(true)), ui.lp(b, h));
        kopf.addView(marke("export", ui.icon(R.drawable.ic_export, "Speichern und teilen", () -> tafel("export"))), ui.lp(b, h));
        if (br) kopf.addView(ui.icon(R.drawable.ic_idee, "Idee oder Fehler melden", () -> Idee.zeigen(this, ui)), ui.lp(b, h));
        kopf.addView(marke("mehr", ui.icon(R.drawable.ic_mehr, "Menü", () -> tafel("mehr"))), ui.lp(b, h));
    }

    private void titelBauen(boolean br) {
        titel = ui.einzeilig(ui.titel(d == null ? "" : d.titel, br ? 18 : 15));
        titel.setGravity(Gravity.CENTER_VERTICAL);
        titel.setOnClickListener(v -> umbenennen());
    }

    private void zurueckBauen() {
        bUndo = ui.icon(R.drawable.ic_undo, "Rückgängig", () -> aktion(3));
        bRedo = ui.icon(R.drawable.ic_redo, "Wiederholen", () -> aktion(7));
        marke("undo", bUndo);
    }

    /** Links alles rund ums Bild, rechts alles zum Malen, dazwischen Ruhe. */
    private void kopfKlar(boolean br, int h) {
        int b = br ? 50 : Px.clamp((ui.breite() - 12) / 9, 36, 42);
        kopf.addView(ui.icon(R.drawable.ic_zurueck, "Speichern und zur Galerie", this::onBackPressed), ui.lp(b, h));
        kopf.addView(marke("mehr", ui.icon(R.drawable.ic_mehr, "Menü", () -> tafel("mehr"))), ui.lp(b, h));
        kopf.addView(marke("werkzeuge", ui.icon(R.drawable.ic_raster, "Alle Werkzeuge", () -> tafel("werkzeuge"))), ui.lp(b, h));
        if (br) kopf.addView(marke("hilfen", ui.icon(R.drawable.ic_symmetrie, "Symmetrie und Lineal", () -> tafel("hilfen"))), ui.lp(b, h));
        kopf.addView(marke("auswahl", ui.icon(R.drawable.ic_auswahl, "Auswahl", () -> nimm(CanvasView.Werkzeug.AUSWAHL))), ui.lp(b, h));
        if (br) kopf.addView(marke("trafo", ui.icon(R.drawable.ic_trafo, "Transformieren", () -> trafo(null, null))), ui.lp(b, h));
        titelBauen(br);
        titel.setGravity(Gravity.CENTER); titel.setTextColor(Ui.LEISE); ui.schrift(titel, 14);
        kopf.addView(titel, ui.lp(0, -1, 1));
        if (!br) titel.setVisibility(View.INVISIBLE);
        leiste = ui.zeile(); leisteRahmen = new FrameLayout(this);
        leisteRahmen.addView(leiste, new FrameLayout.LayoutParams(-2, -1));
        kopf.addView(leisteRahmen, ui.lp(-2, -1));
        zurueckBauen();
    }

    private void kopfSkizze(boolean br, int h) {
        int b = br ? 46 : 42;
        kopf.addView(ui.icon(R.drawable.ic_zurueck, "Speichern und zur Galerie", this::onBackPressed), ui.lp(b, h));
        titelBauen(br);
        boolean platz = ui.breite() >= 960;
        if (!br || platz) kopf.addView(titel, ui.rand(br ? ui.lp(130, -1) : ui.lp(0, -1, 1), 4, 0, 8, 0));
        zurueckBauen();
        kopf.addView(bUndo, ui.lp(b, h)); kopf.addView(bRedo, ui.lp(b, h));
        if (br) { leisteRahmen = quer(); kopf.addView(leisteRahmen, ui.lp(0, -1, 1)); }
        kopf.addView(marke("hilfen", ui.icon(R.drawable.ic_symmetrie, "Symmetrie und Lineal", () -> tafel("hilfen"))), ui.lp(b, h));
        if (br) kopf.addView(ui.icon(R.drawable.ic_vollbild, "Nur Leinwand", () -> freieLeinwand(true)), ui.lp(b, h));
        kopf.addView(marke("export", ui.icon(R.drawable.ic_export, "Speichern und teilen", () -> tafel("export"))), ui.lp(b, h));
        kopf.addView(marke("mehr", ui.icon(R.drawable.ic_mehr, "Menü", () -> tafel("mehr"))), ui.lp(b, h));
    }

    // ---------- Skizzenbuch: Palette und Pucks ----------
    private void skizzeBauen(boolean links) {
        if (palette()) {
            schnell = ui.spalte(); schnell.setGravity(Gravity.CENTER_HORIZONTAL);
            schnell.setBackground(ui.tafel()); schnell.setClickable(true); schnell.setPadding(0, ui.px(8), 0, ui.px(8));
            nFarben = 4; nPinsel = Px.clamp((ui.hoehe() - hKopf() - 230) / 48, 1, 8);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(PALETTE), -2, Gravity.CENTER_VERTICAL | (links ? Gravity.RIGHT : Gravity.LEFT));
            p.setMargins(ui.px(6), ui.px(hKopf() / 2f), ui.px(6), 0);
            wurzel.addView(schnell, p); rand.add(schnell);
            schnellZeigen();
        }
        LinearLayout z = ui.zeile();
        Puck g = new Puck(false), f = new Puck(true);
        g.setContentDescription("Pinselpuck: ziehen für Größe und Deckkraft, tippen für alle Pinsel");
        f.setContentDescription("Farbpuck: ziehen für Helligkeit und Sättigung, tippen für die Farbtafel");
        z.addView(marke("groesse", g), ui.lp(PUCK, PUCK)); z.addView(marke("farbe", f), ui.rand(ui.lp(PUCK, PUCK), 10, 0, 0, 0));
        farbknopf = f; puck = g;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = ui.px(8);
        wurzel.addView(z, p); rand.add(z);
    }

    private View puck;

    /** Runder Griff ueber dem Blatt. Die erste deutliche Richtung gilt bis zum Loslassen. */
    private final class Puck extends View {
        private final boolean farbe;
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] hsv = new float[3];
        private float x0, y0;
        private int richtung;

        Puck(boolean farbe) { super(Studio.this); this.farbe = farbe; setFocusable(true); setOnClickListener(v -> tafel(farbe ? "farbe" : "pinsel")); }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = x - 2 * ui.dp;
            q.setStyle(Paint.Style.FILL); q.setColor(Ui.LEISTE); c.drawCircle(x, y, r, q);
            if (farbe) { q.setColor(lw.farbe); c.drawCircle(x, y, r - 7 * ui.dp, q); }
            else {
                Brush b = lw.pinsel;
                q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(4 * ui.dp);
                float k = r - 4 * ui.dp;
                q.setColor(Ui.BAHN); c.drawCircle(x, y, k, q);
                q.setColor(Ui.EIS); c.drawArc(x - k, y - k, x + k, y + k, -90, 360 * staerke(), false, q);
                q.setStyle(Paint.Style.FILL); q.setColor(Ui.LEISE);
                c.drawCircle(x, y - 7 * ui.dp, (1.5f + 9 * (float) Math.sqrt(b.groesse / b.maxGroesse)) * ui.dp, q);
                q.setColor(Ui.TEXT); q.setTextAlign(Paint.Align.CENTER); q.setTextSize(12 * ui.dp); q.setTypeface(wGroesse.getTypeface());
                c.drawText(Math.round(b.groesse) + " px", x, y + 19 * ui.dp, q);
            }
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(1.4f * ui.dp); q.setColor(Ui.LINIE); c.drawCircle(x, y, r, q);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float dx = e.getX() - x0, dy = y0 - e.getY(), weg = 260 * ui.dp;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); richtung = 0; Color.colorToHSV(lw.farbe, hsv); return true;
                case MotionEvent.ACTION_MOVE:
                    if (richtung == 0) { if (Math.hypot(dx, dy) < 8 * ui.dp) return true; richtung = Math.abs(dy) > Math.abs(dx) ? 1 : 2; }
                    if (farbe) { int k = richtung == 1 ? 2 : 1; hsv[k] = Px.clamp(hsv[k] + (richtung == 1 ? dy : dx) / weg, 0, 1); farbe(Color.HSVToColor(hsv), false); }
                    else regeln(richtung == 1 ? dy / weg : 0, richtung == 2 ? dx / weg : 0, false);
                    x0 = e.getX(); y0 = e.getY();
                    return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    if (richtung == 0) { if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick(); }
                    else if (farbe) farbe(lw.farbe, true);
                    else regeln(0, 0, true);
            }
            return true;
        }
        private void farbe(int f, boolean fertig) { Studio.this.farbe(f, fertig); }
    }

    // ---------- Werkstatt: feste Tafeln neben dem Blatt ----------
    private final class Dock {
        final String n; final LinearLayout kasten = ui.spalte(), in = ui.spalte(); final View rolle = ui.rolle(in); final ImageView pfeil;
        Tafeln t; boolean auf; int farbe;
        Dock(String n, String titel) {
            this.n = n; auf = Pen.sp(Studio.this).getBoolean("dock." + n, true);
            LinearLayout k = ui.zeile();
            k.setPadding(ui.px(12), 0, ui.px(4), 0);
            k.addView(ui.fett(titel, 15, Ui.TEXT), ui.lp(0, -2, 1));
            pfeil = new ImageView(Studio.this); pfeil.setScaleType(ImageView.ScaleType.CENTER); pfeil.setColorFilter(Ui.LEISE);
            k.addView(pfeil, ui.lp(44, 40));
            ui.klick(k, () -> setze(!auf));
            k.setContentDescription(titel + " ein- oder ausklappen");
            kasten.addView(k); kasten.addView(rolle, ui.lp(-1, 0, 1));
            rolle.setPadding(ui.px(10), 0, ui.px(10), 0);
        }
        void setze(boolean an) { auf = an; Pen.sp(Studio.this).edit().putBoolean("dock." + n, an).apply(); zeigen(); offeneZeigen(); }
        void zeigen() {
            pfeil.setImageResource(auf ? R.drawable.ic_runter : R.drawable.ic_vor);
            rolle.setVisibility(auf ? View.VISIBLE : View.GONE);
            kasten.setLayoutParams(auf ? ui.lp(-1, 0, n.equals("farbe") ? 1.1f : 1) : ui.lp(-1, -2));
            if (auf) bauen(); else { in.removeAllViews(); t = null; }
        }
        void bauen() { if (d == null || !auf) return; in.removeAllViews(); farbe = lw.farbe; t = new Tafeln(Studio.this, in, true); t.bau(n); }
    }

    private final List<Dock> dock = new ArrayList<>();

    private Dock dock(String n) { for (Dock k : dock) if (k.n.equals(n)) return k; return null; }

    private void docksBauen(boolean links) {
        LinearLayout s = ui.spalte();
        s.setBackgroundColor(Ui.LEISTE); s.setClickable(true);
        if (d != null) farbeAlt = lw.farbe;
        for (String[] x : new String[][]{{"farbe", "Farbe"}, {"ebenen", "Ebenen"}}) {
            Dock k = new Dock(x[0], x[1]);
            dock.add(k); s.addView(k.kasten); k.zeigen();
            if (dock.size() == 1) { View t = new View(this); t.setBackgroundColor(Ui.LINIE); s.addView(t, ui.lp(-1, 1)); }
        }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(DOCK), -1, links ? Gravity.LEFT : Gravity.RIGHT);
        p.topMargin = ui.px(hKopf());
        wurzel.addView(s, p); rand.add(s);
    }

    /** Zeigt den Druck als Zahl und als Balken. */
    private final class Druckfeld extends TextView {
        private final Paint q = new Paint();
        float wert;
        Druckfeld() {
            super(Studio.this);
            setTypeface(ui.fett("", 1, 0).getTypeface()); ui.schrift(this, 12); setTextColor(Ui.LEISE); setGravity(Gravity.CENTER); setSingleLine(true);
            setBackground(ui.feld(false));
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float h = 3 * ui.dp, r = 10 * ui.dp, w = getWidth() - 2 * r, y = getHeight() - 6 * ui.dp;
            q.setColor(Ui.BAHN); c.drawRect(r, y, r + w, y + h, q);
            q.setColor(Ui.EIS); c.drawRect(r, y, r + w * wert, y + h, q);
        }
    }

    // ---------- Schnellzugriff ----------
    private int nPinsel, nFarben;

    List<String> favoriten() { return new ArrayList<>(Arrays.asList(Pen.sp(this).getString("favoriten", "bleistift tusche aqua_nass oel_satt").split(" "))); }

    boolean favorit(Brush b) { return favoriten().contains(b.id); }

    void favoritUm(Brush b) {
        List<String> f = favoriten();
        if (!f.remove(b.id)) f.add(b.id);
        f.remove("");
        Pen.sp(this).edit().putString("favoriten", String.join(" ", f)).apply();
        schnellZeigen();
    }

    /** Lieblingspinsel und letzte Farben im Kopf. Der aktuelle Pinsel ist immer dabei. */
    void schnellZeigen() {
        if (schnell == null) return;
        schnell.removeAllViews();
        List<Brush> l = new ArrayList<>();
        if (graffiti()) { for (Brush b : pinsel) if (b.gruppe.equals(Graffiti.GRUPPE)) l.add(b); }
        else for (String s : favoriten()) for (Brush b : pinsel) if (b.id.equals(s)) l.add(b);
        if (palette()) for (String x : new String[]{"tusche", "marker", "airbrush", "kohle", "gouache", "feder", "kreide"}) if (!graffiti() && !l.contains(finde(x))) l.add(finde(x));
        while (l.size() > nPinsel) l.remove(l.size() - 1);
        if (!l.contains(lw.letzter)) { if (l.size() >= nPinsel) l.remove(l.size() - 1); l.add(0, lw.letzter); }
        for (final Brush b : l) {
            boolean an = b == lw.pinsel && lw.werkzeug == CanvasView.Werkzeug.PINSEL;
            LinearLayout k = ui.spalte();
            k.setGravity(Gravity.CENTER); k.setPadding(ui.px(3), ui.px(2), ui.px(3), ui.px(2));
            k.setBackground(an ? ui.feld(true) : ui.iconGrund());
            ImageView v = new ImageView(this); probeZeigen(v, b);
            k.addView(v, ui.lp(-1, 22));
            TextView t = ui.einzeilig(ui.text(b.name, 10, an ? Ui.TEXT : Ui.LEISE));
            k.addView(t, ui.lp(-2, -2));
            k.setContentDescription("Pinsel " + b.name); k.setSelected(an);
            ui.klick(k, () -> { waehle(b); tafelNeu(); });
            schnell.addView(k, ui.rand(ui.lp(74, 46), 1, 0, 1, 0));
        }
        if (nFarben < 1) return;
        View tr = new View(this); tr.setBackgroundColor(Ui.LINIE); schnell.addView(tr, palette() ? ui.rand(ui.lp(50, 1), 0, 5, 0, 5) : ui.rand(ui.lp(1, 28), 5, 0, 5, 0));
        List<Integer> f = new ArrayList<>(zuletzt);
        for (int x : graffiti() ? new int[]{0xFFFF3D94, 0xFF38BDF8, 0xFFFFE14A, 0xFFA3E635, 0xFFF7F7F2, 0xFF111216} : new int[]{0xFF1D1B1A, 0xFF1E6BFF, 0xFFC1121F, 0xFFE9C46A, 0xFF5E7348, 0xFFF4F8FF}) if (f.size() < nFarben && !f.contains(x)) f.add(x);
        for (int i = 0; i < Math.min(nFarben, f.size()); i++) {
            final int c = f.get(i);
            FrameLayout r = new FrameLayout(this);
            View v = new View(this); v.setBackground(new Ui.Schnitt(6 * ui.dp, (c == lw.farbe ? 2 : 1) * ui.dp, new int[]{c}, new int[]{c == lw.farbe ? Ui.EIS : Ui.LINIE}));
            r.addView(v, new FrameLayout.LayoutParams(ui.px(25), ui.px(25), Gravity.CENTER));
            r.setContentDescription(String.format("Farbe #%06X", c & 0xFFFFFF));
            ui.klick(r, () -> { lw.farbe = c; farbeMerken(); farbknopf.invalidate(); schnellZeigen(); tafelNeu(); ereignis("farbe"); });
            schnell.addView(r, palette() ? ui.lp(60, 36) : ui.lp(34, 46));
        }
    }

    private void farbeMerken() { Pen.sp(this).edit().putInt("farbe", lw.farbe).apply(); }

    // ---------- Regler in Reichweite der freien Hand ----------
    private void reglerBauen(boolean br, boolean links) {
        final int stil = Optik.stil;
        final boolean quer = stil == Optik.DAUMEN;
        LinearLayout sl = quer ? ui.zeile() : ui.spalte();
        regler = sl;
        sl.setClickable(true);
        bGroesse = new Ui.Bahn(this, !quer, 1, 300, 20, true, ui.dp); bGroesse.setContentDescription("Pinselgröße");
        bDeck = new Ui.Bahn(this, !quer, .02f, 1, 1, false, ui.dp); bDeck.setContentDescription("Deckkraft oder Farbmenge");
        nDeck = ui.text("", 10.5f, Ui.LEISE); wGroesse = ui.fett("", 12.5f, Ui.TEXT); wDeck = ui.fett("", 12.5f, Ui.TEXT);
        wZoom = null;
        marke("groesse", bGroesse);
        if (stil == Optik.SKIZZE) skizzeBauen(links); // die Pucks ersetzen die Regler
        else if (quer) {
            sl.setBackgroundColor(Ui.LEISTE); sl.setPadding(ui.px(4), 0, ui.px(4), 0);
            sl.addView(bUndo, ui.lp(40, -1));
            sl.addView(wertfeld(ui.text("Größe", 10.5f, Ui.LEISE), wGroesse), ui.lp(48, -2)); sl.addView(bGroesse, ui.lp(0, 44, 1));
            sl.addView(wertfeld(nDeck, wDeck), ui.rand(ui.lp(48, -2), 2, 0, 0, 0)); sl.addView(bDeck, ui.lp(0, 44, 1));
            sl.addView(bRedo, ui.lp(40, -1));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, ui.px(REGLER), Gravity.BOTTOM);
            p.bottomMargin = ui.px(unten() - REGLER);
            wurzel.addView(sl, p);
        } else {
            boolean klar = stil == Optik.KLAR;
            sl.setGravity(Gravity.CENTER_HORIZONTAL); sl.setBackground(ui.tafel()); sl.setPadding(0, ui.px(10), 0, ui.px(6));
            int hoehe = Px.clamp((ui.hoehe() - (br ? klar ? 340 : 330 : 390)) / 2, 60, 200);
            sl.addView(ui.text("Größe", 10.5f, Ui.LEISE), ui.lp(-2, -2)); sl.addView(wGroesse, ui.lp(-2, -2));
            sl.addView(bGroesse, ui.lp(48, hoehe));
            if (klar) sl.addView(marke("pipette", ui.icon(R.drawable.ic_pipette, "Pipette", () -> nimm(CanvasView.Werkzeug.PIPETTE))), ui.lp(48, 44));
            sl.addView(nDeck, ui.rand(ui.lp(-2, -2), 0, klar ? 2 : 10, 0, 0)); sl.addView(wDeck, ui.lp(-2, -2));
            sl.addView(bDeck, ui.lp(48, hoehe));
            if (klar) { sl.addView(bUndo, ui.lp(48, 42)); sl.addView(bRedo, ui.lp(48, 42)); }
            else if (br) {
                View tr = new View(this); tr.setBackgroundColor(Ui.LINIE); sl.addView(tr, ui.rand(ui.lp(36, 1), 0, 6, 0, 2));
                wZoom = ui.fett("", 12.5f, Ui.LEISE); wZoom.setGravity(Gravity.CENTER);
                wZoom.setBackground(ui.iconGrund()); wZoom.setTooltipText("Ansicht einpassen");
                ui.klick(wZoom, () -> { lw.einpassen(); zoomZeigen(); });
                sl.addView(wZoom, ui.lp(54, 40));
            }
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(60), -2, Gravity.CENTER_VERTICAL | (links ? Gravity.RIGHT : Gravity.LEFT));
            int m = ui.px(bLeiste() + 6);
            if (links) p.rightMargin = m; else p.leftMargin = m;
            p.topMargin = ui.px(br || klar ? 28 : 0);
            wurzel.addView(sl, p);
        }
        bGroesse.c = v -> { lw.pinsel.groesse = v; lw.zeigeGroesse(true); werteZeigen(); };
        bGroesse.fertig = () -> { lw.zeigeGroesse(false); lw.pinsel.sichern(Pen.sp(this)); ereignis("groesse"); };
        bDeck.c = v -> { staerke(v); werteZeigen(); };
        bDeck.fertig = () -> lw.pinsel.sichern(Pen.sp(this));
    }

    private View wertfeld(TextView n, TextView w) {
        LinearLayout s = ui.spalte();
        s.setGravity(Gravity.CENTER); s.addView(ui.einzeilig(n), ui.lp(-2, -2)); s.addView(ui.einzeilig(w), ui.lp(-2, -2));
        return s;
    }

    /** Relativ stellen, vom Puck und mit drei Fingern. Ein Viertel des Weges verdoppelt die Groesse. */
    @Override public void regeln(float hoch, float rechts, boolean fertig) {
        Brush b = lw.pinsel;
        if (hoch != 0) { b.groesse = Px.clamp(b.groesse * (float) Math.pow(16, hoch), 1, b.maxGroesse); lw.zeigeGroesse(true); }
        if (rechts != 0) staerke(Px.clamp(staerke() + rechts, .02f, 1));
        if (fertig) { lw.zeigeGroesse(false); b.sichern(Pen.sp(this)); ereignis("groesse"); }
        pinselZeigen();
    }

    void zoomZeigen() {
        if (wZoom == null) return;
        int z = Math.round(lw.zoom() * 100);
        wZoom.setText(z + " %"); wZoom.setContentDescription("Zoom " + z + " Prozent, Ansicht einpassen");
    }

    private static boolean ueberFluss(Brush b) { return b.art == Brush.Art.AQUARELL || b.art == Brush.Art.OEL || b.art == Brush.Art.WISCH; }

    private float staerke() { return ueberFluss(lw.pinsel) ? lw.pinsel.fluss : lw.pinsel.deck; }

    private void staerke(float v) { Brush b = lw.pinsel; if (ueberFluss(b)) b.fluss = v; else b.deck = v; }

    // ---------- Nur Leinwand ----------
    /** Blendet alles ausser dem Blatt aus. Zurueck geht es mit dem Knopf, der Zurueck-Taste oder vier Fingern. */
    void freieLeinwand(boolean an) {
        frei = an;
        if (an) schliessen();
        int v = an ? View.GONE : View.VISIBLE;
        kopf.setVisibility(v); leisteRahmen.setVisibility(v); regler.setVisibility(v); kontext.setVisibility(v);
        for (View x : rand) x.setVisibility(v);
        freiRahmen.removeAllViews();
        if (an) {
            LinearLayout z = ui.zeile();
            z.setBackground(ui.tafel()); z.setAlpha(.82f);
            z.addView(ui.icon(R.drawable.ic_undo, "Rückgängig", () -> aktion(3)), ui.lp(46, 46));
            z.addView(ui.icon(R.drawable.ic_zu, "Werkzeuge wieder zeigen", () -> freieLeinwand(false)), ui.lp(46, 46));
            freiRahmen.addView(z, new FrameLayout.LayoutParams(-2, -2));
            freiRahmen.setPadding(ui.px(10), ui.px(10), ui.px(10), 0);
        }
        raender();
        lw.einpassen(); zoomZeigen();
    }

    View marke(String n, View v) { marken.put(n, v); return v; }
    /** Fehlt ein Knopf in dieser Bedienart, fuehrt das Menue dorthin. */
    View marke(String n) { View v = marken.get(n); return v != null || n.isEmpty() ? v : marken.get(n.equals("trafo") && hat("werkzeuge") ? "werkzeuge" : "mehr"); }
    boolean hat(String n) { return marken.containsKey(n); }

    void einstellungen(String seite) { startActivity(new Intent(this, Einstellungen.class).putExtra("seite", seite)); }

    private void werkzeuge() {
        CanvasView.Werkzeug w = lw.werkzeug;
        final boolean dose = graffiti();
        String g = lw.pinsel.gruppe, stand = dose + " " + w + (w == CanvasView.Werkzeug.PINSEL ? lw.pinsel.malt() ? "malt" : g : "");
        // Hebt die Leiste schon das Richtige hervor, bleibt sie stehen
        if (leiste.getChildCount() > 0 && stand.equals(leiste.getTag())) { if (farbknopf != null) farbknopf.invalidate(); return; }
        leiste.setTag(stand);
        leiste.removeAllViews();
        boolean p = w == CanvasView.Werkzeug.PINSEL;
        werk("pinsel", dose ? R.drawable.ic_dose : R.drawable.ic_pinsel, dose ? "Dose" : "Pinsel", null, p && lw.pinsel.malt(), () -> {
            if (lw.werkzeug == CanvasView.Werkzeug.PINSEL && lw.pinsel.malt()) tafel(dose ? "graffiti" : "pinsel");
            else waehle(lw.letzter);
        });
        werk("radierer", R.drawable.ic_radierer, "Radierer", null, p && g.equals("Radierer"), () -> { if (lw.pinsel.gruppe.equals("Radierer") && lw.werkzeug == CanvasView.Werkzeug.PINSEL) tafel("pinsel"); else waehle(lw.radierer); });
        final boolean daumen = Optik.stil == Optik.DAUMEN; // Farbe und Ebenen duerfen am Handy nicht hinter dem Rand liegen
        if (daumen) { farbknopfBauen(); werkEbenen(); trenner(); }
        werk("wischer", R.drawable.ic_wischer, "Wischer", null, p && g.equals("Wischer"), () -> { if (lw.pinsel.gruppe.equals("Wischer") && lw.werkzeug == CanvasView.Werkzeug.PINSEL) tafel("pinsel"); else waehle(finde("wischer")); });
        boolean klar = Optik.stil == Optik.KLAR, skizze = Optik.stil == Optik.SKIZZE;
        if (!klar) {
            werk("fuellen", R.drawable.ic_fuellen, "Füllen", null, w == CanvasView.Werkzeug.FUELLEN, () -> nimm(CanvasView.Werkzeug.FUELLEN));
            trenner();
            if (zweiteZeile()) werkEbenen();
            werk("form", R.drawable.ic_form, "Formen", null, w == CanvasView.Werkzeug.FORM, () -> nimm(CanvasView.Werkzeug.FORM));
            werk("auswahl", R.drawable.ic_auswahl, "Auswahl", null, w == CanvasView.Werkzeug.AUSWAHL, () -> nimm(CanvasView.Werkzeug.AUSWAHL));
            werk("trafo", R.drawable.ic_trafo, "Transformieren", "Transform.", w == CanvasView.Werkzeug.TRAFO, () -> trafo(null, null));
            trenner();
            werk("pipette", R.drawable.ic_pipette, "Pipette", null, w == CanvasView.Werkzeug.PIPETTE, () -> nimm(CanvasView.Werkzeug.PIPETTE));
            werk("hand", R.drawable.ic_hand, "Hand", null, w == CanvasView.Werkzeug.HAND, () -> nimm(CanvasView.Werkzeug.HAND));
            if (!daumen && !zweiteZeile()) trenner();
        }
        if (klar || skizze && breit()) werkEbenen();
        if (!skizze && !daumen) farbknopfBauen(); // im Skizzenbuch zeigt der Puck die Farbe
        if (!klar && !skizze && !daumen) werkEbenen();
        offeneZeigen();
    }

    private void werkEbenen() { werk("ebenen", R.drawable.ic_ebenen, "Ebenen", null, false, () -> tafel("ebenen")); }

    private void farbknopfBauen() {
        farbknopf = new View(this) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cy, 17 * ui.dp) - 2 * ui.dp, e = r * .55f;
                Path z = new Path();
                if (Optik.ecken > 0) Ui.schnitt(z, cx - r, cy - r, cx + r, cy + r, r * .7f);
                else { z.moveTo(cx - r + e, cy - r); z.lineTo(cx + r - e, cy - r); z.lineTo(cx + r, cy - r + e); z.lineTo(cx + r, cy + r - e); z.lineTo(cx + r - e, cy + r); z.lineTo(cx - r + e, cy + r); z.lineTo(cx - r, cy + r - e); z.lineTo(cx - r, cy - r + e); z.close(); }
                q.setStyle(Paint.Style.FILL); q.setColor(lw.farbe); c.drawPath(z, q);
                q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(2.2f * ui.dp); q.setColor(Ui.TEXT); c.drawPath(z, q);
            }
        };
        werk("farbe", farbknopf, "Farbe", "Farbe wählen", false, () -> tafel("farbe"));
    }

    private void trenner() {
        View t = new View(this); t.setBackgroundColor(Ui.mix(Ui.TAFEL, Ui.LINIE, .6f));
        leiste.addView(t, leisteSenkrecht() ? ui.rand(ui.lp(34, 1), 0, 4, 0, 4) : ui.rand(ui.lp(1, 30), 3, 0, 3, 0));
    }

    private void werk(String n, int res, String s, String kurz, boolean an, Runnable r) {
        ImageView v = new ImageView(this);
        v.setImageResource(res); v.setScaleType(ImageView.ScaleType.CENTER); v.setColorFilter(an ? Ui.EIS : Ui.TEXT);
        werk(n, v, kurz == null ? s : kurz, s, an, r);
    }

    private void werk(String n, View bild, String name, String hinweis, boolean an, Runnable r) {
        boolean br = leisteSenkrecht(), namen = leisteNamen();
        LinearLayout k = ui.spalte();
        k.setGravity(Gravity.CENTER);
        k.setBackground(an ? ui.feld(true) : ui.iconGrund()); k.setSelected(an);
        k.setContentDescription(hinweis); k.setTooltipText(hinweis);
        ui.klick(k, r);
        int h = br ? Px.clamp((ui.hoehe() - 56 - 12 - 27 - 22) / 11, 40, namen ? 58 : 54) : -1;
        boolean text = namen && (!br || h >= 46);
        k.addView(bild, ui.lp(-1, text ? 26 : 34));
        if (text) { TextView t = ui.einzeilig(ui.text(name, 10.5f, an ? Ui.TEXT : Ui.LEISE)); t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); k.addView(t, ui.lp(-2, -2)); }
        leiste.addView(marke(n, k), ui.rand(ui.lp(br ? namen ? 66 : 50 : namen ? 62 : Optik.stil == Optik.KLAR && !breit() ? Px.clamp((ui.breite() - 12) / 9, 36, 42) - 2 : 46, h), 1, 1, 1, 1));
    }

    private void hervor(String n, boolean an) { View v = marken.get(n); if (v == null) return; v.setBackground(an ? ui.feld(true) : ui.iconGrund()); v.setSelected(an); }

    /** Hebt den Knopf der offenen Tafel hervor. */
    private void offeneZeigen() {
        CanvasView.Werkzeug w = lw.werkzeug;
        for (String n : new String[]{"farbe", "ebenen", "hilfen", "export", "mehr"}) { View v = marken.get(n); if (v != null && !(v instanceof Puck)) v.setBackground(n.equals(offen) || dock(n) != null && dock(n).auf ? ui.feld(true) : ui.iconGrund()); }
        if (Optik.stil != Optik.KLAR) return;
        hervor("auswahl", w == CanvasView.Werkzeug.AUSWAHL); hervor("trafo", w == CanvasView.Werkzeug.TRAFO); hervor("pipette", w == CanvasView.Werkzeug.PIPETTE);
        hervor("werkzeuge", "werkzeuge".equals(offen) || w == CanvasView.Werkzeug.FUELLEN || w == CanvasView.Werkzeug.FORM || w == CanvasView.Werkzeug.HAND);
    }

    void nimm(CanvasView.Werkzeug w) {
        if (lw.trafo != null) { lw.trafo.anwenden(); zustand(); }
        if (w != CanvasView.Werkzeug.PINSEL && d != null) { d.trocknen(); lw.invalidate(); }
        lw.werkzeug = w;
        werkzeuge(); kontextZeigen(); schnellZeigen();
        ereignis("werkzeug:" + w.name().toLowerCase(Locale.ROOT));
    }

    void waehle(Brush b) {
        if (b.malt()) { if (!b.gruppe.equals(Graffiti.GRUPPE)) ohneDose = b.id; lw.letzter = b; }
        if (b.gruppe.equals("Radierer")) lw.radierer = b;
        lw.pinsel = b;
        Pen.sp(this).edit().putString("pinsel", b.id).apply();
        nimm(CanvasView.Werkzeug.PINSEL);
        pinselZeigen();
        ereignis("pinsel:" + b.id); ereignis("pinselart:" + b.art.name().toLowerCase(Locale.ROOT));
    }

    // ---------- Graffiti ----------
    private String ohneDose = "bleistift";
    private boolean wandLaeuft;

    /** Der Graffiti-Modus ist an, solange eine Dose in der Hand liegt. */
    boolean graffiti() { return lw.letzter.gruppe.equals(Graffiti.GRUPPE); }

    void graffiti(boolean an) { if (an != graffiti()) waehle(finde(an ? "g_standard" : ohneDose)); }

    private static boolean istWand(Layer l) { return l.name.equals(Graffiti.WAND) || l.name.equals(Graffiti.STRUKTUR); }

    boolean hatWand() { for (Layer l : d.ebenen) if (istWand(l)) return true; return false; }

    /** Legt die Wand unter das Bild und ihre Struktur darueber, -1 nimmt beides weg. Anfang: gehoert zum neuen, noch leeren Bild. */
    void wand(int art, boolean anfang) {
        if (d == null || wandLaeuft) return;
        if (art < 0) { if (hatWand()) wandSetzen(null, false); return; }
        if (!hatWand() && !lw.platz(2)) return;
        wandLaeuft = true;
        final Doc g = d;
        ui.toast("Wand wird gebaut …");
        Store.HG.execute(() -> {
            Graffiti.Wand w = null;
            try { w = Graffiti.bauen(art, g.w, g.h); } catch (OutOfMemoryError e) { System.gc(); }
            final Graffiti.Wand f = w;
            runOnUiThread(() -> {
                wandLaeuft = false;
                if (isDestroyed() || d != g) return;
                if (f == null) hinweis("Für eine Wand in dieser Bildgröße reicht der Speicher nicht."); else wandSetzen(f, anfang);
            });
        });
    }

    private void wandSetzen(Graffiti.Wand w, boolean anfang) {
        lw.abbruch();
        if (lw.trafo != null) { lw.trafo.anwenden(); waehle(lw.pinsel); }
        final boolean leer = anfang && d.rueck.isEmpty() && d.laeufer == null;
        d.struktur(() -> {
            Layer a = d.akt();
            List<Layer> l = new ArrayList<>();
            for (Layer x : d.ebenen) if (!istWand(x)) l.add(x);
            if (l.isEmpty()) l.add(new Layer("Ebene 1", Px.neu(d.w, d.h)));
            if (!l.contains(a)) a = l.get(l.size() - 1);
            if (w != null) { l.add(0, new Layer(Graffiti.WAND, w.farbe)); l.add(new Layer(Graffiti.STRUKTUR, w.struktur)); }
            d.ebenen = l; d.aktiv = l.indexOf(a);
        });
        // Eine Wand allein ist noch kein Bild, das gesichert werden muesste
        if (leer) { d.rueck.clear(); d.geaendert = false; }
        lw.invalidate(); zustand(); if (!"ebenen".equals(offen)) tafelNeu();
        ereignis(w == null ? "wand:ohne" : "wand:neu");
    }

    void pinselZeigen() {
        Brush b = lw.pinsel;
        bGroesse.max = b.maxGroesse;
        bGroesse.setze(b.groesse);
        bDeck.setze(ueberFluss(b) ? b.fluss : b.deck);
        nDeck.setText(b.art == Brush.Art.AQUARELL ? "Pigment" : b.art == Brush.Art.OEL ? "Auftrag" : b.art == Brush.Art.WISCH ? "Stärke" : "Deckkraft");
        werteZeigen();
    }

    private void werteZeigen() { wGroesse.setText(Math.round(lw.pinsel.groesse) + " px"); wDeck.setText(Ui.proz(staerke())); if (puck != null) puck.invalidate(); }

    // ---------- Kontextleiste ----------
    /** Wofuer die Kontextleiste gerade gebaut ist. Nach jedem Strich wird gefragt, neu gebaut nur bei einer Aenderung. */
    private String kontextStand;

    void kontextZeigen() {
        boolean auswahl = d != null && d.selPfad != null;
        String stand = lw.trafo != null ? "trafo" : lw.werkzeug + " " + lw.form + " " + lw.auswahlForm + " " + auswahl;
        if (stand.equals(kontextStand)) return;
        kontextStand = stand;
        kontext.removeAllViews();
        LinearLayout z = ui.zeile();
        z.setBackground(ui.tafel()); z.setClickable(true); z.setPadding(ui.px(8), ui.px(6), ui.px(8), ui.px(6));
        if (lw.trafo != null) {
            z.addView(ui.icon(R.drawable.ic_spiegelh, "Waagerecht spiegeln", () -> { lw.trafo.sx *= -1; lw.invalidate(); }), ui.lp(46, 46));
            z.addView(ui.icon(R.drawable.ic_spiegelv, "Senkrecht spiegeln", () -> { lw.trafo.sy *= -1; lw.invalidate(); }), ui.lp(46, 46));
            z.addView(ui.knopf("Abbrechen", false, () -> { lw.trafo.verwerfen(); waehle(lw.pinsel); zustand(); }), ui.rand(ui.lp(-2, 46), 6, 0, 6, 0));
            z.addView(ui.knopf("Übernehmen", true, () -> { lw.trafo.anwenden(); waehle(lw.pinsel); zustand(); ereignis("trafo:fertig"); }), ui.lp(-2, 46));
        } else if (lw.werkzeug == CanvasView.Werkzeug.FORM) {
            formen(z, 3, lw.form, f -> lw.form = f, CanvasView.Form.LINIE, CanvasView.Form.RECHTECK, CanvasView.Form.ELLIPSE);
        } else if (lw.werkzeug == CanvasView.Werkzeug.FUELLEN) {
            z.addView(ui.regler("Toleranz", 0, 120, lw.toleranz, false, v -> "" + Math.round(v), v -> lw.toleranz = Math.round(v)), ui.rand(ui.lp(230, -2), 10, 0, 10, 0));
        } else if (lw.werkzeug == CanvasView.Werkzeug.AUSWAHL) {
            formen(z, 2, lw.auswahlForm, f -> lw.auswahlForm = f, CanvasView.Form.LASSO, CanvasView.Form.RECHTECK, CanvasView.Form.ELLIPSE);
            if (auswahl) {
                z.addView(ui.knopf("Umkehren", false, () -> { d.auswahlUmkehren(); zustand(); lw.invalidate(); }), ui.rand(ui.lp(-2, 46), 2, 0, 2, 0));
                z.addView(ui.icon(R.drawable.ic_doppeln, "Auf neue Ebene kopieren", this::auswahlKopieren), ui.lp(46, 46));
                z.addView(ui.icon(R.drawable.ic_loeschen, "Inhalt löschen", () -> { if (d.akt().vec != null) hinweis("Bei Vektor-Ebenen lösche Striche mit dem Radierer."); else { d.leeren(); zustand(); lw.invalidate(); } }), ui.lp(46, 46));
                z.addView(ui.icon(R.drawable.ic_zu, "Auswahl aufheben", this::auswahlWeg), ui.lp(46, 46));
            }
        } else if (auswahl) {
            z.addView(ui.text("Auswahl aktiv", 14, Ui.LEISE), ui.rand(ui.lp(-2, -2), 10, 0, 6, 0));
            z.addView(ui.knopf("Aufheben", false, this::auswahlWeg), ui.lp(-2, 46));
        } else return;
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false); h.addView(z);
        kontext.addView(h);
    }

    private void formen(LinearLayout z, int abstand, CanvasView.Form jetzt, Consumer<CanvasView.Form> setze, CanvasView.Form... f) {
        for (final CanvasView.Form x : f) z.addView(ui.wahl(x.name, x == jetzt, () -> { setze.accept(x); kontextZeigen(); }), ui.rand(ui.lp(-2, 46), abstand, 0, abstand, 0));
    }

    private void auswahlWeg() { d.auswahl(null); zustand(); lw.invalidate(); }

    private void auswahlKopieren() {
        if (voll()) return;
        final Bitmap b = d.ausgewaehlt();
        d.struktur(() -> { Layer l = new Layer("Auswahl", b); d.ebenen.add(++d.aktiv, l); });
        zustand(); lw.invalidate();
        ui.toast("Auf neue Ebene kopiert");
    }

    boolean voll() { return !lw.platz(1); }

    void trafo(Bitmap quelle, Doc.Stand s) {
        if (d == null || lw.trafo != null) return;
        if (quelle == null && !d.akt().sichtbar) { hinweis("Diese Ebene ist ausgeblendet."); return; }
        d.trocknen();
        CanvasView.Trafo t = lw.new Trafo(quelle, s);
        if (t.leer()) { t.vorher.an(d); hinweis("Hier ist noch nichts, was du verschieben könntest."); return; }
        lw.trafo = t;
        lw.werkzeug = CanvasView.Werkzeug.TRAFO;
        werkzeuge(); kontextZeigen(); schliessen(); lw.invalidate();
        ereignis("werkzeug:trafo");
    }

    void einsetzen(String name, Bitmap b) {
        if (lw.trafo != null) lw.trafo.anwenden();
        if (voll()) return;
        d.trocknen();
        Doc.Stand s = new Doc.Stand(d);
        d.ebenen.add(Math.min(d.aktiv + 1, d.ebenen.size()), new Layer(name, Px.neu(d.w, d.h)));
        d.aktiv = Math.min(d.aktiv + 1, d.ebenen.size() - 1);
        trafo(b, s);
    }

    // ---------- Tafeln ----------
    void tafel(String n) {
        if (d == null) return;
        if (n.equals(offen)) { schliessen(); return; }
        if (lw.trafo != null) { lw.trafo.anwenden(); waehle(lw.pinsel); }
        d.trocknen(); lw.invalidate();
        if (frei) freieLeinwand(false);
        Dock fest = dock(n);
        if (fest != null) { if (!fest.auf || !kurse.laeuft()) fest.setze(!fest.auf); ereignis("tafel:" + n); return; }
        if (n.equals("farbe")) farbeAlt = lw.farbe;
        offen = n;
        tafelRahmen.removeAllViews();
        LinearLayout s = ui.spalte();
        s.setBackground(ui.tafel());
        s.setClickable(true);
        s.setPadding(ui.px(16), ui.px(10), ui.px(6), ui.px(10));
        LinearLayout k = ui.zeile();
        TextView t = ui.titel("", 21);
        k.addView(t, ui.lp(0, -2, 1));
        k.addView(ui.icon(R.drawable.ic_zu, "Schließen", this::schliessen), ui.lp(48, 48));
        s.addView(k);
        LinearLayout in = ui.spalte();
        final boolean klappt = Optik.stil == Optik.KLAR && breit(); // faellt unter dem Knopf herunter und ist nur so hoch wie noetig
        s.addView(ui.rolle(in), klappt ? ui.lp(-1, -2, 1) : ui.lp(-1, 0, 1));
        neuBauen = () -> { in.removeAllViews(); inhalt = new Tafeln(this, in, false); t.setText(inhalt.bau(n)); };
        neuBauen.run();
        FrameLayout.LayoutParams p;
        if (breit()) {
            boolean links = Optik.linkshand;
            if (klappt) {
                p = new FrameLayout.LayoutParams(ui.px(376), -2, Gravity.TOP | (Arrays.asList("mehr", "werkzeuge", "hilfen", "export", "lernen").contains(n) ? Gravity.LEFT : Gravity.RIGHT));
                p.setMargins(ui.px(10), ui.px(hKopf() + 6), ui.px(10), ui.px(10));
            } else {
                // Neben festen Tafeln oeffnet sich alles andere bei den Werkzeugen
                boolean seite = docks();
                p = new FrameLayout.LayoutParams(ui.px(376), -1, links != seite ? Gravity.LEFT : Gravity.RIGHT);
                int m = ui.px(seite ? bLeiste() + 8 : 10);
                p.setMargins(m, ui.px(64), m, ui.px(unten() + 10));
            }
        } else {
            p = new FrameLayout.LayoutParams(-1, ui.px(ui.hoehe() * .58f), Gravity.BOTTOM);
            p.setMargins(ui.px(6), 0, ui.px(6), ui.px(unten() + (unten() > 0 ? 4 : 8)));
        }
        tafelRahmen.addView(s, p);
        offeneZeigen();
        kontext.setVisibility(breit() ? View.VISIBLE : View.GONE);
        ereignis("tafel:" + n);
    }

    private Tafeln inhalt;

    void schliessen() { offen = null; neuBauen = null; inhalt = null; tafelRahmen.removeAllViews(); kontext.setVisibility(View.VISIBLE); offeneZeigen(); }

    void tafelNeu() { if (neuBauen != null) neuBauen.run(); Dock f = dock("farbe"); if (f != null) f.bauen(); }

    /** Farbe aus einer Tafel. Die Tafel zeigt sie selbst schon an. */
    void tafelFarbe(int f, boolean fertig) { vonTafel = true; farbe(f, fertig); vonTafel = false; }
    private boolean vonTafel;

    /** Zeigt den Probestrich, sobald er gerechnet ist. */
    void probeZeigen(ImageView v, Brush b) {
        final Brush k = b.kopie(); final boolean hell = Optik.welt == 2;
        Ui.nachladen(v, "probe " + hell + b.id + Arrays.toString(b.werte()), () -> probe(k, hell));
    }

    /** Echter Probestrich mit der Pinsel-Engine. Laeuft im Hintergrund auf einem eigenen kleinen Blatt. */
    static Bitmap probe(Brush k, boolean hell) {
        Doc t = Doc.neu(300, 64);
        t.papierAn = false;
        if (k.art == Brush.Art.VEKTOR) t.neueEbene(true);
        Engine e = new Engine(t);
        k.groesse = Px.clamp(k.groesse, 4, 30);
        if (k.art == Brush.Art.SPRUEH) k.wasser = 0; // in der Vorschau laeuft nichts
        int fa = hell ? 0xFF1D2338 : 0xFFE6EAF6;
        if (k.art == Brush.Art.WISCH || k.art == Brush.Art.RADIERER || k.id.equals("wasser")) {
            Canvas c = new Canvas(t.akt().bmp); Paint p = new Paint();
            p.setShader(new LinearGradient(0, 0, 300, 0, new int[]{0xFF38C6FF, 0xFF1E6BFF, 0xFFB02BFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(16, 14, 284, 50, p);
        }
        if (k.art == Brush.Art.AQUARELL || k.art == Brush.Art.OEL) fa = 0xFF2F8BFF;
        e.start(k, fa, pt(0));
        for (int i = 1; i <= 60; i++) e.weiter(pt(i / 60f));
        e.ende();
        if (t.nass != null) { for (int i = 0; i < 90; i++) t.nass.schritt(); t.nass.zeichnen(); t.trocknen(); }
        return t.flach(false);
    }

    private static Engine.Pt pt(float t) { return new Engine.Pt(24 + 252 * t, 32 + (float) Math.sin(t * 6.283) * 11, .12f + .88f * (float) Math.sin(t * Math.PI), 0, 0); }

    void umbenennen() {
        if (d == null) return;
        EditText e = ui.eingabe(d.titel, "Titel");
        ui.dialog("Bild benennen", e, "Übernehmen", () -> { String s = e.getText().toString().trim(); d.titel = s.isEmpty() ? "Ohne Titel" : s; d.geaendert = true; titel.setText(d.titel); }, "Abbrechen");
    }

    // ---------- Wirt ----------
    @Override public void ereignis(String e) { kurse.ereignis(e); if (e.equals("zoom")) zoomZeigen(); if (e.equals("stift") && druckAnzeige != null) druckText(); }

    @Override public void farbe(int f, boolean fertig) {
        lw.farbe = f | 0xFF000000;
        farbknopf.invalidate();
        if (!fertig) return;
        zuletzt.remove((Integer) lw.farbe);
        zuletzt.add(0, lw.farbe);
        while (zuletzt.size() > 14) zuletzt.remove(zuletzt.size() - 1);
        StringBuilder s = new StringBuilder();
        for (int x : zuletzt) s.append(Integer.toHexString(x)).append(' ');
        Pen.sp(this).edit().putInt("farbe", lw.farbe).putString("farben", s.toString().trim()).apply();
        if (lw.werkzeug == CanvasView.Werkzeug.PIPETTE) waehle(lw.letzter); else schnellZeigen();
        Dock k = dock("farbe");
        if (k != null && !vonTafel) { if (k.auf) farbeAlt = k.farbe; k.bauen(); }
        ereignis("farbe");
    }

    @Override public void hinweis(String s) { ui.toast(s); }

    @Override public void aktion(int a) {
        if (d == null) return;
        if (a == 3 || a == 7) {
            if (lw.trafo != null) { lw.trafo.verwerfen(); waehle(lw.pinsel); return; }
            lw.abbruch();
            boolean ok = a == 3 ? d.undo() : d.redo();
            if (ok) ereignis(a == 3 ? "undo" : "redo");
            lw.invalidate(); zustand(); if (!"ebenen".equals(offen)) tafelNeu();
        } else if (a == 5) { Brush b = lw.pinsel; Brush z = b == lw.letzter ? lw.radierer : lw.letzter; waehle(z); }
        else if (a == 6) { if (frei) freieLeinwand(false); tafel("farbe"); }
        else if (a == 8) freieLeinwand(!frei);
    }

    @Override public void zustand() {
        if (d == null || bUndo == null) return;
        bUndo.setAlpha(d.rueck.isEmpty() && d.nass == null && d.laeufer == null ? .35f : 1);
        bRedo.setAlpha(d.vor.isEmpty() ? .35f : 1);
        kontextZeigen();
        if ("ebenen".equals(offen) && !inhalt.ebenenNurBilder()) tafelNeu();
        Dock k = dock("ebenen");
        if (k != null && k.auf && (k.t == null || !k.t.ebenenNurBilder())) k.bauen();
    }

    private long letzteAnzeige;

    @Override public void druck(float roh, float p, float tilt) {
        if (druckAnzeige == null) return;
        long t = SystemClock.uptimeMillis();
        if (t - letzteAnzeige < 60) return;
        letzteAnzeige = t;
        druckAnzeige.wert = p;
        druckAnzeige.setText("Druck " + Math.round(p * 4096) + (tilt > .02f ? "  ∠" + Math.round(tilt * 100) : ""));
    }

    private void druckText() { druckAnzeige.setText(!pen.stiftGesehen ? "Stift einrichten" : pen.kalibriert ? "Stift bereit" : "Stift kalibrieren"); }

    // ---------- Laden, Speichern, Exportieren ----------
    void bildWaehlen() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), BILD); }

    /** Das jetzige Bild wird beim Verlassen gesichert, das neue bekommt ein eigenes Atelier. */
    void neuesBild() { Runnable r = () -> Neu.zeigen(this, ui, this::finish); if (!driveFragen(r)) r.run(); }

    void oeffnen() { if (!driveFragen(this::dateiWaehlen)) dateiWaehlen(); }

    private void dateiWaehlen() {
        try { startActivityForResult(Galerie.dateiwahl(), OEFFNEN); } catch (ActivityNotFoundException e) { hinweis("Auf diesem Gerät fehlt eine Dateiauswahl."); }
    }

    private boolean druckt;

    void drucken() {
        if (d == null || druckt) return;
        druckt = true;
        ui.toast("Druck wird vorbereitet …");
        final Doc g = d.schnappschuss(true);
        final String n = dateiname();
        Store.HG.execute(() -> {
            String f = null;
            try { Drucken.ablegen(this, g); } catch (IOException | RuntimeException | OutOfMemoryError e) { f = "" + e.getMessage(); } finally { g.freigeben(); }
            final String fehler = f;
            runOnUiThread(() -> { druckt = false; if (isDestroyed()) return; if (fehler != null) hinweis("Drucken fehlgeschlagen: " + fehler); else startActivity(new Intent(this, Drucken.class).putExtra("titel", n)); });
        });
    }

    String dateiname() { String s = d.titel.replaceAll("[^\\p{L}\\p{N}._ -]", "").trim(); return s.isEmpty() ? "Farbnacht" : s; }

    void exportieren(Export.Fmt f, boolean papier) {
        exFmt = f; exPapier = papier;
        try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(f.mime).putExtra(Intent.EXTRA_TITLE, dateiname() + "." + f.endung), SPEICHERN); }
        catch (ActivityNotFoundException e) { hinweis("Auf diesem Gerät fehlt eine Dateiauswahl. Nutze „In die Galerie“."); }
    }

    /** Legt das Bild in Bilder/Farbnacht ab; auf Wunsch danach teilen. */
    void galerie(boolean papier, boolean teilen) {
        ui.toast("Wird gespeichert …");
        final Doc g = d.schnappschuss(true); // weitermalen, waehrend gespeichert wird
        final String n = dateiname(); final Signatur sig = Signatur.laden(this, d.titel);
        Store.HG.execute(() -> {
            Uri u = null;
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, n + ".png"); v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Farbnacht"); v.put(MediaStore.Images.Media.IS_PENDING, 1);
                u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) throw new IOException("Galerie nicht erreichbar");
                try (OutputStream o = getContentResolver().openOutputStream(u)) { if (o == null) throw new IOException("Galerie nicht erreichbar"); Export.schreiben(g, Export.Fmt.PNG, papier, sig, o); }
                v.clear(); v.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(u, v, null, null);
                final Uri z = u;
                runOnUiThread(() -> {
                    if (isDestroyed()) { Toast.makeText(getApplicationContext(), "Gespeichert in Bilder/Farbnacht", Toast.LENGTH_SHORT).show(); return; }
                    ereignis("export");
                    if (teilen) startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, z).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Bild teilen"));
                    else ui.toast("Gespeichert in Bilder/Farbnacht");
                });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                if (u != null) getContentResolver().delete(u, null, null);
                runOnUiThread(() -> hinweis("Speichern fehlgeschlagen: " + e.getMessage()));
            } finally { g.freigeben(); }
        });
    }

    @Override protected void onActivityResult(int rq, int rs, Intent i) {
        super.onActivityResult(rq, rs, i);
        if (rs != RESULT_OK || i == null || i.getData() == null) return;
        // Android hatte die App waehrend der Auswahl beendet: erst laden, dann weitermachen
        if (d == null) { spaeter = () -> onActivityResult(rq, rs, i); return; }
        final Uri u = i.getData();
        if (rq == OEFFNEN) { startActivity(new Intent(this, Studio.class).setData(u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); finish(); return; }
        if (rq == DRIVE) { driveVerbinden(u); return; }
        final int max = Math.max(d.w, d.h);
        if (rq == BILD) Store.HG.execute(() -> {
            try { Bitmap b = bild(ImageDecoder.createSource(getContentResolver(), u), max); runOnUiThread(() -> { if (!isDestroyed()) einsetzen("Bild", b); }); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { runOnUiThread(() -> hinweis("Bild konnte nicht geladen werden.")); }
        });
        if (rq == SPEICHERN && exFmt != null) {
            ui.toast("Wird gespeichert …");
            final Doc g = d.schnappschuss(true); final Export.Fmt f = exFmt; final boolean p = exPapier; final Signatur sig = Signatur.laden(this, d.titel);
            Store.HG.execute(() -> {
                try (OutputStream o = Drive.oeffnen(getApplicationContext(), u)) {
                    Export.schreiben(g, f, p, sig, o);
                    runOnUiThread(() -> { ui.toast(f.name + " gespeichert"); ereignis("export"); });
                } catch (IOException | RuntimeException | OutOfMemoryError e) { runOnUiThread(() -> hinweis("Speichern fehlgeschlagen: " + e.getMessage())); }
                finally { g.freigeben(); }
            });
        }
    }

    // ---------- Google Drive ----------
    /** Platz fuer dieses Bild in Drive waehlen. */
    void driveWaehlen(boolean dannZu) {
        sichern();
        if (d.id == null) { hinweis("Male zuerst etwas, dann kommt das Bild in Google Drive."); return; }
        driveDannZu = dannZu;
        try { startActivityForResult(Drive.auswahl(dateiname()), DRIVE); }
        catch (ActivityNotFoundException e) { driveDannZu = false; hinweis("Auf diesem Gerät fehlt eine Dateiauswahl."); }
    }

    private void driveVerbinden(Uri u) {
        final String id = d.id;
        final Context c = getApplicationContext();
        Drive.verbinden(this, id, u);
        ui.toast("Wird gesichert …");
        // Erst muss das laufende Speichern auf dem Geraet fertig sein
        Store.HG.execute(() -> Drive.hoch(c, id, x -> {
            Toast.makeText(c, x == null ? "Gesichert: " + Drive.ort(u) : "Sicherung fehlgeschlagen: " + x + " Das Bild liegt weiter auf diesem Gerät.", x == null ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
            if (!isDestroyed() && "export".equals(offen)) tafelNeu();
        }));
        ereignis("export");
        if (driveDannZu) { driveDannZu = false; if (driveDanach != null) driveDanach.run(); else finish(); }
    }

    /** Fragt beim ersten Verlassen eines Bildes, ob es nach Drive soll. */
    private boolean driveFragen(Runnable danach) {
        if (d == null || laedt) return false;
        sichern();
        if (d.id == null || getIntent().getIntExtra("kurs", -1) >= 0 || !Drive.fragen(this, d.id)) return false;
        driveDanach = danach;
        final android.app.Dialog[] f = new android.app.Dialog[1];
        LinearLayout v = ui.spalte();
        v.addView(ui.text("Wähle einmal den Ordner. Danach hält Farbnacht die Datei in Drive bei jedem Speichern aktuell, mit allen Ebenen.", 15, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 0, 0, 14));
        v.addView(ui.knopf("In Google Drive sichern", true, () -> { f[0].dismiss(); driveWaehlen(true); }), ui.rand(ui.lp(-1, -2), 0, 0, 0, 8));
        v.addView(ui.knopf("Nur auf diesem Gerät", false, () -> { f[0].dismiss(); Drive.nurHier(this, d.id); if (danach != null) danach.run(); else finish(); }));
        f[0] = ui.dialog("Wohin mit deinem Bild?", v, null, null, "Weitermalen");
        return true;
    }

    void sichern() {
        if (d == null || laedt) return;
        lw.abbruch();
        if (lw.trafo != null) { lw.trafo.anwenden(); waehle(lw.pinsel); }
        d.trocknen();
        if (!d.geaendert && d.id != null) return;
        if (d.rueck.isEmpty() && d.vor.isEmpty() && d.id == null) return; // unberuehrtes Blatt nicht ablegen
        d.geaendert = false;
        if (d.id == null) d.id = "w" + System.currentTimeMillis();
        final Doc o = d, g = d.schnappschuss(false);
        final Context c = getApplicationContext();
        Store.HG.execute(() -> {
            try { Store.sichern(c, g); Drive.hoch(c, g.id, null); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { o.geaendert = true; new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, "Speichern fehlgeschlagen: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
            finally { g.freigeben(); }
        });
    }

    @Override protected void onPause() { super.onPause(); SpaceMouse.aus(this); sichern(); }
    @Override protected void onResume() { super.onResume(); SpaceMouse.an(this, this); pen = Pen.laden(this); lw.pen = pen; if (gebaut != Optik.stand) neuAussehen(); else if ("export".equals(offen)) tafelNeu(); if (druckAnzeige != null) druckText(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); sichern(); if (d != null) b.putString("id", d.id); if (exFmt != null) { b.putString("exFmt", exFmt.name()); b.putBoolean("exPapier", exPapier); } b.putBoolean("driveDannZu", driveDannZu); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); ohneFokus = !f; if (f) ui.vollbild(wurzel, true); }

    @Override public void onBackPressed() {
        if (offen != null) { schliessen(); return; }
        if (frei) { freieLeinwand(false); return; }
        if (lw.trafo != null) { lw.trafo.verwerfen(); waehle(lw.pinsel); zustand(); return; }
        if (driveFragen(null)) return;
        finish();
    }

    // ---------- SpaceMouse ----------
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return SpaceMouse.bewegung(e) || super.dispatchGenericMotionEvent(e); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { return SpaceMouse.taste(e) || super.dispatchKeyEvent(e); }

    @Override public void bewegt(float dx, float dy, float zoom, float grad) { float p = getResources().getDisplayMetrics().density; lw.bewegen(dx * p, dy * p, zoom, grad); }
    @Override public void lage() { }

    @Override public void taste(int nr, boolean unten) {
        String a = SpaceMouse.aktion(this, nr);
        if (a.equals("radierer") || a.equals("pipette")) { lw.gehalten = !unten ? 0 : a.equals("radierer") ? 1 : 2; return; }
        // Nicht mitten im Strich und nicht hinter einem offenen Fenster
        if (!unten || d == null || lw.beschaeftigt() || ohneFokus) return;
        switch (a) {
            case "werkzeuge": case "farbe": case "pinsel": case "ebenen": case "mehr": tafel(a); break;
            case "undo": aktion(3); break;
            case "redo": aktion(7); break;
            case "letzter": aktion(5); break;
            case "frei": aktion(8); break;
            case "groesser": groesse(1.14f); break;
            case "kleiner": groesse(.88f); break;
            case "einpassen": lw.einpassen(); zoomZeigen(); break;
            case "gerade": lw.geradeStellen(); break;
            case "drehsperre": SpaceMouse.setze(this, "sm.drehAn", !SpaceMouse.drehen); hinweis(SpaceMouse.drehen ? "Drehen ist an" : "Drehen ist aus"); break;
            default:
        }
    }

    private boolean ohneFokus;

    private void groesse(float k) { Brush b = lw.pinsel; b.groesse = Px.clamp(b.groesse * k, 1, b.maxGroesse); b.sichern(Pen.sp(this)); pinselZeigen(); }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (e.isCtrlPressed() && k == KeyEvent.KEYCODE_Z) { aktion(e.isShiftPressed() ? 7 : 3); return true; }
        if (e.isCtrlPressed() && k == KeyEvent.KEYCODE_Y) { aktion(7); return true; }
        if (k == KeyEvent.KEYCODE_TAB) { freieLeinwand(!frei); return true; }
        if (k == KeyEvent.KEYCODE_LEFT_BRACKET || k == KeyEvent.KEYCODE_RIGHT_BRACKET) {
            groesse(k == KeyEvent.KEYCODE_LEFT_BRACKET ? .88f : 1.14f); return true;
        }
        if (k == KeyEvent.KEYCODE_B) { waehle(lw.letzter); return true; }
        if (k == KeyEvent.KEYCODE_E) { waehle(lw.radierer); return true; }
        return super.onKeyDown(k, e);
    }
}

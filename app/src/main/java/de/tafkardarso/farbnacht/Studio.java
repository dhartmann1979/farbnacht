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

/** Das Atelier: Leinwand, Werkzeuge und Tafeln. */
public final class Studio extends Activity implements CanvasView.Wirt {
    Ui ui;
    Doc d;
    CanvasView lw;
    Pen pen;
    List<Brush> pinsel;
    FrameLayout wurzel, tafelRahmen, kontext;
    LinearLayout kopf, leiste;
    TextView druckAnzeige, titel;
    ImageView bUndo, bRedo;
    View farbknopf;
    Ui.Bahn bGroesse, bDeck;
    Kurse kurse;
    String offen;
    private Runnable neuBauen;
    private boolean laedt;
    private Export.Fmt exFmt;
    private boolean exPapier = true;
    private final Map<String, Bitmap> proben = new HashMap<>();
    private final Map<String, View> marken = new HashMap<>();
    List<Integer> zuletzt = new ArrayList<>();
    private static final int BILD = 1, SPEICHERN = 2;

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
        lw.farbe = sp.getInt("farbe", 0xFF1E6BFF);
        lw.pinsel = finde(sp.getString("pinsel", "bleistift"));
        lw.letzter = finde("aqua_nass");
        lw.radierer = finde("radierer");
        kurse = new Kurse(this);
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
            if (kurs >= 0) kurse.start(kurs);
        }
    }

    private Doc ausUri(Uri u) throws IOException {
        File t = new File(getCacheDir(), "import.tmp");
        try (InputStream i = getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(t)) {
            if (i == null) throw new IOException("Datei nicht lesbar");
            byte[] p = new byte[1 << 16]; int n;
            while ((n = i.read(p)) > 0) o.write(p, 0, n);
        }
        byte[] k = new byte[2];
        try (InputStream i = new FileInputStream(t)) { if (i.read(k) < 2) throw new IOException("Datei ist leer"); }
        try {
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
        return ImageDecoder.decodeBitmap(s, (de, info, q) -> {
            de.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); de.setMutableRequired(true);
            de.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            float f = Math.min(1, max / (float) Math.max(w, h));
            if (f < 1) de.setTargetSize(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)));
        }).copy(Bitmap.Config.ARGB_8888, true);
    }

    void setzen(Doc g) { d = g; lw.setze(g); titel.setText(g.titel); zustand(); }

    Brush finde(String id) { for (Brush b : pinsel) if (b.id.equals(id)) return b; return pinsel.get(6); }

    // ---------- Aufbau ----------
    void bauen() {
        marken.clear();
        if (lw.getParent() != null) ((ViewGroup) lw.getParent()).removeView(lw);
        FrameLayout aussen = new FrameLayout(this);
        aussen.setBackgroundResource(R.drawable.himmel);
        wurzel = new FrameLayout(this);
        aussen.addView(lw, new FrameLayout.LayoutParams(-1, -1));
        aussen.addView(wurzel, new FrameLayout.LayoutParams(-1, -1));
        boolean br = breit();

        kopf = ui.zeile();
        kopf.setPadding(ui.px(6), 0, ui.px(6), 0);
        kopf.setBackgroundColor(0xE6070B2A);
        kopf.setClickable(true);
        kopf.addView(ui.icon(R.drawable.ic_zurueck, "Speichern und zur Galerie", this::onBackPressed), ui.lp(46, 50));
        titel = ui.einzeilig(ui.titel(d == null ? "" : d.titel, br ? 18 : 15));
        titel.setOnClickListener(v -> umbenennen());
        titel.setContentDescription(null);
        kopf.addView(titel, ui.rand(ui.lp(0, -2, 1), 6, 0, 6, 0));
        if (br) {
            druckAnzeige = ui.fett("", 13, Ui.LEISE);
            druckAnzeige.setGravity(Gravity.CENTER); druckAnzeige.setPadding(ui.px(14), 0, ui.px(14), 0);
            druckAnzeige.setBackground(ui.feld(false));
            druckAnzeige.setOnClickListener(v -> startActivity(new Intent(this, Kalibrierung.class)));
            druckText();
            kopf.addView(druckAnzeige, ui.rand(ui.lp(214, 36), 0, 0, 8, 0));
        } else druckAnzeige = null;
        bUndo = ui.icon(R.drawable.ic_undo, "Rückgängig", () -> aktion(3)); marke("undo", bUndo);
        bRedo = ui.icon(R.drawable.ic_redo, "Wiederholen", () -> aktion(7));
        kopf.addView(bUndo, ui.lp(br ? 48 : 42, 50)); kopf.addView(bRedo, ui.lp(br ? 48 : 42, 50));
        kopf.addView(marke("symmetrie", ui.icon(R.drawable.ic_symmetrie, "Symmetrie und Hilfen", () -> tafel("hilfen"))), ui.lp(br ? 48 : 42, 50));
        kopf.addView(marke("export", ui.icon(R.drawable.ic_export, "Speichern und teilen", () -> tafel("export"))), ui.lp(br ? 48 : 42, 50));
        kopf.addView(marke("hilfe", ui.icon(R.drawable.ic_schule, "Lernen", () -> tafel("lernen"))), ui.lp(br ? 48 : 42, 50));
        if (br) kopf.addView(ui.icon(R.drawable.ic_idee, "Idee oder Fehler melden", () -> Idee.zeigen(this, ui)), ui.lp(48, 50));
        kopf.addView(marke("mehr", ui.icon(R.drawable.ic_mehr, "Mehr", () -> tafel("mehr"))), ui.lp(br ? 48 : 40, 50));
        wurzel.addView(kopf, new FrameLayout.LayoutParams(-1, ui.px(50), Gravity.TOP));

        leiste = ui.spalte();
        if (!br) leiste.setOrientation(LinearLayout.HORIZONTAL);
        leiste.setGravity(Gravity.CENTER);
        leiste.setBackgroundColor(0xE6070B2A);
        leiste.setClickable(true);
        boolean links = Pen.sp(this).getBoolean("linkshand", false);
        if (br) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(60), -1, links ? Gravity.RIGHT : Gravity.LEFT);
            p.topMargin = ui.px(50);
            wurzel.addView(leiste, p);
        } else {
            HorizontalScrollView h = new HorizontalScrollView(this);
            h.setHorizontalScrollBarEnabled(false); h.setFillViewport(true); h.setBackgroundColor(0xE6070B2A);
            leiste.setBackgroundColor(0);
            h.addView(leiste, new FrameLayout.LayoutParams(-2, -1));
            wurzel.addView(h, new FrameLayout.LayoutParams(-1, ui.px(56), Gravity.BOTTOM));
        }
        werkzeuge();

        // Groesse und Deckkraft in Reichweite der freien Hand
        LinearLayout sl = ui.spalte();
        sl.setGravity(Gravity.CENTER_HORIZONTAL);
        sl.setBackground(ui.tafel());
        sl.setClickable(true);
        sl.setPadding(0, ui.px(12), 0, ui.px(8));
        bGroesse = new Ui.Bahn(this, true, 1, 300, 20, true, ui.dp); bGroesse.setContentDescription("Pinselgröße");
        bDeck = new Ui.Bahn(this, true, .02f, 1, 1, false, ui.dp); bDeck.setContentDescription("Deckkraft oder Farbmenge");
        int hoehe = Px.clamp((getResources().getConfiguration().screenHeightDp - 300) / 2, 70, 190);
        sl.addView(ui.text("Größe", 11, Ui.LEISE), ui.lp(-2, -2)); sl.addView(marke("groesse", bGroesse), ui.lp(44, hoehe));
        sl.addView(ui.text("Stärke", 11, Ui.LEISE), ui.rand(ui.lp(-2, -2), 0, 8, 0, 0)); sl.addView(bDeck, ui.lp(44, hoehe));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.px(50), -2, Gravity.CENTER_VERTICAL | (links ? Gravity.RIGHT : Gravity.LEFT));
        if (links) p.rightMargin = ui.px(br ? 68 : 6); else p.leftMargin = ui.px(br ? 68 : 6);
        wurzel.addView(sl, p);
        bGroesse.c = v -> { lw.pinsel.groesse = v; lw.zeigeGroesse(true); };
        bGroesse.fertig = () -> { lw.zeigeGroesse(false); lw.pinsel.sichern(Pen.sp(this)); ereignis("groesse"); };
        bDeck.c = this::staerke;
        bDeck.fertig = () -> lw.pinsel.sichern(Pen.sp(this));

        kontext = new FrameLayout(this);
        FrameLayout.LayoutParams k = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        k.setMargins(ui.px(8), 0, ui.px(8), ui.px(br ? 14 : 64));
        wurzel.addView(kontext, k);
        tafelRahmen = new FrameLayout(this);
        wurzel.addView(tafelRahmen, new FrameLayout.LayoutParams(-1, -1));
        kurse.anbringen();
        setContentView(aussen);
        ui.vollbild(wurzel, true);
        lw.randO = ui.px(50); lw.randU = br ? 0 : ui.px(56);
        lw.randL = br && !links ? ui.px(60) : 0; lw.randR = br && links ? ui.px(60) : 0;
        lw.einpassen();
        pinselZeigen();
        kontextZeigen();
        if (d != null) zustand();
        if (offen != null) { String o = offen; offen = null; tafel(o); }
    }

    private void staerke(float v) {
        Brush b = lw.pinsel;
        if (b.art == Brush.Art.AQUARELL || b.art == Brush.Art.OEL || b.art == Brush.Art.WISCH) b.fluss = v; else b.deck = v;
    }

    View marke(String n, View v) { marken.put(n, v); return v; }
    View marke(String n) { return marken.get(n); }

    private void werkzeuge() {
        leiste.removeAllViews();
        CanvasView.Werkzeug w = lw.werkzeug;
        String g = lw.pinsel.gruppe;
        boolean p = w == CanvasView.Werkzeug.PINSEL;
        werk("pinsel", R.drawable.ic_pinsel, "Pinsel", p && !g.equals("Radierer") && !g.equals("Wischer"), () -> {
            if (lw.werkzeug == CanvasView.Werkzeug.PINSEL && !lw.pinsel.gruppe.equals("Radierer") && !lw.pinsel.gruppe.equals("Wischer")) tafel("pinsel");
            else waehle(lw.letzter);
        });
        werk("radierer", R.drawable.ic_radierer, "Radierer", p && g.equals("Radierer"), () -> { if (lw.pinsel.gruppe.equals("Radierer") && lw.werkzeug == CanvasView.Werkzeug.PINSEL) tafel("pinsel"); else waehle(lw.radierer); });
        werk("wischer", R.drawable.ic_wischer, "Wischer", p && g.equals("Wischer"), () -> { if (lw.pinsel.gruppe.equals("Wischer") && lw.werkzeug == CanvasView.Werkzeug.PINSEL) tafel("pinsel"); else waehle(finde("wischer")); });
        werk("fuellen", R.drawable.ic_fuellen, "Füllen", w == CanvasView.Werkzeug.FUELLEN, () -> nimm(CanvasView.Werkzeug.FUELLEN));
        werk("form", R.drawable.ic_form, "Formen", w == CanvasView.Werkzeug.FORM, () -> nimm(CanvasView.Werkzeug.FORM));
        werk("auswahl", R.drawable.ic_auswahl, "Auswahl", w == CanvasView.Werkzeug.AUSWAHL, () -> nimm(CanvasView.Werkzeug.AUSWAHL));
        werk("trafo", R.drawable.ic_trafo, "Transformieren", w == CanvasView.Werkzeug.TRAFO, () -> trafo(null, null));
        werk("pipette", R.drawable.ic_pipette, "Pipette", w == CanvasView.Werkzeug.PIPETTE, () -> nimm(CanvasView.Werkzeug.PIPETTE));
        werk("hand", R.drawable.ic_hand, "Hand", w == CanvasView.Werkzeug.HAND, () -> nimm(CanvasView.Werkzeug.HAND));
        farbknopf = new View(this) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f, r = 16 * ui.dp, e = r * .55f;
                Path z = new Path(); z.moveTo(cx - r + e, cy - r); z.lineTo(cx + r - e, cy - r); z.lineTo(cx + r, cy - r + e); z.lineTo(cx + r, cy + r - e); z.lineTo(cx + r - e, cy + r); z.lineTo(cx - r + e, cy + r); z.lineTo(cx - r, cy + r - e); z.lineTo(cx - r, cy - r + e); z.close();
                q.setStyle(Paint.Style.FILL); q.setColor(lw.farbe); c.drawPath(z, q);
                q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(2.2f * ui.dp); q.setColor(Ui.TEXT); c.drawPath(z, q);
            }
        };
        farbknopf.setContentDescription("Farbe wählen"); farbknopf.setFocusable(true);
        farbknopf.setOnClickListener(v -> tafel("farbe"));
        leiste.addView(marke("farbe", farbknopf), ui.lp(50, breit() ? 54 : 56));
        leiste.addView(marke("ebenen", ui.icon(R.drawable.ic_ebenen, "Ebenen", () -> tafel("ebenen"))), ui.lp(50, breit() ? 50 : 56));
    }

    private void werk(String n, int res, String s, boolean an, Runnable r) {
        ImageView v = ui.icon(res, s, r);
        if (an) { v.setBackground(ui.feld(true)); v.setColorFilter(Ui.EIS); v.setSelected(true); }
        int h = Px.clamp((getResources().getConfiguration().screenHeightDp - 180) / 9, 38, 52);
        leiste.addView(marke(n, v), ui.rand(ui.lp(48, breit() ? h : 48), 1, 1, 1, 1));
    }

    void nimm(CanvasView.Werkzeug w) {
        if (lw.trafo != null) { lw.trafo.anwenden(); zustand(); }
        if (w != CanvasView.Werkzeug.PINSEL && d != null) { d.trocknen(); lw.invalidate(); }
        lw.werkzeug = w;
        werkzeuge(); kontextZeigen();
        ereignis("werkzeug:" + w.name().toLowerCase(Locale.ROOT));
    }

    void waehle(Brush b) {
        if (!b.gruppe.equals("Radierer") && !b.gruppe.equals("Wischer")) lw.letzter = b;
        if (b.gruppe.equals("Radierer")) lw.radierer = b;
        lw.pinsel = b;
        Pen.sp(this).edit().putString("pinsel", b.id).apply();
        nimm(CanvasView.Werkzeug.PINSEL);
        pinselZeigen();
        ereignis("pinsel:" + b.id); ereignis("pinselart:" + b.art.name().toLowerCase(Locale.ROOT));
    }

    private void pinselZeigen() {
        Brush b = lw.pinsel;
        bGroesse.setze(b.groesse);
        bDeck.setze(b.art == Brush.Art.AQUARELL || b.art == Brush.Art.OEL || b.art == Brush.Art.WISCH ? b.fluss : b.deck);
    }

    // ---------- Kontextleiste ----------
    void kontextZeigen() {
        kontext.removeAllViews();
        LinearLayout z = ui.zeile();
        z.setBackground(ui.tafel()); z.setClickable(true); z.setPadding(ui.px(8), ui.px(6), ui.px(8), ui.px(6));
        if (lw.trafo != null) {
            z.addView(ui.icon(R.drawable.ic_spiegelh, "Waagerecht spiegeln", () -> { lw.trafo.sx *= -1; lw.invalidate(); }), ui.lp(46, 46));
            z.addView(ui.icon(R.drawable.ic_spiegelv, "Senkrecht spiegeln", () -> { lw.trafo.sy *= -1; lw.invalidate(); }), ui.lp(46, 46));
            z.addView(ui.knopf("Abbrechen", false, () -> { lw.trafo.verwerfen(); waehle(lw.pinsel); zustand(); }), ui.rand(ui.lp(-2, 46), 6, 0, 6, 0));
            z.addView(ui.knopf("Übernehmen", true, () -> { lw.trafo.anwenden(); waehle(lw.pinsel); zustand(); ereignis("trafo:fertig"); }), ui.lp(-2, 46));
        } else if (lw.werkzeug == CanvasView.Werkzeug.FORM) {
            String[] n = {"Linie", "Rechteck", "Ellipse"};
            CanvasView.Form[] f = {CanvasView.Form.LINIE, CanvasView.Form.RECHTECK, CanvasView.Form.ELLIPSE};
            for (int i = 0; i < 3; i++) { final int k = i; z.addView(ui.wahl(n[i], lw.form == f[i], () -> { lw.form = f[k]; kontextZeigen(); }), ui.rand(ui.lp(-2, 46), 3, 0, 3, 0)); }
        } else if (lw.werkzeug == CanvasView.Werkzeug.FUELLEN) {
            z.addView(ui.regler("Toleranz", 0, 120, lw.toleranz, false, v -> "" + Math.round(v), v -> lw.toleranz = Math.round(v)), ui.rand(ui.lp(230, -2), 10, 0, 10, 0));
        } else if (lw.werkzeug == CanvasView.Werkzeug.AUSWAHL) {
            String[] n = {"Lasso", "Rechteck", "Ellipse"};
            CanvasView.Form[] f = {CanvasView.Form.LASSO, CanvasView.Form.RECHTECK, CanvasView.Form.ELLIPSE};
            for (int i = 0; i < 3; i++) { final int k = i; z.addView(ui.wahl(n[i], lw.auswahlForm == f[i], () -> { lw.auswahlForm = f[k]; kontextZeigen(); }), ui.rand(ui.lp(-2, 46), 2, 0, 2, 0)); }
            if (d != null && d.selPfad != null) {
                z.addView(ui.knopf("Umkehren", false, () -> { d.auswahlUmkehren(); zustand(); lw.invalidate(); }), ui.rand(ui.lp(-2, 46), 2, 0, 2, 0));
                z.addView(ui.icon(R.drawable.ic_doppeln, "Auf neue Ebene kopieren", this::auswahlKopieren), ui.lp(46, 46));
                z.addView(ui.icon(R.drawable.ic_loeschen, "Inhalt löschen", () -> { if (d.akt().vec != null) hinweis("Bei Vektor-Ebenen lösche Striche mit dem Radierer."); else { d.leeren(); zustand(); lw.invalidate(); } }), ui.lp(46, 46));
                z.addView(ui.icon(R.drawable.ic_zu, "Auswahl aufheben", () -> { d.auswahl(null); zustand(); lw.invalidate(); }), ui.lp(46, 46));
            }
        } else if (d != null && d.selPfad != null) {
            z.addView(ui.text("Auswahl aktiv", 14, Ui.LEISE), ui.rand(ui.lp(-2, -2), 10, 0, 6, 0));
            z.addView(ui.knopf("Aufheben", false, () -> { d.auswahl(null); zustand(); lw.invalidate(); }), ui.lp(-2, 46));
        } else return;
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false); h.addView(z);
        kontext.addView(h);
    }

    private void auswahlKopieren() {
        if (voll()) return;
        final Bitmap q = d.akt().bmp;
        Bitmap b = Px.neu(d.w, d.h);
        Canvas c = new Canvas(b);
        c.drawPath(d.selPfad, new Paint(Paint.ANTI_ALIAS_FLAG));
        Paint p = new Paint(); p.setBlendMode(BlendMode.SRC_IN);
        c.drawBitmap(q, 0, 0, p);
        d.struktur(() -> { Layer l = new Layer("Auswahl", b); d.ebenen.add(++d.aktiv, l); });
        zustand(); lw.invalidate();
        ui.toast("Auf neue Ebene kopiert");
    }

    boolean voll() { if (d.ebenen.size() < d.maxEbenen()) return false; hinweis("Mehr Ebenen passen bei dieser Bildgröße nicht in den Speicher. Führe Ebenen zusammen."); return true; }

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
        ScrollView sv = new ScrollView(this);
        sv.setPadding(0, 0, ui.px(10), 0); sv.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        LinearLayout in = ui.spalte();
        sv.addView(in);
        s.addView(sv, ui.lp(-1, 0, 1));
        neuBauen = () -> { in.removeAllViews(); t.setText(new Tafeln(this, in).bau(n)); };
        neuBauen.run();
        FrameLayout.LayoutParams p;
        if (breit()) {
            boolean links = Pen.sp(this).getBoolean("linkshand", false);
            p = new FrameLayout.LayoutParams(ui.px(376), -1, links ? Gravity.LEFT : Gravity.RIGHT);
            p.setMargins(ui.px(10), ui.px(60), ui.px(10), ui.px(10));
        } else {
            p = new FrameLayout.LayoutParams(-1, ui.px(getResources().getConfiguration().screenHeightDp * .58f), Gravity.BOTTOM);
            p.setMargins(ui.px(6), 0, ui.px(6), ui.px(60));
        }
        tafelRahmen.addView(s, p);
        kontext.setVisibility(breit() ? View.VISIBLE : View.GONE);
        ereignis("tafel:" + n);
    }

    void schliessen() { offen = null; neuBauen = null; tafelRahmen.removeAllViews(); kontext.setVisibility(View.VISIBLE); }

    void tafelNeu() { if (neuBauen != null) neuBauen.run(); }

    /** Echter Probestrich mit der Pinsel-Engine. */
    Bitmap probe(Brush b) {
        String key = b.id + Arrays.toString(b.werte());
        Bitmap f = proben.get(key);
        if (f != null) return f;
        Doc t = Doc.neu(300, 64);
        t.papierAn = false;
        Engine e = new Engine(t);
        Brush k = null;
        for (Brush x : Brush.alle()) if (x.id.equals(b.id)) k = x;
        k.setze(b.werte());
        k.groesse = Px.clamp(b.groesse, 4, 30);
        int fa = 0xFFDDE8FF;
        if (k.art == Brush.Art.WISCH || k.art == Brush.Art.RADIERER || b.id.equals("wasser")) {
            Canvas c = new Canvas(t.akt().bmp); Paint p = new Paint();
            p.setShader(new LinearGradient(0, 0, 300, 0, new int[]{0xFF38C6FF, 0xFF1E6BFF, 0xFFB02BFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(16, 14, 284, 50, p);
        }
        if (k.art == Brush.Art.AQUARELL || k.art == Brush.Art.OEL) fa = 0xFF2F8BFF;
        e.start(k, fa, pt(0));
        for (int i = 1; i <= 60; i++) e.weiter(pt(i / 60f));
        e.ende();
        if (t.nass != null) { for (int i = 0; i < 90; i++) t.nass.schritt(); t.nass.zeichnen(); t.trocknen(); }
        f = t.flach(false);
        proben.put(key, f);
        return f;
    }

    private static Engine.Pt pt(float t) { return new Engine.Pt(24 + 252 * t, 32 + (float) Math.sin(t * 6.283) * 11, .12f + .88f * (float) Math.sin(t * Math.PI), 0, 0); }

    void umbenennen() {
        if (d == null) return;
        EditText e = ui.eingabe(d.titel, "Titel");
        ui.dialog("Bild benennen", e, "Übernehmen", () -> { String s = e.getText().toString().trim(); d.titel = s.isEmpty() ? "Ohne Titel" : s; d.geaendert = true; titel.setText(d.titel); }, "Abbrechen");
    }

    // ---------- Wirt ----------
    @Override public void ereignis(String e) { kurse.ereignis(e); if (e.equals("stift") && druckAnzeige != null) druckText(); }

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
        if (lw.werkzeug == CanvasView.Werkzeug.PIPETTE) waehle(lw.letzter);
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
            lw.invalidate(); zustand(); tafelNeu();
        } else if (a == 5) { Brush b = lw.pinsel; Brush z = b == lw.letzter ? lw.radierer : lw.letzter; waehle(z); }
        else if (a == 6) tafel("farbe");
    }

    @Override public void zustand() {
        if (d == null || bUndo == null) return;
        bUndo.setAlpha(d.rueck.isEmpty() && d.nass == null ? .35f : 1);
        bRedo.setAlpha(d.vor.isEmpty() ? .35f : 1);
        kontextZeigen();
        if ("ebenen".equals(offen)) tafelNeu();
    }

    private long letzteAnzeige;

    @Override public void druck(float roh, float p, float tilt) {
        if (druckAnzeige == null) return;
        long t = SystemClock.uptimeMillis();
        if (t - letzteAnzeige < 60) return;
        letzteAnzeige = t;
        druckAnzeige.setText(String.format(Locale.GERMANY, "Druck %d / 4096", Math.round(p * 4096)) + (tilt > .02f ? "  ∠ " + Math.round(tilt * 100) + " %" : ""));
    }

    private void druckText() { druckAnzeige.setText(!pen.stiftGesehen ? "Stift einrichten" : pen.kalibriert ? "Stift bereit" : "Stift kalibrieren"); }

    // ---------- Laden, Speichern, Exportieren ----------
    void bildWaehlen() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), BILD); }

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
        final String n = dateiname();
        Store.HG.execute(() -> {
            Uri u = null;
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, n + ".png"); v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Farbnacht"); v.put(MediaStore.Images.Media.IS_PENDING, 1);
                u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) throw new IOException("Galerie nicht erreichbar");
                try (OutputStream o = getContentResolver().openOutputStream(u)) { if (o == null) throw new IOException("Galerie nicht erreichbar"); Export.schreiben(g, Export.Fmt.PNG, papier, o); }
                v.clear(); v.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(u, v, null, null);
                final Uri z = u;
                runOnUiThread(() -> {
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
        if (rs != RESULT_OK || i == null || i.getData() == null || d == null) return;
        final Uri u = i.getData();
        if (rq == BILD) Store.HG.execute(() -> {
            try { Bitmap b = bild(ImageDecoder.createSource(getContentResolver(), u), Math.max(d.w, d.h)); runOnUiThread(() -> einsetzen("Bild", b)); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { runOnUiThread(() -> hinweis("Bild konnte nicht geladen werden.")); }
        });
        if (rq == SPEICHERN && exFmt != null) {
            ui.toast("Wird gespeichert …");
            final Doc g = d.schnappschuss(true); final Export.Fmt f = exFmt; final boolean p = exPapier;
            Store.HG.execute(() -> {
                try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                    if (o == null) throw new IOException("Ziel nicht beschreibbar");
                    Export.schreiben(g, f, p, o);
                    runOnUiThread(() -> { ui.toast(f.name + " gespeichert"); ereignis("export"); });
                } catch (IOException | RuntimeException | OutOfMemoryError e) { runOnUiThread(() -> hinweis("Speichern fehlgeschlagen: " + e.getMessage())); }
                finally { g.freigeben(); }
            });
        }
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
            try { Store.sichern(c, g); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { o.geaendert = true; new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, "Speichern fehlgeschlagen: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
            finally { g.freigeben(); }
        });
    }

    @Override protected void onPause() { super.onPause(); sichern(); }
    @Override protected void onResume() { super.onResume(); pen = Pen.laden(this); lw.pen = pen; if (druckAnzeige != null) druckText(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); sichern(); if (d != null) b.putString("id", d.id); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); bauen(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) ui.vollbild(wurzel, true); }

    @Override public void onBackPressed() {
        if (offen != null) { schliessen(); return; }
        if (lw.trafo != null) { lw.trafo.verwerfen(); waehle(lw.pinsel); zustand(); return; }
        finish();
    }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (e.isCtrlPressed() && k == KeyEvent.KEYCODE_Z) { aktion(e.isShiftPressed() ? 7 : 3); return true; }
        if (e.isCtrlPressed() && k == KeyEvent.KEYCODE_Y) { aktion(7); return true; }
        if (k == KeyEvent.KEYCODE_B) { waehle(lw.letzter); return true; }
        if (k == KeyEvent.KEYCODE_E) { waehle(lw.radierer); return true; }
        return super.onKeyDown(k, e);
    }
}

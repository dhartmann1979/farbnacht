package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Point;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.*;

/** Neues Bild anlegen: Vorlagen fuer Bildschirm, Papier und Thermodrucker. Von der Startseite und aus dem Atelier. */
final class Neu {
    /** Vorlage mit bekanntem Papiermass. Papier hat 300 dpi, Thermopapier doppelte Druckeraufloesung (16 Pixel je mm). */
    static final class Vorlage {
        final String name; final int w, h; final float mmB, mmH; final Papier papier;
        Vorlage(String name, int w, int h, float mmB, float mmH, Papier papier) { this.name = name; this.w = w; this.h = h; this.mmB = mmB; this.mmH = mmH; this.papier = papier; }
    }

    /** Papier im Thermodrucker. mm ist die bedruckbare Breite, eine Hoehe von 0 heisst endlos. */
    enum Papier {
        ROLLE58("Bon 58 mm", 48, 0), ROLLE80("Bon 80 mm", 72, 0), A6("A6", 104, 148), A5("A5", 148, 210), A4("A4", 210, 297), ETIKETT("Etikett", 40, 30);
        final String name; final int b, h;
        Papier(String n, int b, int h) { name = n; this.b = b; this.h = h; }
        boolean rolle() { return h == 0; }
    }

    static final Vorlage[] BLATT = {
            blatt("A4 hoch", 210, 297, Papier.A4), blatt("A4 quer", 297, 210, Papier.A4), blatt("A5 hoch", 148, 210, Papier.A5), blatt("A5 quer", 210, 148, Papier.A5),
            blatt("A6 hoch", 105, 148, Papier.A6), blatt("A6 quer", 148, 105, Papier.A6)};
    static final Vorlage[] THERMO = {
            thermo("Bon 58 mm", 48, 100, Papier.ROLLE58), thermo("Bon 80 mm", 72, 150, Papier.ROLLE80), thermo("Etikett 40 × 30 mm", 40, 30, Papier.ETIKETT), thermo("Etikett 50 × 30 mm", 50, 30, Papier.ETIKETT),
            thermo("Etikett 60 × 40 mm", 60, 40, Papier.ETIKETT), thermo("Etikett 50 × 80 mm", 50, 80, Papier.ETIKETT), thermo("Etikett 40 × 12 mm", 40, 12, Papier.ETIKETT), thermo("Versand 100 × 150 mm", 100, 150, Papier.ETIKETT)};

    private static Vorlage blatt(String n, int b, int h, Papier p) { return new Vorlage(n, Math.round(b * 300 / 25.4f), Math.round(h * 300 / 25.4f), b, h, p); }
    private static Vorlage thermo(String n, int b, int h, Papier p) { return new Vorlage(n, b * 16, h * 16, b, h, p); }

    /** Findet zu einem Bild die Vorlage, aus der es stammt, sonst null. */
    static Vorlage zu(int w, int h) {
        for (Vorlage[] g : new Vorlage[][]{BLATT, THERMO}) for (Vorlage v : g) if (v.w == w && v.h == h) return v;
        return null;
    }

    private Neu() { }

    /** danach laeuft, sobald das neue Bild geoeffnet ist, zum Beispiel um das alte Atelier zu schliessen. */
    static void zeigen(Activity a, Ui ui, Runnable danach) {
        Point p = new Point();
        a.getWindowManager().getDefaultDisplay().getRealSize(p);
        int max = Math.max(p.x, p.y), min = Math.min(p.x, p.y);
        final Object[][] g = {{"ArtPad Pro quer", 2176, 1600}, {"ArtPad Pro hoch", 1600, 2176}, {"Dieses Display quer", max, min}, {"Dieses Display hoch", min, max}, {"Quadrat", 2048, 2048}, {"Full HD", 1920, 1080}, {"4K", 3840, 2160}};
        final android.app.Dialog[] d = new android.app.Dialog[1];
        LinearLayout s = ui.spalte();
        List<View> v = new ArrayList<>();
        Set<String> da = new HashSet<>();
        for (final Object[] x : g) if (da.add(x[1] + "x" + x[2])) v.add(ui.wahl(x[0] + "\n" + x[1] + " × " + x[2], false, () -> { d[0].dismiss(); los(a, (int) x[1], (int) x[2], danach); }));
        gruppe(ui, s, "Bildschirm", null, v);
        v = new ArrayList<>();
        for (Vorlage x : BLATT) v.add(knopf(a, ui, x, d, danach));
        v.add(ui.wahl("A4 hoch, sparsam\n1654 × 2339", false, () -> { d[0].dismiss(); los(a, 1654, 2339, danach); }));
        v.add(ui.wahl("A4 quer, sparsam\n2339 × 1654", false, () -> { d[0].dismiss(); los(a, 2339, 1654, danach); }));
        gruppe(ui, s, "Papier", "300 dpi, die sparsamen mit 200 dpi lassen mehr Ebenen zu.", v);
        v = new ArrayList<>();
        for (Vorlage x : THERMO) v.add(knopf(a, ui, x, d, danach));
        gruppe(ui, s, "Thermodrucker", "Bon und Etikett in doppelter Druckerauflösung.", v);
        v = new ArrayList<>();
        for (int i = 0; i < Graffiti.WAENDE.length; i++) v.add(wand(a, ui, i, d, danach));
        gruppe(ui, s, "Graffiti-Wand", "Startet gleich mit Wand und Sprühdose.", v);
        s.addView(ui.fett("Eigene Größe in Pixel", 15, Ui.TEXT), ui.rand(ui.lp(-1, -2), 0, 8, 0, 6));
        EditText b = ui.eingabe("2176", "Breite"), h = ui.eingabe("1600", "Höhe");
        b.setInputType(InputType.TYPE_CLASS_NUMBER); h.setInputType(InputType.TYPE_CLASS_NUMBER);
        s.addView(ui.raster(2, b, h));
        d[0] = ui.dialog("Neues Bild", s, "Eigene Größe", () -> {
            try {
                int bw = Integer.parseInt(b.getText().toString()), bh = Integer.parseInt(h.getText().toString());
                if (bw < 16 || bh < 16 || bw > 8000 || bh > 8000 || (long) bw * bh > 24_000_000L) throw new NumberFormatException();
                los(a, bw, bh, danach);
            } catch (NumberFormatException e) { ui.toast("Bitte 16 bis 8000 Pixel je Seite, zusammen höchstens 24 Megapixel."); }
        }, "Abbrechen");
    }

    private static View wand(Activity a, Ui ui, int n, android.app.Dialog[] d, Runnable danach) {
        return ui.wahl(Graffiti.WAENDE[n] + "\n2560 × 1440", false, () -> { d[0].dismiss(); a.startActivity(new Intent(a, Studio.class).putExtra("w", 2560).putExtra("h", 1440).putExtra("wand", n)); if (danach != null) danach.run(); });
    }

    private static void gruppe(Ui ui, LinearLayout s, String t, String info, List<View> v) {
        s.addView(ui.titel(t, 16), ui.rand(ui.lp(-1, -2), 0, 8, 0, info == null ? 6 : 0));
        if (info != null) s.addView(ui.text(info, 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 0, 0, 6));
        s.addView(ui.raster(2, v.toArray(new View[0])));
    }

    private static View knopf(Activity a, Ui ui, Vorlage x, android.app.Dialog[] d, Runnable danach) { return ui.wahl(x.name + "\n" + x.w + " × " + x.h, false, () -> { d[0].dismiss(); los(a, x.w, x.h, danach); }); }

    private static void los(Activity a, int w, int h, Runnable danach) {
        a.startActivity(new Intent(a, Studio.class).putExtra("w", w).putExtra("h", h));
        if (danach != null) danach.run();
    }
}

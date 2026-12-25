package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Gefuehrte Kurse: jeder Schritt wartet auf das passende Ereignis und zeigt auf den richtigen Knopf. */
final class Kurse {
    /** Schritt: Text, Ereignis (leer = Knopf „Weiter“), Markierung. */
    static final String[][][] ALLE = {
            {{"Erste Striche", "Malen, Farbe, Größe, Rückgängig", "ic_pinsel"},
                    {"Male einen Strich auf das Blatt. Drücke erst sanft, dann fester.", "strich", ""},
                    {"Tippe auf das Pinsel-Symbol, um alle Pinsel zu sehen.", "tafel:pinsel", "pinsel"},
                    {"Such dir einen anderen Pinsel aus. Die Vorschau zeigt einen echten Strich von leicht nach fest.", "pinsel:", ""},
                    {"Öffne jetzt die Farbe über den farbigen Knopf.", "tafel:farbe", "farbe"},
                    {"Außen wählst du den Farbton, innen Sättigung und Helligkeit.", "farbe", ""},
                    {"Zieh am Regler „Größe“. In der Bildmitte siehst du, wie dick der Strich wird.", "groesse", "groesse"},
                    {"Etwas misslungen? Tippe auf Rückgängig oder tippe mit zwei Fingern auf das Blatt.", "undo", "undo"},
                    {"Zieh zwei Finger auseinander, um näher heranzugehen. Drehen geht genauso.", "zoom", ""}},
            {{"Der Stift", "Druck und Neigung gezielt einsetzen", "ic_stift"},
                    {"Wähle den Bleistift: Pinsel antippen, dann „Pixel“, dann „Bleistift“.", "pinsel:bleistift", "pinsel"},
                    {"Male ganz leicht, als würdest du das Blatt nur streicheln. Der Strich bleibt hell und körnig.", "leicht", ""},
                    {"Jetzt kräftig aufdrücken. Der Strich wird dunkel und breiter.", "fest", ""},
                    {"Leg den Stift flach und schraffiere mit der Seite der Spitze. Das gibt breite, weiche Flächen. Liefert dein Stift keine Neigung, tippe auf Weiter.", "neigung", ""},
                    {"Zieh eine Linie und halte am Ende kurz still. Der Strich wird gerade.", "lineal", ""},
                    {"Die Tasten am Stift kannst du frei belegen: Radierer, Pipette, Rückgängig und mehr. Das stellst du in den Einstellungen unter „Stift“ ein.", "", "mehr"}},
            {{"Aquarell", "Nass in nass, Lasuren, Verläufe", "ic_wischer"},
                    {"Wähle „Aquarell nass“ in der Gruppe „Live“.", "pinsel:aqua_nass", "pinsel"},
                    {"Setz einen breiten Strich und schau zu: Die Farbe läuft und sammelt sich an den Rändern.", "strich:aquarell", ""},
                    {"Wechsle schnell die Farbe, solange das Blatt noch nass ist.", "farbe", "farbe"},
                    {"Male in die nasse Stelle hinein. Blau und Gelb werden dort zu Grün.", "strich:aquarell", ""},
                    {"Nimm „Klares Wasser“ und streich über einen nassen Rand. Er wird weich.", "pinsel:wasser", "pinsel"},
                    {"Streich mit dem Wasser über die Farbe.", "strich:aquarell", ""},
                    {"Trocken wird das Bild von allein. Danach legst du mit „Aquarell Lasur“ klare Schichten darüber.", "", ""}},
            {{"Öl", "Pastos malen und Farben mischen", "ic_fuellen"},
                    {"Wähle „Öl satt“ in der Gruppe „Live“.", "pinsel:oel_satt", "pinsel"},
                    {"Male eine Fläche. Du siehst die Spuren der einzelnen Borsten.", "strich:oel", ""},
                    {"Wähle eine zweite Farbe.", "farbe", "farbe"},
                    {"Zieh sie quer durch die erste. Der Pinsel nimmt Farbe mit.", "strich:oel", ""},
                    {"Nimm den „Mischpinsel“. Er hat kaum eigene Farbe und verbindet Übergänge.", "pinsel:oel_misch", "pinsel"},
                    {"Streich über die Grenze der beiden Farben.", "strich:oel", ""}},
            {{"Ebenen", "Übereinander arbeiten, ohne zu zerstören", "ic_ebenen"},
                    {"Öffne die Ebenen.", "tafel:ebenen", "ebenen"},
                    {"Leg eine neue Pixel-Ebene an.", "ebene:neu", ""},
                    {"Schließ die Tafel und male darauf. Die Ebene darunter bleibt unberührt.", "strich", ""},
                    {"Öffne die Ebenen wieder und tippe auf das Auge, um eine Ebene auszublenden.", "ebene:sicht", "ebenen"},
                    {"Unter „Füllmethode“ wählst du, wie sich Farben überlagern. „Multiplizieren“ eignet sich für Schatten.", "ebene:modus", ""},
                    {"„Schnittmaske“ zeigt eine Ebene nur dort, wo die darunter Farbe hat. So malst du Schatten, ohne über den Rand zu kommen.", "", ""}},
            {{"Vektoren und Formen", "Linien, die immer scharf bleiben", "ic_form"},
                    {"Wähle den „Vektor-Liner“ in der Gruppe „Vektor“.", "pinsel:v_liner", "pinsel"},
                    {"Zeichne eine Linie. Sie landet auf einer eigenen Vektor-Ebene.", "strich:vektor", ""},
                    {"Nimm das Werkzeug „Formen“ und zieh eine Ellipse oder ein Rechteck auf.", "form", "form"},
                    {"Tippe auf „Transformieren“. An den Griffen änderst du Größe und Drehung.", "werkzeug:trafo", "trafo"},
                    {"Zieh an einer Ecke und tippe dann auf „Übernehmen“. Die Linien bleiben gestochen scharf.", "trafo:fertig", ""},
                    {"Beim Speichern als SVG bleiben die Linien echte Vektoren.", "", "export"}},
            {{"Speichern und teilen", "PNG, PSD, PDF und mehr", "ic_export"},
                    {"Dein Bild wird automatisch in der Farbnacht-Galerie gesichert. Für andere Programme öffne „Speichern“.", "tafel:export", "export"},
                    {"Such dir ein Format aus. PSD behält die Ebenen, PNG ist gut zum Zeigen, PDF zum Drucken.", "export", ""}},
            {{"Graffiti: Dose und Tag", "Caps, saubere Linien, Farbläufer", "ic_dose"},
                    {"Öffne das Menü und tippe auf „Graffiti-Modus“.", "tafel:graffiti", "mehr"},
                    {"Such dir weiter unten in der Tafel eine Wand aus.", "wand:neu", ""},
                    {"Nimm jetzt den „Skinny Cap“. Er sprüht dünne Linien. Schließ danach die Tafel.", "pinsel:g_skinny", "pinsel"},
                    {"Zieh eine lange Linie in einem Zug. Beweg den ganzen Arm, nicht nur das Handgelenk. Zügig wird sie sauberer.", "strich:sprueh", ""},
                    {"Schreib dein Kürzel, so flüssig wie eine Unterschrift. Das ist dein Tag.", "strich:sprueh", ""},
                    {"Halte die Dose auf einer Stelle, bis die Farbe herunterläuft.", "laeufer", ""},
                    {"Nicht gewollt? Rückgängig nimmt den Strich samt Läufer weg.", "undo", "undo"},
                    {"Wechsle zum „Fat Cap“. Er deckt breit und weich. Alle Dosen findest du hinter dem Dosen-Symbol.", "pinsel:g_fat", "pinsel"},
                    {"Fülle eine Fläche: Bahnen dicht nebeneinander, immer in Bewegung bleiben.", "strich:sprueh", ""},
                    {"Mit dem Regler „Farbe läuft“ in der Dosen-Tafel stellst du ein, wie schnell Nasen entstehen. Ganz links läuft nichts.", "", "pinsel"}},
            {{"Graffiti: Das Piece", "Vom Entwurf bis zum Glanzlicht", "ic_dose"},
                    {"Öffne den Graffiti-Modus im Menü und wähle eine Wand, falls noch keine da ist.", "tafel:graffiti", "mehr"},
                    {"Nimm den „Skinny Cap“ und eine helle Farbe für den Entwurf.", "pinsel:g_skinny", ""},
                    {"Skizziere ein paar dicke Buchstaben. Lass sie sich ruhig berühren oder überlappen.", "strich:sprueh", ""},
                    {"Leg in den Ebenen eine neue Pixel-Ebene an. So bleibt der Entwurf frei zum Löschen.", "ebene:neu", "ebenen"},
                    {"Fill-in: Fülle die Buchstaben mit dem „Fat Cap“ oder „Standard Cap“.", "strich:sprueh", "pinsel"},
                    {"Nimm eine zweite Dosenfarbe für den Verlauf.", "farbe", "pinsel"},
                    {"Wähle „Sprühnebel“ und zieh ihn weich über die untere Hälfte der Buchstaben.", "pinsel:g_nebel", "pinsel"},
                    {"Outline: Leg eine weitere Ebene an und zieh die Umrisse mit „Skinny Cap“ und dunkler Farbe nach.", "ebene:neu", "ebenen"},
                    {"3D-Block: Setz an jeder Ecke eine kurze Linie nach rechts unten an und verbinde die Enden. Immer in dieselbe Richtung.", "strich:sprueh", ""},
                    {"Glanzlichter: Nimm den „Lackmarker“ und Weiß. Setz kurze Striche oben links in die Buchstaben.", "pinsel:g_lack", "pinsel"},
                    {"Saubere Kanten bekommst du mit der Auswahl. Sie wirkt wie eine Schablone: Gesprüht wird nur darin.", "", "auswahl"},
                    {"Blende die Ebene mit dem Entwurf aus. Dein erstes Piece steht. Draußen gilt: nur an freigegebenen Wänden sprühen.", "", "ebenen"}},
    };

    private final Studio s;
    private int kurs = -1, schritt;
    private FrameLayout karte;
    private Drawable puls;
    private View gezeigt;

    Kurse(Studio s) { this.s = s; }

    static View karte(Activity a, Ui ui, int i, Runnable r) {
        String[] k = ALLE[i][0];
        LinearLayout z = ui.zeile();
        z.setBackground(ui.feld(false)); z.setPadding(ui.px(12), ui.px(10), ui.px(12), ui.px(10));
        ImageView v = new ImageView(a);
        v.setImageResource(a.getResources().getIdentifier(k[2], "drawable", a.getPackageName())); v.setColorFilter(Ui.EIS);
        z.addView(v, ui.lp(26, 26));
        LinearLayout t = ui.spalte();
        t.addView(ui.fett(k[0], 15, Ui.TEXT)); t.addView(ui.text(k[1], 13, Ui.LEISE));
        z.addView(t, ui.rand(ui.lp(0, -2, 1), 12, 0, 6, 0));
        if (Pen.sp(a).getBoolean("kurs." + i, false)) { ImageView h = new ImageView(a); h.setImageResource(R.drawable.ic_haken); h.setColorFilter(Ui.GUT); h.setContentDescription("Erledigt"); z.addView(h, ui.lp(22, 22)); }
        z.setOnClickListener(x -> r.run());
        return z;
    }

    boolean laeuft() { return kurs >= 0; }

    void start(int k) { kurs = k; schritt = 1; zeigen(); }

    void anbringen() {
        karte = new FrameLayout(s);
        boolean br = s.breit();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(br ? s.ui.px(460) : -1, -2, Gravity.TOP | (br ? Gravity.CENTER_HORIZONTAL : Gravity.LEFT));
        p.setMargins(s.ui.px(br ? 0 : 8), s.oben() + s.ui.px(2), s.ui.px(br ? 0 : 8), 0);
        s.wurzel.addView(karte, p);
        if (kurs >= 0) zeigen();
    }

    void ereignis(String e) {
        if (kurs < 0 || schritt >= ALLE[kurs].length) return;
        String w = ALLE[kurs][schritt][1];
        if (w.isEmpty() || !(e.equals(w) || w.endsWith(":") && e.startsWith(w))) return;
        final int k = schritt;
        // kurze Pause, damit man das Ergebnis sieht
        karte.postDelayed(() -> { if (kurs >= 0 && schritt == k) weiter(); }, e.equals("zoom") ? 900 : 450);
    }

    /** Im Skizzenbuch gibt es statt des Reglers einen Puck. */
    private static String text(String t) { return Optik.stil == Optik.SKIZZE ? t.replace("Zieh am Regler „Größe“.", "Zieh auf dem linken Puck nach oben oder unten.") : t; }

    private void weiter() { schritt++; zeigen(); }

    private void ende() { kurs = -1; pulsWeg(); karte.removeAllViews(); }

    private void pulsWeg() { if (gezeigt != null) gezeigt.setForeground(null); gezeigt = null; }

    private void zeigen() {
        pulsWeg();
        karte.removeAllViews();
        if (kurs < 0) return;
        final Ui ui = s.ui;
        String[][] k = ALLE[kurs];
        boolean fertig = schritt >= k.length;
        LinearLayout l = ui.spalte();
        l.setBackground(ui.tafel()); l.setClickable(true);
        l.setPadding(ui.px(16), ui.px(8), ui.px(8), ui.px(12));
        LinearLayout z = ui.zeile();
        z.addView(ui.titel(k[0][0], 16), ui.lp(0, -2, 1));
        z.addView(ui.text(fertig ? "" : schritt + " von " + (k.length - 1), 13, Ui.LEISE));
        z.addView(ui.icon(R.drawable.ic_zu, "Kurs beenden", this::ende), ui.lp(44, 40));
        l.addView(z);
        TextView t = ui.text(fertig ? "Geschafft! Probier das Gelernte gleich an einem eigenen Bild aus." : text(k[schritt][0]), 16, Ui.TEXT);
        t.setPadding(0, 0, ui.px(8), ui.px(8));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        l.addView(t);
        LinearLayout b = ui.zeile();
        if (fertig) {
            Pen.sp(s).edit().putBoolean("kurs." + kurs, true).apply();
            final int n = kurs + 1;
            b.addView(ui.knopf("Fertig", n >= ALLE.length, this::ende), ui.rand(ui.lp(0, 48, 1), 0, 0, 4, 0));
            if (n < ALLE.length) b.addView(ui.knopf("Weiter: " + ALLE[n][0][0], true, () -> start(n)), ui.rand(ui.lp(0, 48, 2), 4, 0, 8, 0));
        } else {
            if (schritt > 1) b.addView(ui.knopf("Zurück", false, () -> { schritt--; zeigen(); }), ui.rand(ui.lp(-2, 46), 0, 0, 6, 0));
            b.addView(ui.knopf(k[schritt][1].isEmpty() ? "Weiter" : "Überspringen", k[schritt][1].isEmpty(), this::weiter), ui.lp(-2, 46));
            View v = s.marke(k[schritt][2]);
            if (v != null) {
                gezeigt = v;
                puls = new Ui.Schnitt(9 * ui.dp, 3 * ui.dp, new int[]{0x33C77DFF}, new int[]{Ui.VIOLETT, Ui.EIS});
                v.setForeground(puls);
            }
        }
        l.addView(b);
        karte.addView(l);
    }
}

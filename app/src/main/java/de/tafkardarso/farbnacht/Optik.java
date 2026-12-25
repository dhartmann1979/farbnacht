package de.tafkardarso.farbnacht;

import android.content.*;

/** Aussehen der Oberflaeche: Bedienart, Farbwelt, Akzent, Umgebung der Leinwand, Groesse und was im Atelier zu sehen ist. */
final class Optik {
    static final String[] WELTEN = {"Farbnacht", "Graphit", "Tageslicht"};
    static final String[] WELT_INFO = {"Tiefes Nachtblau mit Neonkanten", "Neutrales Grau, verfälscht keine Farbe", "Hell, für draußen und helle Räume"};
    static final String[] AKZENTE = {"Nachtlicht", "Glut", "Wald", "Silber"};
    static final String[] UMGEBUNGEN = {"Wie Farbwelt", "Dunkel", "Mittelgrau", "Hell"};
    static final String[] GROESSEN = {"Kompakt", "Normal", "Groß"};
    private static final float[] FAKTOR = {.88f, 1, 1.16f};
    /** Je Akzent: Schrift und Linien, Flaeche, zweite Farbe, Ende des Verlaufs. Zweite Reihe fuer Tageslicht. */
    static final int[][] FARBEN = {
            {0xFF38C6FF, 0xFF1E6BFF, 0xFFC77DFF, 0xFFB02BFF}, {0xFFFFB340, 0xFFC2410C, 0xFFFF8A6B, 0xFFE0245E},
            {0xFF5EE0A0, 0xFF0B7F56, 0xFFA6E35E, 0xFF14808F}, {0xFFDDE3EE, 0xFF5A6272, 0xFFB8C0CE, 0xFF7B8496},
            {0xFF0A5FD0, 0xFF1E6BFF, 0xFF8A2BE8, 0xFFB02BFF}, {0xFFB23A08, 0xFFC2410C, 0xFFC2185B, 0xFFE0245E},
            {0xFF0A6E4B, 0xFF0B7F56, 0xFF4C7A0B, 0xFF14808F}, {0xFF3F4654, 0xFF5A6272, 0xFF5A6272, 0xFF7B8496}};

    /** Bedienarten: Aufbau des Ateliers samt passender Optik. Gezeichnet ist alles selbst, nur die Anordnung folgt den Vorbildern. */
    static final int EIGEN = 0, KLAR = 1, WERKSTATT = 2, SKIZZE = 3, DAUMEN = 4;
    static final String[] STILE = {"Farbnacht", "Klar", "Werkstatt", "Skizzenbuch", "Daumen"};
    static final String[] VORBILD = {"Unser eigener Aufbau", "Nach Art von Procreate", "Nach Art von Clip Studio Paint und Krita", "Nach Art von Sketchbook und Infinite Painter", "Nach Art von ibis Paint"};
    static final String[] STIL_INFO = {"Werkzeuge an der Seite, Lieblingspinsel und Farben oben, Neonkanten.",
            "Viel Platz fürs Bild: Malwerkzeuge oben rechts, alles andere oben links, am Rand nur Größe, Pipette und Deckkraft.",
            "Alles gleichzeitig im Blick: Farbe und Ebenen bleiben neben dem Blatt offen, dazu eine schmale Werkzeugleiste. Am Handy ist dafür zu wenig Platz, dort liegen die Werkzeuge unten.",
            "Fast wie Papier: Werkzeuge oben, Pinselpalette am Rand und zwei Pucks. Zieh am linken für Größe und Deckkraft, am rechten für Helligkeit und Sättigung.",
            "Gut fürs Handy: Werkzeuge, Regler und Rückgängig liegen unten in Reichweite des Daumens."};
    static final String[] ECKEN = {"Angeschnitten", "Rund", "Eckig"};
    /** Was zu einer Bedienart gehoert. Jede merkt sich ihre eigenen Aenderungen. */
    private static final String[] ZAHLEN = {"o.welt", "o.akzent", "o.umgebung", "o.groesse", "o.ecken"}, SCHALTER = {"o.namen", "o.schnell", "o.druck", "o.ziehen", "o.kneifen"};
    private static final int[][] VORGABE = {{0, 0, 1, 1, 0, 1, 1, 1, 0, 0}, {1, 0, 1, 1, 1, 0, 0, 0, 0, 1}, {1, 3, 2, 0, 2, 0, 1, 1, 0, 0}, {2, 0, 3, 1, 1, 0, 1, 0, 1, 1}, {1, 1, 1, 1, 1, 1, 1, 0, 0, 1}};

    static int stil, welt, akzent, umgebung, groesse, ecken;
    static boolean namen, schnell, druck, linkshand;
    /** Gesten: drei Finger ziehen stellt den Pinsel, schnelles Zusammenkneifen passt die Ansicht ein. */
    static boolean ziehen, kneifen;
    /** Zaehlt jede Aenderung. Offene Fenster bauen sich neu, wenn ihr Stand aelter ist. */
    static int stand;
    private static boolean geladen;

    private Optik() { }

    static void laden(Context c) {
        SharedPreferences s = Pen.sp(c);
        stil = Px.clamp(s.getInt("o.stil", 0), 0, STILE.length - 1); ecken = Px.clamp(s.getInt("o.ecken", 0), 0, 2);
        ziehen = s.getBoolean("o.ziehen", false); kneifen = s.getBoolean("o.kneifen", false);
        welt = Px.clamp(s.getInt("o.welt", 0), 0, 2); akzent = Px.clamp(s.getInt("o.akzent", 0), 0, 3);
        umgebung = Px.clamp(s.getInt("o.umgebung", 1), 0, 3); groesse = Px.clamp(s.getInt("o.groesse", 1), 0, 2);
        namen = s.getBoolean("o.namen", true); schnell = s.getBoolean("o.schnell", true); druck = s.getBoolean("o.druck", true);
        linkshand = s.getBoolean("linkshand", false);
        geladen = true;
        Ui.farben();
    }

    static void bereit(Context c) { if (!geladen) laden(c); }

    static void setze(Context c, String n, int v) { Pen.sp(c).edit().putInt(n, v).apply(); laden(c); stand++; }
    static void setze(Context c, String n, boolean v) { Pen.sp(c).edit().putBoolean(n, v).apply(); laden(c); stand++; }

    /** Wechselt die Bedienart und holt ihre Optik: die zuletzt eingestellte, beim ersten Mal die Vorgabe. */
    static void stil(Context c, int neu) {
        bereit(c);
        if (neu == stil) return;
        SharedPreferences s = Pen.sp(c); SharedPreferences.Editor e = s.edit();
        for (int i = 0; i < 10; i++) {
            boolean zahl = i < 5; String n = zahl ? ZAHLEN[i] : SCHALTER[i - 5]; int alt = VORGABE[0][i];
            e.putInt("stil" + stil + "." + n, zahl ? s.getInt(n, alt) : s.getBoolean(n, alt == 1) ? 1 : 0);
            int v = s.getInt("stil" + neu + "." + n, VORGABE[neu][i]);
            if (zahl) e.putInt(n, v); else e.putBoolean(n, v == 1);
        }
        e.putInt("o.stil", neu).apply();
        laden(c); stand++;
    }

    /** Farbwelt, mit der eine Bedienart erscheinen wuerde, fuer die Vorschau. */
    static int weltVon(Context c, int n) { return n == stil ? welt : Px.clamp(Pen.sp(c).getInt("stil" + n + ".o.welt", VORGABE[n][0]), 0, 2); }

    static float faktor() { return FAKTOR[groesse]; }

    /** Farbe rund um das Blatt, 0 = Hintergrund der Farbwelt. */
    static int umgebungsFarbe() { return umgebungsFarbe(umgebung); }
    static int umgebungsFarbe(int umgebung) { return umgebung == 1 ? 0xFF1A1B1E : umgebung == 2 ? 0xFF777777 : umgebung == 3 ? 0xFFD2D3D6 : 0; }
}

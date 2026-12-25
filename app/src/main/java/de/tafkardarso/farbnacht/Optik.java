package de.tafkardarso.farbnacht;

import android.content.*;

/** Aussehen der Oberflaeche: Farbwelt, Akzent, Umgebung der Leinwand, Groesse und was im Atelier zu sehen ist. */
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

    static int welt, akzent, umgebung, groesse;
    static boolean namen, schnell, druck, linkshand;
    /** Zaehlt jede Aenderung. Offene Fenster bauen sich neu, wenn ihr Stand aelter ist. */
    static int stand;
    private static boolean geladen;

    private Optik() { }

    static void laden(Context c) {
        SharedPreferences s = Pen.sp(c);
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

    static float faktor() { return FAKTOR[groesse]; }

    /** Farbe rund um das Blatt, 0 = Hintergrund der Farbwelt. */
    static int umgebungsFarbe() { return umgebungsFarbe(umgebung); }
    static int umgebungsFarbe(int umgebung) { return umgebung == 1 ? 0xFF1A1B1E : umgebung == 2 ? 0xFF777777 : umgebung == 3 ? 0xFFD2D3D6 : 0; }
}

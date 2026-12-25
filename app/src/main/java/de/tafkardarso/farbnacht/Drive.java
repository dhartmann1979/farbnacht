package de.tafkardarso.farbnacht;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Sicherung in Google Drive ueber die Dateiauswahl von Android, ohne eigene Anmeldung und ohne Google-Bibliothek.
 * Je Bild waehlt man den Ort einmal. Danach schreibt Farbnacht nach jedem Speichern dieselbe Datei neu.
 * Die Datei im App-Speicher bleibt immer das Original, Drive bekommt eine Kopie.
 */
final class Drive {
    static final String PAKET = "com.google.android.apps.docs", MIME = "image/openraster";
    private static final int RECHTE = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    /** Eigener Faden: Ein langsames Drive darf Speichern und Laden in der App nicht aufhalten. */
    private static final ExecutorService HG = Executors.newSingleThreadExecutor();

    static boolean da(Context c) {
        try { c.getPackageManager().getPackageInfo(PAKET, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static boolean bevorzugt(Context c) { return Pen.sp(c).getBoolean("drive.an", true); }

    /** Beim ersten Verlassen eines Bildes nach dem Platz in Drive fragen? */
    static boolean fragen(Context c, String id) { return bevorzugt(c) && da(c) && ziel(c, id) == null && !Pen.sp(c).getBoolean("drive.nein." + id, false); }

    static void nurHier(Context c, String id) { Pen.sp(c).edit().putBoolean("drive.nein." + id, true).apply(); }

    static Uri ziel(Context c, String id) { String s = id == null ? null : Pen.sp(c).getString("drive." + id, null); return s == null ? null : Uri.parse(s); }

    /** Name des Ortes. Die Dateiauswahl laesst auch andere Speicher zu. */
    static String ort(Uri u) { return u != null && u.getAuthority() != null && !u.getAuthority().startsWith(PAKET) ? "gewählter Speicherort" : "Google Drive"; }

    /** Die Kopie ist so neu wie das Bild auf dem Geraet. */
    static boolean aktuell(Context c, String id) { long s = Pen.sp(c).getLong("drive.stand." + id, 0); return s != 0 && s == Store.datei(c, id).lastModified(); }

    static Intent auswahl(String name) { return new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(MIME).putExtra(Intent.EXTRA_TITLE, name + ".ora").addFlags(RECHTE | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION); }

    static void verbinden(Context c, String id, Uri u) {
        loesen(c, id);
        // Ohne dauerhaftes Recht klappt wenigstens diese eine Sicherung
        try { c.getContentResolver().takePersistableUriPermission(u, RECHTE); } catch (SecurityException e) { android.util.Log.w("Farbnacht", "Kein dauerhaftes Recht fuer die Drive-Datei", e); }
        Pen.sp(c).edit().putString("drive." + id, u.toString()).remove("drive.nein." + id).apply();
    }

    /** Vergisst die Verbindung. Die Datei in Drive bleibt liegen. */
    static void loesen(Context c, String id) {
        Uri u = ziel(c, id);
        if (u != null) try { c.getContentResolver().releasePersistableUriPermission(u, RECHTE); } catch (SecurityException e) { /* Recht war schon weg */ }
        Pen.sp(c).edit().remove("drive." + id).remove("drive.stand." + id).remove("drive.nein." + id).apply();
    }

    /** Kopiert das Bild nach Drive, wenn es dort veraltet ist. Meldet auf dem UI-Thread null oder den Fehler. */
    static void hoch(Context k, String id, Consumer<String> fertig) {
        final Context c = k.getApplicationContext();
        HG.execute(() -> {
            String fehler = null;
            final Uri u = ziel(c, id);
            final File f = Store.datei(c, id);
            if (u != null && f.exists() && !aktuell(c, id)) {
                try {
                    // Store ersetzt die Datei als Ganzes, ein offener Strom liest deshalb immer einen vollstaendigen Stand.
                    // Die Zeit vorher lesen: Kommt ein neuer Stand dazwischen, gilt die Kopie als veraltet und wird wiederholt.
                    final long stand = f.lastModified();
                    try (InputStream i = new FileInputStream(f); OutputStream o = oeffnen(c, u)) {
                        byte[] p = new byte[1 << 16]; int n;
                        while ((n = i.read(p)) > 0) o.write(p, 0, n);
                    }
                    if (u.equals(ziel(c, id))) Pen.sp(c).edit().putLong("drive.stand." + id, stand).apply();
                } catch (IOException | RuntimeException e) {
                    android.util.Log.w("Farbnacht", "Sicherung in Drive fehlgeschlagen", e);
                    fehler = e instanceof SecurityException || e instanceof FileNotFoundException ? "Die Datei ist nicht erreichbar." : String.valueOf(e.getMessage());
                }
            }
            final String x = fehler;
            if (fertig != null) new Handler(Looper.getMainLooper()).post(() -> fertig.accept(x));
        });
    }

    /** Nicht jeder Speicher kennt jeden Schreibmodus, Drive lehnte „wt“ zeitweise ab. */
    private static OutputStream oeffnen(Context c, Uri u) throws IOException {
        IOException fehler = null;
        for (String m : new String[]{"wt", "rwt", "w"}) {
            try {
                OutputStream o = c.getContentResolver().openOutputStream(u, m);
                if (o == null) continue;
                // „w“ kuerzt eine vorhandene Datei seit Android 10 nicht mehr von selbst
                if (m.equals("w") && o instanceof FileOutputStream) try { ((FileOutputStream) o).getChannel().truncate(0); } catch (IOException e) { /* Leitung statt Datei: beginnt ohnehin leer */ }
                return o;
            } catch (FileNotFoundException | IllegalArgumentException | UnsupportedOperationException e) { fehler = e instanceof IOException ? (IOException) e : new IOException(e); }
        }
        throw fehler != null ? fehler : new FileNotFoundException("Speicherort antwortet nicht");
    }

    /** Holt Sicherungen nach, die ohne Internet oder beim Beenden liegen geblieben sind. */
    static void nachholen(Context c) { for (String id : Store.liste(c)) if (ziel(c, id) != null && !aktuell(c, id)) hoch(c, id, null); }
}

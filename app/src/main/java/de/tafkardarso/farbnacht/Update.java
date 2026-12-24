package de.tafkardarso.farbnacht;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * Sucht neue Versionen in den GitHub-Releases, laedt sie und uebergibt sie an Android.
 * Ab Android 12 installiert Android die eigene App ohne Rueckfrage, sobald Farbnacht einmal als Quelle erlaubt ist.
 */
final class Update {
    static final String REPO = "https://github.com/dhartmann1979/farbnacht";
    static final int ERLAUBNIS = 71;
    /** Quelle der Versionsinfo. Nur die Tests setzen hier etwas anderes ein. */
    static String quelle = REPO + "/releases/latest/download/update.json";
    private static final ExecutorService NETZ = Executors.newSingleThreadExecutor();
    private static final Handler HAUPT = new Handler(Looper.getMainLooper());
    private static final long PAUSE = 60 * 60 * 1000;

    /** Gefundene neuere Version, sonst null. */
    static Stand da;
    /** Text zum laufenden Vorgang, sonst null. */
    static String lauf;
    /** Letzter Fehler beim Installieren, sonst null. */
    static String fehler;
    /** Wird bei jeder Aenderung im Hauptthread gerufen. */
    static Runnable anzeige;
    private static long zuletzt = -PAUSE;

    static final class Stand {
        final int code; final String name, neu, sha, url; final long groesse;
        Stand(JSONObject o) throws JSONException {
            code = o.getInt("versionCode"); name = o.getString("versionName"); neu = o.optString("neu", "").trim();
            sha = o.getString("sha256"); groesse = o.getLong("groesse");
            url = o.getString("apk"); // Android laesst nur https zu
        }
    }

    private Update() { }

    static int eigenerCode(Context c) {
        try { return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); }
        catch (PackageManager.NameNotFoundException e) { return Integer.MAX_VALUE; }
    }

    static boolean automatisch(Context c) { return Pen.sp(c).getBoolean("update.auto", true); }

    /** Beim Oeffnen der Startseite: hoechstens einmal je Stunde und ohne Fehlermeldung. */
    static void vonSelbst(Context c) {
        if (!automatisch(c) || lauf != null || SystemClock.elapsedRealtime() - zuletzt < PAUSE) return;
        suchen(c, null);
    }

    /** Sucht nach einer neueren Version. ergebnis bekommt einen Satz fuer den Nutzer, null bei stiller Suche. */
    static void suchen(Context x, java.util.function.Consumer<String> ergebnis) {
        final Context c = x.getApplicationContext();
        zuletzt = SystemClock.elapsedRealtime();
        NETZ.execute(() -> {
            Stand s = null; String text;
            try {
                HttpURLConnection v = oeffnen(quelle);
                try (InputStream i = v.getInputStream()) { s = new Stand(new JSONObject(lesen(i))); }
                finally { v.disconnect(); }
                if (s.code <= eigenerCode(c)) s = null;
                text = s == null ? "Du hast die neueste Version." : "Version " + s.name + " ist da.";
            } catch (FileNotFoundException e) { text = "Es gibt noch keine veröffentlichte Version."; }
            catch (IOException | JSONException e) { text = "Die Suche hat nicht geklappt. Bist du online?"; HAUPT.post(() -> zuletzt = -PAUSE); }
            final Stand n = s; final String t = text;
            HAUPT.post(() -> { if (n != null && lauf == null) da = n; melden(); if (ergebnis != null) ergebnis.accept(t); });
        });
    }

    /** Ein Tipp: Erlaubnis pruefen, laden, pruefen, installieren. */
    static void installieren(android.app.Activity a, Ui ui) {
        if (da == null || lauf != null) return;
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            ui.dialog("Einmal erlauben", ui.text("Android fragt einmalig, ob Farbnacht Updates installieren darf. Schalte auf der nächsten Seite den Schalter für diese Quelle ein und geh zurück. Danach startet das Update von selbst.", 15, Ui.LEISE), "Weiter", () -> {
                try { a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())), ERLAUBNIS); }
                catch (ActivityNotFoundException e) { ui.toast("Die Einstellung fehlt auf diesem Gerät."); }
            }, "Abbrechen");
            return;
        }
        starten(a.getApplicationContext(), da);
    }

    private static void starten(Context c, Stand s) {
        fehler = null; stand("Wird geladen …");
        NETZ.execute(() -> {
            PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(c.getPackageName()); p.setSize(s.groesse);
                if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                id = pi.createSession(p);
                try (PackageInstaller.Session z = pi.openSession(id)) {
                    laden(s, z);
                    stand("Wird installiert …");
                    // Hinter alle offenen Speichervorgaenge einreihen, denn Android beendet die App beim Update.
                    Store.HG.submit(() -> { }).get();
                    Pen.sp(c).edit().putInt("update.code", s.code).putString("update.neu", s.neu).commit();
                    int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    z.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Empfang.class), f).getIntentSender());
                }
            } catch (IOException | GeneralSecurityException | RuntimeException | ExecutionException | InterruptedException e) {
                if (id >= 0) try { pi.abandonSession(id); } catch (RuntimeException ignored) { }
                gescheitert(e instanceof SignatureException ? e.getMessage() : "Das Update konnte nicht geladen werden. Prüfe die Verbindung und versuche es noch einmal.");
            }
        });
    }

    private static void laden(Stand s, PackageInstaller.Session z) throws IOException, GeneralSecurityException {
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        HttpURLConnection v = oeffnen(s.url);
        long n = 0; int alt = -1;
        try (InputStream i = v.getInputStream(); OutputStream o = z.openWrite("farbnacht", 0, s.groesse)) {
            byte[] b = new byte[65536];
            for (int k; (k = i.read(b)) > 0; ) {
                n += k;
                if (n > s.groesse) break;
                o.write(b, 0, k); m.update(b, 0, k);
                int q = (int) (n * 100 / s.groesse);
                if (q != alt) { alt = q; stand("Wird geladen … " + q + " %"); }
            }
            z.fsync(o);
        } finally { v.disconnect(); }
        StringBuilder h = new StringBuilder();
        for (byte x : m.digest()) h.append(String.format("%02x", x));
        if (n != s.groesse || !h.toString().equalsIgnoreCase(s.sha)) throw new SignatureException("Die geladene Datei ist unvollständig oder verändert. Sie wurde nicht installiert.");
    }

    private static HttpURLConnection oeffnen(String u) throws IOException {
        HttpURLConnection v = (HttpURLConnection) new URL(u).openConnection();
        v.setConnectTimeout(15000); v.setReadTimeout(30000);
        v.setRequestProperty("User-Agent", "Farbnacht"); v.setUseCaches(false);
        return v;
    }

    private static String lesen(InputStream i) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int k; (k = i.read(b)) > 0 && o.size() < 262144; ) o.write(b, 0, k);
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void stand(String s) { HAUPT.post(() -> { lauf = s; melden(); }); }
    private static void gescheitert(String s) { HAUPT.post(() -> { lauf = null; fehler = s; melden(); }); }
    private static void melden() { if (anzeige != null) anzeige.run(); }

    /** Rueckmeldung von Android zur Installation. */
    public static final class Empfang extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent f = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (f == null) { gescheitert("Android hat die Installation nicht gestartet."); return; }
                stand("Bitte die Installation bestätigen …");
                c.startActivity(f.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (s == PackageInstaller.STATUS_SUCCESS) { HAUPT.post(() -> { lauf = null; da = null; melden(); }); }
            else if (s == PackageInstaller.STATUS_FAILURE_ABORTED) gescheitert("Die Installation wurde abgebrochen.");
            else if (s == PackageInstaller.STATUS_FAILURE_STORAGE) gescheitert("Für das Update fehlt Speicherplatz.");
            else if (s == PackageInstaller.STATUS_FAILURE_CONFLICT || s == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) gescheitert("Das Update passt nicht zur installierten App.");
            else if (s == PackageInstaller.STATUS_FAILURE_BLOCKED) gescheitert("Android oder Play Protect hat das Update blockiert.");
            else gescheitert("Android hat das Update abgelehnt: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
    }

    // ---------- Oberflaeche ----------
    /** Karte fuer die Startseite. Leer und unsichtbar, solange es nichts zu melden gibt. */
    static LinearLayout karte(android.app.Activity a, Ui ui) {
        LinearLayout k = ui.spalte();
        k.setBackground(ui.tafel()); k.setPadding(ui.px(18), ui.px(14), ui.px(18), ui.px(16));
        final TextView knopf = ui.knopf("Jetzt aktualisieren", true, () -> installieren(a, ui));
        final TextView titel = ui.titel("", 19), neu = ui.text("", 14, Ui.LEISE), f = ui.text("", 14, Ui.WARN);
        k.addView(titel, ui.lp(-1, -2)); k.addView(neu, ui.rand(ui.lp(-1, -2), 0, 6, 0, 0)); k.addView(f, ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        k.addView(ui.text("Farbnacht schließt sich beim Aktualisieren. Öffne es danach einfach wieder, deine Bilder bleiben erhalten.", 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 8, 0, 10));
        k.addView(knopf, ui.lp(-1, 52));
        Runnable r = () -> {
            k.setVisibility(da == null ? android.view.View.GONE : android.view.View.VISIBLE);
            if (da == null) return;
            titel.setText("Version " + da.name + " ist da");
            neu.setText(da.neu); neu.setVisibility(da.neu.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
            f.setText(fehler); f.setVisibility(fehler == null ? android.view.View.GONE : android.view.View.VISIBLE);
            knopf.setText(lauf == null ? "Jetzt aktualisieren" : lauf); knopf.setEnabled(lauf == null);
        };
        r.run(); anzeige = r;
        return k;
    }

    /** Einstellungen zu Updates: Schalter und Suche von Hand. */
    static void fenster(android.app.Activity a, Ui ui) {
        LinearLayout s = ui.spalte();
        s.addView(ui.schalter("Automatisch suchen", "Farbnacht fragt beim Öffnen bei GitHub nach einer neuen Version.", automatisch(a), an -> Pen.sp(a).edit().putBoolean("update.auto", an).apply()));
        ui.dialog("Updates", s, "Jetzt suchen", () -> { ui.toast("Suche läuft …"); suchen(a, t -> { if (!a.isDestroyed()) ui.toast(t); }); }, "Schließen");
    }

    /** Nach einem Update einmal zeigen, was neu ist. */
    static void neuigkeiten(android.app.Activity a, Ui ui) {
        SharedPreferences p = Pen.sp(a);
        if (p.getInt("update.code", -1) != eigenerCode(a)) return;
        String neu = p.getString("update.neu", "");
        p.edit().remove("update.code").remove("update.neu").apply();
        ui.dialog("Farbnacht ist aktuell", ui.text(neu.isEmpty() ? "Das Update ist installiert." : neu, 15, Ui.LEISE), "Los geht's", null, null);
    }
}

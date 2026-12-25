package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.text.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.json.*;

/**
 * Ideen-Birne: Wunsch oder Fehler aufschreiben und ohne GitHub-Konto direkt aus der App senden.
 * Die Zwischenstelle (Ordner relais) legt daraus ein GitHub-Issue an. Was nicht rausgeht, wartet im Postausgang.
 */
final class Idee {
    /** Adresse der Zwischenstelle. Nur die Tests setzen in stelle etwas anderes ein. */
    static final String STELLE = "https://farbnacht-ideen.tafkardarso.workers.dev/";
    static String stelle = STELLE;
    private static final ExecutorService NETZ = Executors.newSingleThreadExecutor();
    private static final Handler HAUPT = new Handler(Looper.getMainLooper());

    private Idee() { }

    static void zeigen(Activity a, Ui ui) {
        SharedPreferences sp = Pen.sp(a);
        final boolean[] fehler = {sp.getBoolean("idee.fehler", false)}, geraet = {true};
        LinearLayout s = ui.spalte();
        TextView[] w = new TextView[2];
        Runnable[] neu = new Runnable[1];
        EditText t = ui.eingabe(sp.getString("idee.titel", ""), "Kurz in einem Satz"), b = ui.eingabe(sp.getString("idee.text", ""), "");
        w[0] = ui.wahl("Wunsch", true, () -> { fehler[0] = false; neu[0].run(); });
        w[1] = ui.wahl("Fehler", false, () -> { fehler[0] = true; neu[0].run(); });
        neu[0] = () -> {
            for (int i = 0; i < 2; i++) { boolean an = fehler[0] == (i == 1); w[i].setBackground(ui.feld(an)); w[i].setTextColor(an ? Ui.TEXT : Ui.LEISE); w[i].setSelected(an); }
            b.setHint(fehler[0] ? "Was hast du gemacht, und was ist passiert?" : "Was wünschst du dir, und wobei hilft es dir?");
        };
        neu[0].run();
        t.setSelectAllOnFocus(false); b.setSelectAllOnFocus(false);
        t.setSingleLine(true); t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        b.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        b.setMinLines(4); b.setGravity(android.view.Gravity.TOP); b.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4000)});
        s.addView(ui.raster(2, w));
        s.addView(t, ui.rand(ui.lp(-1, -2), 0, 4, 0, 8));
        s.addView(b, ui.lp(-1, -2));
        s.addView(ui.schalter("Gerätedaten beilegen", daten(a), true, an -> geraet[0] = an), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        s.addView(ui.text("Der Eintrag ist danach für alle auf GitHub zu sehen, ohne deinen Namen. Schreib bitte nichts Privates hinein.", 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        ui.dialog("Idee oder Fehler", s, "Senden", () -> {
            String ti = t.getText().toString().trim();
            if (ti.isEmpty()) { ui.toast("Bitte schreib kurz, worum es geht."); zeigen(a, ui); return; }
            einwerfen(a, fehler[0], ti, b.getText().toString().trim(), geraet[0] ? daten(a) : "");
            sp.edit().remove("idee.titel").remove("idee.text").remove("idee.fehler").apply();
            ui.toast("Wird gesendet …");
            final Context c = a.getApplicationContext();
            leeren(c, x -> Toast.makeText(c, x, Toast.LENGTH_LONG).show());
        }, "Schließen");
        // Jede Eingabe sofort merken, damit ein Entwurf das Schliessen uebersteht.
        TextWatcher merken = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int i, int k, int n) { }
            @Override public void onTextChanged(CharSequence c, int i, int k, int n) { }
            @Override public void afterTextChanged(Editable e) { sp.edit().putString("idee.titel", t.getText().toString()).putString("idee.text", b.getText().toString()).putBoolean("idee.fehler", fehler[0]).apply(); }
        };
        t.addTextChangedListener(merken); b.addTextChangedListener(merken);
    }

    static String daten(Context c) {
        String v = "";
        try { v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        Pen p = Pen.laden(c);
        return "Farbnacht " + v + ", Android " + Build.VERSION.RELEASE + ", " + Build.MANUFACTURER + " " + Build.MODEL + (p.gemessen > 0 ? ", Stift mit " + p.gemessen + " Stufen" : "");
    }

    // ---------- Postausgang ----------
    private static synchronized JSONArray post(Context c) {
        try { return new JSONArray(Pen.sp(c).getString("idee.post", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    static synchronized void einwerfen(Context c, boolean fehler, String titel, String text, String geraet) {
        try {
            // An der id erkennt die Zwischenstelle einen Eintrag wieder, der schon angekommen ist.
            JSONObject o = new JSONObject().put("id", UUID.randomUUID().toString()).put("art", fehler ? "fehler" : "wunsch").put("titel", titel).put("text", text).put("geraet", geraet.substring(0, Math.min(200, geraet.length())));
            Pen.sp(c).edit().putString("idee.post", post(c).put(o).toString()).commit();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private static synchronized void entfernen(Context c, String id) {
        JSONArray alt = post(c), neu = new JSONArray();
        for (int i = 0; i < alt.length(); i++) if (!id.equals(alt.optJSONObject(i).optString("id"))) neu.put(alt.optJSONObject(i));
        Pen.sp(c).edit().putString("idee.post", neu.toString()).commit();
    }

    /** Beim Oeffnen der Startseite: liegen gebliebene Eintraege nachsenden. */
    static void nachholen(Context x) {
        final Context c = x.getApplicationContext();
        if (post(c).length() > 0) leeren(c, null);
    }

    /** Sendet alles im Postausgang. ergebnis bekommt einen Satz fuer den Nutzer, null beim stillen Nachsenden. */
    static void leeren(Context c, Consumer<String> ergebnis) {
        NETZ.execute(() -> {
            String satz = null;
            JSONArray p = post(c);
            for (int i = 0; i < p.length(); i++) {
                JSONObject o = p.optJSONObject(i);
                try {
                    int nr = senden(o);
                    entfernen(c, o.optString("id"));
                    satz = "Danke! Dein Eintrag ist angekommen, er hat die Nummer " + nr + ".";
                } catch (IOException | JSONException e) {
                    satz = "Gerade nicht erreichbar. Dein Eintrag ist gespeichert, Farbnacht sendet ihn später von selbst.";
                    break;
                }
            }
            final String s = satz;
            if (ergebnis != null && s != null) HAUPT.post(() -> ergebnis.accept(s));
        });
    }

    private static int senden(JSONObject o) throws IOException, JSONException {
        byte[] b = o.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection v = (HttpURLConnection) new URL(stelle).openConnection();
        try {
            v.setConnectTimeout(15000); v.setReadTimeout(30000);
            v.setRequestProperty("User-Agent", "Farbnacht"); v.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            v.setDoOutput(true); v.setFixedLengthStreamingMode(b.length);
            try (OutputStream a = v.getOutputStream()) { a.write(b); }
            int s = v.getResponseCode();
            if (s != 200 && s != 201) throw new IOException("Antwort " + s);
            ByteArrayOutputStream a = new ByteArrayOutputStream();
            byte[] t = new byte[1024];
            try (InputStream i = v.getInputStream()) { for (int k; (k = i.read(t)) > 0 && a.size() < 16384; ) a.write(t, 0, k); }
            return new JSONObject(new String(a.toByteArray(), StandardCharsets.UTF_8)).getInt("nummer");
        } finally { v.disconnect(); }
    }
}

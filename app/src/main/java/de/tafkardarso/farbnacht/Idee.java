package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.text.*;
import android.widget.*;

/** Ideen-Birne: Wunsch oder Fehler aufschreiben und als vorausgefuelltes GitHub-Issue im Browser oeffnen. */
final class Idee {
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
        b.setMinLines(4); b.setGravity(android.view.Gravity.TOP); b.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1200)});
        s.addView(ui.raster(2, w));
        s.addView(t, ui.rand(ui.lp(-1, -2), 0, 4, 0, 8));
        s.addView(b, ui.lp(-1, -2));
        s.addView(ui.schalter("Gerätedaten beilegen", daten(a), true, an -> geraet[0] = an), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        s.addView(ui.text("Im Browser siehst du alles noch einmal und schickst es dort ab. Du brauchst ein GitHub-Konto, der Eintrag ist öffentlich.", 13, Ui.LEISE), ui.rand(ui.lp(-1, -2), 0, 6, 0, 0));
        ui.dialog("Idee oder Fehler", s, "Auf GitHub öffnen", () -> {
            String ti = t.getText().toString().trim();
            if (ti.isEmpty()) { ui.toast("Bitte schreib kurz, worum es geht."); zeigen(a, ui); return; }
            if (oeffnen(a, adresse(fehler[0], ti, b.getText().toString().trim(), geraet[0] ? daten(a) : ""))) sp.edit().remove("idee.titel").remove("idee.text").remove("idee.fehler").apply();
            else ui.toast("Kein Browser gefunden. Dein Text bleibt gespeichert.");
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

    /** Die Feldnamen gehoeren zu .github/ISSUE_TEMPLATE/wunsch.yml und fehler.yml. */
    static Uri adresse(boolean fehler, String titel, String text, String geraet) {
        return Uri.parse(Update.REPO + "/issues/new").buildUpon().appendQueryParameter("template", fehler ? "fehler.yml" : "wunsch.yml")
                .appendQueryParameter("title", titel).appendQueryParameter("beschreibung", text).appendQueryParameter("geraet", geraet).build();
    }

    /** Bevorzugt den Browser, weil die GitHub-App vorausgefuellte Felder verwerfen kann. */
    private static boolean oeffnen(Activity a, Uri u) {
        try { a.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER).setData(u)); return true; }
        catch (ActivityNotFoundException e) {
            try { a.startActivity(new Intent(Intent.ACTION_VIEW, u)); return true; }
            catch (ActivityNotFoundException f) { return false; }
        }
    }
}

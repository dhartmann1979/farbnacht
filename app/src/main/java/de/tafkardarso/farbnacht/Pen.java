package de.tafkardarso.farbnacht;

import android.content.*;
import android.view.*;
import java.util.*;

/** Stiftprofil: Kennlinie mit 4096 Stufen, Neigung, Versatz, Tasten und Handballen. */
final class Pen {
    static final int STUFEN = 4096;
    static final String[] AKTION = {"Nichts", "Radierer (gedrückt halten)", "Pipette", "Rückgängig", "Hand (verschieben)", "Letzter Pinsel", "Farben öffnen"};

    float lo = 0.01f, hi = 1, gamma = 1, tiltNull = .35f, dx, dy;
    boolean tiltAn = true, kalibriert, stiftGesehen;
    int taste1 = 1, taste2 = 2, ende = 1;
    /** 0 automatisch (Finger malt nur, solange kein Stift erkannt wurde), 1 nur Stift, 2 Finger malt immer. */
    int finger;
    boolean ballen = true;
    String geraet = "";
    int gemessen;
    private final float[] lut = new float[STUFEN + 1];

    Pen() { bauen(); }

    /** Tabelle mit 4096 Schritten; dazwischen wird interpoliert, feinere Stifte verlieren also nichts. */
    void bauen() {
        float s = Math.max(.02f, hi - lo);
        for (int i = 0; i <= STUFEN; i++) {
            float t = Px.clamp((i / (float) STUFEN - lo) / s, 0, 1);
            lut[i] = (float) Math.pow(t, gamma);
        }
    }

    float druck(float p) {
        float f = Px.clamp(p, 0, 1) * STUFEN;
        int i = (int) f;
        return i >= STUFEN ? lut[STUFEN] : lut[i] + (lut[i + 1] - lut[i]) * (f - i);
    }

    /** Neigung 0..1: 0 bis zur ueblichen Haltung, 1 bei flach gelegtem Stift. */
    float neigung(float t) { return tiltAn ? Px.clamp((t - tiltNull - .12f) / Math.max(.2f, 1.15f - tiltNull - .12f), 0, 1) : 0; }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("farbnacht", 0); }

    static Pen laden(Context c) {
        SharedPreferences s = sp(c);
        Pen p = new Pen();
        p.lo = s.getFloat("p.lo", p.lo); p.hi = s.getFloat("p.hi", p.hi); p.gamma = s.getFloat("p.gamma", 1);
        p.tiltNull = s.getFloat("p.tilt", p.tiltNull); p.tiltAn = s.getBoolean("p.tiltAn", true);
        p.dx = s.getFloat("p.dx", 0); p.dy = s.getFloat("p.dy", 0);
        p.taste1 = s.getInt("p.t1", 1); p.taste2 = s.getInt("p.t2", 2); p.ende = s.getInt("p.ende", 1);
        p.finger = s.getInt("p.finger", 0); p.ballen = s.getBoolean("p.ballen", true);
        p.kalibriert = s.getBoolean("p.kal", false); p.stiftGesehen = s.getBoolean("p.da", false);
        p.geraet = s.getString("p.name", ""); p.gemessen = s.getInt("p.stufen", 0);
        p.bauen();
        return p;
    }

    void sichern(Context c) {
        sp(c).edit().putFloat("p.lo", lo).putFloat("p.hi", hi).putFloat("p.gamma", gamma).putFloat("p.tilt", tiltNull).putBoolean("p.tiltAn", tiltAn)
                .putFloat("p.dx", dx).putFloat("p.dy", dy).putInt("p.t1", taste1).putInt("p.t2", taste2).putInt("p.ende", ende)
                .putInt("p.finger", finger).putBoolean("p.ballen", ballen).putBoolean("p.kal", kalibriert).putBoolean("p.da", stiftGesehen)
                .putString("p.name", geraet).putInt("p.stufen", gemessen).apply();
    }

    static boolean stift(MotionEvent e, int i) {
        int t = e.getToolType(i);
        return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER;
    }

    boolean fingerMalt() { return finger == 2 || finger == 0 && !stiftGesehen; }

    /** Kennlinie aus drei Messungen: leicht, normal, kraeftig. Gibt null oder eine Fehlermeldung zurueck. */
    String berechnen(List<Float> leicht, List<Float> normal, List<Float> fest) {
        float l = quantil(leicht, .1f), n = quantil(normal, .5f), f = quantil(fest, .85f);
        if (f - l < .06f) return "Leichter und kräftiger Druck liegen zu nah beieinander. Bitte wiederhole die Messung mit deutlicherem Unterschied.";
        lo = Math.max(0, l * .75f);
        hi = Px.clamp(f, lo + .05f, 1);
        float t = Px.clamp((n - lo) / (hi - lo), .04f, .96f);
        gamma = Px.clamp((float) (Math.log(.45) / Math.log(t)), .35f, 3f);
        kalibriert = true;
        bauen();
        return null;
    }

    static float quantil(List<Float> a, float q) {
        if (a.isEmpty()) return 0;
        List<Float> s = new ArrayList<>(a);
        Collections.sort(s);
        return s.get(Math.min(s.size() - 1, (int) (q * s.size())));
    }

    /** Misst, wie viele Druckstufen Stift und Tablet wirklich liefern. */
    static final class Stufen {
        final TreeSet<Float> werte = new TreeSet<>();
        void dazu(float p) { if (p > 0 && p < 1 && werte.size() < 6000) werte.add(p); }

        /** Erkannte Aufloesung (256, 512 ... 65536) oder 0, wenn noch zu wenige Werte vorliegen. */
        int erkannt() {
            if (werte.size() < 24) return 0;
            for (int n = 256; n <= 65536; n *= 2) for (int m = n - 1; m <= n; m++) {
                int ok = 0;
                for (float v : werte) if (Math.abs(v * m - Math.round(v * m)) < .02f + m * 2e-7f) ok++;
                if (ok >= werte.size() * .97f) return n;
            }
            float d = 1, a = -1;
            for (float v : werte) { if (a >= 0 && v - a > 1e-5f) d = Math.min(d, v - a); a = v; }
            int n = 256;
            while (n < 1 / d && n < 65536) n *= 2;
            return n;
        }
    }
}

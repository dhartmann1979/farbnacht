package de.tafkardarso.farbnacht;

import android.content.SharedPreferences;
import java.util.*;

/** Pinselvorlage. Alle Werte 0..1, ausser groesse (Pixel) und winkel (Grad). */
final class Brush {
    enum Art { DECKEND, AUFBAU, AQUARELL, OEL, WISCH, RADIERER, VEKTOR, SPRUEH }

    final String id, name, gruppe;
    final Art art;
    float groesse, deck = 1, fluss = 1, haerte = 1, abstand = .12f, korn, grob, glatt = .25f;
    float pGroesse, pDeck, neigung, winkel, rund = 1, streuung, wasser = .6f, farbmenge = .6f;
    /** Spruehdosen nutzen zwei Werte anders: wasser = wie leicht die Farbe laeuft, farbmenge = Spruehnebel neben dem Strahl. */
    float maxGroesse = 300;
    private float[] std;

    Brush(String id, String n, String g, Art a, float gr) { this.id = id; name = n; gruppe = g; art = a; groesse = gr; }

    Brush w(float deck, float fluss, float haerte, float abstand) { this.deck = deck; this.fluss = fluss; this.haerte = haerte; this.abstand = abstand; return this; }
    Brush d(float pGroesse, float pDeck, float neigung) { this.pGroesse = pGroesse; this.pDeck = pDeck; this.neigung = neigung; return this; }
    Brush k(float korn, float grob, float streuung) { this.korn = korn; this.grob = grob; this.streuung = streuung; return this; }
    Brush f(float rund, float winkel) { this.rund = rund; this.winkel = winkel; return this; }
    Brush n(float wasser, float menge) { this.wasser = wasser; farbmenge = menge; return this; }

    float[] werte() { return new float[]{groesse, deck, fluss, haerte, abstand, korn, grob, glatt, pGroesse, pDeck, neigung, winkel, rund, streuung, wasser, farbmenge}; }

    void setze(float[] v) {
        groesse = v[0]; deck = v[1]; fluss = v[2]; haerte = v[3]; abstand = v[4]; korn = v[5]; grob = v[6]; glatt = v[7];
        pGroesse = v[8]; pDeck = v[9]; neigung = v[10]; winkel = v[11]; rund = v[12]; streuung = v[13]; wasser = v[14]; farbmenge = v[15];
    }

    /** Eigene Werte, zum Rechnen im Hintergrund. */
    Brush kopie() { Brush b = new Brush(id, name, gruppe, art, groesse); b.setze(werte()); b.maxGroesse = maxGroesse; b.std = std; return b; }

    /** Radierer und Wischer malen nicht, sie bearbeiten nur. */
    boolean malt() { return !gruppe.equals("Radierer") && !gruppe.equals("Wischer"); }

    void standard() { setze(std); }

    void sichern(SharedPreferences sp) {
        StringBuilder b = new StringBuilder();
        for (float f : werte()) b.append(f).append(' ');
        sp.edit().putString("pinsel." + id, b.toString().trim()).apply();
    }

    void laden(SharedPreferences sp) {
        String s = sp.getString("pinsel." + id, null);
        if (s == null) return;
        try {
            String[] t = s.split(" ");
            float[] v = new float[t.length];
            for (int i = 0; i < v.length; i++) v[i] = Float.parseFloat(t[i]);
            if (v.length == std.length) setze(v);
        } catch (NumberFormatException ignored) { }
    }

    static List<Brush> alle() {
        List<Brush> l = new ArrayList<>();
        l.add(new Brush("aqua_nass", "Aquarell nass", "Live", Art.AQUARELL, 70).w(1, .5f, .55f, .12f).d(.6f, .6f, 0).n(.85f, .5f));
        l.add(new Brush("aqua_lasur", "Aquarell Lasur", "Live", Art.AQUARELL, 46).w(1, .7f, .85f, .1f).d(.75f, .5f, 0).n(.35f, .6f));
        l.add(new Brush("wasser", "Klares Wasser", "Live", Art.AQUARELL, 80).w(1, 0, .6f, .12f).d(.5f, .3f, 0).n(1, 0));
        l.add(new Brush("oel_satt", "Öl satt", "Live", Art.OEL, 54).w(1, .9f, .9f, .06f).d(.45f, .4f, 0).k(.15f, 0, 0).n(0, .8f));
        l.add(new Brush("oel_trocken", "Öl trocken", "Live", Art.OEL, 64).w(1, .75f, .85f, .06f).d(.4f, .8f, 0).k(.75f, 0, 0).n(0, .55f));
        l.add(new Brush("oel_misch", "Mischpinsel", "Live", Art.OEL, 60).w(1, .85f, .8f, .06f).d(.4f, .5f, 0).k(.1f, 0, 0).n(0, .12f));
        l.add(new Brush("bleistift", "Bleistift", "Pixel", Art.AUFBAU, 7).w(.92f, .5f, .7f, .1f).d(.35f, .85f, .9f).k(.75f, 0, 0));
        l.add(new Brush("tusche", "Tusche", "Pixel", Art.DECKEND, 14).w(1, 1, 1, .07f).d(.92f, 0, 0));
        l.add(new Brush("feder", "Bandzugfeder", "Pixel", Art.DECKEND, 24).w(1, 1, 1, .05f).d(.3f, 0, 0).f(.16f, 40));
        l.add(new Brush("marker", "Marker", "Pixel", Art.DECKEND, 36).w(.55f, 1, .95f, .08f).d(.1f, .15f, 0).k(.12f, 0, 0).f(.55f, 30));
        l.add(new Brush("airbrush", "Airbrush", "Pixel", Art.AUFBAU, 120).w(1, .12f, 0, .1f).d(.2f, .9f, .2f));
        l.add(new Brush("kohle", "Zeichenkohle", "Pixel", Art.AUFBAU, 34).w(.95f, .42f, .6f, .1f).d(.35f, .8f, .8f).k(.95f, .6f, .06f));
        l.add(new Brush("kreide", "Pastellkreide", "Pixel", Art.AUFBAU, 48).w(1, .7f, .85f, .1f).d(.25f, .55f, .5f).k(.85f, 1, .03f));
        l.add(new Brush("gouache", "Gouache", "Pixel", Art.DECKEND, 44).w(1, 1, .92f, .06f).d(.55f, .12f, 0).k(.22f, .5f, 0));
        l.add(new Brush("v_liner", "Vektor-Liner", "Vektor", Art.VEKTOR, 8).w(1, 1, 1, .2f).d(.75f, 0, 0));
        l.add(new Brush("v_kontur", "Vektor-Kontur", "Vektor", Art.VEKTOR, 6).w(1, 1, 1, .2f).d(0, 0, 0));
        l.add(new Brush("radierer", "Radierer hart", "Radierer", Art.RADIERER, 40).w(1, 1, .92f, .08f).d(.5f, 0, 0));
        l.add(new Brush("radierer_weich", "Radierer weich", "Radierer", Art.RADIERER, 90).w(1, .3f, .1f, .1f).d(.2f, .8f, 0));
        l.add(new Brush("knete", "Knetgummi", "Radierer", Art.RADIERER, 50).w(1, .25f, .4f, .1f).d(.3f, .8f, 0).k(.6f, .4f, 0));
        l.add(new Brush("wischer", "Wischer", "Wischer", Art.WISCH, 60).w(1, .75f, .4f, .05f).d(.2f, .7f, 0));
        l.add(new Brush("papierwischer", "Papierwischer", "Wischer", Art.WISCH, 26).w(1, .6f, .5f, .06f).d(.3f, .7f, 0).k(.4f, 0, 0));
        l.add(new Brush("g_skinny", "Skinny Cap", "Graffiti", Art.SPRUEH, 20).w(1, .5f, .5f, .1f).d(.25f, .4f, 0).k(.3f, 0, 0).n(.45f, .25f));
        l.add(new Brush("g_standard", "Standard Cap", "Graffiti", Art.SPRUEH, 54).w(1, .42f, .35f, .1f).d(.25f, .45f, 0).k(.4f, 0, 0).n(.5f, .4f));
        l.add(new Brush("g_fat", "Fat Cap", "Graffiti", Art.SPRUEH, 130).w(1, .5f, .4f, .09f).d(.2f, .4f, 0).k(.45f, 0, 0).n(.6f, .55f));
        l.add(new Brush("g_flach", "Flat Cap", "Graffiti", Art.SPRUEH, 90).w(1, .7f, .7f, .1f).d(.15f, .3f, 0).k(.25f, 0, 0).f(.16f, 40).n(.4f, .2f));
        l.add(new Brush("g_nebel", "Sprühnebel", "Graffiti", Art.SPRUEH, 240).w(1, .09f, 0, .1f).d(.15f, .8f, 0).k(.7f, 0, 0).n(0, .8f));
        l.add(new Brush("g_drip", "Drip-Marker", "Graffiti", Art.SPRUEH, 34).w(1, 1, .96f, .1f).d(.1f, 0, 0).n(1, 0));
        l.add(new Brush("g_lack", "Lackmarker", "Graffiti", Art.SPRUEH, 14).w(1, 1, .92f, .08f).d(.3f, 0, 0).n(0, 0));
        for (Brush b : l) { b.std = b.werte(); if (b.art == Art.VEKTOR || b.id.equals("bleistift")) b.maxGroesse = 80; }
        return l;
    }
}

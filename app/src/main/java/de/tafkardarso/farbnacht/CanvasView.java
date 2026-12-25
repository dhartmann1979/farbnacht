package de.tafkardarso.farbnacht;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/** Zeichenflaeche: Stift, Finger, Ansicht, Auswahl, Formen und Transformieren. */
final class CanvasView extends View {
    enum Werkzeug { PINSEL, FUELLEN, AUSWAHL, TRAFO, FORM, PIPETTE, HAND }
    enum Form {
        LINIE("Linie"), RECHTECK("Rechteck"), ELLIPSE("Ellipse"), LASSO("Lasso");
        final String name;
        Form(String n) { name = n; }
    }

    interface Wirt {
        void ereignis(String e);
        void farbe(int f, boolean fertig);
        void hinweis(String s);
        void aktion(int a);
        /** Drei Finger ziehen: Groesse und Deckkraft um diesen Anteil des Bildschirms aendern. */
        void regeln(float hoch, float rechts, boolean fertig);
        void zustand();
        void druck(float roh, float p, float tilt);
    }

    Doc d;
    Engine en;
    Pen pen;
    Wirt wirt;
    Brush pinsel, letzter, radierer;
    int farbe = 0xFF1E6BFF, toleranz = 24;
    Werkzeug werkzeug = Werkzeug.PINSEL;
    Form form = Form.LINIE, auswahlForm = Form.LASSO;
    Trafo trafo;
    final Matrix m = new Matrix(), inv = new Matrix();
    private final Paint pb = new Paint(), pl = new Paint(Paint.ANTI_ALIAS_FLAG), schach = new Paint();
    private final float dp;
    private boolean eingepasst;
    private int bildNr;

    CanvasView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        pl.setStyle(Paint.Style.STROKE);
        pb.setAntiAlias(false); // sonst scheinen die Kachelkanten durch
        Bitmap b = Px.neu(16, 16);
        b.eraseColor(0xFFFFFFFF);
        for (int i = 0; i < 256; i++) if ((i % 16 < 8) != (i / 16 < 8)) b.setPixel(i % 16, i / 16, 0xFFD5DAE6);
        schach.setShader(new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        setContentDescription("Leinwand");
        setFocusable(true);
    }

    void setze(Doc doc) { d = doc; en = new Engine(d); eingepasst = false; trafo = null; einpassen(); }

    // ---------- Ansicht ----------
    int randL, randO, randR, randU;

    void einpassen() {
        if (d == null || getWidth() == 0) return;
        eingepasst = true;
        float bw = getWidth() - randL - randR, bh = getHeight() - randO - randU;
        float s = Math.min(bw / d.w, bh / d.h) * .96f;
        m.setScale(s, s);
        m.postTranslate(randL + (bw - d.w * s) / 2, randO + (bh - d.h * s) / 2);
        neueSicht();
    }

    private void neueSicht() { m.invert(inv); invalidate(); }

    /** Malt, zieht oder greift gerade jemand auf der Leinwand? */
    boolean beschaeftigt() { return malt || gz > 0; }

    /** Von der SpaceMouse gehaltene Taste: 1 Radierer, 2 Pipette, wie die Stifttasten. */
    int gehalten;

    /** Ansicht um die Mitte der freien Flaeche bewegen (SpaceMouse). Das Blatt bleibt immer ein Stueck im Bild. */
    void bewegen(float dx, float dy, float k, float grad) {
        if (d == null || beschaeftigt()) return;
        float cx = (randL + getWidth() - randR) / 2f, cy = (randO + getHeight() - randU) / 2f, z = zoom() * k;
        m.postTranslate(dx, dy);
        if (z > .04f && z < 40) m.postScale(k, k, cx, cy);
        m.postRotate(grad, cx, cy);
        RectF r = new RectF(0, 0, d.w, d.h); m.mapRect(r);
        float e = 70 * dp, l = randL + e, o = randO + e, re = getWidth() - randR - e, u = getHeight() - randU - e;
        m.postTranslate(r.right < l ? l - r.right : r.left > re ? re - r.left : 0, r.bottom < o ? o - r.bottom : r.top > u ? u - r.top : 0);
        neueSicht();
        wirt.ereignis("zoom");
    }

    void geradeStellen() { bewegen(0, 0, 1, (float) -Math.toDegrees(winkel())); }

    float zoom() { return m.mapRadius(1); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { if (!eingepasst || ow != w || oh != h) einpassen(); setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, h / 3, w, h * 2 / 3))); }

    @Override protected void onDraw(Canvas c) {
        if (d == null) return;
        if (d.nass != null && d.nass.nass) {
            boolean gr = d.nass.gross(); // grosse nasse Flaechen: halbe Bildrate, damit der Stift fluessig bleibt
            bildNr++;
            if (!gr) { d.nass.schritt(); d.nass.schritt(); d.nass.strichZeichnen(); }
            else if (!en.laeuft || bildNr % 4 == 0) {
                d.nass.schritt();
                if ((bildNr & 1) == 0 || !d.nass.nass) d.nass.strichZeichnen();
            }
            postInvalidateOnAnimation();
        } else if (d.nass != null && !en.laeuft) d.trocknen();
        d.auffrischen();
        c.save();
        c.concat(m);
        float z = zoom();
        pl.setPathEffect(null);
        pl.setColor(0x66000000); pl.setStrokeWidth(1.5f * dp / z);
        c.drawRect(0, 0, d.w, d.h, pl);
        if (!d.papierAn) c.drawRect(0, 0, d.w, d.h, schach);
        pb.setFilterBitmap(z < 3);
        for (int i = 0; i < d.kachel.length; i++) c.drawBitmap(d.kachel[i], i % d.kx * Doc.TS, i / d.kx * Doc.TS, pb);
        if (trafo != null) trafo.inhalt(c);
        if (en.symmetrie > 0) {
            pl.setColor(0x99C77DFF); pl.setStrokeWidth(1.2f * dp / z);
            if (en.symmetrie == 1 || en.symmetrie == 3) c.drawLine(d.w / 2f, 0, d.w / 2f, d.h, pl);
            if (en.symmetrie == 2 || en.symmetrie == 3) c.drawLine(0, d.h / 2f, d.w, d.h / 2f, pl);
            if (en.symmetrie > 3) for (int i = 0; i < en.symmetrie; i++) { double a = 2 * Math.PI * i / en.symmetrie - Math.PI / 2; float l = Math.min(d.w, d.h) / 2f; c.drawLine(d.w / 2f, d.h / 2f, d.w / 2f + (float) Math.cos(a) * l, d.h / 2f + (float) Math.sin(a) * l, pl); }
        }
        if (d.selPfad != null && trafo == null) ameisen(c, d.selPfad, z);
        if (zug != null) ameisen(c, zug, z);
        c.restore();
        if (trafo != null) trafo.griffe(c);
        if (hx >= 0 && (werkzeug == Werkzeug.PINSEL || werkzeug == Werkzeug.PIPETTE)) {
            float r = werkzeug == Werkzeug.PIPETTE ? 14 * dp : Math.max(3 * dp, pinsel.groesse / 2 * z);
            pl.setPathEffect(null); pl.setStrokeWidth(2.4f * dp); pl.setColor(0x66000000); c.drawCircle(hx, hy, r, pl);
            pl.setStrokeWidth(1.1f * dp); pl.setColor(0xFFFFFFFF); c.drawCircle(hx, hy, r, pl);
        }
        if (gross) {
            float r = pinsel.groesse / 2 * z;
            pl.setPathEffect(null); pl.setStrokeWidth(3 * dp); pl.setColor(0x66000000); c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, pl);
            pl.setStrokeWidth(1.4f * dp); pl.setColor(0xFFFFFFFF); c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, pl);
        }
        if (probe != 0) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF04051A); c.drawCircle(px, py - 70 * dp, 34 * dp, p);
            p.setColor(probe); c.drawCircle(px, py - 70 * dp, 30 * dp, p);
        }
    }

    private void ameisen(Canvas c, Path p, float z) {
        pl.setStrokeWidth(1.6f * dp / z); pl.setPathEffect(null); pl.setColor(0xFFFFFFFF); c.drawPath(p, pl);
        pl.setPathEffect(new DashPathEffect(new float[]{6 * dp / z, 5 * dp / z}, 0)); pl.setColor(0xFF1E6BFF); c.drawPath(p, pl);
        pl.setPathEffect(null);
    }

    // ---------- Eingabe ----------
    private float hx = -1, hy;
    private int probe;
    private float px, py;
    private long stiftZeit;
    private boolean stiftUnten, malt, hand, pipette, fuellt;
    private int uebersteuert;
    private final float[] q = new float[2];

    private Engine.Pt punkt(float x, float y, float p, float tilt, float ori) {
        q[0] = x + pen.dx; q[1] = y + pen.dy;
        inv.mapPoints(q);
        float dreh = winkel();
        // Ausrichtung: 0 = Stift zeigt nach oben; die lange Achse der Flaeche liegt in Neigungsrichtung
        return new Engine.Pt(q[0], q[1], p, tilt, ori - (float) Math.PI / 2 - dreh);
    }

    private float winkel() { float[] v = new float[9]; m.getValues(v); return (float) Math.atan2(v[Matrix.MSKEW_Y], v[Matrix.MSCALE_X]); }

    @Override public boolean onHoverEvent(MotionEvent e) {
        if (Pen.stift(e, 0)) {
            stiftDa(e);
            stiftZeit = e.getEventTime();
            boolean weg = e.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT;
            hx = weg ? -1 : e.getX(); hy = e.getY();
            invalidate();
            return true;
        }
        return super.onHoverEvent(e);
    }

    private void stiftDa(MotionEvent e) {
        if (pen.stiftGesehen) return;
        pen.stiftGesehen = true;
        if (e.getDevice() != null) pen.geraet = e.getDevice().getName();
        pen.sichern(getContext());
        wirt.ereignis("stift");
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (d == null) return true;
        boolean st = false;
        for (int i = 0; i < e.getPointerCount(); i++) st |= Pen.stift(e, i);
        if (st || e.isFromSource(InputDevice.SOURCE_MOUSE)) { stift(e); return true; }
        if (pen.ballen && (stiftUnten || e.getEventTime() - stiftZeit < 350)) { if (gz > 0) fingerEnde(); return true; }
        finger(e);
        return true;
    }

    private void stift(MotionEvent e) {
        int a = e.getActionMasked(), pi = 0;
        for (int i = 0; i < e.getPointerCount(); i++) if (Pen.stift(e, i)) { pi = i; break; }
        boolean maus = !Pen.stift(e, pi);
        stiftZeit = e.getEventTime();
        // manche Geraete melden den Stift als weiteren Zeiger, wenn schon ein Finger liegt
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN && e.getActionIndex() == pi) {
            if (malt) abbruch();
            if (gz > 0) fingerEnde();
            if (!maus) stiftDa(e);
            requestUnbufferedDispatch(e);
            stiftUnten = true;
            int bs = e.getButtonState();
            int akt = e.getToolType(pi) == MotionEvent.TOOL_TYPE_ERASER ? pen.ende
                    : (bs & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 || maus && (bs & MotionEvent.BUTTON_SECONDARY) != 0 ? pen.taste1
                    : (bs & MotionEvent.BUTTON_STYLUS_SECONDARY) != 0 || maus && (bs & MotionEvent.BUTTON_TERTIARY) != 0 ? pen.taste2 : 0;
            hx = -1;
            if (akt == 3 || akt == 5 || akt == 6) { wirt.aktion(akt); return; }
            ab(probeP(e, pi, -1, maus), e.getX(pi), e.getY(pi), akt);
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (!malt) return;
            for (int h = 0; h < e.getHistorySize(); h++) zieh(probeP(e, pi, h, maus), e.getHistoricalX(pi, h), e.getHistoricalY(pi, h));
            zieh(probeP(e, pi, -1, maus), e.getX(pi), e.getY(pi));
            zeigen();
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) {
            if (a == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() != pi) return;
            stiftUnten = false;
            if ((e.getFlags() & 0x20) != 0) abbruch(); else auf(e.getX(pi), e.getY(pi)); // FLAG_CANCELED
        } else if (a == MotionEvent.ACTION_CANCEL) { stiftUnten = false; abbruch(); }
    }

    private float maxDruck, maxTilt;

    private Engine.Pt probeP(MotionEvent e, int i, int h, boolean maus) {
        float x = h < 0 ? e.getX(i) : e.getHistoricalX(i, h), y = h < 0 ? e.getY(i) : e.getHistoricalY(i, h);
        float r = h < 0 ? e.getPressure(i) : e.getHistoricalPressure(i, h);
        float t = h < 0 ? e.getAxisValue(MotionEvent.AXIS_TILT, i) : e.getHistoricalAxisValue(MotionEvent.AXIS_TILT, i, h);
        float o = h < 0 ? e.getOrientation(i) : e.getHistoricalOrientation(i, h);
        float p = maus ? .6f : pen.druck(r), n = maus ? 0 : pen.neigung(t);
        maxDruck = Math.max(maxDruck, p); maxTilt = Math.max(maxTilt, n);
        if (h < 0) wirt.druck(r, p, n);
        return punkt(x, y, p, n, o);
    }

    // Finger
    private int gz, gmax;
    private float gx, gy, gd, gw, ax, ay, dreh, gd0, rx, ry;
    private long gt;
    /** Drei Finger ziehen: 0 nichts, 1 noch offen, 2 Groesse, 3 Deckkraft. */
    private int regelt;
    private boolean bewegt, gmalt;
    private final Runnable lang = () -> { if (gz == 1 && !bewegt && !gmalt) { probeZeigen(ax, ay); } };

    private void finger(MotionEvent e) {
        int a = e.getActionMasked(), n = e.getPointerCount();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
                gz = gmax = 1; bewegt = false; gt = e.getEventTime(); ax = e.getX(); ay = e.getY(); dreh = 0;
                gmalt = werkzeug != Werkzeug.HAND && (pen.fingerMalt() || trafo != null || werkzeug == Werkzeug.PIPETTE || werkzeug == Werkzeug.FUELLEN);
                merkeGeste(e);
                if (gmalt) { requestUnbufferedDispatch(e); ab(punkt(ax, ay, .6f, 0, 0), ax, ay, 0); }
                else postDelayed(lang, 480);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                removeCallbacks(lang);
                if (gmalt) { abbruch(); gmalt = false; }
                probe = 0;
                gz = n; gmax = Math.max(gmax, n);
                merkeGeste(e);
                if (n == 2) gd0 = gd;
                if (n == 3 && Optik.ziehen && regelt == 0) { regelt = 1; rx = gx; ry = gy; }
                break;
            case MotionEvent.ACTION_MOVE:
                if (gz == 0) return;
                if (Math.hypot(e.getX() - ax, e.getY() - ay) > 12 * dp) { bewegt = true; removeCallbacks(lang); }
                if (gmalt) {
                    if (!malt) return;
                    for (int h = 0; h < e.getHistorySize(); h++) zieh(punkt(e.getHistoricalX(h), e.getHistoricalY(h), .6f, 0, 0), e.getHistoricalX(h), e.getHistoricalY(h));
                    zieh(punkt(e.getX(), e.getY(), .6f, 0, 0), e.getX(), e.getY());
                    zeigen();
                } else if (probe != 0) probeZeigen(e.getX(), e.getY());
                else if (regelt > 0) regeln(e);
                else if (gmax > 1 || bewegt && gmax > 0) geste(e);
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (Optik.kneifen && n == 2 && gmax == 2 && e.getEventTime() - gt < 350 && gd0 > 0 && gd < gd0 * .75f) { bewegt = true; gmax = 0; einpassen(); wirt.ereignis("zoom"); }
                merkeGeste(e, e.getActionIndex());
                gz = n - 1;
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(lang);
                if (gmalt) auf(e.getX(), e.getY());
                else if (probe != 0) { wirt.farbe(probe, true); wirt.ereignis("pipette"); probe = 0; }
                else if (!bewegt && gmax > 1 && e.getEventTime() - gt < 320) wirt.aktion(gmax == 2 ? 3 : gmax == 3 ? 7 : 8);
                regelnEnde();
                gz = 0; invalidate();
                break;
            case MotionEvent.ACTION_CANCEL: fingerEnde(); break;
        }
    }

    /** Die erste deutliche Richtung gilt, bis alle Finger weg sind. */
    private void regeln(MotionEvent e) {
        if (e.getPointerCount() < 3) return;
        float[] g = mitte(e, -1);
        float dx = g[0] - rx, dy = ry - g[1];
        if (regelt == 1) { if (Math.hypot(dx, dy) < 14 * dp) return; regelt = Math.abs(dy) > Math.abs(dx) ? 2 : 3; bewegt = true; }
        wirt.regeln(regelt == 2 ? dy / getHeight() : 0, regelt == 3 ? dx / getWidth() : 0, false);
        rx = g[0]; ry = g[1];
    }

    private void regelnEnde() { if (regelt > 1) wirt.regeln(0, 0, true); regelt = 0; }

    private void fingerEnde() { regelnEnde(); removeCallbacks(lang); if (gmalt) abbruch(); gmalt = false; gz = 0; probe = 0; invalidate(); }

    private void merkeGeste(MotionEvent e) { merkeGeste(e, -1); }

    private void merkeGeste(MotionEvent e, int ohne) { float[] g = mitte(e, ohne); gx = g[0]; gy = g[1]; gd = g[2]; gw = g[3]; }

    private float[] mitte(MotionEvent e, int ohne) {
        float x = 0, y = 0; int n = 0, i0 = -1, i1 = -1;
        for (int i = 0; i < e.getPointerCount(); i++) if (i != ohne) { x += e.getX(i); y += e.getY(i); n++; if (i0 < 0) i0 = i; else if (i1 < 0) i1 = i; }
        float dd = 0, w = 0;
        if (i1 >= 0) { float dx = e.getX(i1) - e.getX(i0), dy = e.getY(i1) - e.getY(i0); dd = (float) Math.hypot(dx, dy); w = (float) Math.toDegrees(Math.atan2(dy, dx)); }
        return new float[]{x / n, y / n, dd, w};
    }

    private void geste(MotionEvent e) {
        float[] g = mitte(e, -1);
        m.postTranslate(g[0] - gx, g[1] - gy);
        if (gd > 0 && g[2] > 0) {
            float k = g[2] / gd, z = zoom() * k;
            if (Math.abs(g[2] - gd) > 0) bewegt |= Math.abs(k - 1) > .02f;
            if (z > .04f && z < 40) m.postScale(k, k, g[0], g[1]);
            float w = (float) Math.IEEEremainder(g[3] - gw, 360);
            float vorher = dreh; dreh += w;
            if (Math.abs(dreh) > 9) m.postRotate(Math.abs(vorher) > 9 ? w : dreh, g[0], g[1]);
            wirt.ereignis("zoom");
        }
        gx = g[0]; gy = g[1]; gd = g[2]; gw = g[3];
        neueSicht();
    }

    private void probeZeigen(float x, float y) {
        px = x; py = y; q[0] = x; q[1] = y; inv.mapPoints(q);
        probe = d.farbeAn((int) Math.floor(q[0]), (int) Math.floor(q[1]));
        if (probe != 0) wirt.farbe(probe, false);
        invalidate();
    }

    // ---------- Werkzeuge ----------
    private Engine.Pt start, ende;
    private Path zug;
    private boolean lineal;
    private float ruheX, ruheY, sx, sy;
    private final Runnable ruhe = this::linealAn;
    private Brush aktiv;

    private void ab(Engine.Pt p, float x, float y, int akt) {
        if (akt == 0) akt = gehalten;
        malt = true; uebersteuert = akt; start = ende = p; sx = x; sy = y; maxDruck = p.p; maxTilt = p.tilt; lineal = pipette = fuellt = false;
        hand = akt == 4 || werkzeug == Werkzeug.HAND;
        if (hand) return;
        if (trafo != null) { trafo.ab(x, y); return; }
        if (akt == 2 || werkzeug == Werkzeug.PIPETTE) { pipette = true; probeZeigen(x, y); return; }
        if (akt == 1 || werkzeug == Werkzeug.PINSEL) {
            aktiv = akt == 1 ? radierer : pinsel;
            if (!ebeneOk(aktiv)) { malt = false; return; }
            en.start(aktiv, farbe, p);
            ruheX = x; ruheY = y;
            postDelayed(ruhe, 650);
            zeigen();
            taktAn();
            return;
        }
        if (werkzeug == Werkzeug.FUELLEN) { fuellt = true; return; } // erst beim Abheben: ein zweiter Finger zoomt, statt zu fuellen
        zug = new Path(); zug.moveTo(p.x, p.y);
        invalidate();
    }

    // Spruehdose: Farbe kommt auch bei ruhiger Hand und laeuft nach dem Absetzen weiter
    private long taktZeit;
    private final Runnable takt = this::takt;

    private void taktAn() {
        if (!en.fliesst() && !(en.laeuft && aktiv.art == Brush.Art.SPRUEH)) return;
        removeCallbacks(takt);
        taktZeit = android.os.SystemClock.uptimeMillis();
        postDelayed(takt, 16);
    }

    private void takt() {
        long t = android.os.SystemClock.uptimeMillis();
        boolean lief = en.fliesst();
        en.zeit(Math.min(.1f, (t - taktZeit) / 1000f));
        taktZeit = t;
        invalidate();
        if (en.getropft()) wirt.ereignis("laeufer");
        if (en.laeuft && aktiv.art == Brush.Art.SPRUEH || en.fliesst()) postDelayed(takt, 16);
        else if (lief) wirt.zustand();
    }

    private void fuellen(Engine.Pt p) {
        if (!d.akt().sichtbar) { wirt.hinweis("Diese Ebene ist ausgeblendet."); return; }
        if (d.akt().vec != null) { wirt.hinweis("Füllen geht nur auf Pixel-Ebenen."); return; }
        if (d.fuellen((int) Math.floor(p.x), (int) Math.floor(p.y), farbe, toleranz)) { wirt.ereignis("fuellen"); wirt.zustand(); invalidate(); }
    }

    /** Passen noch so viele Ebenen in den Speicher? Sagt sonst Bescheid. */
    boolean platz(int neue) {
        if (d.ebenen.size() + neue <= d.maxEbenen()) return true;
        wirt.hinweis("Mehr Ebenen passen bei dieser Bildgröße nicht in den Speicher. Führe Ebenen zusammen.");
        return false;
    }

    private boolean ebeneOk(Brush b) {
        Layer l = d.akt();
        if (!l.sichtbar) { wirt.hinweis("Diese Ebene ist ausgeblendet. Blende sie ein oder wähle eine andere."); return false; }
        if (b.art == Brush.Art.VEKTOR && l.vec == null) { if (!platz(1)) return false; d.neueEbene(true); wirt.hinweis("Neue Vektor-Ebene angelegt"); wirt.zustand(); }
        else if (l.vec != null && b.art != Brush.Art.VEKTOR && b.art != Brush.Art.RADIERER) {
            if (b.art == Brush.Art.WISCH) { wirt.hinweis("Wischen geht nur auf Pixel-Ebenen."); return false; }
            if (!platz(1)) return false;
            d.neueEbene(false); wirt.hinweis("Neue Pixel-Ebene angelegt"); wirt.zustand();
        }
        return true;
    }

    private void zieh(Engine.Pt p, float x, float y) {
        if (!malt) return;
        ende = p;
        if (hand) { m.postTranslate(x - sx, y - sy); sx = x; sy = y; neueSicht(); return; }
        if (trafo != null) { trafo.zieh(x, y); invalidate(); return; }
        if (pipette) { probeZeigen(x, y); return; }
        if (fuellt) return;
        if (en.laeuft) {
            if (Math.hypot(x - ruheX, y - ruheY) > 5 * dp) { ruheX = x; ruheY = y; removeCallbacks(ruhe); if (!lineal) postDelayed(ruhe, 650); }
            if (!lineal) en.weiter(p);
            return;
        }
        if (zug != null) {
            Form f = werkzeug == Werkzeug.AUSWAHL ? auswahlForm : form;
            if (f == Form.LASSO) zug.lineTo(p.x, p.y);
            else { zug = new Path(); formPfad(zug, f, start, p); }
        }
    }

    private static void formPfad(Path z, Form f, Engine.Pt a, Engine.Pt b) {
        float l = Math.min(a.x, b.x), t = Math.min(a.y, b.y), r = Math.max(a.x, b.x), u = Math.max(a.y, b.y);
        if (f == Form.LINIE) { z.moveTo(a.x, a.y); z.lineTo(b.x, b.y); }
        else if (f == Form.RECHTECK) z.addRect(l, t, r, u, Path.Direction.CW);
        else z.addOval(l, t, r, u, Path.Direction.CW);
    }

    private void linealAn() {
        if (!malt || !en.laeuft || lineal) return;
        Brush.Art a = aktiv.art;
        if (a == Brush.Art.AQUARELL || a == Brush.Art.OEL || a == Brush.Art.WISCH || a == Brush.Art.SPRUEH) return;
        if (Math.hypot(ende.x - start.x, ende.y - start.y) * zoom() < 40 * dp) return;
        lineal = true;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        zeigen();
        wirt.ereignis("lineal");
    }

    private void zeigen() {
        if (en.laeuft && lineal) { en.abbruch(); pfad(new float[]{start.x, start.y, ende.x, ende.y}, aktiv, Math.max(.3f, maxDruck), false); }
        if (en.laeuft) en.zeigen();
        invalidate();
    }

    /** Zieht den aktuellen Pinsel an einem Linienzug entlang. */
    private void pfad(float[] v, Brush b, float druck, boolean fertig) {
        en.gerade = true;
        en.start(b, farbe, new Engine.Pt(v[0], v[1], druck, 0, 0));
        for (int i = 2; i < v.length; i += 2) {
            float dx = v[i] - v[i - 2], dy = v[i + 1] - v[i - 1];
            int n = Math.max(1, (int) (Math.hypot(dx, dy) / 3));
            for (int k = 1; k <= n; k++) en.weiter(new Engine.Pt(v[i - 2] + dx * k / n, v[i - 1] + dy * k / n, druck, 0, 0));
        }
        if (fertig) en.ende();
        en.gerade = false;
    }

    private void auf(float x, float y) {
        removeCallbacks(ruhe);
        if (!malt) return;
        malt = false;
        if (hand) return;
        if (trafo != null) { trafo.auf(); wirt.ereignis("trafo"); return; }
        if (pipette) { if (probe != 0) { wirt.farbe(probe, true); wirt.ereignis("pipette"); } probe = 0; invalidate(); return; }
        if (fuellt) { fuellen(start); return; }
        if (en.laeuft) {
            if (lineal) en.gerade = true;
            en.ende();
            en.gerade = false;
            wirt.ereignis("strich");
            wirt.ereignis("strich:" + aktiv.art.name().toLowerCase(Locale.ROOT));
            if (maxDruck < .4f) wirt.ereignis("leicht");
            if (maxDruck > .85f) wirt.ereignis("fest");
            if (maxTilt > .35f) wirt.ereignis("neigung");
            wirt.zustand();
            invalidate();
            return;
        }
        if (zug != null) {
            Path p = zug; zug = null;
            if (werkzeug == Werkzeug.AUSWAHL) { p.close(); d.auswahl(p); wirt.ereignis("auswahl"); }
            else {
                if (form == Form.LASSO) form = Form.LINIE;
                PathMeasure pm = new PathMeasure(p, false);
                if (pm.getLength() > 3 && ebeneOk(pinsel)) {
                    float[] a = p.approximate(.3f), v = new float[a.length / 3 * 2];
                    for (int i = 0; i < a.length / 3; i++) { v[i * 2] = a[i * 3 + 1]; v[i * 2 + 1] = a[i * 3 + 2]; }
                    pfad(v, pinsel, .7f, true);
                    wirt.ereignis("form");
                }
            }
            wirt.zustand(); invalidate();
            aktiv = pinsel; taktAn();
        }
    }

    private boolean gross;
    /** Zeigt beim Verstellen die Pinselgroesse in der Bildmitte. */
    void zeigeGroesse(boolean an) { gross = an; invalidate(); }

    void abbruch() {
        removeCallbacks(ruhe);
        if (!malt) return;
        malt = false; probe = 0; zug = null;
        en.abbruch();
        invalidate();
    }

    // ---------- Transformieren ----------
    final class Trafo {
        final Doc.Stand vorher;
        final Layer l;
        Bitmap bild;
        List<Layer.VStroke> vek;
        final RectF box = new RectF();
        float cx, cy, sx = 1, sy = 1, rot;
        private int griff = -1;
        private float s0x, s0y, r0, d0, x0, y0, c0x, c0y;

        /** Inhalt der aktiven Ebene (oder der Auswahl) aufnehmen; quelle setzt stattdessen ein neues Bild ein. */
        Trafo(Bitmap quelle, Doc.Stand stand) {
            d.trocknen();
            vorher = stand == null ? new Doc.Stand(d) : stand;
            l = d.akt();
            if (quelle != null) {
                bild = quelle;
                box.set(0, 0, quelle.getWidth(), quelle.getHeight());
                float k = Math.min(1, Math.min(d.w * .85f / box.width(), d.h * .85f / box.height()));
                sx = sy = k; cx = d.w / 2f; cy = d.h / 2f;
            } else if (l.vec != null) {
                vek = l.vec;
                for (Layer.VStroke s : vek) if (box.isEmpty()) box.set(s.box); else box.union(s.box);
                l.vec = new ArrayList<>(); l.bmp = Px.neu(d.w, d.h);
                cx = box.centerX(); cy = box.centerY();
            } else {
                Bitmap a = d.selPfad == null ? l.bmp : d.ausgewaehlt();
                Rect r = Px.grenzen(a);
                if (!r.isEmpty()) {
                    bild = Bitmap.createBitmap(a, r.left, r.top, r.width(), r.height()).copy(Bitmap.Config.ARGB_8888, false);
                    box.set(0, 0, r.width(), r.height());
                    cx = r.exactCenterX(); cy = r.exactCenterY();
                    if (d.selPfad != null) {
                        l.bmp = l.bmp.copy(Bitmap.Config.ARGB_8888, true);
                        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setBlendMode(BlendMode.DST_OUT);
                        new Canvas(l.bmp).drawPath(d.selPfad, p);
                    } else l.bmp = Px.neu(d.w, d.h);
                }
            }
            d.allesUngueltig();
        }

        boolean leer() { return box.isEmpty(); }

        Matrix mat() {
            Matrix a = new Matrix();
            a.setTranslate(-box.centerX(), -box.centerY());
            a.postScale(sx, sy); a.postRotate(rot); a.postTranslate(cx, cy);
            return a;
        }

        void inhalt(Canvas c) {
            c.save(); c.clipRect(0, 0, d.w, d.h); malen(c); c.restore();
        }

        private void malen(Canvas c) {
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            c.save(); c.concat(mat());
            if (bild != null) c.drawBitmap(bild, 0, 0, p);
            else if (vek != null) for (Layer.VStroke s : vek) s.malen(c);
            c.restore();
        }

        /** 0-3 Ecken, 4 rechts, 5 unten, 6 drehen. */
        private float[] punkte() {
            float x = box.centerX(), y = box.centerY();
            float[] v = {box.left, box.top, box.right, box.top, box.right, box.bottom, box.left, box.bottom, box.right, y, x, box.bottom, x, box.top, x, y};
            mat().mapPoints(v); m.mapPoints(v);
            float dx = v[12] - v[14], dy = v[13] - v[15], n = Math.max(1, (float) Math.hypot(dx, dy));
            v[12] += dx / n * 44 * dp; v[13] += dy / n * 44 * dp;
            return v;
        }

        void griffe(Canvas c) {
            float[] v = punkte();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * dp); p.setColor(0xFF38C6FF);
            Path r = new Path(); r.moveTo(v[0], v[1]); r.lineTo(v[2], v[3]); r.lineTo(v[4], v[5]); r.lineTo(v[6], v[7]); r.close();
            r.moveTo((v[0] + v[2]) / 2, (v[1] + v[3]) / 2); r.lineTo(v[12], v[13]);
            c.drawPath(r, p);
            for (int i = 0; i < 7; i++) {
                p.setStyle(Paint.Style.FILL); p.setColor(i == 6 ? 0xFFC77DFF : 0xFFF4F8FF);
                c.drawCircle(v[i * 2], v[i * 2 + 1], 8 * dp, p);
                p.setStyle(Paint.Style.STROKE); p.setColor(0xFF1E6BFF); c.drawCircle(v[i * 2], v[i * 2 + 1], 8 * dp, p);
            }
        }

        void ab(float x, float y) {
            float[] v = punkte();
            griff = 7;
            float best = 28 * dp;
            for (int i = 0; i < 7; i++) { float h = (float) Math.hypot(x - v[i * 2], y - v[i * 2 + 1]); if (h < best) { best = h; griff = i; } }
            float[] a = zuDoc(x, y);
            x0 = a[0]; y0 = a[1]; s0x = sx; s0y = sy; r0 = rot; c0x = cx; c0y = cy;
            d0 = Math.max(4, (float) Math.hypot(x0 - cx, y0 - cy));
        }

        private float[] zuDoc(float x, float y) { float[] a = {x, y}; inv.mapPoints(a); return a; }

        void zieh(float x, float y) {
            float[] a = zuDoc(x, y);
            if (griff == 7) { cx = c0x + a[0] - x0; cy = c0y + a[1] - y0; return; }
            if (griff == 6) {
                float w = r0 + (float) Math.toDegrees(Math.atan2(a[1] - cy, a[0] - cx) - Math.atan2(y0 - cy, x0 - cx));
                float n = Math.round(w / 45) * 45;
                rot = Math.abs(w - n) < 3 ? n : w;
                return;
            }
            float k = Math.max(.02f, (float) Math.hypot(a[0] - cx, a[1] - cy) / d0);
            if (griff != 5) sx = s0x * k;
            if (griff != 4) sy = s0y * k;
        }

        void auf() { griff = -1; }

        void anwenden() {
            if (vek != null) {
                List<Layer.VStroke> n = new ArrayList<>();
                Matrix a = mat();
                for (Layer.VStroke s : vek) n.add(s.mit(a));
                l.vec = n; l.bmp = Px.neu(d.w, d.h); l.rendern();
            } else {
                l.bmp = l.bmp.copy(Bitmap.Config.ARGB_8888, true);
                malen(new Canvas(l.bmp));
            }
            trafo = null;
            d.selPfad = null; d.sel = null;
            d.merkeStruktur(vorher);
            d.allesUngueltig(); invalidate();
        }

        void verwerfen() { trafo = null; vorher.an(d); d.allesUngueltig(); invalidate(); }
    }
}

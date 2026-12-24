package de.tafkardarso.farbnacht;

import android.graphics.*;
import java.util.*;

/** Eine Ebene: Pixelbild oder Vektorstriche (dann ist das Bild nur der gerenderte Stand). */
final class Layer {
    static final String[] MODUS = {"Normal", "Multiplizieren", "Negativ multipl.", "Überlagern", "Weiches Licht", "Hartes Licht",
            "Abdunkeln", "Aufhellen", "Farbig abwedeln", "Farbig nachbel.", "Addieren", "Differenz", "Farbton", "Sättigung", "Farbe", "Luminanz"};
    static final BlendMode[] BM = {BlendMode.SRC_OVER, BlendMode.MULTIPLY, BlendMode.SCREEN, BlendMode.OVERLAY, BlendMode.SOFT_LIGHT, BlendMode.HARD_LIGHT,
            BlendMode.DARKEN, BlendMode.LIGHTEN, BlendMode.COLOR_DODGE, BlendMode.COLOR_BURN, BlendMode.PLUS, BlendMode.DIFFERENCE,
            BlendMode.HUE, BlendMode.SATURATION, BlendMode.COLOR, BlendMode.LUMINOSITY};
    static final String[] ORA = {"svg:src-over", "svg:multiply", "svg:screen", "svg:overlay", "svg:soft-light", "svg:hard-light",
            "svg:darken", "svg:lighten", "svg:color-dodge", "svg:color-burn", "svg:plus", "svg:difference",
            "svg:hue", "svg:saturation", "svg:color", "svg:luminosity"};
    static final String[] CSS = {"normal", "multiply", "screen", "overlay", "soft-light", "hard-light", "darken", "lighten",
            "color-dodge", "color-burn", "plus-lighter", "difference", "hue", "saturation", "color", "luminosity"};

    String name;
    Bitmap bmp;
    boolean sichtbar = true, alphaSperre, schnitt;
    float deckkraft = 1;
    int modus;
    List<VStroke> vec;

    Layer(String n, Bitmap b) { name = n; bmp = b; }

    Layer kopie() {
        Layer l = new Layer(name, bmp);
        l.sichtbar = sichtbar; l.alphaSperre = alphaSperre; l.schnitt = schnitt;
        l.deckkraft = deckkraft; l.modus = modus; l.vec = vec;
        return l;
    }

    /** Ebenen aus Schnappschuessen, die der Hintergrund-Thread gerade speichert (siehe Doc.schnappschuss). */
    static final List<Layer> GEFROREN = new ArrayList<>();

    /**
     * Vor jedem Schreiben in das vorhandene Bild aufrufen: Haengt noch ein Schnappschuss daran, bekommt er vorher eine Kopie.
     * Liest der Hintergrund diese Ebene gerade, wartet der Aufruf, bis sie fertig ist.
     */
    Bitmap schreibbar() {
        Layer[] f;
        synchronized (GEFROREN) { if (GEFROREN.isEmpty()) return bmp; f = GEFROREN.toArray(new Layer[0]); }
        Bitmap k = null;
        for (Layer x : f) if (x.bmp == bmp) synchronized (x) {
            try { if (k == null) k = bmp.copy(Bitmap.Config.ARGB_8888, true); }
            catch (OutOfMemoryError e) { return bmp; } // dann lieber ein halber Strich in der Datei als ein Absturz
            x.bmp = k;
        }
        return bmp;
    }

    void rendern() {
        schreibbar().eraseColor(0);
        Canvas c = new Canvas(bmp);
        for (VStroke s : vec) s.malen(c);
    }

    /** Vektorstrich: Punktliste mit Breiten, beliebig skalierbar. */
    static final class VStroke {
        float[] p = new float[96];
        int n;
        int farbe;
        final Path pfad = new Path();
        final RectF box = new RectF();

        VStroke(int f) { farbe = f; }

        void punkt(float x, float y, float r) {
            if (n * 3 + 3 > p.length) p = Arrays.copyOf(p, p.length * 2);
            p[n * 3] = x; p[n * 3 + 1] = y; p[n * 3 + 2] = r;
            n++;
            pfad.addCircle(x, y, r, Path.Direction.CW);
            if (n > 1) {
                float x0 = p[n * 3 - 6], y0 = p[n * 3 - 5], r0 = p[n * 3 - 4];
                float dx = x - x0, dy = y - y0, d = (float) Math.hypot(dx, dy);
                if (d > 1e-3f) {
                    float nx = dy / d, ny = -dx / d;
                    pfad.moveTo(x0 + nx * r0, y0 + ny * r0);
                    pfad.lineTo(x + nx * r, y + ny * r);
                    pfad.lineTo(x - nx * r, y - ny * r);
                    pfad.lineTo(x0 - nx * r0, y0 - ny * r0);
                    pfad.close();
                }
                box.union(x - r - 1, y - r - 1, x + r + 1, y + r + 1);
            } else box.set(x - r - 1, y - r - 1, x + r + 1, y + r + 1);
        }

        void malen(Canvas c) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); // kein gemeinsamer Paint: auch der Export-Thread malt
            p.setColor(farbe);
            c.drawPath(pfad, p);
        }

        VStroke mit(Matrix m) {
            VStroke s = new VStroke(farbe);
            float k = m.mapRadius(1);
            float[] q = new float[2];
            for (int i = 0; i < n; i++) {
                q[0] = p[i * 3]; q[1] = p[i * 3 + 1];
                m.mapPoints(q);
                s.punkt(q[0], q[1], p[i * 3 + 2] * k);
            }
            return s;
        }

        boolean trifft(float x, float y, float r) {
            if (x < box.left - r || x > box.right + r || y < box.top - r || y > box.bottom + r) return false;
            for (int i = 0; i < n; i++) {
                float ax = p[i * 3], ay = p[i * 3 + 1], w = p[i * 3 + 2] + r;
                float bx = i + 1 < n ? p[i * 3 + 3] : ax, by = i + 1 < n ? p[i * 3 + 4] : ay;
                float dx = bx - ax, dy = by - ay, l = dx * dx + dy * dy;
                float t = l == 0 ? 0 : Px.clamp(((x - ax) * dx + (y - ay) * dy) / l, 0, 1);
                float ex = ax + dx * t - x, ey = ay + dy * t - y;
                if (ex * ex + ey * ey < w * w) return true;
            }
            return false;
        }

        /** Umriss als SVG-Pfad (Kreise und Verbindungsstuecke, Fuellregel nonzero). */
        String svg() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < n; i++) {
                float x = p[i * 3], y = p[i * 3 + 1], r = p[i * 3 + 2];
                b.append(String.format(Locale.ROOT, "M%.2f %.2fa%.2f %.2f 0 1 1 %.2f 0a%.2f %.2f 0 1 1 %.2f 0z", x - r, y, r, r, 2 * r, r, r, -2 * r));
                if (i == 0) continue;
                float x0 = p[i * 3 - 3], y0 = p[i * 3 - 2], r0 = p[i * 3 - 1], dx = x - x0, dy = y - y0, d = (float) Math.hypot(dx, dy);
                if (d < 1e-3f) continue;
                float nx = dy / d, ny = -dx / d;
                b.append(String.format(Locale.ROOT, "M%.2f %.2fL%.2f %.2fL%.2f %.2fL%.2f %.2fz", x0 + nx * r0, y0 + ny * r0, x + nx * r, y + ny * r,
                        x - nx * r, y - ny * r, x0 - nx * r0, y0 - ny * r0));
            }
            return b.toString();
        }
    }
}

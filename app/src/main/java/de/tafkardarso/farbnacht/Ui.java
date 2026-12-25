package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Bausteine im Tafkardarso-Design: angeschnittene Ecken, Eisblau bis Magenta, Exo 2 und IBM Plex Sans. */
final class Ui {
    // Kommen aus der gewaehlten Farbwelt, siehe farben()
    static int GRUND, TAFEL, FELD, LINIE, BAHN, LEISTE, EIS, BLAU, VIOLETT, MAGENTA, TEXT, LEISE, GUT, WARN;
    static final int WEISS = 0xFFFFFFFF;
    final Activity a;
    final float dp;
    private static Typeface exo, plex, plexB, tag;

    /** Je Farbwelt: Grund, Tafel, Feld, Linie, Reglerbahn, Leisten, Text, leiser Text. */
    static final int[][] WELT = {{0xFF04051A, 0xFF0B1238, 0xFF121B4D, 0xFF2F4696, 0xFF28345F, 0xF2070B2A, 0xFFF4F8FF, 0xFFB4C1EA},
            {0xFF17181A, 0xFF242528, 0xFF323438, 0xFF56595F, 0xFF484B51, 0xF7202124, 0xFFF3F3F4, 0xFFBDBFC4},
            {0xFFE3E5EA, 0xFFF7F8FA, 0xFFFFFFFF, 0xFFAEB5C4, 0xFFC5CAD6, 0xFAF1F2F5, 0xFF14172A, 0xFF4F566B}};

    static void farben() {
        boolean hell = Optik.welt == 2;
        int[] f = Optik.FARBEN[Optik.akzent + (hell ? 4 : 0)];
        EIS = f[0]; BLAU = f[1]; VIOLETT = f[2]; MAGENTA = f[3];
        int[] v = WELT[Optik.welt];
        GRUND = v[0]; TAFEL = v[1]; FELD = v[2]; LINIE = v[3]; BAHN = v[4]; LEISTE = v[5]; TEXT = v[6]; LEISE = v[7];
        GUT = hell ? 0xFF137333 : 0xFF30D158; WARN = hell ? 0xFF9A5B00 : 0xFFFFB340;
    }

    static int mix(int a, int b, float t) {
        int o = 0;
        for (int i = 0; i < 32; i += 8) o |= Math.round((a >>> i & 255) + ((b >>> i & 255) - (a >>> i & 255)) * t) << i;
        return o;
    }

    Ui(Activity a) {
        this.a = a;
        Optik.bereit(a);
        dp = a.getResources().getDisplayMetrics().density * Optik.faktor();
        if (exo == null) {
            exo = Typeface.createFromAsset(a.getAssets(), "fonts/Exo2-800-italic.ttf");
            plex = Typeface.createFromAsset(a.getAssets(), "fonts/IBMPlexSans-400.ttf");
            plexB = Typeface.createFromAsset(a.getAssets(), "fonts/IBMPlexSans-600.ttf");
        }
    }

    /** Genug Platz, um Tafeln und Spalten nebeneinander zu stellen. */
    static boolean breit(Activity a) { return a.getResources().getConfiguration().screenWidthDp >= 720; }

    int px(float v) { return Math.round(v * dp); }
    /** Breite und Hoehe des Fensters in den Einheiten dieser Oberflaeche. */
    int breite() { return Math.round(a.getResources().getConfiguration().screenWidthDp / Optik.faktor()); }
    int hoehe() { return Math.round(a.getResources().getConfiguration().screenHeightDp / Optik.faktor()); }
    void schrift(TextView t, float g) { t.setTextSize(g * Optik.faktor()); }

    /** Handschrift der Graffiti-Tags. */
    Typeface tag() { if (tag == null) tag = Typeface.createFromAsset(a.getAssets(), "fonts/SedgwickAveDisplay-Regular.ttf"); return tag; }

    void hintergrund(View v) { if (Optik.welt == 0) v.setBackgroundResource(R.drawable.himmel); else v.setBackgroundColor(GRUND); }

    /** Umriss mit abgeschnittener Ecke oben links und unten rechts, die Form der Marke. Auf Wunsch rund oder eckig. */
    static Path schnitt(Path p, float l, float t, float r, float u, float e) {
        p.rewind();
        if (Optik.ecken > 0) { float k = Math.min(e * (Optik.ecken == 1 ? 1.5f : .25f), Math.min(r - l, u - t) / 2); p.addRoundRect(l, t, r, u, k, k, Path.Direction.CW); return p; }
        p.moveTo(l + e, t); p.lineTo(r, t); p.lineTo(r, u - e); p.lineTo(r - e, u); p.lineTo(l, u); p.lineTo(l, t + e); p.close();
        return p;
    }

    /** Flaeche mit abgeschnittener Ecke oben links und unten rechts. */
    static final class Schnitt extends Drawable {
        private final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), r = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path p = new Path();
        private final float ecke;
        private final int[] fuell, rand;

        Schnitt(float ecke, float strich, int[] fuell, int[] rand) {
            this.ecke = ecke; this.fuell = fuell; this.rand = rand;
            r.setStyle(Paint.Style.STROKE); r.setStrokeWidth(strich);
        }

        @Override protected void onBoundsChange(Rect b) {
            float h = r.getStrokeWidth() / 2, l = b.left + h, t = b.top + h, re = b.right - h, u = b.bottom - h, e = Math.min(ecke, Math.min(b.width(), b.height()) / 2.2f);
            schnitt(p, l, t, re, u, e);
            f.setShader(verlauf(b, fuell)); r.setShader(verlauf(b, rand));
        }

        private static Shader verlauf(Rect b, int[] c) { return new LinearGradient(b.left, b.top, b.right, b.bottom, c.length == 1 ? new int[]{c[0], c[0]} : c, null, Shader.TileMode.CLAMP); }

        @Override public void draw(Canvas c) { c.drawPath(p, f); if (rand[0] != 0) c.drawPath(p, r); }
        @Override public void getOutline(Outline o) { o.setEmpty(); }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    Drawable tafel() { return new Schnitt(16 * dp, 1.2f * dp, new int[]{mix(TAFEL, FELD, .25f), TAFEL}, Optik.welt == 0 ? new int[]{mix(BLAU, LINIE, .4f), LINIE, mix(MAGENTA, LINIE, .45f)} : new int[]{LINIE}); }
    /** Bedienfeld. Ruhend nur eine Flaeche, gewaehlt mit klarer Kante. */
    Drawable feld(boolean an) { return druck(new Schnitt(9 * dp, 1.4f * dp, an ? new int[]{mix(FELD, BLAU, Optik.welt == 2 ? .16f : .55f), mix(FELD, BLAU, Optik.welt == 2 ? .22f : .3f)} : new int[]{FELD}, new int[]{an ? EIS : mix(FELD, LINIE, Optik.welt == 2 ? .7f : .4f)}), 9); }
    Drawable haupt() { return druck(new Schnitt(10 * dp, 1.2f * dp, new int[]{BLAU, mix(MAGENTA, 0xFF000000, .16f)}, new int[]{mix(BLAU, WEISS, .4f), mix(MAGENTA, WEISS, .35f)}), 10); }
    /** Flaeche ohne Kante, zum Beispiel fuer Gruppen in den Einstellungen. */
    Drawable karte() { return new Schnitt(14 * dp, 1 * dp, new int[]{mix(TAFEL, FELD, .3f)}, new int[]{mix(TAFEL, LINIE, .45f)}); }

    private static int welle() { return EIS & 0xFFFFFF | 0x44000000; }
    private Drawable druck(Drawable d, float e) { return new RippleDrawable(android.content.res.ColorStateList.valueOf(welle()), d, new Schnitt(e * dp, 0, new int[]{-1}, new int[]{0})); }

    TextView text(String s, float g, int f) {
        TextView t = new TextView(a);
        t.setText(s); schrift(t, g); t.setTextColor(f); t.setTypeface(plex); t.setLineSpacing(0, 1.12f);
        return t;
    }

    TextView fett(String s, float g, int f) { TextView t = text(s, g, f); t.setTypeface(plexB); return t; }

    TextView titel(String s, float g) { TextView t = text(s, g, TEXT); t.setTypeface(Optik.stil == Optik.EIGEN ? exo : plexB); t.setPadding(0, 0, px(4), 0); if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }

    TextView knopf(String s, boolean haupt, Runnable r) {
        TextView t = fett(s, 15, haupt ? WEISS : TEXT);
        t.setGravity(Gravity.CENTER); t.setMinHeight(px(48)); t.setPadding(px(16), px(8), px(16), px(8));
        t.setBackground(haupt ? haupt() : feld(false));
        klick(t, r);
        return t;
    }

    /** Unsichtbar, bis man tippt. */
    Drawable iconGrund() { return new RippleDrawable(android.content.res.ColorStateList.valueOf(welle()), null, new Schnitt(9 * dp, 0, new int[]{-1}, new int[]{0})); }

    void klick(View v, Runnable r) {
        v.setClickable(true); v.setFocusable(true);
        if (r != null) v.setOnClickListener(x -> r.run());
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); }
        });
    }

    TextView wahl(String s, boolean an, Runnable r) { TextView t = knopf(s, false, r); schrift(t, 14); t.setBackground(feld(an)); t.setTextColor(an ? TEXT : LEISE); t.setSelected(an); return t; }

    ImageView icon(int res, String hinweis, Runnable r) {
        ImageView v = new ImageView(a);
        v.setImageResource(res); v.setColorFilter(TEXT); v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(hinweis); v.setTooltipText(hinweis);
        v.setBackground(iconGrund());
        klick(v, r);
        return v;
    }

    /** Menuezeile: Symbol, Titel, Erklaerung und Pfeil. */
    LinearLayout eintrag(int res, String titel, String info, boolean weiter, Runnable r) {
        LinearLayout z = zeile();
        z.setBackground(feld(false)); z.setMinimumHeight(px(56)); z.setPadding(px(14), px(8), px(12), px(8));
        ImageView v = new ImageView(a); v.setImageResource(res); v.setColorFilter(EIS);
        z.addView(v, lp(24, 24));
        LinearLayout t = spalte();
        t.addView(fett(titel, 15, TEXT));
        if (info != null) t.addView(text(info, 13, LEISE));
        z.addView(t, rand(lp(0, -2, 1), 14, 0, 8, 0));
        if (weiter) { ImageView p = new ImageView(a); p.setImageResource(R.drawable.ic_vor); p.setColorFilter(LEISE); z.addView(p, lp(18, 18)); }
        klick(z, r);
        return z;
    }

    LinearLayout spalte() { LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout zeile() { LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    LinearLayout.LayoutParams lp(float w, float h) { return new LinearLayout.LayoutParams(mass(w), mass(h)); }
    LinearLayout.LayoutParams lp(float w, float h, float gewicht) { return new LinearLayout.LayoutParams(mass(w), mass(h), gewicht); }
    LinearLayout.LayoutParams rand(LinearLayout.LayoutParams p, float l, float t, float r, float u) { p.setMargins(px(l), px(t), px(r), px(u)); return p; }
    int mass(float v) { return v < 0 ? (int) v : px(v); }

    /** Rollt, wenn der Inhalt nicht passt. Der Balken steht neben dem Inhalt. */
    ScrollView rolle(View v) {
        ScrollView r = new ScrollView(a);
        r.setPadding(0, 0, px(10), 0); r.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        r.addView(v);
        return r;
    }

    /** Kopf einer Seite mit Zurueck-Pfeil. */
    LinearLayout seitenkopf(String t) {
        boolean br = breit(a);
        LinearLayout k = zeile();
        k.setPadding(px(br ? 14 : 8), px(8), px(16), px(4));
        k.addView(icon(R.drawable.ic_zurueck, "Zurück", a::finish), lp(48, 48));
        k.addView(titel(t, br ? 24 : 20), rand(lp(0, -2, 1), 6, 0, 0, 0));
        return k;
    }

    /** Leere Karte fuer eine Gruppe. */
    LinearLayout kasten() { LinearLayout k = spalte(); k.setBackground(karte()); k.setPadding(px(18), px(14), px(18), px(14)); return k; }

    /** Gleich breite Knoepfe nebeneinander, bei Bedarf in mehreren Zeilen. */
    LinearLayout raster(int spalten, View... v) {
        LinearLayout s = spalte();
        for (int i = 0; i < v.length; i += spalten) {
            LinearLayout z = zeile();
            z.setBaselineAligned(false);
            for (int k = i; k < i + spalten; k++) z.addView(k < v.length ? v[k] : new Space(a), rand(lp(0, -1, 1), k == i ? 0 : 3, 0, k == i + spalten - 1 ? 0 : 3, 0));
            s.addView(z, rand(lp(-1, -2), 0, 0, 0, 6));
        }
        return s;
    }

    View schalter(String s, String info, boolean an, Consumer<Boolean> c) {
        LinearLayout z = zeile();
        z.setMinimumHeight(px(52));
        LinearLayout t = spalte();
        t.addView(fett(s, 15, TEXT));
        if (info != null) t.addView(text(info, 13, LEISE));
        z.addView(t, rand(lp(0, -2, 1), 0, 6, 12, 6));
        Kippe k = new Kippe(a, an, dp);
        z.addView(k, lp(50, 28));
        z.setOnClickListener(v -> { k.an = !k.an; k.invalidate(); c.accept(k.an); });
        z.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Switch"); i.setCheckable(true); i.setChecked(k.an); }
        });
        return z;
    }

    private static final class Kippe extends View {
        boolean an; final float dp; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Kippe(Context c, boolean an, float dp) { super(c); this.an = an; this.dp = dp; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), e = h * .32f, x = an ? w - h : 0;
            Path q = schnitt(new Path(), 0, 0, w, h, e);
            p.setColor(an ? BLAU : BAHN); c.drawPath(q, p);
            float r = 4 * dp;
            schnitt(q, x + r, r, x + h - r, h - r, e * .6f);
            p.setColor(an || Optik.welt == 2 ? WEISS : 0xFFC3CADF); c.drawPath(q, p);
        }
    }

    /** Regler mit Namen und Wert. */
    View regler(String s, float min, float max, float wert, boolean quad, Function<Float, String> fmt, Consumer<Float> c) { return regler(s, min, max, wert, quad, fmt, c, null); }

    /** fertig laeuft beim Loslassen. */
    View regler(String s, float min, float max, float wert, boolean quad, Function<Float, String> fmt, Consumer<Float> c, Runnable fertig) {
        LinearLayout l = spalte();
        LinearLayout k = zeile();
        k.addView(text(s, 14, LEISE), lp(0, -2, 1));
        TextView w = fett(fmt.apply(wert), 14, TEXT);
        k.addView(w);
        l.addView(k, lp(-1, -2));
        Bahn b = new Bahn(a, false, min, max, wert, quad, dp);
        b.setContentDescription(s);
        b.c = v -> { w.setText(fmt.apply(v)); c.accept(v); };
        b.fertig = fertig;
        l.addView(b, lp(-1, 36));
        l.setPadding(0, px(6), 0, 0);
        return l;
    }

    static String proz(float v) { return Math.round(v * 100) + " %"; }

    /** Schieberegler, waagerecht oder senkrecht. */
    static final class Bahn extends View {
        final boolean senk, quad; final float min, dp; float max, wert; int[] verlauf;
        Consumer<Float> c; Runnable fertig;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float x0, y0; private boolean zieht;

        Bahn(Context x, boolean senk, float min, float max, float wert, boolean quad, float dp) { super(x); this.senk = senk; this.min = min; this.max = max; this.wert = wert; this.quad = quad; this.dp = dp; setFocusable(true); }

        void setze(float v) { wert = v; invalidate(); }
        private float t() { float t = Px.clamp((wert - min) / (max - min), 0, 1); return quad ? (float) Math.sqrt(t) : t; }

        @Override protected void onDraw(Canvas k) {
            float w = getWidth(), h = getHeight(), r = 9 * dp, t = t();
            p.setStrokeWidth(4 * dp); p.setStrokeCap(Paint.Cap.BUTT);
            float x, y;
            if (senk) {
                x = w / 2; y = h - r - t * (h - 2 * r);
                p.setShader(null); p.setColor(BAHN); k.drawLine(x, r, x, h - r, p);
                p.setShader(new LinearGradient(0, h, 0, 0, BLAU, EIS, Shader.TileMode.CLAMP)); k.drawLine(x, y, x, h - r, p);
            } else {
                y = h / 2; x = r + t * (w - 2 * r);
                if (verlauf != null) { // Farbregler zeigen, wohin sie fuehren
                    p.setStrokeWidth(14 * dp); p.setShader(new LinearGradient(r, 0, w - r, 0, verlauf, null, Shader.TileMode.CLAMP)); k.drawLine(r, y, w - r, y, p);
                } else {
                    p.setShader(null); p.setColor(BAHN); k.drawLine(r, y, w - r, y, p);
                    p.setShader(new LinearGradient(0, 0, w, 0, EIS, MAGENTA, Shader.TileMode.CLAMP)); k.drawLine(r, y, x, y, p);
                }
            }
            p.setShader(null);
            p.setColor(Optik.welt == 2 ? BLAU : WEISS); k.drawPath(schnitt(new Path(), x - r, y - r, x + r, y + r, r * .7f), p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); zieht = senk; if (senk) getParent().requestDisallowInterceptTouchEvent(true); if (!senk) return true; break;
                case MotionEvent.ACTION_MOVE:
                    if (!zieht && Math.abs(e.getX() - x0) > 6 * dp) { zieht = true; getParent().requestDisallowInterceptTouchEvent(true); }
                    break;
                case MotionEvent.ACTION_UP: zieht = true; break;
                case MotionEvent.ACTION_CANCEL: if (zieht) losgelassen(); zieht = false; return true;
            }
            if (!zieht) return true;
            float r = 9 * dp, t = senk ? 1 - (e.getY() - r) / (getHeight() - 2 * r) : (e.getX() - r) / (getWidth() - 2 * r);
            um(t);
            if (e.getActionMasked() == MotionEvent.ACTION_UP) losgelassen();
            return true;
        }

        private void losgelassen() { if (fertig != null) fertig.run(); }
        /** Ein Schritt mit Tastatur oder Bedienungshilfe ist sofort fertig. */
        private void schritt(float t) { um(t() + t); losgelassen(); }

        private void um(float t) { t = Px.clamp(t, 0, 1); if (quad) t *= t; wert = min + t * (max - min); invalidate(); if (c != null) c.accept(wert); }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.setClassName("android.widget.SeekBar");
            i.setRangeInfo(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(1, min, max, wert));
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override public boolean performAccessibilityAction(int a, android.os.Bundle b) {
            if (a == 4096 || a == 8192) { schritt(a == 4096 ? .05f : -.05f); return true; }
            return super.performAccessibilityAction(a, b);
        }

        @Override public boolean onKeyDown(int k, KeyEvent e) {
            if (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_UP && senk) { schritt(.03f); return true; }
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_DOWN && senk) { schritt(-.03f); return true; }
            return super.onKeyDown(k, e);
        }
    }

    // ---------- Bilder nachladen ----------
    /** Rechnet und liest kleine Bilder, damit Tippen und Blaettern nicht darauf warten. */
    static final ThreadPoolExecutor BILDER = (ThreadPoolExecutor) Executors.newFixedThreadPool(2);
    private static final LruCache<String, Bitmap> FERTIG = new LruCache<String, Bitmap>((int) Math.min(48 << 20, Runtime.getRuntime().maxMemory() / 6)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getAllocationByteCount(); }
    };

    /** Setzt das Bild sofort, wenn es schon da ist, sonst sobald es fertig ist. Der Name muss sich mit dem Inhalt aendern. */
    static void nachladen(ImageView v, String name, Callable<Bitmap> quelle) {
        v.setTag(name);
        Bitmap da = FERTIG.get(name);
        if (da != null) { v.setImageBitmap(da); return; }
        BILDER.execute(() -> {
            Bitmap b = FERTIG.get(name);
            try { if (b == null && (b = quelle.call()) != null) FERTIG.put(name, b); }
            catch (Exception | OutOfMemoryError e) { android.util.Log.w("Farbnacht", "Kein Bild fuer " + name, e); }
            final Bitmap x = b;
            if (x != null) new Handler(Looper.getMainLooper()).post(() -> { if (name.equals(v.getTag())) v.setImageBitmap(x); });
        });
    }

    // ---------- Fenster ----------
    void vollbild(View wurzel, boolean ohneLeisten) {
        Window w = a.getWindow();
        w.setStatusBarColor(0); w.setNavigationBarColor(0);
        w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getDecorView().getWindowInsetsController();
            if (ohneLeisten && c != null) { c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); }
            wurzel.setOnApplyWindowInsetsListener((v, i) -> {
                Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(s.left, s.top, s.right, s.bottom);
                return WindowInsets.CONSUMED;
            });
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | (ohneLeisten ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0));
            wurzel.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); return i.consumeSystemWindowInsets(); });
        }
    }

    android.app.Dialog dialog(String titel, View inhalt, String ja, Runnable aktion, String nein) {
        android.app.Dialog d = new android.app.Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout s = spalte();
        s.setPadding(px(22), px(20), px(22), px(18));
        s.setBackground(tafel());
        s.addView(titel(titel, 22), rand(lp(-1, -2), 0, 0, 0, 10));
        ScrollView sv = new ScrollView(a);
        sv.addView(inhalt);
        s.addView(sv, lp(-1, -2, 1));
        LinearLayout z = zeile();
        if (nein != null) z.addView(knopf(nein, false, d::dismiss), rand(lp(0, -2, 1), 0, 0, 5, 0));
        if (ja != null) z.addView(knopf(ja, true, () -> { d.dismiss(); if (aktion != null) aktion.run(); }), rand(lp(0, -2, 1), 5, 0, 0, 0));
        s.addView(z, rand(lp(-1, -2), 0, 16, 0, 0));
        d.setContentView(s);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        d.show();
        int b = a.getResources().getDisplayMetrics().widthPixels;
        d.getWindow().setLayout(Math.min(b - px(24), px(480)), -2);
        return d;
    }

    EditText eingabe(String wert, String hinweis) {
        EditText e = new EditText(a);
        e.setText(wert); e.setHint(hinweis); e.setTextColor(TEXT); e.setHintTextColor(mix(LEISE, FELD, .25f)); e.setTypeface(plex); schrift(e, 16);
        e.setBackground(feld(false)); e.setPadding(px(14), px(12), px(14), px(12)); e.setSelectAllOnFocus(true);
        return e;
    }

    void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_SHORT).show(); }

    TextView einzeilig(TextView t) { t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); return t; }
}

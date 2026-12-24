package de.tafkardarso.farbnacht;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.function.*;

/** Bausteine im Tafkardarso-Design: angeschnittene Ecken, Eisblau bis Magenta, Exo 2 und IBM Plex Sans. */
final class Ui {
    static final int GRUND = 0xFF04051A, FLAECHE = 0xF20A1238, HELL = 0xFF14205A, LINIE = 0xFF2B428F, EIS = 0xFF38C6FF, BLAU = 0xFF1E6BFF,
            VIOLETT = 0xFFC77DFF, MAGENTA = 0xFFB02BFF, TEXT = 0xFFF4F8FF, LEISE = 0xFFB4C1EA, GUT = 0xFF30D158, WARN = 0xFFFFB340;
    final Activity a;
    final float dp;
    private static Typeface exo, plex, plexB;

    Ui(Activity a) {
        this.a = a;
        dp = a.getResources().getDisplayMetrics().density;
        if (exo == null) {
            exo = Typeface.createFromAsset(a.getAssets(), "fonts/Exo2-800-italic.ttf");
            plex = Typeface.createFromAsset(a.getAssets(), "fonts/IBMPlexSans-400.ttf");
            plexB = Typeface.createFromAsset(a.getAssets(), "fonts/IBMPlexSans-600.ttf");
        }
    }

    int px(float v) { return Math.round(v * dp); }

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
            p.rewind();
            p.moveTo(l + e, t); p.lineTo(re, t); p.lineTo(re, u - e); p.lineTo(re - e, u); p.lineTo(l, u); p.lineTo(l, t + e); p.close();
            f.setShader(verlauf(b, fuell)); r.setShader(verlauf(b, rand));
        }

        private static Shader verlauf(Rect b, int[] c) { return new LinearGradient(b.left, b.top, b.right, b.bottom, c.length == 1 ? new int[]{c[0], c[0]} : c, null, Shader.TileMode.CLAMP); }

        @Override public void draw(Canvas c) { c.drawPath(p, f); if (rand[0] != 0) c.drawPath(p, r); }
        @Override public void getOutline(Outline o) { o.setEmpty(); }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    Drawable tafel() { return new Schnitt(16 * dp, 1.3f * dp, new int[]{0xF40E1748, 0xF4070B2A}, new int[]{0xFF3E8BE0, 0xFF2B428F, 0xFF7A3BC0}); }
    Drawable feld(boolean an) { return druck(new Schnitt(9 * dp, 1.4f * dp, an ? new int[]{0xFF14469C, 0xFF0F2C73} : new int[]{0xFF0F1848}, an ? new int[]{EIS} : new int[]{LINIE}), 9); }
    Drawable haupt() { return druck(new Schnitt(10 * dp, 1.2f * dp, new int[]{0xFF1E6BFF, 0xFF8A2BE8}, new int[]{0xFF7FD9FF, 0xFFDC8BFF}), 10); }

    private Drawable druck(Drawable d, float e) { return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44FFFFFF), d, new Schnitt(e * dp, 0, new int[]{-1}, new int[]{0})); }

    TextView text(String s, float g, int f) {
        TextView t = new TextView(a);
        t.setText(s); t.setTextSize(g); t.setTextColor(f); t.setTypeface(plex); t.setLineSpacing(0, 1.12f);
        return t;
    }

    TextView fett(String s, float g, int f) { TextView t = text(s, g, f); t.setTypeface(plexB); return t; }

    TextView titel(String s, float g) { TextView t = text(s, g, TEXT); t.setTypeface(exo); t.setPadding(0, 0, px(4), 0); if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }

    TextView knopf(String s, boolean haupt, Runnable r) {
        TextView t = fett(s, 15, TEXT);
        t.setGravity(Gravity.CENTER); t.setMinHeight(px(48)); t.setPadding(px(16), px(8), px(16), px(8));
        t.setBackground(haupt ? haupt() : feld(false));
        klick(t, r);
        return t;
    }

    private static void klick(View v, Runnable r) {
        v.setClickable(true); v.setFocusable(true);
        if (r != null) v.setOnClickListener(x -> r.run());
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); }
        });
    }

    TextView wahl(String s, boolean an, Runnable r) { TextView t = knopf(s, false, r); t.setTextSize(14); t.setBackground(feld(an)); t.setTextColor(an ? TEXT : LEISE); t.setSelected(an); return t; }

    ImageView icon(int res, String hinweis, Runnable r) {
        ImageView v = new ImageView(a);
        v.setImageResource(res); v.setColorFilter(TEXT); v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(hinweis); v.setTooltipText(hinweis);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x5538C6FF), null, new Schnitt(9 * dp, 0, new int[]{-1}, new int[]{0})));
        klick(v, r);
        return v;
    }

    LinearLayout spalte() { LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout zeile() { LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    LinearLayout.LayoutParams lp(float w, float h) { return new LinearLayout.LayoutParams(mass(w), mass(h)); }
    LinearLayout.LayoutParams lp(float w, float h, float gewicht) { return new LinearLayout.LayoutParams(mass(w), mass(h), gewicht); }
    LinearLayout.LayoutParams rand(LinearLayout.LayoutParams p, float l, float t, float r, float u) { p.setMargins(px(l), px(t), px(r), px(u)); return p; }
    int mass(float v) { return v < 0 ? (int) v : px(v); }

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
            Path q = new Path(); q.moveTo(e, 0); q.lineTo(w, 0); q.lineTo(w, h - e); q.lineTo(w - e, h); q.lineTo(0, h); q.lineTo(0, e); q.close();
            p.setColor(an ? BLAU : 0xFF28345F); c.drawPath(q, p);
            float r = 4 * dp;
            q.rewind(); q.moveTo(x + r + e * .6f, r); q.lineTo(x + h - r, r); q.lineTo(x + h - r, h - r - e * .6f); q.lineTo(x + h - r - e * .6f, h - r); q.lineTo(x + r, h - r); q.lineTo(x + r, r + e * .6f); q.close();
            p.setColor(an ? TEXT : 0xFFA9B4D8); c.drawPath(q, p);
        }
    }

    /** Regler mit Namen und Wert. */
    View regler(String s, float min, float max, float wert, boolean quad, Function<Float, String> fmt, Consumer<Float> c) {
        LinearLayout l = spalte();
        LinearLayout k = zeile();
        k.addView(text(s, 14, LEISE), lp(0, -2, 1));
        TextView w = fett(fmt.apply(wert), 14, TEXT);
        k.addView(w);
        l.addView(k, lp(-1, -2));
        Bahn b = new Bahn(a, false, min, max, wert, quad, dp);
        b.setContentDescription(s);
        b.c = v -> { w.setText(fmt.apply(v)); c.accept(v); };
        l.addView(b, lp(-1, 36));
        l.setPadding(0, px(6), 0, 0);
        return l;
    }

    static String proz(float v) { return Math.round(v * 100) + " %"; }

    /** Schieberegler, waagerecht oder senkrecht. */
    static final class Bahn extends View {
        final boolean senk, quad; final float min, max, dp; float wert;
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
                p.setShader(null); p.setColor(0xFF28345F); k.drawLine(x, r, x, h - r, p);
                p.setShader(new LinearGradient(0, h, 0, 0, BLAU, EIS, Shader.TileMode.CLAMP)); k.drawLine(x, y, x, h - r, p);
            } else {
                y = h / 2; x = r + t * (w - 2 * r);
                p.setShader(null); p.setColor(0xFF28345F); k.drawLine(r, y, w - r, y, p);
                p.setShader(new LinearGradient(0, 0, w, 0, EIS, MAGENTA, Shader.TileMode.CLAMP)); k.drawLine(r, y, x, y, p);
            }
            p.setShader(null);
            float e = r * .7f;
            Path q = new Path(); q.moveTo(x - r + e, y - r); q.lineTo(x + r, y - r); q.lineTo(x + r, y + r - e); q.lineTo(x + r - e, y + r); q.lineTo(x - r, y + r); q.lineTo(x - r, y - r + e); q.close();
            p.setColor(TEXT); k.drawPath(q, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); zieht = senk; if (senk) getParent().requestDisallowInterceptTouchEvent(true); if (!senk) return true; break;
                case MotionEvent.ACTION_MOVE:
                    if (!zieht && Math.abs(e.getX() - x0) > 6 * dp) { zieht = true; getParent().requestDisallowInterceptTouchEvent(true); }
                    break;
                case MotionEvent.ACTION_UP: zieht = true; break;
                case MotionEvent.ACTION_CANCEL: zieht = false; return true;
            }
            if (!zieht) return true;
            float r = 9 * dp, t = senk ? 1 - (e.getY() - r) / (getHeight() - 2 * r) : (e.getX() - r) / (getWidth() - 2 * r);
            um(t);
            if (e.getActionMasked() == MotionEvent.ACTION_UP && fertig != null) fertig.run();
            return true;
        }

        private void um(float t) { t = Px.clamp(t, 0, 1); if (quad) t *= t; wert = min + t * (max - min); invalidate(); if (c != null) c.accept(wert); }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.setClassName("android.widget.SeekBar");
            i.setRangeInfo(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(1, min, max, wert));
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override public boolean performAccessibilityAction(int a, android.os.Bundle b) {
            if (a == 4096 || a == 8192) { um(t() + (a == 4096 ? .05f : -.05f)); return true; }
            return super.performAccessibilityAction(a, b);
        }

        @Override public boolean onKeyDown(int k, KeyEvent e) {
            if (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_UP && senk) { um(t() + .03f); return true; }
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_DOWN && senk) { um(t() - .03f); return true; }
            return super.onKeyDown(k, e);
        }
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
        e.setText(wert); e.setHint(hinweis); e.setTextColor(TEXT); e.setHintTextColor(0xFF8794C4); e.setTypeface(plex); e.setTextSize(16);
        e.setBackground(feld(false)); e.setPadding(px(14), px(12), px(14), px(12)); e.setSelectAllOnFocus(true);
        return e;
    }

    void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_SHORT).show(); }

    TextView einzeilig(TextView t) { t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); return t; }
}

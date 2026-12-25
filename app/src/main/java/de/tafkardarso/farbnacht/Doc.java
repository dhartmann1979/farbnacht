package de.tafkardarso.farbnacht;

import android.graphics.*;
import java.util.*;
import java.util.stream.IntStream;

/** Dokument: Ebenen, Auswahl, Verlauf und gekachelte Anzeige. */
final class Doc {
    static final int TS = 256;
    final int w, h;
    String id, titel = "Ohne Titel";
    int papier = 0xFFFFFFFF;
    boolean papierAn = true, geaendert;
    List<Layer> ebenen = new ArrayList<>();
    int aktiv;
    Path selPfad;
    byte[] sel;
    Wet nass;
    Layer.VStroke live;
    /** Gesetzt, solange nach einem Spruehstrich noch Farbe laeuft; bringt den Strich zu Ende. */
    Runnable laeufer;
    final int kx, ky;
    final Bitmap[] kachel;
    final boolean[] alt;
    /** Je Kachel Papier und alle Ebenen unter der aktiven, fertig verrechnet. Beim Malen aendert sich nur darueber etwas. */
    private final Bitmap[] unten;
    private final boolean[] untenOk, oertlich;
    private int untenBis = -1;
    private boolean eingefroren;

    interface Akt { void zurueck(); void vor(); long bytes(); }
    final ArrayDeque<Akt> rueck = new ArrayDeque<>(), vor = new ArrayDeque<>();
    private final long grenze = Math.max(48L << 20, Runtime.getRuntime().maxMemory() / 3);

    Doc(int w, int h) {
        this.w = w; this.h = h;
        kx = (w + TS - 1) / TS; ky = (h + TS - 1) / TS;
        kachel = new Bitmap[kx * ky]; alt = new boolean[kx * ky];
        unten = new Bitmap[kx * ky]; untenOk = new boolean[kx * ky]; oertlich = new boolean[kx * ky];
        Arrays.fill(alt, true);
    }

    static Doc neu(int w, int h) {
        Doc d = new Doc(w, h);
        d.ebenen.add(new Layer("Ebene 1", Px.neu(w, h)));
        return d;
    }

    Layer akt() { return ebenen.get(Px.clamp(aktiv, 0, ebenen.size() - 1)); }

    int maxEbenen() {
        long frei = Math.max(Runtime.getRuntime().maxMemory() * 2, 700L << 20);
        return (int) Px.clamp(frei / (w * 4L * h), 4, 60);
    }

    // ---------- Anzeige ----------
    /** Nur fuer Aenderungen an der aktiven Ebene; alles andere meldet allesUngueltig(). */
    void ungueltig(float l, float t, float r, float b) {
        int x0 = Math.max(0, (int) Math.floor(l) / TS), y0 = Math.max(0, (int) Math.floor(t) / TS);
        int x1 = Math.min(kx - 1, (int) r / TS), y1 = Math.min(ky - 1, (int) b / TS);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) alt[y * kx + x] = oertlich[y * kx + x] = true;
        geaendert = true;
    }

    void allesUngueltig() { Arrays.fill(alt, true); Arrays.fill(oertlich, false); Arrays.fill(untenOk, false); geaendert = true; }

    void auffrischen() {
        final int[] neu = new int[alt.length];
        int n = 0;
        for (int i = 0; i < alt.length; i++) if (alt[i]) { alt[i] = false; neu[n++] = i; }
        if (n == 0) return;
        if (untenBis != aktiv) { Arrays.fill(untenOk, false); untenBis = aktiv; }
        // Zwischenspeicher lohnt erst ab zwei Ebenen darunter und kostet hoechstens so viel Speicher wie eine Ebene
        final boolean puffer = aktiv >= 2 && (long) w * h <= 24_000_000L && (nass == null || nass.ebene == akt());
        if (nass != null) kornVorbereiten();
        // Kacheln sind voneinander unabhaengig. Ein lebender Vektorstrich bleibt auf einem Thread, Path ist nicht threadfest.
        if (n > 1 && live == null) IntStream.range(0, n).parallel().forEach(k -> kachelNeu(neu[k], puffer));
        else for (int k = 0; k < n; k++) kachelNeu(neu[k], puffer);
    }

    private void kachelNeu(int i, boolean puffer) {
        int x = i % kx * TS, y = i / kx * TS, kw = Math.min(TS, w - x), kh = Math.min(TS, h - y);
        if (kachel[i] == null) kachel[i] = Px.neu(kw, kh);
        kachel[i].eraseColor(0);
        Canvas c = new Canvas(kachel[i]);
        if (!puffer || !oertlich[i]) {
            c.translate(-x, -y);
            malen(c, papierAn, 0, ebenen.size());
            return;
        }
        if (!untenOk[i]) {
            if (unten[i] == null) unten[i] = Px.neu(kw, kh); else unten[i].eraseColor(0);
            Canvas u = new Canvas(unten[i]);
            u.translate(-x, -y);
            malen(u, papierAn, 0, aktiv);
            untenOk[i] = true;
        }
        c.drawBitmap(unten[i], 0, 0, null);
        c.translate(-x, -y);
        malen(c, false, aktiv, ebenen.size());
    }

    void malen(Canvas c, boolean mitPapier, int von, int bis) {
        if (mitPapier) c.drawColor(papier);
        Paint pm = new Paint(Paint.FILTER_BITMAP_FLAG), pr = new Paint(); // eigene Paints: mehrere Threads malen gleichzeitig
        Layer basis = null;
        for (int i = 0; i < von; i++) { Layer l = ebenen.get(i); if (!l.schnitt || basis == null) basis = l; }
        for (int i = von; i < bis; i++) {
            Layer l = ebenen.get(i);
            if (!eingefroren) { basis = ebeneMalen(c, l, basis, pm, pr); continue; }
            synchronized (l) {
                if (basis == null) basis = ebeneMalen(c, l, null, pm, pr);
                else synchronized (basis) { basis = ebeneMalen(c, l, basis, pm, pr); }
            }
        }
    }

    /** Malt eine Ebene und gibt die Basis fuer die naechste Schnittmaske zurueck. */
    private Layer ebeneMalen(Canvas c, Layer l, Layer basis, Paint pm, Paint pr) {
        boolean sch = l.schnitt && basis != null;
        if (!sch) basis = l;
        if (!l.sichtbar || l.deckkraft <= 0 || sch && !basis.sichtbar) return basis;
        boolean lebt = nass != null && nass.ebene == l || live != null && akt() == l;
        pm.setAlpha(Math.round(l.deckkraft * 255));
        pm.setBlendMode(Layer.BM[l.modus]);
        if (!sch && !lebt) { c.drawBitmap(l.bmp, 0, 0, pm); return basis; }
        c.saveLayer(null, pm);
        c.drawBitmap(l.bmp, 0, 0, null);
        if (nass != null && nass.ebene == l) nassMalen(c, l.alphaSperre);
        if (live != null && akt() == l) live.malen(c);
        if (sch) {
            pr.setBlendMode(BlendMode.DST_IN);
            c.drawBitmap(basis.bmp, 0, 0, pr);
        }
        c.restore();
        return basis;
    }

    private static Bitmap kornBild;
    private static Shader kornShader;

    /** Papierkorn in voller Aufloesung: nimmt der Lasur auf den Papierspitzen etwas Farbe. */
    private static synchronized void kornVorbereiten() {
        if (kornBild == null) {
            int[] p = new int[65536];
            for (int i = 0; i < p.length; i++) p[i] = (int) (Px.KORN[i] * Px.KORN[i] * 78) << 24;
            kornBild = Bitmap.createBitmap(p, 256, 256, Bitmap.Config.ARGB_8888);
            kornShader = new BitmapShader(kornBild, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
    }

    private static Paint korn() {
        kornVorbereiten();
        Paint k = new Paint();
        k.setShader(kornShader);
        k.setBlendMode(BlendMode.DST_OUT);
        return k;
    }

    private void nassMalen(Canvas c, boolean atop) {
        Paint p = new Paint();
        if (atop) p.setBlendMode(BlendMode.SRC_ATOP);
        Paint f = new Paint(Paint.FILTER_BITMAP_FLAG);
        f.setFilterBitmap(true);
        Wet n = nass;
        RectF r = new RectF(0, 0, n.w * n.sc, n.h * n.sc);
        c.saveLayer(null, p);
        c.drawBitmap(n.bild, null, r, f);
        c.drawRect(r, korn());
        c.restore();
    }

    Bitmap flach(boolean mitPapier) {
        Bitmap b = Px.neu(w, h);
        malen(new Canvas(b), mitPapier, 0, ebenen.size());
        return b;
    }

    /**
     * Unveraenderlicher Stand zum Speichern im Hintergrund, im UI-Thread aufzurufen. Teilt sich die Bilder mit dem Dokument;
     * Layer.schreibbar() trennt sie erst, wenn weitergemalt wird. gleichKopieren trennt die aktive Ebene sofort, damit der
     * naechste Strich nicht auf das Packen warten muss. Danach immer freigeben().
     */
    Doc schnappschuss(boolean gleichKopieren) {
        Doc s = new Doc(w, h);
        s.id = id; s.titel = titel; s.papier = papier; s.papierAn = papierAn; s.aktiv = aktiv; s.eingefroren = true;
        for (Layer l : ebenen) s.ebenen.add(l.kopie());
        synchronized (Layer.GEFROREN) { Layer.GEFROREN.addAll(s.ebenen); }
        if (gleichKopieren) akt().schreibbar();
        return s;
    }

    void freigeben() { synchronized (Layer.GEFROREN) { Layer.GEFROREN.removeAll(ebenen); } }

    // ---------- Aquarell fixieren ----------
    void trocknen() {
        if (laeufer != null) laeufer.run();
        Wet n = nass;
        if (n == null) return;
        if (n.benutzt) {
            TileEdit e = new TileEdit(this, n.ebene);
            int S = TileEdit.S;
            int x0 = Math.max(0, (n.x0 - 1) * n.sc), y0 = Math.max(0, (n.y0 - 1) * n.sc), x1 = Math.min(w, (n.x1 + 1) * n.sc), y1 = Math.min(h, (n.y1 + 1) * n.sc);
            Bitmap t = Px.neu(S, S);
            int[] q = new int[S * S];
            for (int ty = y0 / S; ty * S < y1; ty++) for (int tx = x0 / S; tx * S < x1; tx++) {
                t.eraseColor(0);
                Canvas c = new Canvas(t);
                c.translate(-tx * S, -ty * S);
                nassMalen(c, false);
                Px.get(t, q, 0, S, 0, 0, S, S);
                boolean leer = true;
                for (int v : q) if (v != 0) { leer = false; break; }
                if (leer) continue;
                TileEdit.Tile k = e.at(tx, ty);
                for (int y = 0; y < k.h; y++) for (int x = 0; x < k.w; x++) {
                    int i = y * S + x, s = q[i];
                    if (s == 0) continue;
                    float m = sel == null ? 1 : (sel[(ty * S + y) * w + tx * S + x] & 255) / 255f;
                    k.cur[i] = TileEdit.ueber(k.orig[i], (s >>> 24) * m, (s >> 16 & 255) * m, (s >> 8 & 255) * m, (s & 255) * m, n.ebene.alphaSperre);
                }
                k.neu = true;
            }
            nass = null;
            e.schieben();
            e.fertig();
        }
        nass = null;
        allesUngueltig();
    }

    // ---------- Verlauf ----------
    void merke(Akt a) {
        rueck.addLast(a);
        vor.clear();
        long s = 0;
        for (Akt x : rueck) s += x.bytes();
        while (s > grenze && rueck.size() > 3) s -= rueck.removeFirst().bytes();
        geaendert = true;
    }

    boolean undo() {
        if (laeufer != null) laeufer.run();
        if (nass != null) {
            if (nass.zurueck()) { if (!nass.benutzt) nass = null; allesUngueltig(); return true; }
            trocknen();
        }
        Akt a = rueck.pollLast();
        if (a == null) return false;
        a.zurueck(); vor.addLast(a);
        allesUngueltig();
        return true;
    }

    boolean redo() {
        if (laeufer != null) laeufer.run();
        if (nass != null) return false;
        Akt a = vor.pollLast();
        if (a == null) return false;
        a.vor(); rueck.addLast(a);
        allesUngueltig();
        return true;
    }

    /** Fuehrt eine Aenderung an der Ebenenstruktur aus und macht sie ruecknehmbar. */
    void struktur(Runnable r) {
        trocknen();
        final Stand a = new Stand(this);
        r.run();
        aktiv = Px.clamp(aktiv, 0, ebenen.size() - 1);
        merkeStruktur(a);
        allesUngueltig();
    }

    void merkeStruktur(final Stand a) {
        final Stand b = new Stand(this);
        long by = 256;
        for (Layer l : a.k) if (!b.hat(l.bmp)) by += l.bmp.getAllocationByteCount();
        final long bytes = by;
        merke(new Akt() {
            public void zurueck() { a.an(Doc.this); }
            public void vor() { b.an(Doc.this); }
            public long bytes() { return bytes; }
        });
    }

    static final class Stand {
        final List<Layer> l, k = new ArrayList<>();
        final int aktiv, papier;
        final boolean an;
        Stand(Doc d) { l = new ArrayList<>(d.ebenen); for (Layer x : l) k.add(x.kopie()); aktiv = d.aktiv; papier = d.papier; an = d.papierAn; }
        boolean hat(Bitmap b) { for (Layer x : k) if (x.bmp == b) return true; return false; }
        void an(Doc d) {
            d.ebenen = new ArrayList<>(l);
            for (int i = 0; i < l.size(); i++) {
                Layer z = l.get(i), q = k.get(i);
                z.name = q.name; z.bmp = q.bmp; z.sichtbar = q.sichtbar; z.alphaSperre = q.alphaSperre; z.schnitt = q.schnitt;
                z.deckkraft = q.deckkraft; z.modus = q.modus; z.vec = q.vec;
            }
            d.aktiv = Px.clamp(aktiv, 0, l.size() - 1); d.papier = papier; d.papierAn = an;
        }
    }

    void merkeVektor(final Layer l, final List<Layer.VStroke> a, final List<Layer.VStroke> b) {
        merke(new Akt() {
            public void zurueck() { l.vec = a; l.rendern(); }
            public void vor() { l.vec = b; l.rendern(); }
            public long bytes() { return 2048; }
        });
    }

    // ---------- Ebenen ----------
    Layer neueEbene(final boolean vektor) {
        final Layer l = new Layer(frei(vektor ? "Vektor " : "Ebene "), Px.neu(w, h));
        if (vektor) l.vec = new ArrayList<>();
        struktur(() -> { ebenen.add(Math.min(aktiv + 1, ebenen.size()), l); aktiv = ebenen.indexOf(l); });
        return l;
    }

    private String frei(String s) {
        for (int i = 1; ; i++) { boolean da = false; for (Layer l : ebenen) if (l.name.equals(s + i)) da = true; if (!da) return s + i; }
    }

    void doppeln() {
        struktur(() -> {
            Layer o = akt(), l = o.kopie();
            l.name = o.name + " Kopie";
            l.bmp = o.bmp.copy(Bitmap.Config.ARGB_8888, true);
            if (o.vec != null) l.vec = new ArrayList<>(o.vec);
            ebenen.add(++aktiv, l);
        });
    }

    void loeschen() { if (ebenen.size() > 1) struktur(() -> { ebenen.remove(aktiv); aktiv = Math.max(0, aktiv - 1); }); }

    void schieben(int dz) {
        int z = aktiv + dz;
        if (z < 0 || z >= ebenen.size()) return;
        struktur(() -> { Collections.swap(ebenen, aktiv, z); aktiv = z; });
    }

    /** Falsch, wenn darunter nichts liegt oder eine der beiden Ebenen ausgeblendet ist. */
    boolean vereinen() {
        if (aktiv == 0 || !akt().sichtbar || !ebenen.get(aktiv - 1).sichtbar) return false;
        struktur(() -> {
            Layer u = ebenen.get(aktiv - 1), o = akt();
            Layer n = u.kopie();
            boolean beide = u.vec != null && o.vec != null && o.modus == 0 && o.deckkraft == 1 && u.deckkraft == 1 && !o.schnitt && !u.schnitt;
            Layer basis = null;
            for (int i = 0; i < aktiv - 1; i++) { Layer l = ebenen.get(i); if (!l.schnitt || basis == null) basis = l; }
            boolean us = u.schnitt && basis != null;
            n.bmp = Px.neu(w, h);
            if (beide) { n.vec = new ArrayList<>(u.vec); n.vec.addAll(o.vec); n.rendern(); }
            else {
                n.vec = null; n.deckkraft = 1;
                Canvas c = new Canvas(n.bmp);
                Paint p = new Paint(); p.setAlpha(Math.round(u.deckkraft * 255));
                Paint q = new Paint(); q.setBlendMode(BlendMode.DST_IN);
                c.drawBitmap(u.bmp, 0, 0, p);
                // Nur die untere Ebene war beschnitten: ihre Maske jetzt einrechnen, sonst schnitte sie auch die obere ab
                if (us && !o.schnitt) { c.drawBitmap(basis.bmp, 0, 0, q); n.schnitt = false; }
                p.setAlpha(Math.round(o.deckkraft * 255)); p.setBlendMode(Layer.BM[o.modus]);
                c.saveLayer(null, p);
                c.drawBitmap(o.bmp, 0, 0, null);
                if (o.schnitt && !us) c.drawBitmap(u.bmp, 0, 0, q); // teilen sich beide eine Basis, schneidet diese weiterhin
                c.restore();
            }
            ebenen.set(aktiv - 1, n); ebenen.remove(aktiv); aktiv--;
        });
        return true;
    }

    void rastern() { struktur(() -> { Layer l = akt(); l.bmp = l.bmp.copy(Bitmap.Config.ARGB_8888, true); l.vec = null; }); }

    void leeren() {
        final Layer l = akt();
        struktur(() -> {
            if (sel == null || l.vec != null) { l.bmp = Px.neu(w, h); if (l.vec != null) l.vec = new ArrayList<>(); }
            else { l.bmp = l.bmp.copy(Bitmap.Config.ARGB_8888, true); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setBlendMode(BlendMode.CLEAR); new Canvas(l.bmp).drawPath(selPfad, p); }
        });
    }

    // ---------- Auswahl ----------
    void auswahl(Path p) {
        trocknen();
        if (p != null) {
            Path r = new Path(); r.addRect(0, 0, w, h, Path.Direction.CW);
            p.op(r, Path.Op.INTERSECT);
            RectF b = new RectF(); p.computeBounds(b, true);
            if (p.isEmpty() || b.width() < 2 || b.height() < 2) p = null;
        }
        selPfad = p;
        if (p == null) { sel = null; return; }
        sel = new byte[w * h];
        int[] z = new int[w * TS];
        Bitmap t = Px.neu(w, TS);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int y = 0; y < h; y += TS) {
            t.eraseColor(0);
            Canvas c = new Canvas(t); c.translate(0, -y); c.drawPath(p, q);
            int n = Math.min(TS, h - y);
            Px.get(t, z, 0, w, 0, 0, w, n);
            for (int i = 0; i < n * w; i++) sel[y * w + i] = (byte) (z[i] >>> 24);
        }
    }

    /** Der ausgewaehlte Teil der aktiven Ebene als eigenes Bild. */
    Bitmap ausgewaehlt() {
        Bitmap b = Px.neu(w, h);
        Canvas c = new Canvas(b);
        c.drawPath(selPfad, new Paint(Paint.ANTI_ALIAS_FLAG));
        Paint p = new Paint(); p.setBlendMode(BlendMode.SRC_IN);
        c.drawBitmap(akt().bmp, 0, 0, p);
        return b;
    }

    void auswahlUmkehren() {
        Path r = new Path(); r.addRect(0, 0, w, h, Path.Direction.CW);
        if (selPfad != null) r.op(selPfad, Path.Op.DIFFERENCE);
        auswahl(r);
    }

    // ---------- Fuellen ----------
    int farbeAn(int x, int y) {
        if (x < 0 || y < 0 || x >= w || y >= h) return 0;
        Bitmap b = Px.neu(1, 1);
        Canvas c = new Canvas(b); c.translate(-x, -y);
        malen(c, true, 0, ebenen.size());
        return b.getPixel(0, 0) | 0xFF000000;
    }

    boolean fuellen(int sx, int sy, int farbe, int toleranz) {
        if (sx < 0 || sy < 0 || sx >= w || sy >= h || akt().vec != null) return false;
        trocknen();
        Bitmap f = flach(true);
        int[] p = new int[w * h];
        f.getPixels(p, 0, w, 0, 0, w, h);
        f.recycle();
        int ref = p[sy * w + sx], tol = toleranz * 3;
        byte[] m = new byte[w * h];
        int[] st = new int[4096]; int n = 0;
        st[n++] = sy * w + sx;
        while (n > 0) {
            int i = st[--n];
            if (m[i] != 0) continue;
            int y = i / w, a = i, b = i, l = y * w, r = l + w - 1;
            while (a > l && m[a - 1] == 0 && nah(p[a - 1], ref, tol)) a--;
            while (b < r && m[b + 1] == 0 && nah(p[b + 1], ref, tol)) b++;
            boolean o = false, u = false;
            for (int k = a; k <= b; k++) {
                m[k] = 1;
                if (n + 2 >= st.length) st = Arrays.copyOf(st, st.length * 2);
                if (y > 0) { boolean q = m[k - w] == 0 && nah(p[k - w], ref, tol); if (q && !o) st[n++] = k - w; o = q; }
                if (y < h - 1) { boolean q = m[k + w] == 0 && nah(p[k + w], ref, tol); if (q && !u) st[n++] = k + w; u = q; }
            }
        }
        Layer la = akt();
        TileEdit e = new TileEdit(this, la);
        int S = TileEdit.S, R = farbe >> 16 & 255, G = farbe >> 8 & 255, B = farbe & 255;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            float c = m[i];
            if (c == 0) { // ein Pixel unter die Kante ziehen, damit kein heller Saum bleibt
                if (x > 0 && m[i - 1] != 0 || x < w - 1 && m[i + 1] != 0 || y > 0 && m[i - w] != 0 || y < h - 1 && m[i + w] != 0) c = .75f; else continue;
            }
            if (sel != null) { c *= (sel[i] & 255) / 255f; if (c == 0) continue; }
            TileEdit.Tile t = e.at(x / S, y / S);
            int k = (y % S) * S + x % S;
            t.cur[k] = TileEdit.ueber(t.orig[k], 255 * c, R * c, G * c, B * c, la.alphaSperre);
            t.neu = true;
        }
        e.schieben(); e.fertig();
        return true;
    }

    private static boolean nah(int a, int b, int t) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)) <= t;
    }
}

package de.tafkardarso.farbnacht;

import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Schreibt ein Werk in alle gaengigen Bildformate. */
final class Export {
    enum Fmt {
        PNG("PNG", "png", "image/png", "Verlustfrei, auch durchsichtig"),
        JPG("JPG", "jpg", "image/jpeg", "Klein, zum Verschicken"),
        WEBP("WebP", "webp", "image/webp", "Verlustfrei und kompakt"),
        PSD("PSD", "psd", "image/vnd.adobe.photoshop", "Mit Ebenen, für Photoshop, Krita, Affinity"),
        TIFF("TIFF", "tif", "image/tiff", "Für Druck und Archiv"),
        PDF("PDF", "pdf", "application/pdf", "Zum Drucken und Weitergeben"),
        SVG("SVG", "svg", "image/svg+xml", "Vektor-Ebenen bleiben scharf"),
        ORA("ORA", "ora", "image/openraster", "Alles inklusive, für Krita und GIMP"),
        BMP("BMP", "bmp", "image/bmp", "Unkomprimiert, sehr verträglich"),
        GIF("GIF", "gif", "image/gif", "256 Farben, für Webseiten");
        final String name, endung, mime, info;
        Fmt(String n, String e, String m, String i) { name = n; endung = e; mime = m; info = i; }
        boolean durchsichtig() { return this != JPG && this != BMP && this != PDF; }
    }

    static void schreiben(Doc d, Fmt f, boolean papier, OutputStream roh) throws IOException { schreiben(d, f, papier, null, roh); }

    /** Mit sig stehen Wasserzeichen und Urheber in der Datei. PSD und ORA tragen das Zeichen im Gesamtbild, die Ebenen bleiben unberuehrt. */
    static void schreiben(Doc d, Fmt f, boolean papier, Signatur sig, OutputStream roh) throws IOException {
        OutputStream o = new BufferedOutputStream(roh, 1 << 16);
        Bitmap b = d.flach(papier && d.papierAn);
        if (!f.durchsichtig()) { Bitmap c = Px.neu(d.w, d.h); c.eraseColor(d.papierAn ? d.papier : -1); new Canvas(c).drawBitmap(b, 0, 0, null); b.recycle(); b = c; }
        if (sig != null && f != Fmt.SVG) sig.markieren(b);
        switch (f) {
            case PNG: pruefe(b.compress(Bitmap.CompressFormat.PNG, 100, sig == null ? o : sig.png(o))); break;
            case JPG: pruefe(b.compress(Bitmap.CompressFormat.JPEG, 95, sig == null ? o : sig.jpg(o))); break;
            case WEBP: if (sig == null) webp(b, o); else { ByteArrayOutputStream z = new ByteArrayOutputStream(); webp(b, z); sig.webp(z.toByteArray(), d.w, d.h, o); } break;
            case PSD: psd(d, b, papier && d.papierAn, sig, o); break;
            case TIFF: tiff(b, sig, o); break;
            case PDF: pdf(b, sig, o); break;
            case SVG: svg(d, papier && d.papierAn, sig, o); break;
            case ORA: { boolean an = d.papierAn; d.papierAn = an && papier; try { Store.ora(d, b, sig, o); } finally { d.papierAn = an; } } break;
            case BMP: bmp(b, o); break;
            case GIF: gif(b, sig, o); break;
        }
        b.recycle();
        o.flush();
    }

    private static void pruefe(boolean ok) throws IOException { if (!ok) throw new IOException("Bild konnte nicht gepackt werden"); }

    @SuppressWarnings("deprecation")
    private static void webp(Bitmap b, OutputStream o) throws IOException {
        // Qualitaet 100 bedeutet beim alten WEBP-Format (Android 10) verlustfrei
        pruefe(b.compress(android.os.Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSLESS : Bitmap.CompressFormat.WEBP, 100, o));
    }

    private static int[] zeile(Bitmap b, int y, int[] p) { b.getPixels(p, 0, p.length, 0, y, p.length, 1); return p; }

    /** Farben als RGB oder RGBA, mit Deflate gepackt, fuer PDF und TIFF. */
    private static ByteArrayOutputStream gepackt(Bitmap b, int kanaele) throws IOException {
        ByteArrayOutputStream dat = new ByteArrayOutputStream();
        Deflater df = new Deflater();
        try (DeflaterOutputStream o = new DeflaterOutputStream(dat, df, 1 << 14)) {
            int[] p = new int[b.getWidth()]; byte[] z = new byte[p.length * kanaele];
            for (int y = 0; y < b.getHeight(); y++) {
                zeile(b, y, p);
                for (int x = 0, i = 0; x < p.length; x++) { int v = p[x]; z[i++] = (byte) (v >> 16); z[i++] = (byte) (v >> 8); z[i++] = (byte) v; if (kanaele == 4) z[i++] = (byte) (v >>> 24); }
                o.write(z);
            }
        } finally { df.end(); }
        return dat;
    }

    /** Eine Seite mit dem Bild, verlustfrei gepackt, 300 Pixel je Zoll. */
    private static void pdf(Bitmap b, Signatur sig, OutputStream aus) throws IOException { float w = b.getWidth() * .24f, h = b.getHeight() * .24f; pdf(b, w, h, new RectF(0, 0, w, h), new RectF(0, 0, w, h), sig, aus); }

    /** Bild an einer Stelle der Seite, beschnitten auf einen Ausschnitt. Alle Masse in Punkt (1/72 Zoll), gerechnet von oben links. */
    static void pdf(Bitmap b, float seiteB, float seiteH, RectF lage, RectF schnitt, Signatur sig, OutputStream aus) throws IOException {
        int w = b.getWidth(), h = b.getHeight();
        ByteArrayOutputStream dat = gepackt(b, 3);
        String bw = String.format(Locale.ROOT, "%.2f", seiteB), bh = String.format(Locale.ROOT, "%.2f", seiteH);
        String inhalt = String.format(Locale.ROOT, "q %.2f %.2f %.2f %.2f re W n %.2f 0 0 %.2f %.2f %.2f cm /B Do Q", schnitt.left, seiteH - schnitt.bottom, schnitt.width(), schnitt.height(), lage.width(), lage.height(), lage.left, seiteH - lage.bottom);
        String[] o = {"<</Type/Catalog/Pages 2 0 R" + (sig == null ? "" : "/Metadata 6 0 R") + ">>", "<</Type/Pages/Kids[3 0 R]/Count 1>>",
                "<</Type/Page/Parent 2 0 R/MediaBox[0 0 " + bw + " " + bh + "]/Resources<</XObject<</B 5 0 R>>>>/Contents 4 0 R>>",
                "<</Length " + inhalt.length() + ">>stream\n" + inhalt + "\nendstream",
                "<</Type/XObject/Subtype/Image/Width " + w + "/Height " + h + "/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/FlateDecode/Length " + dat.size() + ">>stream\n"};
        if (sig != null) {
            o = Arrays.copyOf(o, 7);
            o[5] = "<</Type/Metadata/Subtype/XML/Length " + sig.xmp().length + ">>stream\n" + new String(sig.xmp(), StandardCharsets.ISO_8859_1) + "\nendstream";
            o[6] = "<</Author" + Signatur.pdfText(sig.name) + (sig.titel.isEmpty() ? "" : "/Title" + Signatur.pdfText(sig.titel)) + "/Subject" + Signatur.pdfText(sig.rechte()) + "/Creator(Farbnacht)>>";
        }
        int pos = 0;
        StringBuilder x = new StringBuilder("xref\n0 " + (o.length + 1) + "\n0000000000 65535 f \n");
        byte[] k = "%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n".getBytes(StandardCharsets.ISO_8859_1);
        aus.write(k); pos += k.length;
        for (int i = 0; i < o.length; i++) {
            x.append(String.format(Locale.ROOT, "%010d 00000 n \n", pos));
            byte[] t = ((i + 1) + " 0 obj\n" + o[i]).getBytes(StandardCharsets.ISO_8859_1), e = (i == 4 ? "\nendstream\nendobj\n" : "\nendobj\n").getBytes(StandardCharsets.ISO_8859_1);
            aus.write(t); pos += t.length;
            if (i == 4) { dat.writeTo(aus); pos += dat.size(); }
            aus.write(e); pos += e.length;
        }
        aus.write((x + "trailer\n<</Size " + (o.length + 1) + "/Root 1 0 R" + (sig == null ? "" : "/Info 7 0 R") + ">>\nstartxref\n" + pos + "\n%%EOF\n").getBytes(StandardCharsets.ISO_8859_1));
    }

    private static void svg(Doc d, boolean papier, Signatur sig, OutputStream aus) throws IOException {
        Writer o = new OutputStreamWriter(aus, StandardCharsets.UTF_8);
        o.write("<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\"" + d.w + "\" height=\"" + d.h + "\" viewBox=\"0 0 " + d.w + " " + d.h + "\">\n");
        if (sig != null) {
            String x = new String(sig.xmp(), StandardCharsets.UTF_8);
            o.write((sig.titel.isEmpty() ? "" : "<title>" + Store.xml(sig.titel) + "</title>\n") + "<desc>" + Store.xml(sig.rechte()) + "</desc>\n<metadata>" + x.substring(x.indexOf("<x:"), x.indexOf("\n<?xpacket end")) + "</metadata>\n");
        }
        if (papier) o.write(String.format(Locale.ROOT, "<rect width=\"100%%\" height=\"100%%\" fill=\"#%06x\"/>\n", d.papier & 0xFFFFFF));
        // Sichtbare Ebenen, daneben ihre Basis, falls sie eine Schnittmaske haben
        final List<Layer> l1 = new ArrayList<>(), l2 = new ArrayList<>();
        Layer unten = null;
        for (Layer l : d.ebenen) {
            boolean sch = l.schnitt && unten != null;
            if (!sch) unten = l;
            if (l.sichtbar && unten.sichtbar) { l1.add(l); l2.add(sch ? unten : null); }
        }
        Strom.<String>verteilt(l1.size(), i -> {
            Layer l = l1.get(i), basis = l2.get(i);
            if (l.vec != null && basis == null) return null;
            synchronized (l) {
                Bitmap b = l.bmp;
                if (basis != null) synchronized (basis) { b = l.bmp.copy(Bitmap.Config.ARGB_8888, true); Paint p = new Paint(); p.setBlendMode(BlendMode.DST_IN); new Canvas(b).drawBitmap(basis.bmp, 0, 0, p); }
                return Base64.encodeToString(Store.png(b), Base64.NO_WRAP);
            }
        }, (i, bild) -> {
            Layer l = l1.get(i);
            o.write("<g id=\"" + Store.xml(l.name).replace(' ', '_') + "\" opacity=\"" + l.deckkraft + "\" style=\"mix-blend-mode:" + Layer.CSS[l.modus] + "\">\n");
            if (bild != null) o.write("<image width=\"" + d.w + "\" height=\"" + d.h + "\" xlink:href=\"data:image/png;base64," + bild + "\"/>\n");
            else for (Layer.VStroke v : l.vec) o.write(String.format(Locale.ROOT, "<path fill=\"#%06x\" d=\"%s\"/>\n", v.farbe & 0xFFFFFF, v.svg()));
            o.write("</g>\n");
        });
        o.write("</svg>\n");
        o.flush();
    }

    // ---------- PSD ----------
    private static final String[] PSD_MODUS = {"norm", "mul ", "scrn", "over", "sLit", "hLit", "dark", "lite", "div ", "idiv", "lddg", "diff", "hue ", "sat ", "colr", "lum "};

    private static final class EbeneRoh { String name; int modus, deck, flags, l, t, r, b; boolean schnitt; byte[][] k = new byte[4][]; }

    private static void psd(Doc d, Bitmap flach, boolean papier, Signatur sig, OutputStream aus) throws IOException {
        DataOutputStream o = new DataOutputStream(aus);
        o.writeBytes("8BPS"); o.writeShort(1); o.write(new byte[6]); o.writeShort(papier ? 3 : 4); o.writeInt(d.h); o.writeInt(d.w); o.writeShort(8); o.writeShort(3);
        o.writeInt(0);
        // Aufloesung 300 dpi
        byte[] xmp = sig == null ? new byte[0] : sig.xmp();
        o.writeInt(28 + (sig == null ? 0 : 12 + (xmp.length + 1 & ~1))); o.writeBytes("8BIM"); o.writeShort(1005); o.writeShort(0); o.writeInt(16);
        for (int i = 0; i < 2; i++) { o.writeInt(300 << 16); o.writeShort(1); o.writeShort(1); }
        if (sig != null) { o.writeBytes("8BIM"); o.writeShort(1060); o.writeShort(0); o.writeInt(xmp.length); o.write(xmp); if ((xmp.length & 1) == 1) o.writeByte(0); }
        List<EbeneRoh> e = new ArrayList<>();
        if (papier) { Bitmap p = Px.neu(d.w, d.h); p.eraseColor(d.papier); e.add(roh("Papier", p, 0, 1, true, false, false)); p.recycle(); }
        Strom.<EbeneRoh>verteilt(d.ebenen.size(), i -> { Layer l = d.ebenen.get(i); synchronized (l) { return roh(l.name, l.bmp, l.modus, l.deckkraft, l.sichtbar, l.alphaSperre, l.schnitt && i > 0); } }, (i, r) -> e.add(r));
        ByteArrayOutputStream kopf = new ByteArrayOutputStream();
        DataOutputStream k = new DataOutputStream(kopf);
        k.writeShort(papier ? e.size() : -e.size());
        long daten = 0;
        for (EbeneRoh l : e) {
            k.writeInt(l.t); k.writeInt(l.l); k.writeInt(l.b); k.writeInt(l.r);
            k.writeShort(4);
            for (int c = 0; c < 4; c++) { k.writeShort(c == 0 ? -1 : c - 1); k.writeInt(l.k[c].length); daten += l.k[c].length; }
            k.writeBytes("8BIM"); k.writeBytes(PSD_MODUS[l.modus]);
            k.writeByte(l.deck); k.writeByte(l.schnitt ? 1 : 0); k.writeByte(l.flags); k.writeByte(0);
            byte[] n = l.name.replaceAll("[^\\x20-\\x7e]", "_").getBytes(StandardCharsets.US_ASCII);
            int nl = Math.min(n.length, 255), np = (nl + 1 + 3) / 4 * 4, ul = 4 + l.name.length() * 2, up = (ul + 3) / 4 * 4;
            k.writeInt(4 + 4 + np + 12 + up);
            k.writeInt(0); k.writeInt(0);
            k.writeByte(nl); k.write(n, 0, nl); k.write(new byte[np - nl - 1]);
            k.writeBytes("8BIMluni"); k.writeInt(up); k.writeInt(l.name.length()); k.writeChars(l.name); k.write(new byte[up - ul]);
        }
        long info = kopf.size() + daten, pad = info & 1;
        o.writeInt((int) (4 + info + pad + 4)); o.writeInt((int) (info + pad));
        kopf.writeTo(o);
        for (EbeneRoh l : e) for (byte[] c : l.k) o.write(c);
        if (pad == 1) o.writeByte(0);
        o.writeInt(0);
        // Zusammengerechnetes Bild
        // Im Gesamtbild erwartet Photoshop durchsichtige Farben auf Weiss gerechnet
        Kanaele g = new Kanaele(flach, new Rect(0, 0, d.w, d.h), papier ? new int[]{16, 8, 0} : new int[]{16, 8, 0, 24}, true);
        o.writeShort(1);
        for (ByteArrayOutputStream c : g.laengen) c.writeTo(o);
        for (ByteArrayOutputStream c : g.daten) c.writeTo(o);
        o.flush();
    }

    private static int matt(int c, int a) { return (c * a + 255 * (255 - a) + 127) / 255; }

    private static EbeneRoh roh(String name, Bitmap b, int modus, float deck, boolean an, boolean sperre, boolean schnitt) throws IOException {
        EbeneRoh e = new EbeneRoh();
        e.name = name; e.modus = modus; e.deck = Math.round(deck * 255); e.flags = (an ? 0 : 2) | (sperre ? 1 : 0) | 8; e.schnitt = schnitt;
        Rect r = Px.grenzen(b);
        e.l = r.left; e.t = r.top; e.r = r.right; e.b = r.bottom;
        Kanaele k = new Kanaele(b, r, new int[]{24, 16, 8, 0}, false);
        for (int c = 0; c < 4; c++) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(2 + k.laengen[c].size() + k.daten[c].size());
            o.write(0); o.write(1); k.laengen[c].writeTo(o); k.daten[c].writeTo(o);
            e.k[c] = o.toByteArray();
        }
        return e;
    }

    /** Farbkanaele eines Ausschnitts, jede Zeile fuer sich gepackt. Liest Zeile fuer Zeile, damit grosse Bilder wenig Speicher brauchen. */
    private static final class Kanaele {
        final ByteArrayOutputStream[] laengen, daten;
        Kanaele(Bitmap b, Rect r, int[] stelle, boolean aufWeiss) {
            int n = stelle.length, w = r.width();
            laengen = new ByteArrayOutputStream[n]; daten = new ByteArrayOutputStream[n];
            for (int c = 0; c < n; c++) { laengen[c] = new ByteArrayOutputStream(); daten[c] = new ByteArrayOutputStream(); }
            int[] p = new int[w]; byte[] z = new byte[w];
            for (int y = r.top; y < r.bottom; y++) {
                b.getPixels(p, 0, w, r.left, y, w, 1);
                if (aufWeiss) for (int i = 0; i < w; i++) { int v = p[i], al = v >>> 24; if (al < 255) p[i] = al << 24 | matt(v >> 16 & 255, al) << 16 | matt(v >> 8 & 255, al) << 8 | matt(v & 255, al); }
                for (int c = 0; c < n; c++) {
                    for (int x = 0; x < w; x++) z[x] = (byte) (p[x] >> stelle[c]);
                    int v = daten[c].size(); packbits(z, w, daten[c]); v = daten[c].size() - v;
                    laengen[c].write(v >> 8); laengen[c].write(v);
                }
            }
        }
    }

    static void packbits(byte[] z, int n, ByteArrayOutputStream o) {
        int i = 0;
        while (i < n) {
            int j = i + 1;
            while (j < n && z[j] == z[i] && j - i < 128) j++;
            if (j - i >= 3 || j == n && j - i > 1) { o.write(1 - (j - i)); o.write(z[i]); i = j; continue; }
            int s = i;
            i++;
            while (i < n && i - s < 128 && !(i + 2 < n && z[i] == z[i + 1] && z[i] == z[i + 2])) i++;
            o.write(i - s - 1); o.write(z, s, i - s);
        }
    }

    // ---------- TIFF (RGBA, Deflate, 300 dpi) ----------
    private static void tiff(Bitmap b, Signatur sig, OutputStream aus) throws IOException {
        int w = b.getWidth(), h = b.getHeight();
        ByteArrayOutputStream dat = gepackt(b, 4);
        if ((dat.size() & 1) == 1) dat.write(0);
        DataOutputStream o = new DataOutputStream(aus);
        int n = 13, ex = 8 + dat.size(), text = ex + 24, ifd = text;
        // Programm, Urheber, XMP, Copyright; die Eintraege muessen nach Nummern sortiert sein
        byte[][] t = sig == null ? new byte[0][] : new byte[][]{Signatur.utf("Farbnacht\0"), Signatur.utf(sig.name + "\0"), sig.xmp(), Signatur.utf(sig.rechte() + "\0")};
        int[] an = new int[4];
        for (int i = 0; i < t.length; i++) { an[i] = ifd; ifd += t[i].length + 1 & ~1; n++; }
        o.writeBytes("MM"); o.writeShort(42); o.writeInt(ifd);
        dat.writeTo(o);
        for (int i = 0; i < 4; i++) o.writeShort(8);
        for (int i = 0; i < 2; i++) { o.writeInt(300); o.writeInt(1); }
        for (byte[] v : t) { o.write(v); if ((v.length & 1) == 1) o.writeByte(0); }
        o.writeShort(n);
        tag(o, 256, 4, 1, w); tag(o, 257, 4, 1, h); tag(o, 258, 3, 4, ex); tag(o, 259, 3, 1, 8 << 16); tag(o, 262, 3, 1, 2 << 16); tag(o, 273, 4, 1, 8);
        tag(o, 277, 3, 1, 4 << 16); tag(o, 278, 4, 1, h); tag(o, 279, 4, 1, dat.size()); tag(o, 282, 5, 1, ex + 8); tag(o, 283, 5, 1, ex + 16); tag(o, 296, 3, 1, 2 << 16);
        if (sig != null) { text(o, 305, 2, t[0], an[0]); text(o, 315, 2, t[1], an[1]); }
        tag(o, 338, 3, 1, 2 << 16);
        if (sig != null) { text(o, 700, 1, t[2], an[2]); text(o, 33432, 2, t[3], an[3]); }
        o.writeInt(0);
        o.flush();
    }

    /** Bis vier Bytes stehen im Eintrag selbst, alles andere an der Stelle an. */
    private static void text(DataOutputStream o, int t, int typ, byte[] b, int an) throws IOException { tag(o, t, typ, b.length, b.length > 4 ? an : java.nio.ByteBuffer.wrap(Arrays.copyOf(b, 4)).getInt()); }

    private static void tag(DataOutputStream o, int t, int typ, int n, int v) throws IOException { o.writeShort(t); o.writeShort(typ); o.writeInt(n); o.writeInt(v); }

    private static void bmp(Bitmap b, OutputStream o) throws IOException {
        int w = b.getWidth(), h = b.getHeight(), z = (w * 3 + 3) / 4 * 4;
        int[] p = new int[w];
        le(o, 0x4D42, 2); le(o, 54 + z * h, 4); le(o, 0, 4); le(o, 54, 4);
        le(o, 40, 4); le(o, w, 4); le(o, h, 4); le(o, 1, 2); le(o, 24, 2); le(o, 0, 4); le(o, z * h, 4); le(o, 11811, 4); le(o, 11811, 4); le(o, 0, 4); le(o, 0, 4);
        byte[] r = new byte[z];
        for (int y = h - 1; y >= 0; y--) {
            zeile(b, y, p);
            for (int x = 0; x < w; x++) { int v = p[x]; r[x * 3] = (byte) v; r[x * 3 + 1] = (byte) (v >> 8); r[x * 3 + 2] = (byte) (v >> 16); }
            o.write(r);
        }
    }

    private static void le(OutputStream o, int v, int n) throws IOException { for (int i = 0; i < n; i++) o.write(v >> 8 * i); }

    // ---------- GIF: Median-Cut-Palette, Fehlerverteilung, LZW ----------
    private static void gif(Bitmap b, Signatur sig, OutputStream o) throws IOException {
        int w = b.getWidth(), h = b.getHeight();
        int[] p = new int[w], hist = new int[32768];
        for (int y = 0; y < h; y++) for (int v : zeile(b, y, p)) if (v >>> 24 >= 128) hist[(v >> 9 & 0x7C00) | (v >> 6 & 0x3E0) | (v >> 3 & 31)]++;
        List<int[]> kisten = new ArrayList<>();
        int m = 0;
        int[] alle = new int[32768];
        for (int i = 0; i < 32768; i++) if (hist[i] > 0) alle[m++] = i;
        kisten.add(Arrays.copyOf(alle, m));
        while (kisten.size() < 255) {
            int best = -1, achse = 0; double wert = 0;
            for (int i = 0; i < kisten.size(); i++) {
                int[] k = kisten.get(i);
                if (k.length < 2) continue;
                long n = 0; int[] lo = {31, 31, 31}, hi = {0, 0, 0};
                for (int c : k) { n += hist[c]; for (int a = 0; a < 3; a++) { int v = c >> (10 - 5 * a) & 31; lo[a] = Math.min(lo[a], v); hi[a] = Math.max(hi[a], v); } }
                for (int a = 0; a < 3; a++) { double s = (hi[a] - lo[a]) * Math.sqrt(n); if (s > wert) { wert = s; best = i; achse = a; } }
            }
            if (best < 0) break;
            int[] k = kisten.remove(best);
            final int sh = 10 - 5 * achse;
            Integer[] q = new Integer[k.length];
            long n = 0;
            for (int i = 0; i < k.length; i++) { q[i] = k[i]; n += hist[k[i]]; }
            Arrays.sort(q, (x, y) -> (x >> sh & 31) - (y >> sh & 31));
            long s = 0; int t = 0;
            while (t < q.length - 1 && (s += hist[q[t]]) < n / 2) t++;
            t = Px.clamp(t, 1, q.length - 1);
            int[] a = new int[t], c = new int[q.length - t];
            for (int i = 0; i < q.length; i++) if (i < t) a[i] = q[i]; else c[i - t] = q[i];
            kisten.add(a); kisten.add(c);
        }
        int[] pal = new int[256];
        for (int i = 0; i < kisten.size(); i++) {
            long r = 0, g = 0, bl = 0, n = 0;
            for (int c : kisten.get(i)) { int z = hist[c]; n += z; r += z * (long) (c >> 10 & 31); g += z * (long) (c >> 5 & 31); bl += z * (long) (c & 31); }
            if (n > 0) pal[i] = (int) (r * 255 / 31 / n) << 16 | (int) (g * 255 / 31 / n) << 8 | (int) (bl * 255 / 31 / n);
        }
        int np = kisten.size();
        short[] cache = new short[32768]; Arrays.fill(cache, (short) -1);
        byte[] idx = new byte[w * h];
        float[][] f0 = new float[3][w + 2], f1 = new float[3][w + 2];
        for (int y = 0; y < h; y++) {
            for (float[] f : f1) Arrays.fill(f, 0);
            zeile(b, y, p);
            for (int x = 0; x < w; x++) {
                int v = p[x];
                if (v >>> 24 < 128) { idx[y * w + x] = (byte) 255; continue; }
                int r = (int) Px.clamp((v >> 16 & 255) + f0[0][x + 1], 0, 255), g = (int) Px.clamp((v >> 8 & 255) + f0[1][x + 1], 0, 255), bl = (int) Px.clamp((v & 255) + f0[2][x + 1], 0, 255);
                int key = r >> 3 << 10 | g >> 3 << 5 | bl >> 3, k = cache[key];
                if (k < 0) { int bd = Integer.MAX_VALUE; k = 0; for (int i = 0; i < np; i++) { int dr = (pal[i] >> 16) - r, dg = (pal[i] >> 8 & 255) - g, db = (pal[i] & 255) - bl, q = 2 * dr * dr + 4 * dg * dg + db * db; if (q < bd) { bd = q; k = i; } } cache[key] = (short) k; }
                idx[y * w + x] = (byte) k;
                float[] er = {r - (pal[k] >> 16), g - (pal[k] >> 8 & 255), bl - (pal[k] & 255)};
                for (int c = 0; c < 3; c++) { f0[c][x + 2 > w + 1 ? w + 1 : x + 2] += er[c] * 7 / 16; f1[c][x] += er[c] * 3 / 16; f1[c][x + 1] += er[c] * 5 / 16; f1[c][x + 2 > w + 1 ? w + 1 : x + 2] += er[c] / 16; }
            }
            float[][] t = f0; f0 = f1; f1 = t;
        }
        o.write("GIF89a".getBytes(StandardCharsets.US_ASCII));
        le(o, w, 2); le(o, h, 2); o.write(0xF7); o.write(0); o.write(0);
        for (int c : pal) { o.write(c >> 16); o.write(c >> 8); o.write(c); }
        if (sig != null) sig.gif(o);
        o.write(new byte[]{0x21, (byte) 0xF9, 4, 1, 0, 0, (byte) 255, 0, 0x2C});
        le(o, 0, 4); le(o, w, 2); le(o, h, 2); o.write(0); o.write(8);
        lzw(idx, o);
        o.write(0); o.write(0x3B);
    }

    private static void lzw(byte[] d, OutputStream o) throws IOException {
        int[] tab = new int[1 << 20];           // Schluessel: Vorgaenger (12 Bit) und Byte (8 Bit)
        int next = 258, bits = 9, puffer = 0, voll = 0;
        byte[] block = new byte[255]; int bn = 0;
        int vor = -1;
        int[] raus = new int[2];
        for (int i = -1; i <= d.length + 1; i++) {
            int n = 0;
            if (i == -1) raus[n++] = 256;
            else if (i == d.length) { if (vor >= 0) raus[n++] = vor; }
            else if (i == d.length + 1) raus[n++] = 257;
            else {
                int c = d[i] & 255;
                if (vor < 0) { vor = c; continue; }
                int s = vor << 8 | c;
                if (tab[s] != 0) { vor = tab[s]; continue; }
                raus[n++] = vor;
                tab[s] = next;
                vor = c;
            }
            for (int q = 0; q < n; q++) {
                puffer |= raus[q] << voll; voll += bits;
                while (voll >= 8) { block[bn++] = (byte) puffer; puffer >>>= 8; voll -= 8; if (bn == 255) { o.write(255); o.write(block); bn = 0; } }
            }
            if (i >= 0 && i < d.length) {
                next++;
                if (next == 4096) {
                    puffer |= 256 << voll; voll += bits;
                    while (voll >= 8) { block[bn++] = (byte) puffer; puffer >>>= 8; voll -= 8; if (bn == 255) { o.write(255); o.write(block); bn = 0; } }
                    Arrays.fill(tab, 0); next = 258; bits = 9;
                } else if (next > 1 << bits) bits++;
            } else if (i == d.length) { next++; if (next > 1 << bits && bits < 12) bits++; }
        }
        if (voll > 0) { block[bn++] = (byte) puffer; }
        if (bn > 0) { o.write(bn); o.write(block, 0, bn); }
    }
}

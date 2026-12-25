package de.tafkardarso.farbnacht;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import org.json.*;

/** Werke liegen als OpenRaster-Dateien (.ora) im App-Speicher; lesbar auch fuer Krita, GIMP und MyPaint. */
final class Store {
    static final ExecutorService HG = Executors.newSingleThreadExecutor();

    static File ordner(Context c) { File f = new File(c.getFilesDir(), "werke"); f.mkdirs(); return f; }
    static File datei(Context c, String id) { return new File(ordner(c), id + ".ora"); }
    static File vorschau(Context c, String id) { return new File(ordner(c), id + ".png"); }

    static List<String> liste(Context c) {
        File[] f = ordner(c).listFiles((d, n) -> n.endsWith(".ora"));
        List<String> l = new ArrayList<>();
        if (f == null) return l;
        Arrays.sort(f, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File x : f) l.add(x.getName().substring(0, x.getName().length() - 4));
        return l;
    }

    static void sichern(Context c, Doc d) throws IOException {
        if (d.id == null) d.id = "w" + System.currentTimeMillis();
        File z = datei(c, d.id), t = new File(ordner(c), d.id + ".tmp");
        Bitmap f = d.flach(true);
        try {
            try (FileOutputStream r = new FileOutputStream(t); OutputStream o = new BufferedOutputStream(r)) {
                ora(d, f, o);
                o.flush();
                r.getFD().sync(); // erst auf der Platte, dann das alte Bild ersetzen: uebersteht auch einen leeren Akku
            }
            if (!t.renameTo(z)) throw new IOException("Datei konnte nicht ersetzt werden");
        } finally { t.delete(); }
        Bitmap v = klein(f, 480);
        try (OutputStream o = new FileOutputStream(vorschau(c, d.id))) { v.compress(Bitmap.CompressFormat.PNG, 100, o); }
        Pen.sp(c).edit().putString("titel." + d.id, d.titel).apply();
        f.recycle();
    }

    static Bitmap klein(Bitmap b, int max) {
        float k = Math.min(1, max / (float) Math.max(b.getWidth(), b.getHeight()));
        return Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
    }

    static void ora(Doc d, Bitmap flach, OutputStream aus) throws IOException { ora(d, flach, null, aus); }

    static void ora(Doc d, Bitmap flach, Signatur sig, OutputStream aus) throws IOException {
        ZipOutputStream z = new ZipOutputStream(aus);
        z.setLevel(1);
        byte[] m = "image/openraster".getBytes(StandardCharsets.US_ASCII);
        fertig(z, "mimetype", m);
        StringBuilder x = new StringBuilder("<?xml version='1.0' encoding='UTF-8'?>\n<image version=\"0.0.3\" w=\"" + d.w + "\" h=\"" + d.h + "\"><stack>");
        for (int i = d.ebenen.size() - 1; i >= 0; i--) {
            Layer l = d.ebenen.get(i);
            x.append("<layer name=\"").append(xml(l.name)).append("\" src=\"data/ebene").append(i).append(".png\" x=\"0\" y=\"0\" opacity=\"").append(l.deckkraft)
                    .append("\" visibility=\"").append(l.sichtbar ? "visible" : "hidden").append("\" composite-op=\"").append(Layer.ORA[l.modus]).append("\"/>");
        }
        if (d.papierAn) x.append("<layer name=\"Papier\" src=\"data/papier.png\" x=\"0\" y=\"0\" opacity=\"1.0\" visibility=\"visible\" composite-op=\"svg:src-over\"/>");
        rein(z, "stack.xml", x.append("</stack></image>").toString().getBytes(StandardCharsets.UTF_8));
        try {
            JSONObject j = new JSONObject().put("w", d.w).put("h", d.h).put("titel", d.titel).put("papier", d.papier).put("papierAn", d.papierAn).put("aktiv", d.aktiv);
            JSONArray a = new JSONArray();
            for (Layer l : d.ebenen) {
                JSONObject q = new JSONObject().put("name", l.name).put("an", l.sichtbar).put("deck", l.deckkraft).put("modus", l.modus).put("sperre", l.alphaSperre).put("schnitt", l.schnitt);
                if (l.vec != null) {
                    JSONArray v = new JSONArray();
                    for (Layer.VStroke s : l.vec) {
                        StringBuilder b = new StringBuilder();
                        for (int i = 0; i < s.n * 3; i++) b.append(Math.round(s.p[i] * 100) / 100f).append(' ');
                        v.put(new JSONObject().put("f", s.farbe).put("p", b.toString().trim()));
                    }
                    q.put("vek", v);
                }
                a.put(q);
            }
            rein(z, "farbnacht.json", j.put("ebenen", a).toString().getBytes(StandardCharsets.UTF_8));
        } catch (JSONException ex) { throw new IOException(ex); }
        if (sig != null) rein(z, "META-INF/metadata.xmp", sig.xmp());
        final int n = d.ebenen.size();
        Strom.<byte[]>verteilt(n + (d.papierAn ? 3 : 2), i -> {
            if (i < n) { Layer l = d.ebenen.get(i); synchronized (l) { return png(l.bmp); } }
            if (i == n) return png(flach);
            if (i == n + 1) return png(klein(flach, 256));
            Bitmap p = Px.neu(d.w, d.h); p.eraseColor(d.papier);
            byte[] b = png(p); p.recycle();
            return b;
        }, (i, b) -> fertig(z, i < n ? "data/ebene" + i + ".png" : i == n ? "mergedimage.png" : i == n + 1 ? "Thumbnails/thumbnail.png" : "data/papier.png", b));
        z.finish();
        z.flush();
    }

    private static void rein(ZipOutputStream z, String n, byte[] b) throws IOException { z.putNextEntry(new ZipEntry(n)); z.write(b); z.closeEntry(); }

    /** Legt schon Gepacktes unveraendert ab, noch einmal packen spart nichts. */
    private static void fertig(ZipOutputStream z, String n, byte[] b) throws IOException {
        ZipEntry e = new ZipEntry(n);
        CRC32 crc = new CRC32(); crc.update(b);
        e.setMethod(ZipEntry.STORED); e.setSize(b.length); e.setCompressedSize(b.length); e.setCrc(crc.getValue());
        z.putNextEntry(e); z.write(b); z.closeEntry();
    }

    static String xml(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

    /** PNG im Speicher, damit mehrere Ebenen gleichzeitig gepackt werden koennen. */
    static byte[] png(Bitmap b) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 16);
        if (!b.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("Bild konnte nicht gepackt werden");
        return o.toByteArray();
    }

    static Doc laden(File f) throws IOException {
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry e = z.getEntry("farbnacht.json");
            if (e == null) return fremd(z);
            JSONObject j = new JSONObject(new String(Strom.alles(z.getInputStream(e)), StandardCharsets.UTF_8));
            Doc d = new Doc(mass(j.getInt("w")), mass(j.getInt("h")));
            d.titel = j.optString("titel", "Ohne Titel"); d.papier = j.getInt("papier"); d.papierAn = j.getBoolean("papierAn");
            JSONArray a = j.getJSONArray("ebenen");
            final Bitmap[] bild = new Bitmap[a.length()];
            Strom.<Bitmap>verteilt(bild.length, i -> png(z, "data/ebene" + i + ".png", d, 0, 0), (i, b) -> bild[i] = b);
            for (int i = 0; i < a.length(); i++) {
                JSONObject q = a.getJSONObject(i);
                Layer l = new Layer(q.getString("name"), bild[i]);
                l.sichtbar = q.getBoolean("an"); l.deckkraft = (float) q.getDouble("deck"); l.modus = Px.clamp(q.getInt("modus"), 0, Layer.BM.length - 1);
                l.alphaSperre = q.getBoolean("sperre"); l.schnitt = q.getBoolean("schnitt");
                JSONArray v = q.optJSONArray("vek");
                if (v != null) {
                    l.vec = new ArrayList<>();
                    for (int k = 0; k < v.length(); k++) {
                        JSONObject s = v.getJSONObject(k);
                        Layer.VStroke st = new Layer.VStroke(s.getInt("f"));
                        String[] t = s.getString("p").split(" ");
                        for (int m = 0; m + 2 < t.length; m += 3) st.punkt(Float.parseFloat(t[m]), Float.parseFloat(t[m + 1]), Float.parseFloat(t[m + 2]));
                        l.vec.add(st);
                    }
                }
                d.ebenen.add(l);
            }
            if (d.ebenen.isEmpty()) d.ebenen.add(new Layer("Ebene 1", Px.neu(d.w, d.h)));
            d.aktiv = Px.clamp(j.getInt("aktiv"), 0, d.ebenen.size() - 1);
            return d;
        } catch (JSONException ex) { throw new IOException("Datei ist beschädigt", ex); }
    }

    private static int mass(int v) throws IOException { if (v < 1 || v > 12000) throw new IOException("Bildmaße ungültig"); return v; }

    private static Bitmap png(ZipFile z, String n, Doc d, int x, int y) throws IOException {
        ZipEntry e = n == null ? null : z.getEntry(n);
        if (e == null) throw new IOException("Ebene fehlt: " + n);
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inMutable = true;
        Bitmap q;
        try (InputStream i = new BufferedInputStream(z.getInputStream(e), 1 << 16)) { q = BitmapFactory.decodeStream(i, null, o); }
        if (q == null) throw new IOException("Ebene unlesbar: " + n);
        // Eigene Dateien passen genau, dann ist das gelesene Bild schon die Ebene
        if (x == 0 && y == 0 && q.getWidth() == d.w && q.getHeight() == d.h && q.isMutable() && q.getConfig() == Bitmap.Config.ARGB_8888 && q.getColorSpace() != null && q.getColorSpace().isSrgb()) { q.setHasAlpha(true); return q; }
        Bitmap b = Px.neu(d.w, d.h);
        new Canvas(b).drawBitmap(q, x, y, null);
        q.recycle();
        return b;
    }

    /** ORA aus Krita, GIMP oder MyPaint. */
    private static Doc fremd(ZipFile z) throws IOException {
        try {
            ZipEntry e = z.getEntry("stack.xml");
            if (e == null) throw new IOException("Keine OpenRaster-Datei");
            org.xmlpull.v1.XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(z.getInputStream(e), "UTF-8");
            Doc d = null;
            // Gruppen gibt es hier nicht: Versatz, Deckkraft und Sichtbarkeit wandern auf die Ebenen darin
            ArrayDeque<float[]> gr = new ArrayDeque<>();
            gr.push(new float[]{0, 0, 1, 1});
            for (int t = p.getEventType(); t != 1; t = p.next()) {
                if (t == 3 && p.getName().equals("stack")) gr.pop();
                if (t != 2) continue;
                if (p.getName().equals("stack")) {
                    float[] o = gr.peek();
                    gr.push(new float[]{o[0] + zahl(p, "x", 0), o[1] + zahl(p, "y", 0), o[2] * Px.clamp(zahl(p, "opacity", 1), 0, 1), "hidden".equals(p.getAttributeValue(null, "visibility")) ? 0 : o[3]});
                    continue;
                }
                if (p.getName().equals("image")) { d = new Doc(mass(Integer.parseInt(p.getAttributeValue(null, "w"))), mass(Integer.parseInt(p.getAttributeValue(null, "h")))); d.papierAn = false; }
                else if (p.getName().equals("layer") && d != null) {
                    Layer l = new Layer(oder(p.getAttributeValue(null, "name"), "Ebene"), png(z, p.getAttributeValue(null, "src"), d, (int) (gr.peek()[0] + zahl(p, "x", 0)), (int) (gr.peek()[1] + zahl(p, "y", 0))));
                    l.deckkraft = gr.peek()[2] * Px.clamp(zahl(p, "opacity", 1), 0, 1);
                    l.sichtbar = gr.peek()[3] > 0 && !"hidden".equals(p.getAttributeValue(null, "visibility"));
                    l.modus = Math.max(0, Arrays.asList(Layer.ORA).indexOf(p.getAttributeValue(null, "composite-op")));
                    d.ebenen.add(0, l);
                }
            }
            if (d == null || d.ebenen.isEmpty()) throw new IOException("Keine Ebenen gefunden");
            d.aktiv = d.ebenen.size() - 1;
            return d;
        } catch (org.xmlpull.v1.XmlPullParserException | RuntimeException ex) { throw new IOException("OpenRaster-Datei unlesbar", ex); }
    }

    private static float zahl(org.xmlpull.v1.XmlPullParser p, String n, float sonst) { String s = p.getAttributeValue(null, n); return s == null || s.isEmpty() ? sonst : Float.parseFloat(s); }

    private static String oder(String a, String b) { return a == null || a.isEmpty() ? b : a; }

    static void loeschen(Context c, String id) {
        Drive.loesen(c, id);
        weg(c, id);
        HG.execute(() -> weg(c, id)); // laeuft noch ein Speichern, kaeme das Bild sonst zurueck
    }

    private static void weg(Context c, String id) { datei(c, id).delete(); vorschau(c, id).delete(); Pen.sp(c).edit().remove("titel." + id).apply(); }
}

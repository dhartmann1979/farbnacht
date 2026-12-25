package de.tafkardarso.farbnacht;

import android.content.*;
import android.graphics.Bitmap;
import android.media.ExifInterface;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/**
 * Name des Urhebers fuer exportierte Bilder: unsichtbar in den Pixeln (Wasserzeichen) und lesbar in den Bildeigenschaften.
 * Hier stehen die Angaben selbst und wie sie in die einzelnen Dateiformate kommen und wieder heraus.
 */
final class Signatur {
    final String name, titel;
    private final Date jetzt = new Date();

    Signatur(String name, String titel) { this.name = name; this.titel = titel == null || titel.equals("Ohne Titel") ? "" : titel; }

    static String name(Context c) { return Wasserzeichen.passend(Pen.sp(c).getString("sig.name", "")); }
    static boolean an(Context c) { return Pen.sp(c).getBoolean("sig.an", true); }
    /** null, wenn kein Name eingetragen oder das Einbetten ausgeschaltet ist. */
    static Signatur laden(Context c, String titel) { String n = name(c); return n.isEmpty() || !an(c) ? null : new Signatur(n, titel); }

    String rechte() { return "© " + new java.text.SimpleDateFormat("yyyy", Locale.ROOT).format(jetzt) + " " + name; }

    /** Bettet das unsichtbare Zeichen ein, in Streifen, damit grosse Bilder wenig Speicher brauchen. */
    void markieren(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(), s = 128, r = 4;
        byte[] k = Wasserzeichen.kachel(name, (int) java.time.LocalDate.now().toEpochDay());
        // Zufaellige Lage: War schon ein anderes Zeichen im Bild, liegen beide nebeneinander statt uebereinander und bleiben lesbar
        Random z = new Random();
        int ox = z.nextInt(Wasserzeichen.G), oy = z.nextInt(Wasserzeichen.G);
        int[] p = new int[w * (s + 2 * r)];
        for (int y = 0; y < h; y += s) {
            int o = Math.max(0, y - r), u = Math.min(h, y + s + r), n = Math.min(s, h - y);
            b.getPixels(p, 0, w, 0, o, w, u - o);
            Wasserzeichen.einbetten(p, w, u - o, o, y - o, y - o + n, k, ox, oy);
            b.setPixels(p, (y - o) * w, w, 0, y, w, n);
        }
    }

    // ---------- Schreiben ----------
    static byte[] utf(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    /** XMP kennen alle Formate ausser BMP; Photoshop, Lightroom, GIMP, Krita und die Pruefung in Farbnacht lesen es. */
    byte[] xmp() {
        String n = Store.xml(name);
        return utf("<?xpacket begin=\"\uFEFF\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>\n<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                + "<rdf:Description rdf:about=\"\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\" xmlns:xmpRights=\"http://ns.adobe.com/xap/1.0/rights/\">"
                + "<dc:creator><rdf:Seq><rdf:li>" + n + "</rdf:li></rdf:Seq></dc:creator>"
                + "<dc:rights><rdf:Alt><rdf:li xml:lang=\"x-default\">" + Store.xml(rechte()) + "</rdf:li></rdf:Alt></dc:rights>"
                + (titel.isEmpty() ? "" : "<dc:title><rdf:Alt><rdf:li xml:lang=\"x-default\">" + Store.xml(titel) + "</rdf:li></rdf:Alt></dc:title>")
                + "<xmp:CreatorTool>Farbnacht</xmp:CreatorTool><xmp:CreateDate>" + new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).format(jetzt) + "</xmp:CreateDate><xmpRights:Marked>True</xmpRights:Marked>"
                + "</rdf:Description></rdf:RDF></x:xmpmeta>\n<?xpacket end=\"r\"?>");
    }

    /** Exif mit Titel, Programm, Urheber und Copyright. XPAuthor ist das Feld, aus dem Windows Umlaute richtig liest. */
    byte[] exif() {
        TreeMap<Integer, byte[]> f = new TreeMap<>();
        if (!titel.isEmpty()) f.put(0x010E, utf(titel + "\0"));
        f.put(0x0131, utf("Farbnacht\0")); f.put(0x013B, utf(name + "\0")); f.put(0x8298, utf(rechte() + "\0"));
        f.put(0x9C9D, (name + "\0").getBytes(StandardCharsets.UTF_16LE));
        int n = f.size(), pos = 8 + 2 + n * 12 + 4, lang = pos;
        for (byte[] b : f.values()) lang += b.length + 1 & ~1;
        ByteBuffer o = ByteBuffer.allocate(lang).order(ByteOrder.LITTLE_ENDIAN);
        o.put((byte) 'I').put((byte) 'I').putShort((short) 42).putInt(8).putShort((short) n);
        for (Map.Entry<Integer, byte[]> e : f.entrySet()) {
            byte[] b = e.getValue();
            o.putShort(e.getKey().shortValue()).putShort((short) (e.getKey() == 0x9C9D ? 1 : 2)).putInt(b.length);
            if (b.length <= 4) o.put(Arrays.copyOf(b, 4)); else { o.putInt(pos); for (int i = 0; i < b.length; i++) o.put(pos + i, b[i]); pos += b.length + 1 & ~1; }
        }
        return o.array();
    }

    /** Fuegt die Angaben gleich hinter dem Kopf ein, waehrend die Bilddaten durchlaufen. */
    private static final class Einschub extends FilterOutputStream {
        private final boolean jpg; private byte[] rein; private final ByteArrayOutputStream kopf = new ByteArrayOutputStream();
        Einschub(OutputStream o, boolean jpg, byte[] rein) { super(o); this.jpg = jpg; this.rein = rein; }
        @Override public void write(int b) throws IOException { write(new byte[]{(byte) b}, 0, 1); }
        @Override public void write(byte[] b, int o, int n) throws IOException {
            if (rein == null) { out.write(b, o, n); return; }
            kopf.write(b, o, n);
            byte[] k = kopf.toByteArray();
            if (k.length < 33) return;
            // PNG: Signatur und IHDR sind immer 33 Bytes. JPG: hinter den JFIF-Block, falls einer da ist
            int s = !jpg ? 33 : (k[3] & 255) == 0xE0 ? 4 + ((k[4] & 255) << 8 | k[5] & 255) : 2;
            if (k.length < s) return;
            out.write(k, 0, s); out.write(rein); out.write(k, s, k.length - s); rein = null;
        }
    }

    OutputStream png(OutputStream o) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        itxt(b, "Author", utf(name)); itxt(b, "Copyright", utf(rechte())); itxt(b, "Software", utf("Farbnacht"));
        if (!titel.isEmpty()) itxt(b, "Title", utf(titel));
        itxt(b, "XML:com.adobe.xmp", xmp()); stueck(b, "eXIf", exif());
        return new Einschub(o, false, b.toByteArray());
    }
    private static void itxt(OutputStream o, String k, byte[] t) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); b.write(utf(k)); b.write(new byte[5]); b.write(t); stueck(o, "iTXt", b.toByteArray()); }
    private static void stueck(OutputStream o, String typ, byte[] b) throws IOException {
        CRC32 c = new CRC32(); c.update(utf(typ)); c.update(b);
        DataOutputStream d = new DataOutputStream(o); d.writeInt(b.length); d.write(utf(typ)); d.write(b); d.writeInt((int) c.getValue());
    }

    OutputStream jpg(OutputStream o) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        app1(b, "Exif\0\0", exif()); app1(b, "http://ns.adobe.com/xap/1.0/\0", xmp());
        return new Einschub(o, true, b.toByteArray());
    }
    private static void app1(OutputStream o, String k, byte[] b) throws IOException { DataOutputStream d = new DataOutputStream(o); d.writeShort(0xFFE1); d.writeShort(2 + k.length() + b.length); d.writeBytes(k); d.write(b); }

    /** WebP braucht fuer Zusatzangaben den erweiterten Kopf VP8X. */
    void webp(byte[] q, int w, int h, OutputStream o) throws IOException {
        ByteBuffer r = ByteBuffer.wrap(q).order(ByteOrder.LITTLE_ENDIAN);
        ByteArrayOutputStream b = new ByteArrayOutputStream(q.length + 4096);
        int merk = 0; boolean vp8x = false;
        for (int i = 12; i + 8 <= q.length; ) {
            String t = new String(q, i, 4, StandardCharsets.US_ASCII); int n = r.getInt(i + 4);
            if (t.equals("VP8X")) { vp8x = true; merk = q[i + 8]; } else if (t.equals("VP8L") && !vp8x) merk |= (q[i + 12] & 16) != 0 ? 16 : 0;
            if (!t.equals("VP8X") && !t.equals("EXIF") && !t.equals("XMP ")) riff(b, t, Arrays.copyOfRange(q, i + 8, i + 8 + n));
            i += 8 + n + (n & 1);
        }
        riff(b, "EXIF", exif()); riff(b, "XMP ", xmp());
        byte[] x = {(byte) (merk | 8 | 4), 0, 0, 0, (byte) (w - 1), (byte) (w - 1 >> 8), (byte) (w - 1 >> 16), (byte) (h - 1), (byte) (h - 1 >> 8), (byte) (h - 1 >> 16)};
        o.write(utf("RIFF")); o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(4 + 18 + b.size()).array()); o.write(utf("WEBP"));
        riff(o, "VP8X", x); b.writeTo(o);
    }
    private static void riff(OutputStream o, String t, byte[] b) throws IOException { o.write(utf(t)); o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(b.length).array()); o.write(b); if ((b.length & 1) == 1) o.write(0); }

    /** GIF: Kommentar fuer einfache Programme, dazu XMP in einem eigenen Block mit dem vorgeschriebenen Nachspann. */
    void gif(OutputStream o) throws IOException {
        byte[] k = utf(rechte()); // Name hat hoechstens 24 Bytes, passt immer in einen Block
        o.write(0x21); o.write(0xFE); o.write(k.length); o.write(k); o.write(0);
        o.write(0x21); o.write(0xFF); o.write(11); o.write(utf("XMP DataXMP")); o.write(xmp());
        o.write(1); for (int i = 255; i >= 0; i--) o.write(i); o.write(0);
    }

    /** Text fuer das Infofeld einer PDF-Datei. */
    static String pdfText(String s) { StringBuilder b = new StringBuilder("<FEFF"); for (char c : s.toCharArray()) b.append(String.format("%04X", (int) c)); return b.append('>').toString(); }

    // ---------- Lesen ----------
    /** Was in den Bildeigenschaften steht. Leere Felder fehlen in der Datei. */
    static final class Angaben { String urheber = "", rechte = "", titel = "", programm = ""; boolean leer() { return urheber.isEmpty() && rechte.isEmpty(); } }

    static Angaben lesen(File f) {
        Angaben a = new Angaben();
        try {
            String x = null;
            try (InputStream i = new FileInputStream(f)) {
                if (i.read() == 'P' && i.read() == 'K') try (ZipFile z = new ZipFile(f)) { ZipEntry e = z.getEntry("META-INF/metadata.xmp"); if (e != null) x = new String(alles(z.getInputStream(e)), StandardCharsets.UTF_8); }
            }
            if (x == null) x = xmpSuchen(f);
            if (x != null) { a.urheber = feld(x, "dc:creator"); a.rechte = feld(x, "dc:rights"); a.titel = feld(x, "dc:title"); a.programm = feld(x, "xmp:CreatorTool"); }
        } catch (IOException | RuntimeException ignored) { }
        try {
            ExifInterface e = new ExifInterface(f.getPath());
            if (a.urheber.isEmpty()) a.urheber = exifText(e, ExifInterface.TAG_ARTIST);
            if (a.rechte.isEmpty()) a.rechte = exifText(e, ExifInterface.TAG_COPYRIGHT);
            if (a.programm.isEmpty()) a.programm = exifText(e, ExifInterface.TAG_SOFTWARE);
        } catch (IOException | RuntimeException ignored) { }
        return a;
    }
    private static String exifText(ExifInterface e, String t) { String s = e.getAttribute(t); return s == null ? "" : s.replace("\0", "").trim(); }

    static byte[] alles(InputStream i) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] p = new byte[1 << 14]; int n; while ((n = i.read(p)) > 0 && o.size() < 1 << 20) o.write(p, 0, n); return o.toByteArray(); }

    /** XMP steht in allen Formaten im Klartext, deshalb reicht es, danach zu suchen. */
    private static String xmpSuchen(File f) throws IOException {
        try (FileInputStream i = new FileInputStream(f)) {
            ByteBuffer b = i.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, Math.min(f.length(), Integer.MAX_VALUE));
            int a = stelle(b, utf("<x:xmpmeta"), 0); if (a < 0) return null;
            int e = stelle(b, utf("</x:xmpmeta>"), a); if (e < 0 || e - a > 1 << 20) return null;
            byte[] t = new byte[e - a]; b.position(a); b.get(t);
            return new String(t, StandardCharsets.UTF_8);
        }
    }
    private static int stelle(ByteBuffer b, byte[] w, int ab) {
        for (int i = ab, n = b.limit() - w.length; i <= n; i++) { if (b.get(i) != w[0]) continue; int k = 1; while (k < w.length && b.get(i + k) == w[k]) k++; if (k == w.length) return i; }
        return -1;
    }
    private static String feld(String x, String f) {
        Matcher m = Pattern.compile("<" + f + "(?:\\s[^>]*)?>(.*?)</" + f + ">", Pattern.DOTALL).matcher(x);
        String s;
        if (m.find()) { List<String> l = new ArrayList<>(); Matcher k = Pattern.compile("<rdf:li[^>]*>(.*?)</rdf:li>", Pattern.DOTALL).matcher(m.group(1)); while (k.find()) l.add(k.group(1)); s = l.isEmpty() ? m.group(1).replaceAll("<[^>]*>", "") : String.join(", ", l); }
        else { m = Pattern.compile("\\s" + f + "=\"([^\"]*)\"").matcher(x); s = m.find() ? m.group(1) : ""; }
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&").trim();
    }
}

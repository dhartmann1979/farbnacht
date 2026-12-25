package de.tafkardarso.farbnacht;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Sprachen der Thermodrucker. Ein gemeinsames Protokoll gibt es nicht. Quellen: ESC/POS (GS v 0), TSPL-Handbuch von TSC, fuer Mini-Drucker
 * github.com/NaitLee/Cat-Printer und github.com/rbaron/catprinter, fuer Phomemo github.com/vivier/phomemo-tools, fuer NIIMBOT github.com/MultiMote/niimbluelib.
 */
final class Thermo {
    enum Sprache {
        ESCPOS("Bondrucker", "ESC/POS, die meisten Kassen- und Bondrucker"), TSPL("Etikettendrucker", "TSPL, viele Versand- und Etikettendrucker"),
        MINI("Mini-Drucker", "Modelle GB, GT und MX, oft in Tierform"), PHOMEMO_ROLLE("Phomemo Rolle", "Phomemo M02, T02, M03, M04, M08"),
        PHOMEMO_ETIKETT("Phomemo Etikett", "Phomemo M110, M120, M200, M220"), NIIMBOT("NIIMBOT", "NIIMBOT B1, B21, D11, D110 und verwandte");
        final String name, info;
        Sprache(String n, String i) { name = n; info = i; }
    }

    /** Verbindung zum Drucker. In den Tests steht dahinter ein nachgebauter Drucker. */
    interface Leitung {
        void senden(byte[] b) throws IOException;
        /** Naechste Nachricht des Druckers oder null nach Ablauf der Zeit. */
        byte[] empfangen(long ms) throws IOException;
    }

    interface Fortschritt { void bei(float t) throws IOException; }

    static final class Auftrag {
        Raster bild; Sprache sprache; boolean etikett; int mmB, mmH, dpi = 203, staerke = 3, anzahl = 1;
    }

    private Thermo() { }

    // ---------- Erkennen ----------
    private static final Pattern NIIM = Pattern.compile("(NIIMBOT.*|(A8|A20|A203|A63|B1|B11|B16|B18|B2|B203|B21|B3S|B31|B32|B4|B50|C1|D101|D11|D110|H1|K2|K3|K4|M2|M3|N1|P1|P18|S1|S3|S6|T2|T6|T7|T8|Z401)[A-Z0-9_ ]{0,6}-[A-Z]?\\d{5,}.*)");
    private static final Pattern MINI = Pattern.compile("(GB0[123]|GT01|MX(05|06|08|09|10|11|TP)|PD01|YT01|SC03).*");
    private static final Pattern PH_ETIKETT = Pattern.compile("(PHOMEMO[ _-]?)?(M110|M120|M200|M220|M221).*");
    private static final Pattern PH_ROLLE = Pattern.compile("((MR\\.IN|PHOMEMO)[ _-]?)?(M02|T02|M03|M04|M08).*");

    /** Sprache nach dem Bluetooth-Namen, null wenn er nichts verraet. */
    static Sprache nachName(String n) {
        if (n == null) return null;
        n = n.trim().toUpperCase(Locale.ROOT);
        return MINI.matcher(n).matches() ? Sprache.MINI : PH_ETIKETT.matcher(n).matches() ? Sprache.PHOMEMO_ETIKETT : PH_ROLLE.matcher(n).matches() ? Sprache.PHOMEMO_ROLLE : NIIM.matcher(n).matches() ? Sprache.NIIMBOT : null;
    }

    static Sprache raten(String name, boolean etikett) { Sprache s = nachName(name); return s != null ? s : etikett ? Sprache.TSPL : Sprache.ESCPOS; }

    /** Druckkopf der NIIMBOT-Drucker mit 300 dpi. */
    static int dpi(String name) { return name != null && nachName(name) == Sprache.NIIMBOT && Pattern.compile("(B1|B21|B2|B4|D11)[_ ]?PRO.*|D11_H.*|M2_H.*|(A63|B32|C1|M3|P1|T8|Z401).*").matcher(name.trim().toUpperCase(Locale.ROOT)).matches() ? 300 : 203; }

    static float punkteJeMm(int dpi) { return dpi == 300 ? 11.81f : 8; }

    // ---------- Drucken ----------
    static void drucken(Auftrag a, Leitung l, Fortschritt f) throws IOException {
        if (a.sprache == Sprache.NIIMBOT) { new Niimbot(a, l, f).los(); return; }
        List<byte[]> p = pakete(a);
        long ganz = 0, weg = 0;
        for (byte[] b : p) ganz += b.length;
        for (byte[] b : p) { l.senden(b); weg += b.length; f.bei(weg / (float) ganz); }
    }

    /** Alles, was ohne Rueckfrage an den Drucker geht. */
    static List<byte[]> pakete(Auftrag a) {
        List<byte[]> p = new ArrayList<>();
        int n = Px.clamp(a.staerke, 1, 5) - 1;
        if (a.sprache == Sprache.TSPL) { tspl(a, n, p); return p; }
        for (int i = 0; i < a.anzahl; i++) switch (a.sprache) {
            case MINI: mini(a.bild.breite(384), n, p); break;
            case PHOMEMO_ROLLE:
                p.add(b(0x1B, 0x40, 0x1B, 0x61, 1, 0x1F, 0x11, 2, Math.min(4, n + 1)));
                streifen(a.bild, 255, p);
                p.add(b(0x1B, 0x64, 2, 0x1B, 0x64, 2, 0x1F, 0x11, 8, 0x1F, 0x11, 0x0E, 0x1F, 0x11, 7, 0x1F, 0x11, 9));
                break;
            case PHOMEMO_ETIKETT:
                p.add(b(0x1B, 0x4E, 0x0D, 3, 0x1B, 0x4E, 4, 3 + 3 * n, 0x1F, 0x11, a.etikett ? 0x0A : 0x0B));
                streifen(a.bild, 65535, p);
                p.add(b(0x1F, 0xF0, 5, 0, 0x1F, 0xF0, 3, 0));
                break;
            default:
                p.add(b(0x1B, 0x40, 0x1B, 0x61, 0));
                streifen(a.bild, 128, p);
                p.add(b(0x1B, 0x64, 4, 0x1D, 0x56, 0x42, 0)); // vorschieben, abschneiden falls es ein Messer gibt
        }
        return p;
    }

    private static byte[] b(int... v) { byte[] b = new byte[v.length]; for (int i = 0; i < v.length; i++) b[i] = (byte) v[i]; return b; }
    private static byte[] an(byte[] a, byte[] b) { byte[] r = Arrays.copyOf(a, a.length + b.length); System.arraycopy(b, 0, r, a.length, b.length); return r; }

    /** GS v 0 in Streifen, weil kleine Drucker nicht mehr am Stueck fassen. */
    private static void streifen(Raster r, int hoechstens, List<byte[]> p) {
        for (int y = 0; y < r.h; y += hoechstens) {
            int n = Math.min(hoechstens, r.h - y);
            p.add(an(b(0x1D, 0x76, 0x30, 0, r.zeile, r.zeile >> 8, n, n >> 8), Arrays.copyOfRange(r.d, y * r.zeile, (y + n) * r.zeile)));
        }
    }

    private static void tspl(Auftrag a, int n, List<byte[]> p) {
        Raster r = a.bild;
        int hoehe = a.etikett ? a.mmH : (int) Math.ceil(r.h / punkteJeMm(a.dpi));
        String k = "SIZE " + a.mmB + " mm," + hoehe + " mm\r\nGAP " + (a.etikett ? "2 mm" : "0 mm") + ",0 mm\r\nDENSITY " + new int[]{4, 6, 8, 11, 14}[n] + "\r\nDIRECTION 0\r\nCLS\r\nBITMAP 0,0," + r.zeile + "," + r.h + ",0,";
        byte[] um = new byte[r.d.length];
        for (int i = 0; i < um.length; i++) um[i] = (byte) ~r.d[i]; // hier ist 0 schwarz
        p.add(k.getBytes(StandardCharsets.US_ASCII)); p.add(um);
        p.add(("\r\nPRINT 1," + a.anzahl + "\r\n").getBytes(StandardCharsets.US_ASCII));
    }

    // ---------- Mini-Drucker ----------
    static byte[] mini(int befehl, byte... d) {
        byte[] b = new byte[d.length + 8];
        b[0] = 0x51; b[1] = 0x78; b[2] = (byte) befehl; b[4] = (byte) d.length;
        int crc = 0;
        for (int i = 0; i < d.length; i++) { b[6 + i] = d[i]; crc ^= d[i] & 255; for (int k = 0; k < 8; k++) crc = (crc & 128) != 0 ? (crc << 1 ^ 7) & 255 : crc << 1; }
        b[d.length + 6] = (byte) crc; b[d.length + 7] = (byte) 255;
        return b;
    }

    private static void mini(Raster r, int n, List<byte[]> p) {
        int e = new int[]{0x2000, 0x4000, 0x6000, 0x9000, 0xD000}[n];
        p.add(mini(0xA3, (byte) 0)); p.add(mini(0xA4, (byte) 50)); p.add(mini(0xBD, (byte) 32));
        p.add(mini(0xAF, (byte) (e >> 8), (byte) e)); p.add(mini(0xBE, (byte) 1)); p.add(mini(0xA9, (byte) 0));
        p.add(mini(0xA6, b(0xAA, 0x55, 0x17, 0x38, 0x44, 0x5F, 0x5F, 0x5F, 0x44, 0x38, 0x2C)));
        for (int y = 0; y < r.h; y++) { byte[] z = r.reihe(y); for (int i = 0; i < z.length; i++) z[i] = (byte) (Integer.reverse(z[i]) >>> 24); p.add(mini(0xA2, z)); }
        // Leere Zeilen statt Vorschub, damit kommen alle Modelle zurecht
        for (int y = 0; y < 96; y++) p.add(mini(0xA2, new byte[r.zeile]));
        p.add(mini(0xA6, b(0xAA, 0x55, 0x17, 0, 0, 0, 0, 0, 0, 0, 0x17))); p.add(mini(0xA3, (byte) 0));
    }

    // ---------- NIIMBOT ----------
    /** Diese Drucker antworten auf jeden Befehl, und der Ablauf haengt vom Modell ab. */
    static final class Niimbot {
        private enum Ablauf { D11, D110, B1, B21, H1S, V4 }
        private final Auftrag a; private final Leitung l; private final Fortschritt f;
        private byte[] rest = new byte[0];
        private final ArrayDeque<int[]> da = new ArrayDeque<>();

        Niimbot(Auftrag a, Leitung l, Fortschritt f) { this.a = a; this.l = l; this.f = f; }

        static byte[] paket(int befehl, int... d) {
            byte[] b = new byte[d.length + 7];
            b[0] = b[1] = 0x55; b[2] = (byte) befehl; b[3] = (byte) d.length;
            int x = befehl ^ d.length;
            for (int i = 0; i < d.length; i++) { b[4 + i] = (byte) d[i]; x ^= d[i] & 255; }
            b[4 + d.length] = (byte) x; b[5 + d.length] = b[6 + d.length] = (byte) 0xAA;
            return b;
        }

        /** Sendet und wartet auf eine der Antworten. Gibt die Daten der Antwort zurueck. */
        private int[] frage(int befehl, int antwort, long ms, int... d) throws IOException {
            byte[] p = paket(befehl, d);
            if (befehl == 0xC1) p = an(new byte[]{3}, p);
            l.senden(p);
            long bis = System.nanoTime() + ms * 1000000;
            while (true) {
                while (!da.isEmpty()) {
                    int[] x = da.poll();
                    if (x[0] == antwort) return Arrays.copyOfRange(x, 1, x.length);
                    if (x[0] == 0xDB) throw new IOException("Der Drucker meldet einen Fehler. Prüfe Etiketten, Deckel und Akku.");
                }
                long t = (bis - System.nanoTime()) / 1000000;
                if (t <= 0) return null;
                byte[] n = l.empfangen(t);
                if (n != null) zerlegen(n);
            }
        }

        private int[] sicher(int befehl, int antwort, int... d) throws IOException {
            int[] r = frage(befehl, antwort, 5000, d);
            if (r == null) throw new IOException("Der Drucker antwortet nicht. Schalte ihn aus und wieder ein.");
            return r;
        }

        /** Nachrichten koennen zusammen oder in Stuecken ankommen. */
        private void zerlegen(byte[] n) {
            rest = an(rest, n);
            int i = 0;
            while (i + 7 <= rest.length) {
                if (rest[i] != 0x55 || rest[i + 1] != 0x55) { i++; continue; }
                int len = rest[i + 3] & 255;
                if (i + 7 + len > rest.length) break;
                int[] x = new int[len + 1]; int c = rest[i + 2] ^ rest[i + 3];
                x[0] = rest[i + 2] & 255;
                for (int k = 0; k < len; k++) { x[k + 1] = rest[i + 4 + k] & 255; c ^= rest[i + 4 + k]; }
                if ((byte) c == rest[i + 4 + len]) { da.add(x); i += 7 + len; } else i++;
            }
            rest = Arrays.copyOfRange(rest, i, rest.length);
        }

        private static Ablauf ablauf(int id, int v) {
            switch (id) {
                case 512: return v == 1 || v == 2 ? Ablauf.D110 : Ablauf.D11;
                case 514: return Ablauf.D11;
                case 768: case 769: return Ablauf.B21;
                case 776: case 777: case 2304: case 2305: return Ablauf.D110;
                case 771: case 775: case 2560: case 3586: case 4096: case 4608: return Ablauf.B1;
                case 528: case 785: case 4097: case 5120: case 5121: return Ablauf.V4;
                case 4352: return Ablauf.H1S;
                default: return v >= 4 ? Ablauf.V4 : Ablauf.B1;
            }
        }

        private static boolean in(int id, int... l) { for (int x : l) if (x == id) return true; return false; }

        void los() throws IOException {
            int[] r = frage(0xC1, 0xC2, 3000, 1);
            int v = r == null || r.length == 0 ? 0 : r[0] == 2 ? 1 : 0;
            if (r != null && r.length > 0 && r[0] == 3) {
                int[] s = frage(0xA5, 0xB5, 2000, 1);
                if (s != null && s.length >= 13) { int n = s[11] * 100 + s[12]; v = n >= 302 ? 5 : n >= 300 ? 4 : n >= 204 ? 3 : 0; }
            }
            r = sicher(0x40, 0x48, 8);
            int id = r.length == 1 ? r[0] << 8 : r.length > 1 ? r[0] << 8 | r[1] : 0;
            Ablauf w = ablauf(id, v);
            // Schmale Drucker ziehen das Etikett laengs ein
            boolean laengs = in(id, 512, 513, 514, 528, 531, 1024, 1025, 1026, 1792, 2304, 2305, 2320, 2560, 2561, 3584, 3585, 3586, 3840, 4352, 5120, 5121, 7424);
            int kopf = in(id, 512, 514, 2304, 2305, 2320) ? 96 : in(id, 4096, 768, 769, 771, 775, 776, 777) ? 384 : 0;
            Raster b = laengs ? a.bild.gedreht() : a.bild;
            if (kopf > 0 && b.w > kopf) b = b.breite(kopf);
            int hoechstens = in(id, 512, 514, 1792, 2304, 2305, 2560, 2561, 3584, 3585, 3586, 3840, 4352) ? 3 : 5;
            drucken(b, w, kopf, Math.min(hoechstens, a.staerke));
        }

        private void drucken(Raster b, Ablauf w, int kopf, int dichte) throws IOException {
            int n = a.anzahl, cols = b.zeile * 8, h1 = b.h >> 8, h0 = b.h & 255, c1 = cols >> 8, c0 = cols & 255, typ = a.etikett ? 1 : 3;
            sicher(0x21, 0x31, dichte); sicher(0x23, 0x33, typ);
            sicher(0x01, 0x02, w == Ablauf.B1 ? new int[]{0, n, 0, 0, 0, 0, 0} : w == Ablauf.V4 ? new int[]{0, n, 0, 0, 0, 0, 0, 1, 0} : w == Ablauf.H1S ? new int[]{0, n} : new int[]{1});
            try {
                for (int s = 0; s < (w == Ablauf.B21 ? n : 1); s++) {
                    if (w == Ablauf.V4) l.senden(paket(0xA3, 1)); // die erste Nachricht nach dem Start geht bei diesen Modellen verloren
                    if (w == Ablauf.D11 || w == Ablauf.D110) sicher(0x20, 0x30, 1);
                    if (w != Ablauf.V4) sicher(0x03, 0x04, 1);
                    sicher(0x13, 0x14, w == Ablauf.D11 ? new int[]{h1, h0} : w == Ablauf.D110 || w == Ablauf.B21 ? new int[]{h1, h0, c1, c0} : w == Ablauf.B1 ? new int[]{h1, h0, c1, c0, 0, n}
                            : w == Ablauf.H1S ? new int[]{h1, h0, c1, c0, 0, n, 0, 0, 0} : new int[]{h1, h0, c1, c0, 0, n, 0, 0, 0, 0, 0, 0, 0});
                    if (w == Ablauf.D11 || w == Ablauf.D110) sicher(0x15, 0x16, 0, n);
                    zeilen(b, w == Ablauf.B21, kopf);
                    int[] r = frage(0xE3, 0xE4, 10000, 1);
                    if (r == null) throw new IOException("Der Drucker hat das Bild nicht angenommen.");
                }
                fertig(w, n);
            } finally {
                try { if (w != Ablauf.B21) { frage(0xF3, 0xF4, 2000, 1); if (w == Ablauf.V4) l.senden(paket(0xDC, 1)); } } catch (IOException e) { /* der erste Fehler zaehlt */ }
            }
        }

        private void zeilen(Raster b, boolean pruefen, int kopf) throws IOException {
            for (int y = 0; y < b.h; ) {
                int grenze = pruefen ? Math.min(b.h, (y / 200 + 1) * 200) : b.h, m = 1;
                byte[] z = b.reihe(y);
                while (y + m < grenze && m < 255 && Arrays.equals(z, b.reihe(y + m))) m++;
                l.senden(zeile(z, y, m, pruefen ? 0 : kopf));
                y += m;
                if (pruefen && y % 200 == 0) sicher(0x86, 0xD3, y - 1 >> 8, y - 1 & 255, 1);
                f.bei(y / (float) b.h);
            }
        }

        static byte[] zeile(byte[] z, int y, int m, int kopf) {
            int summe = 0, teil = kopf / 24; int[] t = new int[3];
            boolean geteilt = teil > 0 && z.length <= teil * 3;
            for (int i = 0; i < z.length; i++) { int c = Integer.bitCount(z[i] & 255); summe += c; if (geteilt) t[i / teil] += c; }
            if (summe == 0) return paket(0x84, y >> 8, y & 255, m);
            if (!geteilt) t = new int[]{0, summe & 255, summe >> 8};
            // Fast leere Zeilen nennen nur die Lage der Punkte
            int[] d = new int[6 + (summe <= 6 ? summe * 2 : z.length)];
            d[0] = y >> 8; d[1] = y & 255; d[2] = t[0]; d[3] = t[1]; d[4] = t[2]; d[5] = m;
            if (summe > 6) for (int i = 0; i < z.length; i++) d[6 + i] = z[i] & 255;
            else { int k = 6; for (int x = 0; x < z.length * 8; x++) if ((z[x >> 3] >> (7 - (x & 7)) & 1) != 0) { d[k++] = x >> 8; d[k++] = x & 255; } }
            return paket(summe <= 6 ? 0x83 : 0x85, d);
        }

        private void fertig(Ablauf w, int n) throws IOException {
            long bis = System.nanoTime() + (20 + 10L * n) * 1000000000L;
            while (System.nanoTime() < bis) {
                f.bei(1);
                if (w == Ablauf.B21) { int[] r = frage(0xF3, 0xF4, 5000, 1); if (r != null && r.length > 0 && r[0] == 1) return; }
                else if (w == Ablauf.D11) { warten(); return; } // meldet nur die Seite, die Zeit reicht zum Auswerfen
                else {
                    int[] r = frage(0xA3, 0xB3, 5000, 1);
                    if (r != null && r.length == 10 && r[6] != 0) throw new IOException("Der Drucker meldet Fehler " + r[6] + ". Prüfe Etiketten, Deckel und Akku.");
                    if (r != null && r.length >= 2 && (r[0] << 8 | r[1]) >= n) return;
                }
                byte[] x = l.empfangen(300); // zugleich die Pause zwischen zwei Fragen
                if (x != null) zerlegen(x);
            }
            throw new IOException("Der Drucker meldet nicht, dass er fertig ist.");
        }

        private void warten() throws IOException {
            long bis = System.nanoTime() + (3 + 2L * a.anzahl) * 1000000000L;
            while (System.nanoTime() < bis) {
                byte[] b = l.empfangen(500);
                if (b == null) continue;
                zerlegen(b);
                for (int[] x; (x = da.poll()) != null; ) if (x[0] == 0xE0 && x.length > 2 && (x[1] << 8 | x[2]) >= a.anzahl) return;
            }
        }
    }
}

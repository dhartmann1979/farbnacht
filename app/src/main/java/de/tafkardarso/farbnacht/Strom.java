package de.tafkardarso.farbnacht;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Datenstroeme und Arbeit, die sich auf mehrere Kerne verteilen laesst. */
final class Strom {
    private Strom() { }

    static void kopieren(InputStream i, OutputStream o) throws IOException { byte[] p = new byte[1 << 16]; for (int n; (n = i.read(p)) > 0; ) o.write(p, 0, n); }

    static byte[] alles(InputStream i) throws IOException { return alles(i, Integer.MAX_VALUE); }

    /** Hoert kurz hinter max auf, damit eine fremde Quelle den Speicher nicht fuellt. Schliesst den Strom. */
    static byte[] alles(InputStream i, int max) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] p = new byte[1 << 14];
        try (InputStream q = i) { for (int n; o.size() < max && (n = q.read(p)) > 0; ) o.write(p, 0, n); }
        return o.toByteArray();
    }

    interface Arbeit<T> { T machen(int i) throws IOException; }
    interface Ablage<T> { void ab(int i, T t) throws IOException; }

    /** Eigene Faeden, damit Packen und Malen sich nicht dieselben teilen. */
    private static final int FAEDEN = Px.clamp(Runtime.getRuntime().availableProcessors() / 2, 2, 4);
    private static final ExecutorService PACKER = Executors.newFixedThreadPool(FAEDEN, r -> { Thread t = new Thread(r, "Packer"); t.setDaemon(true); t.setPriority(Thread.NORM_PRIORITY - 1); return t; });

    /**
     * Macht n Arbeiten auf mehreren Kernen und legt die Ergebnisse der Reihe nach ab. Es liegen nie mehr als eine Handvoll
     * Ergebnisse im Speicher. Kommt ein Fehler, ist beim Verlassen keine Arbeit mehr unterwegs.
     */
    static <T> void verteilt(int n, Arbeit<T> w, Ablage<T> a) throws IOException {
        ArrayDeque<Future<T>> q = new ArrayDeque<>();
        try {
            for (int rein = 0, raus = 0; raus < n; raus++) {
                while (rein < n && q.size() < FAEDEN) { final int i = rein++; q.add(PACKER.submit(() -> w.machen(i))); }
                a.ab(raus, q.element().get());
                q.remove();
            }
        } catch (ExecutionException e) {
            Throwable t = e.getCause();
            if (t instanceof IOException) throw (IOException) t;
            if (t instanceof RuntimeException) throw (RuntimeException) t;
            if (t instanceof Error) throw (Error) t;
            throw new IOException(t);
        } catch (InterruptedException e) { throw new InterruptedIOException("Abgebrochen"); }
        finally { for (Future<T> f : q) try { f.get(); } catch (ExecutionException | InterruptedException e) { /* der erste Fehler zaehlt */ } }
    }
}

package de.tafkardarso.farbnacht;
import android.content.Intent; import android.view.*; import android.widget.*;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Handbuch: Inhalt vollstaendig, Bilder vorhanden, jede Seite in der App lesbar. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35, qualifiers = "w1088dp-h800dp-land-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
public class Buch {
    @Before public void laufzeit() throws Exception { T.nativ(); }
    static int bilder(View v) { int n = v instanceof ImageView && ((ImageView) v).getDrawable() != null && v.getTag() instanceof String ? 1 : 0; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) n += bilder(((ViewGroup) v).getChildAt(i)); return n; }

    @Test public void handbuch() throws Exception {
        android.content.res.AssetManager am = RuntimeEnvironment.getApplication().getAssets();
        String text; try (InputStream i = am.open("handbuch/README.md")) { text = new String(i.readAllBytes(), StandardCharsets.UTF_8); }
        List<Hilfe.Kapitel> buch = Hilfe.lesen(RuntimeEnvironment.getApplication());
        assertTrue(buch.size() > 10);
        Set<String> da = new TreeSet<>(Arrays.asList(am.list("handbuch"))), genutzt = new TreeSet<>(Collections.singleton("README.md"));
        Hilfe h = Robolectric.buildActivity(Hilfe.class).setup().get();
        for (int i = 0; i < buch.size(); i++) {
            Hilfe.Kapitel k = buch.get(i); int n = 0;
            String anker = k.titel.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\- ]", "").replace(' ', '-');
            assertTrue("Inhaltsverzeichnis: " + k.titel, text.contains("- [" + k.titel + "](#" + anker + ")"));
            for (String z : k.zeilen) { if (z.startsWith("![")) { n++; genutzt.add(z.substring(z.indexOf("](") + 2, z.length() - 1)); } assertEquals("fett: " + z, 1, z.split("\\*\\*", -1).length % 2); }
            h.geh(i); T.bilder();
            assertEquals("Bilder in " + k.titel, n, bilder(h.getWindow().getDecorView()));
        }
        assertEquals(da, genutzt);
        h = Robolectric.buildActivity(Hilfe.class, new Intent().putExtra("kapitel", "Pinsel")).setup().get();
        assertEquals("Pinsel", buch.get(h.kapitel).titel); T.shot(h, "70-hilfe"); h.geh(1); T.shot(h, "71-hilfe");
        Optik.setze(h, "o.welt", 2); T.shot(Robolectric.buildActivity(Hilfe.class, new Intent().putExtra("kapitel", "Ebenen")).setup().get(), "74-hilfe-hell"); Optik.setze(h, "o.welt", 0);
        Galerie g = Robolectric.buildActivity(Galerie.class).setup().get(); T.tipp(g, "Menü"); T.tipp(g, "Handbuch"); assertEquals(Hilfe.class.getName(), Shadows.shadowOf(g).getNextStartedActivity().getComponent().getClassName());
        Studio s = T.studio(new Intent()); s.tafel("mehr"); T.tipp(s, "Kurse und Gesten"); T.tipp(s, "Handbuch"); assertEquals(Hilfe.class.getName(), Shadows.shadowOf(s).getNextStartedActivity().getComponent().getClassName());
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi") public void handbuchAufDemHandy() throws Exception {
        Hilfe h = Robolectric.buildActivity(Hilfe.class).setup().get(); T.shot(h, "72-hilfe-handy");
        T.tipp(h, "Ebenen"); assertEquals("Ebenen", Hilfe.lesen(h).get(h.kapitel).titel); T.shot(h, "73-hilfe-handy");
        h.onBackPressed(); assertEquals(-1, h.kapitel); h.onBackPressed(); assertTrue(h.isFinishing());
    }
}

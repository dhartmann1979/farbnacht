# Farbnacht

![Banner](marke/banner.png)

Mal-App für Android-Tablets und -Handys von Tafkardarso. Eigenständig entwickelt, nicht mit Adobe verbunden.

![Aquarell](docs/aquarell.png)

## Funktionen
- **Live-Pinsel:** Aquarell mit fließendem Wasser und Farbmischung, Öl mit einzelnen Borsten
- **Pixel und Vektor:** Bleistift, Tusche, Feder, Marker, Airbrush, Kohle, Kreide, Gouache, Vektor-Liner
- **Ebenen:** 16 Füllmethoden, Schnittmaske, Transparenzsperre, Auswahl, Transformieren, Formen, Text, Symmetrie
- **Stift:** 4096 Druckstufen, Neigung, Tasten, Handballenerkennung
- **Speichern:** PNG, JPG, WebP, PSD mit Ebenen, TIFF, PDF, SVG, ORA, BMP, GIF

![Kalibrierung](docs/kalibrierung.png)

## Installieren
APK aufs Tablet kopieren, antippen und die Installation aus dieser Quelle erlauben. Ab Android 10.

## Stift einrichten
Beim ersten Start „Stift einrichten“ wählen. Der Assistent misst leichten, normalen und kräftigen Druck, Genauigkeit und Neigung. Später erreichst du ihn über das Druckfeld oben im Studio.

## Bauen
```
WERKZEUG=/pfad tools/bauen.sh
```
Vorher einmal `tools/einrichten.sh /pfad` ausführen, es lädt alle Werkzeuge. `WERKZEUG=/pfad tools/testen.sh` startet die Tests. `tools/marke.py` zeichnet Icons und Banner neu, `tools/icons.py` die Symbole der App.

**Den Ordner `signatur/` sicher aufbewahren und nicht veröffentlichen.** Nur mit diesem Schlüssel lassen sich Updates über die installierte App spielen.

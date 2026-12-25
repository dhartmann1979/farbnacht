# Farbnacht

![Banner](marke/banner.png)

Mal-App für Android-Tablets und -Handys von Tafkardarso. Eigenständig entwickelt, nicht mit Adobe verbunden.

![Atelier](docs/atelier.png)

## Funktionen
- **Live-Pinsel:** Aquarell mit fließendem Wasser und Farbmischung, Öl mit einzelnen Borsten
- **Pixel und Vektor:** Bleistift, Tusche, Feder, Marker, Airbrush, Kohle, Kreide, Gouache, Vektor-Liner
- **Graffiti-Modus:** Sprühdosen mit verschiedenen Caps, Farbe, die herunterläuft, fünf Wände und zwei Kurse
- **Ebenen:** 16 Füllmethoden, Schnittmaske, Transparenzsperre, Auswahl, Transformieren, Formen, Text, Symmetrie
- **Stift:** 4096 Druckstufen, Neigung, Tasten, Handballenerkennung
- **3D-Maus:** SpaceMouse zum Verschieben, Zoomen und Drehen, mit frei belegbaren Tasten
- **Tempo:** Beim Malen wird nur neu gerechnet, was sich ändert, verteilt auf mehrere Prozessorkerne. Auch Speichern, Laden und Export nutzen mehrere Kerne, Vorschaubilder entstehen im Hintergrund
- **Google Drive:** einmal je Bild den Ordner wählen, danach hält Farbnacht die Datei mit allen Ebenen aktuell
- **Speichern:** im Hintergrund, während du weitermalst. PNG, JPG, WebP, PSD mit Ebenen, TIFF, PDF, SVG, ORA, BMP, GIF
- **Drucken:** auf A4, A5, A6 und 10 × 15 über Android, auf Bon- und Etikettendrucker direkt über Bluetooth LE
- **Signatur:** dein Name als unsichtbares Wasserzeichen und in den Bildeigenschaften, mit Prüfung für Bilddateien

![Aquarell](docs/aquarell.png)

## Das Atelier
- **Links** liegen die Werkzeuge in Gruppen, daneben Größe, Deckkraft und Zoom. Ein Tipp auf den Zoom passt das Blatt ein.
- **Oben** stehen Lieblingspinsel und letzte Farben. Den Stern dafür setzt du in der Pinseltafel.
- **Rechts** öffnen sich die Tafeln für Pinsel, Farbe, Ebenen, Hilfen, Speichern und Menü.
- **Nur Leinwand** blendet alles aus: Knopf im Kopf, vier Finger tippen oder Tabulator-Taste.

| Farbe | Pinsel |
|---|---|
| ![Farbtafel](docs/farbe.png) | ![Pinseltafel](docs/vektor.png) |

**Gesten:** zwei Finger tippen macht rückgängig, drei wiederholen, vier zeigen nur die Leinwand. Finger halten nimmt eine Farbe auf. Stift am Strichende stillhalten zieht den Strich gerade.

**Tastatur:** Strg+Z, Strg+Y, B Pinsel, E Radierer, [ und ] Pinselgröße, Tabulator nur Leinwand.

## Graffiti-Modus
![Piece auf der Ziegelwand](docs/graffiti.webp)

Im Atelier unter *Menü → Graffiti-Modus* oder über „Neues Bild“ mit einer Graffiti-Wand. Sieben Dosen und Marker, 21 Dosenfarben, fünf Wände.

- **Farbläufer:** Jeder Sprühstoß legt Lack in ein grobes Raster. Ist ein Feld voll, löst sich eine Nase und läuft nach dem Absetzen weiter. Der Strich bleibt ein einziger Schritt im Verlauf. Der Code steht in `Engine.java` unter „Spruehdose“.
- **Wände:** werden in `Graffiti.java` gerechnet und liegen als zwei normale Ebenen im Bild, eine unten, die Struktur oben.
- **Kurse:** „Dose und Tag“ und „Das Piece“ führen auf der Leinwand hindurch.

| Dosen | Tafel |
|---|---|
| ![Dosen](docs/graffiti-caps.webp) | ![Graffiti-Tafel](docs/graffiti-tafel.webp) |

## Drucken
![Druckmenü](docs/drucken.png)

Im Atelier unter *Menü → Drucken*. Links steht die Vorschau, rechts Papier und Lage. „Neues Bild“ hat passende Vorlagen: A4, A5, A6, Bon mit 58 und 80 mm und Etiketten.

- **Normale Drucker:** über den Druckdienst von Android, dort auch als PDF
- **Thermodrucker:** Bluetooth LE mit ESC/POS, TSPL, Mini-Drucker (GB, GT, MX), Phomemo und NIIMBOT. Drucker, die nur klassisches Bluetooth können, gehen nicht.
- **Stand der Prüfung:** Die Datenströme sind mit nachgebauten Druckern getestet, noch nicht mit echten Geräten. Rückmeldungen gern über die Ideen-Birne.

![Etikett auf dem Thermodrucker](docs/drucken-thermo.png)

Die Protokolle stützen sich auf die öffentliche Dokumentation von [Cat-Printer](https://github.com/NaitLee/Cat-Printer), [catprinter](https://github.com/rbaron/catprinter), [phomemo-tools](https://github.com/vivier/phomemo-tools) und [niimbluelib](https://github.com/MultiMote/niimbluelib).

## Google Drive
![Speichern in Google Drive](docs/drive.png)

Beim ersten Verlassen eines neuen Bildes fragt Farbnacht nach dem Platz in Drive. Danach wird die ORA-Datei dort bei jedem Speichern neu geschrieben. Das Original bleibt auf dem Gerät. Was ohne Verbindung liegen bleibt, holt die Startseite nach.

Das läuft über die Dateiauswahl von Android und die Drive-App, ohne eigene Anmeldung und ohne Zugangsdaten. Deshalb wird jedes Bild einmal von Hand zugeordnet. Den Code dazu enthält `Drive.java`.

## Einstellungen
![Optik](docs/optik.png)

Erreichbar über das Menü im Atelier und oben rechts auf der Startseite.

- **Bedienart:** stellt Aufbau, Aussehen und Gesten um. Zur Wahl stehen Farbnacht, Klar (nach Art von Procreate), Werkstatt (Clip Studio Paint und Krita), Skizzenbuch (Sketchbook und Infinite Painter) und Daumen (ibis Paint). Farbnacht gehört zu keinem dieser Programme.
- **Optik:** Farbwelt, Akzentfarbe, Umgebung der Leinwand, Größe der Bedienung, Namen, Schnellzugriff, Druckanzeige, Linkshänder
- **Stift:** Kennlinie und Messwerte, Assistent, Feinabstimmung, Tasten, Finger und Handballen
- **3D-Maus:** SpaceMouse verbinden, Tasten belegen, Tempo und Richtung
- **Updates:** Suche nach neuen Versionen, Ideen-Birne
- **Über:** Widmung, Impressum, Datenschutz, Schriften

| Klar | Werkstatt |
|---|---|
| ![Klar](docs/klar.png) | ![Werkstatt](docs/werkstatt.png) |

| Skizzenbuch | Daumen |
|---|---|
| ![Skizzenbuch](docs/skizzenbuch.png) | ![Daumen](docs/daumen.png) |

| Graphit | Tageslicht |
|---|---|
| ![Graphit](docs/graphit.png) | ![Tageslicht](docs/tageslicht.png) |

![Widmung für Meggy](docs/widmung.png)

## 3D-Maus
![Einstellungen für die 3D-Maus](docs/maus.png)

Eine SpaceMouse von 3Dconnexion verschiebt, zoomt und dreht das Blatt. Die linke Taste öffnet das Werkzeugmenü, die rechte das Farbmenü, beides lässt sich unter *Einstellungen → 3D-Maus* ändern.

![Werkzeugmenü](docs/werkzeugmenue.png)

- **USB (Kabel oder Funkempfänger):** Farbnacht liest die Maus direkt. Android fragt dafür einmal um Erlaubnis.
- **Bluetooth:** nur, wenn Android die Maus als Joystick meldet.
- **Stand:** mit nachgebildeten Daten getestet, noch nicht mit einer echten SpaceMouse.

Der Code liegt in `SpaceMouse.java`, die Tests in `test/Maus.java`. Welche Modelle Android beim Einstecken anbietet, steht in `app/src/main/res/xml/spacemouse.xml`.

## Signatur und Wasserzeichen
| Name eintragen | Bild prüfen |
|---|---|
| ![Signatur](docs/signatur.png) | ![Prüfung](docs/pruefen.png) |

Wer unter *Einstellungen → Signatur* einen Namen einträgt, findet ihn in jedem exportierten Bild an zwei Stellen: unsichtbar in den Pixeln (Steganographie) und lesbar in den Bildeigenschaften (Exif, XMP und die Felder des jeweiligen Formats).

- **Aufbau:** Ein Muster aus 128 × 128 Feldern zu 2 × 2 Pixeln wiederholt sich über das Bild und ändert die Helligkeit um höchstens 3 von 255 Stufen. Ein Drittel der Felder ist ein Suchmuster, der Rest trägt Name (24 Bytes) und Datum mit Faltungscode und CRC-32. Der Code steht in `Wasserzeichen.java`.
- **Übersteht laut Tests:** JPG bis Qualität 60, Verkleinern auf 35 %, Vergrößern, Ausschnitte, Drehen um 90 Grad, ein zweites Zeichen darüber. `test/Siegel.java` prüft das bei jedem Bau.
- **Übersteht nicht:** schräges Drehen, Verzerren, Abfotografieren, Ausdrucken. Starkes WebP macht den Namen auf fast leeren Blättern unlesbar.
- **Grenze:** ein Hinweis, kein Beweis. Der Code ist offen, jeder kann jeden Namen eintragen oder ein Zeichen gezielt entfernen.

Die Zahlenfolgen in `Wasserzeichen.java` dürfen sich nie ändern, sonst lassen sich ältere Bilder nicht mehr prüfen.

## Handbuch
Das [Handbuch](app/src/main/assets/handbuch/README.md) erklärt alle Funktionen mit Anleitungen und Bildern. In der App liegt es auf der Startseite und im Atelier im Menü. Dort ist es ohne Internet lesbar.

![Handbuch in der App](docs/handbuch.png)

## Installieren
Die APK aus dem [neuesten Release](https://github.com/dhartmann1979/farbnacht/releases/latest) aufs Tablet laden, antippen und die Installation aus dieser Quelle erlauben. Ab Android 10.

## Updates
![Update auf der Startseite](docs/update.png)

Farbnacht fragt beim Öffnen bei GitHub nach einer neuen Version, höchstens einmal je Stunde. Gibt es eine, erscheint sie auf der Startseite. Ein Tipp auf „Jetzt aktualisieren“ lädt und installiert sie.

- **Beim ersten Mal** fragt Android, ob Farbnacht Apps installieren darf. Das ist einmalig.
- **Ab Android 12** installiert Android danach ohne weitere Frage. Android 10 und 11 zeigen jedes Mal eine Bestätigung.
- Farbnacht schließt sich beim Aktualisieren und zeigt beim nächsten Öffnen, was neu ist.
- Vor der Installation prüft die App die SHA-256-Summe, Android zusätzlich die Signatur.
- Die automatische Suche lässt sich in den Einstellungen unter „Updates“ abschalten.

Der Play Store ist nicht beteiligt. Play Protect gehört zu Android und kann von der App nicht abgeschaltet werden.

## Ideen-Birne
![Idee oder Fehler melden](docs/idee.png)

Die Glühbirne auf der Startseite und im Studio nimmt Wünsche und Fehler auf. „Senden“ schickt den Eintrag direkt aus der App, ohne GitHub-Konto. Er erscheint hier unter [Issues](https://github.com/dhartmann1979/farbnacht/issues) mit dem Label `aus-der-app`, ohne Namen des Absenders. Ohne Internet wartet er in der App und geht beim nächsten Öffnen raus.

**Zwischenstelle:** In der APK steckt kein Zugang zu GitHub. Die App sendet an einen kleinen Cloudflare Worker, der das Issue anlegt. Der Code steht in `relais/worker.js`, getestet mit `node --test relais/test.mjs`. Der Worker braucht das Secret `GITHUB_TOKEN`: ein Fine-grained Token nur für dieses Repo, nur mit *Issues: Read and write*. Gegen Spam nimmt er höchstens 5 Einträge je Minute und Anschluss und 40 am Tag an, doppelt gesendete erkennt er. Der Ablauf `idee.yml` kommentiert jeden Eintrag, damit GitHub Daniel benachrichtigt.

## Stift einrichten
Beim ersten Start „Stift einrichten“ wählen. Der Assistent misst leichten, normalen und kräftigen Druck, Genauigkeit und Neigung. Danach liegt alles zum Stift an einem Ort: *Einstellungen → Stift*. Das Druckfeld oben im Atelier führt ebenfalls dorthin.

![Kalibrierung](docs/kalibrierung.png)

## Neue Version veröffentlichen
1. In `app/src/main/AndroidManifest.xml` `versionCode` um 1 erhöhen und `versionName` anpassen.
2. In `CHANGELOG.md` einen Abschnitt `## <Version>` schreiben. Er erscheint im Release und in der App.
3. Nach `main` übernehmen. GitHub baut, testet, signiert und veröffentlicht die Version, die Apps finden sie von selbst.

Änderungen ohne neue Versionsnummer lösen kein Release aus. Den Ablauf steuert `.github/workflows/release.yml`, die Arbeit macht `tools/veroeffentlichen.sh`. Das Skript bricht ab, wenn ein Test scheitert, der Changelog fehlt oder der Signaturschlüssel nicht zur ersten Version passt.

**Schlüssel einmalig hinterlegen:** Das Repo braucht unter *Settings → Secrets and variables → Actions* das Secret `FARBNACHT_SIGNATUR`. Der Wert ist der gepackte Inhalt von `signatur/`:
```
tar czf - -C signatur farbnacht.p12 farbnacht.passwort | base64 -w0
```

## Bauen
```
tools/einrichten.sh ~/werkzeug                     # einmalig, lädt alle Werkzeuge
WERKZEUG=~/werkzeug tools/bauen.sh                 # braucht signatur/ oder KEYSTORE
WERKZEUG=~/werkzeug PROBE=1 tools/bauen.sh         # mit Wegwerfschlüssel
WERKZEUG=~/werkzeug tools/testen.sh                # alle Tests (Oberfläche: test/T.java, Rechenkern: test/Kern.java, Drucken: test/Druck.java, 3D-Maus: test/Maus.java, Graffiti: test/Spruehen.java)
WERKZEUG=~/werkzeug tools/testen.sh g_update       # nur ein Test
KLASSE=Tempo WERKZEUG=~/werkzeug tools/testen.sh   # misst Wartezeiten beim Speichern, Laden, Export und in der Oberfläche
WERKZEUG=~/werkzeug tools/handbuch.sh               # Bilder im Handbuch neu machen, danach neu bauen
WERKZEUG=~/werkzeug TROCKEN=1 tools/veroeffentlichen.sh   # Release proben
```
**Handbuch pflegen:** Text und Bilder liegen nur einmal in `app/src/main/assets/handbuch/`, GitHub und App zeigen dieselben Dateien. Ändert sich die Oberfläche, passe den Text an und starte `tools/handbuch.sh`. Die Bilder macht `test/Handbuch.java`, `test/Buch.java` prüft Inhaltsverzeichnis und Bilder.

`tools/marke.py` zeichnet Icons und Banner neu, `tools/icons.py` die Symbole der App, `tools/graffiti.py` das Wandbild der Widmung.

**Den Ordner `signatur/` sicher aufbewahren und nie ins Repo legen.** Nur mit diesem Schlüssel lassen sich Updates über die installierte App spielen.

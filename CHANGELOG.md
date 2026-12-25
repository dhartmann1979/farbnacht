# Änderungen

Der Abschnitt der neuen Version erscheint im GitHub-Release und in der App.

## 1.10.0
**Bedienart wählen**
- Unter Einstellungen, Optik stellst du Aufbau, Aussehen und Gesten mit einem Tipp um. Jede Bedienart merkt sich ihre Einstellungen, der bisherige Aufbau bleibt als „Farbnacht“ erhalten.
- **Klar**, nach Art von Procreate: viel Platz fürs Bild, Malwerkzeuge oben rechts, am Rand nur Größe, Pipette und Deckkraft.
- **Werkstatt**, nach Art von Clip Studio Paint und Krita: Farbe und Ebenen bleiben auf dem Tablet neben dem Blatt offen.
- **Skizzenbuch**, nach Art von Sketchbook und Infinite Painter: Pinselpalette am Rand und zwei Pucks, an denen du Größe, Deckkraft und Farbe ziehst.
- **Daumen**, nach Art von ibis Paint: Werkzeuge, Regler und Rückgängig liegen unten, gut fürs Handy.
- **Neue Gesten:** drei Finger ziehen für Größe und Deckkraft, schnell zusammenkneifen zum Einpassen. Beides lässt sich einzeln schalten.
- **Ecken:** angeschnitten, rund oder eckig, passend zu jeder Bedienart.
- Farbnacht gehört zu keinem der genannten Programme. Die Namen gehören ihren Inhabern.

## 1.9.1
**Schneller**
- Speichern, Laden und der Export mit vielen Ebenen nutzen jetzt mehrere Prozessorkerne. Am Rechner gemessen mit zwölf Ebenen: Speichern, Laden, PSD und SVG rund doppelt so schnell. Große Bilder brauchen beim Export weniger Speicher.
- Nach jedem Strich baut das Atelier seine Leisten und die Ebenentafel nicht mehr neu auf, nur die kleinen Ebenenbilder werden erneuert.
- Pinselproben, Bilder auf der Startseite und im Handbuch laden im Hintergrund. Tippen und Blättern warten nicht mehr darauf.
- Die Druckvorschau für Thermodrucker rechnet zwei- bis dreimal so schnell und überspringt Zwischenstände, die schon überholt sind.

**Behoben**
- „Speichern unter“ klappt jetzt auch an Orten, die nur bestimmte Schreibweisen annehmen, zum Beispiel in Google Drive.
- Deckkraft einer Ebene ändern und zurücknehmen nahm unter Umständen Striche mit, die nach dem Öffnen der Ebenentafel entstanden sind.
- Unterbricht Android das Ziehen an einem Regler, bleibt der Größenkreis nicht mehr stehen.
- „Abbrechen“ beim Drucken wirkt sofort, auch während Farbnacht noch den Drucker sucht.
- Wird Farbnacht neu geöffnet, solange die alte Verbindung zur SpaceMouse noch endet, versucht es die App noch einmal.
- Die Startseite zeigt sofort, wenn ein Bild nachträglich in Google Drive gesichert wurde.
- In der Ideen-Birne bleibt die Wahl zwischen Wunsch und Fehler auch ohne weiteren Text gespeichert.
- Lässt sich eine Datei nicht öffnen, bleibt kein Rest im Zwischenspeicher liegen.

**Aufgeräumt**
- Doppelter Code ist zusammengeführt, unter anderem bei Seitenköpfen, Formen, Dateizugriff und Export. Dazu kommen fünf neue automatische Tests und eine Tempomessung.

## 1.9.0
**Graffiti-Modus**
- **Sprühdosen:** Skinny, Standard, Fat und Flat Cap, Sprühnebel, Drip-Marker und Lackmarker. Hältst du still, wird die Farbe dichter und läuft herunter. Du findest den Modus im Atelier im Menü.
- **Fünf Wände:** Beton, Ziegel, Putz, Rolltor und schwarze Wand. Fugen und Poren scheinen durch die Farbe, der Radierer lässt die Wand stehen. „Neues Bild“ hat dafür eigene Vorlagen.
- **21 Dosenfarben** und Regler dafür, wie stark die Farbe nebelt und läuft.
- **Zwei Kurse:** „Graffiti: Dose und Tag“ und „Graffiti: Das Piece“ führen dich auf der Leinwand vom ersten Strich bis zum fertigen Bild.
- **Handbuch:** neues Kapitel „Graffiti“ mit Bildern, Caps, Technik und Aufbau eines Pieces.

## 1.8.0
- **Ideen-Birne ohne Konto:** Wünsche und Fehler sendest du jetzt direkt aus Farbnacht. Du brauchst kein GitHub-Konto und verlässt die App nicht.
- Ohne Internet bleibt dein Eintrag gespeichert und geht beim nächsten Öffnen von selbst raus.
- Handbuch und Datenschutz sind angepasst.

## 1.7.1
**Aufgeräumte Startseite**
- Die Startseite zeigt jetzt vor allem deine Bilder. Die lange Kursliste und die Textlinks darunter sind weg.
- **Neues Menü** oben rechts hinter den drei Punkten: Kurse, Handbuch, Bild prüfen und Updates.
- **Über Farbnacht** mit Impressum und Datenschutz steht ganz unten unter deinen Bildern.
- Solange noch kein Bild da ist, führt ein Knopf auf der Startseite direkt zu den Kursen.
- Im Atelier heißt der Menüpunkt „Hilfe“ jetzt „Kurse und Gesten“.

## 1.7.0
**3D-Maus**
- **SpaceMouse von 3Dconnexion:** Schieben bewegt das Blatt, Hochziehen und Herunterdrücken zoomt, Drehen dreht. Steck Kabel oder Funkempfänger in den USB-Anschluss und erlaube den Zugriff.
- **Tasten:** links öffnet das neue Werkzeugmenü, rechts das Farbmenü. In den Einstellungen unter „3D-Maus“ belegst du jede Taste mit einer von 16 Aktionen, zum Beispiel Rückgängig oder Radierer, solange du sie hältst.
- Tempo und Richtung stellst du für Verschieben, Zoomen und Drehen getrennt ein. Ein kleines Blatt zeigt dir, ob alles ankommt.
- Bisher nur mit nachgebildeten Daten getestet, noch nicht mit einer echten SpaceMouse. Über Bluetooth klappt es nur, wenn Android sie als Joystick erkennt.

## 1.6.0
**Drucken**
- **Druckmenü mit Vorschau:** im Atelier unter Menü, Drucken. Normale Drucker bekommen A4, A5, A6 oder 10 × 15, eingepasst, seitenfüllend oder in Originalgröße.
- **Thermodrucker über Bluetooth LE:** Bondrucker mit 58 und 80 mm, Etikettendrucker, Mini-Drucker, Phomemo und NIIMBOT, dazu Thermopapier in A6, A5 und A4. Farbnacht erkennt die Sprache am Namen, ein Probestreifen hilft beim Einrichten.
- Der Druck auf Thermodrucker ist bisher nur mit nachgebauten Geräten getestet. Klappt etwas nicht, melde es bitte mit dem Modell über die Ideen-Birne.

**Neu und Öffnen**
- Neue Vorlagen: A4, A5 und A6 hoch und quer, Bon und Etiketten in sechs Größen.
- Neues Bild, Bild öffnen und das Handbuch stehen jetzt direkt im Menü des Ateliers.

## 1.5.1
- **Stiftkalibrierung in den Einstellungen:** Assistent, Kennlinie, Tasten und Messwerte liegen jetzt gesammelt unter Einstellungen, Stift. Die Knöpfe auf der Startseite, in den Hilfen und unter Hilfe sind weg.
- Beim ersten Start bietet Farbnacht den Assistenten weiter von selbst an. Danach landest du bei deinen Messwerten in den Einstellungen.
- Handbuch und Bilder sind angepasst.

## 1.5.0
**Signatur als unsichtbares Wasserzeichen**
- Trag unter Einstellungen, Signatur deinen Namen ein. Ab dann steckt er unsichtbar in jedem Bild, das du exportierst oder teilst, zusammen mit dem Datum. In der Tafel „Speichern“ schaltest du das jederzeit ab.
- Name und Copyright stehen zusätzlich lesbar in den Bildeigenschaften. Nur BMP kann das nicht.
- Das Zeichen übersteht in unseren Tests JPG, Verkleinern auf etwa ein Drittel, Zuschneiden und Drehen um 90 Grad.
- **Bild prüfen:** zeigt, ob in einer Datei ein Wasserzeichen steckt, welcher Name darin steht und was in den Bildeigenschaften steht. Du findest es in den Einstellungen, unten auf der Startseite und beim Teilen aus anderen Apps.
- Ohne eingetragenen Namen bleiben deine Dateien, wie sie waren.
- Handbuch und Datenschutz sind ergänzt.

## 1.4.0
**Google Drive**
- Beim ersten Verlassen eines neuen Bildes fragt Farbnacht, ob es in Google Drive soll. Du wählst einmal den Ordner, danach bleibt die Datei dort bei jedem Speichern aktuell, mit allen Ebenen.
- In der Tafel „Speichern“ steht Drive jetzt ganz oben: sofort sichern, Ort neu wählen oder trennen. Die Nachfrage lässt sich dort abschalten.
- Die Startseite zeigt, welche Bilder in Drive liegen und wo die Sicherung noch aussteht. Ausstehende holt sie von selbst nach.
- Das Original bleibt immer auf dem Gerät. Farbnacht braucht kein Passwort und sieht keine anderen Dateien in deinem Drive.
- Handbuch und Datenschutz sind ergänzt.

## 1.3.1
- Impressum aktualisiert.

## 1.3.0
- **Handbuch:** erklärt die ganze App mit Anleitungen, Tabellen und Bildern, vom ersten Strich bis zu den Füllmethoden. Du findest es auf der Startseite oben rechts und im Atelier unter Menü, Hilfe. Es funktioniert ohne Internet.
- Dasselbe Handbuch steht auf GitHub.

## 1.2.0
**Neue Optik**
- Das Blatt liegt neben Werkzeugen und Reglern statt darunter. Rund um die Leinwand ist es neutral dunkel, damit Farben stimmen.
- Werkzeuge haben Namen und sind in Gruppen sortiert.
- **Schnellzugriff:** Lieblingspinsel und letzte Farben oben im Kopf. Den Stern findest du in der Pinseltafel.
- Größe, Deckkraft und Zoom stehen als Zahl an den Reglern. Tipp auf den Zoom, um das Blatt einzupassen.
- **Nur Leinwand:** blendet alles außer dem Blatt aus, auch durch Tippen mit vier Fingern.
- **Farbe:** Farbrad oder Regler, Abstufungen, passende Farben, eigene Palette und die vorherige Farbe zum Vergleich.
- Die Startseite zeigt deine Bilder zuerst.

**Einstellungen**
- Drei Farbwelten (Farbnacht, Graphit, Tageslicht), vier Akzentfarben, drei Größen und Linkshänder-Ansicht.
- Stift: Kennlinie, Messwerte, Tasten und Handballen auf einer Seite.
- Über Farbnacht mit einer Widmung für Meggy.

**Behoben**
- Die Deckkraft einer Ebene lässt sich rückgängig machen.
- Ein Export geht nicht mehr verloren, wenn Android die App während der Dateiauswahl beendet.

## 1.1.1
**Behoben**
- Die Gruppe „Vektor“ in der Pinseltafel brachte die App zum Absturz.
- Ein geöffnetes Menü während eines Aquarellstrichs konnte die App abstürzen lassen.
- Weitermalen während Speichern oder Export verfälscht die Datei nicht mehr.
- Zoomen mit zwei Fingern füllt beim Füllwerkzeug keine Fläche mehr.
- Die Pipette arbeitet weiter, wenn du kurz über den Bildrand gerätst.
- Vereinen von Ebenen mit Schnittmaske oder Deckkraft verändert das Bild nicht mehr. Ausgeblendete Ebenen werden nicht mehr mit vereint.
- Symmetrie spiegelt jetzt auch den Winkel von Bandzugfeder und Marker.
- ORA-Dateien mit Gruppen aus Krita behalten Lage, Deckkraft und Sichtbarkeit.
- ORA-Export ohne Papier enthält kein Papier mehr.
- Gelöschte Bilder können nicht durch ein noch laufendes Speichern zurückkommen. Speichern ist besser gegen plötzliches Ausschalten geschützt.

**Schneller**
- Malen mit vielen Ebenen, nasses Aquarell und Vektorstriche mit Symmetrie.

## 1.1.0
- **Updates auf Knopfdruck:** Farbnacht meldet neue Versionen auf der Startseite und installiert sie mit einem Tipp.
- **Ideen-Birne:** Wünsche und Fehler schreibst du in der App auf und schickst sie über GitHub ab.
- Unter „Updates“ kannst du die automatische Suche abschalten.
- Der Datenschutztext nennt jetzt die Verbindung zu GitHub.

## 1.0.0
- Erste Version.

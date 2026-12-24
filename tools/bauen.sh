#!/bin/bash
# Baut die signierte APK ohne Android Studio.
# WERKZEUG zeigt auf einen Ordner mit aapt2, r8.jar, apksig.jar und android.jar (API 35).
set -euo pipefail
cd "$(dirname "$0")/.."
W=${WERKZEUG:?Ordner mit aapt2, r8.jar, apksig.jar, android.jar angeben}
KS=${KEYSTORE:-signatur/farbnacht.p12}; PW=$(cat "${KS%.p12}.passwort")
B=build; rm -rf $B; mkdir -p $B/{gen,cls,dex}
$W/aapt2 compile --dir app/src/main/res -o $B/res.zip
$W/aapt2 link -I $W/android.jar --manifest app/src/main/AndroidManifest.xml -A app/src/main/assets --java $B/gen --min-sdk-version 29 --target-sdk-version 35 -o $B/roh.apk $B/res.zip
javac -nowarn -Xlint:-options -encoding UTF-8 --release 11 -cp $W/android.jar -d $B/cls $(find app/src/main/java $B/gen -name '*.java')
java -cp $W/r8.jar com.android.tools.r8.D8 --release --min-api 29 --lib $W/android.jar --output $B/dex $(find $B/cls -name '*.class')
(cd $B/dex && zip -q ../roh.apk classes*.dex)
javac -cp $W/apksig.jar -d $B tools/Signieren.java
java -cp $W/apksig.jar:$B Signieren $B/roh.apk $B/Farbnacht-1.0.0.apk $KS "$PW" farbnacht
ls -l $B/Farbnacht-1.0.0.apk

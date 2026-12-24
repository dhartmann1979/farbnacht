#!/bin/bash
# Baut die signierte APK ohne Android Studio.
# WERKZEUG zeigt auf einen Ordner mit aapt2, r8.jar, apksig.jar und android.jar (API 35), siehe tools/einrichten.sh.
# KEYSTORE zeigt auf farbnacht.p12, das Passwort liegt daneben in farbnacht.passwort.
# PROBE=1 signiert mit einem Wegwerfschluessel. So eine APK laesst sich nicht ueber die echte App spielen.
set -euo pipefail
cd "$(dirname "$0")/.."
W=${WERKZEUG:?Ordner mit aapt2, r8.jar, apksig.jar, android.jar angeben}
. tools/version.sh
B=build; rm -rf $B; mkdir -p $B/{gen,cls,dex}
if [ "${PROBE:-}" = 1 ]; then
  KS=$B/probe.p12; echo probe-probe > $B/probe.passwort
  keytool -genkeypair -keystore $KS -storetype PKCS12 -storepass probe-probe -alias farbnacht -keyalg RSA -keysize 2048 -dname CN=Probe -validity 30 2>/dev/null
else KS=${KEYSTORE:-signatur/farbnacht.p12}; fi
[ -s "$KS" ] || { echo "Signaturschluessel fehlt: $KS"; exit 1; }
$W/aapt2 compile --dir app/src/main/res -o $B/res.zip
$W/aapt2 link -I $W/android.jar --manifest app/src/main/AndroidManifest.xml -A app/src/main/assets --java $B/gen --min-sdk-version 29 --target-sdk-version 35 -o $B/roh.apk $B/res.zip
javac -nowarn -Xlint:-options -encoding UTF-8 --release 11 -cp $W/android.jar -d $B/cls $(find app/src/main/java $B/gen -name '*.java')
java -cp $W/r8.jar com.android.tools.r8.D8 --release --min-api 29 --lib $W/android.jar --output $B/dex $(find $B/cls -name '*.class')
(cd $B/dex && zip -q ../roh.apk classes*.dex)
javac -cp $W/apksig.jar -d $B tools/Signieren.java
PASSWORTDATEI=${KS%.p12}.passwort java -cp $W/apksig.jar:$B Signieren $B/roh.apk $B/$APK $KS farbnacht
ls -l $B/$APK

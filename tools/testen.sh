#!/bin/bash
# Mit Namen laufen nur diese Tests: tools/testen.sh g_update h_idee
# Testet den zuletzt gebauten Stand in einer Android-15-Laufzeit (Robolectric). Bilder landen in $WERKZEUG/shots, Exporte in $WERKZEUG/exp.
set -euo pipefail
R=$(cd "$(dirname "$0")/.." && pwd); W=$(cd "${WERKZEUG:?}" && pwd); T=$W/t
rm -rf "$T"; mkdir -p "$T/cfg/com/android/tools" "$T/out" "$W/shots" "$W/exp"
cat > "$T/cfg/com/android/tools/test_config.properties" <<P
android_merged_manifest=$R/app/src/main/AndroidManifest.xml
android_merged_assets=$R/app/src/main/assets
android_resource_apk=$R/build/roh.apk
android_custom_package=de.tafkardarso.farbnacht
P
CP="$T/cfg:$T/out:$R/build/cls:$(ls "$W"/rlib/*.jar | tr '\n' ':')$W/android.jar"
javac -nowarn -proc:none -cp "$CP" -d "$T/out" "$R"/test/*.java
java -Xmx5g -Dausgabe="$W" -Drobolectric.offline=true -Drobolectric.dependency.dir="$W/sdk" --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED -cp "$CP" "de.tafkardarso.farbnacht.${KLASSE:-T}" "$@" 2>&1 | grep -vE 'Picked up|Invalid ID|^\s+at (java|org|jdk|sun)'

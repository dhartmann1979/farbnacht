#!/bin/bash
# Macht alle Bilder im Handbuch neu, nach tools/bauen.sh. Noetig, sobald sich die Oberflaeche aendert.
# Danach noch einmal bauen, damit die neuen Bilder in der APK landen.
set -euo pipefail
R=$(cd "$(dirname "$0")/.." && pwd); W=$(cd "${WERKZEUG:?}" && pwd)
rm -f "$W"/shots/*.webp
KLASSE=Handbuch "$R/tools/testen.sh"
rm -f "$R"/app/src/main/assets/handbuch/*.webp
cp "$W"/shots/*.webp "$R/app/src/main/assets/handbuch/"

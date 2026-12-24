#!/bin/bash
# Baut, testet, signiert und veroeffentlicht die Version aus dem Manifest als GitHub-Release.
# Die App findet neue Versionen ueber die Datei update.json im neuesten Release.
# Laeuft automatisch in .github/workflows/release.yml, geht aber auch von Hand:
#   WERKZEUG=~/werkzeug KEYSTORE=~/schluessel/farbnacht.p12 tools/veroeffentlichen.sh
# TROCKEN=1 macht alles ausser dem Veroeffentlichen.
set -euo pipefail
cd "$(dirname "$0")/.."
. tools/version.sh
REPO=${GITHUB_REPOSITORY:-dhartmann1979/farbnacht}
# Zertifikat der ersten Version. Mit einem anderen Schluessel wuerde Android jedes Update ablehnen.
ERWARTET=FCB2D692EC42DD76571DCDDA8D655F94D1A917133B1595C3D108FF372C8362C5

if [ "${TROCKEN:-}" != 1 ] && [ "$(gh release view "v$VERSION" -R "$REPO" --json isDraft --jq .isDraft 2>/dev/null)" = false ]; then echo "Version $VERSION ist schon veroeffentlicht, nichts zu tun."; exit 0; fi
NEU=$(neuigkeiten)
[ -n "$NEU" ] || { echo "In CHANGELOG.md fehlt der Abschnitt \"## $VERSION\"."; exit 1; }

tools/bauen.sh | tee /tmp/farbnacht-bau.log
grep -q "zertifikat=$ERWARTET" /tmp/farbnacht-bau.log || { echo "Falscher Signaturschluessel, Abbruch."; exit 1; }
tools/testen.sh

NEU="$NEU" python3 - "$VERSION" "$CODE" "$REPO" "build/$APK" > build/update.json <<'P'
import hashlib, json, os, re, sys
version, code, repo, datei = sys.argv[1:]
b = open(datei, "rb").read()
neu = re.sub(r"\*\*|`", "", re.sub(r"^\s*[-*] ", "• ", os.environ["NEU"], flags=re.M)).strip()
print(json.dumps({"versionCode": int(code), "versionName": version, "apk": f"https://github.com/{repo}/releases/download/v{version}/{os.path.basename(datei)}",
                  "sha256": hashlib.sha256(b).hexdigest(), "groesse": len(b), "neu": neu}, ensure_ascii=False, indent=1))
P
cat build/update.json
[ "${TROCKEN:-}" = 1 ] && { echo "Probelauf fertig, nichts veroeffentlicht."; exit 0; }

# Entwurf zuerst: Erst wenn beide Dateien oben sind, wird das Release sichtbar.
gh release delete "v$VERSION" -R "$REPO" --yes >/dev/null 2>&1 || true
printf '%s\n' "$NEU" > build/neu.md
gh release create "v$VERSION" "build/$APK" build/update.json -R "$REPO" --draft --target "$(git rev-parse HEAD)" --title "Farbnacht $VERSION" --notes-file build/neu.md
gh release edit "v$VERSION" -R "$REPO" --draft=false --latest
echo "Veroeffentlicht: https://github.com/$REPO/releases/tag/v$VERSION"

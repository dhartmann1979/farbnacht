# Liest die Version aus dem Manifest. Wird von den anderen Skripten eingebunden.
MANIFEST=app/src/main/AndroidManifest.xml
VERSION=$(sed -n 's/.*android:versionName="\([0-9.]*\)".*/\1/p' $MANIFEST)
CODE=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' $MANIFEST)
APK=Farbnacht-$VERSION.apk
[ -n "$VERSION" ] && [ -n "$CODE" ] || { echo "Version im Manifest nicht gefunden"; exit 1; }
# Abschnitt der Version aus CHANGELOG.md, ohne Ueberschrift
neuigkeiten() { awk -v v="## $VERSION" '$0==v||index($0,v" ")==1{an=1;next} /^## /{an=0} an' CHANGELOG.md | sed -e '/./,$!d'; }

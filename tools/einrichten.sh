#!/bin/bash
# Laedt alles, was zum Bauen und Testen noetig ist, in einen Ordner. Braucht JDK 21, Maven, curl, unzip, zip.
# Aufruf: tools/einrichten.sh /pfad/werkzeug
set -euo pipefail
W=${1:?Zielordner angeben}; mkdir -p "$W/sdk" "$W/rlib" "$W/mvn"; cd "$W"; W=$PWD
G=https://dl.google.com/dl/android/maven2
S=https://maven-central.storage-download.googleapis.com/maven2/org/robolectric   # Spiegel, Maven Central bremst bei grossen Dateien
hol() { [ -s "$2" ] || { curl -fsSL --retry 4 --retry-delay 15 -o "$2.teil" "$1"; mv "$2.teil" "$2"; }; echo "ok $2"; }
hol $G/com/android/tools/build/aapt2/8.13.2-14304508/aapt2-8.13.2-14304508-linux.jar aapt2.jar
unzip -oq aapt2.jar aapt2; chmod +x aapt2
hol $G/com/android/tools/r8/8.13.25/r8-8.13.25.jar r8.jar
hol $G/com/android/tools/build/apksig/8.13.2/apksig-8.13.2.jar apksig.jar
V=15-robolectric-13954326
hol $S/android-all/$V/android-all-$V.jar android.jar
hol $S/android-all-instrumented/$V-i7/android-all-instrumented-$V-i7.jar sdk/android-all-instrumented-$V-i7.jar
cat > mvn/pom.xml <<'P'
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>x</artifactId><version>1</version>
<repositories><repository><id>g</id><url>https://dl.google.com/dl/android/maven2</url></repository></repositories>
<dependencies><dependency><groupId>org.robolectric</groupId><artifactId>robolectric</artifactId><version>4.16</version></dependency>
<dependency><groupId>junit</groupId><artifactId>junit</artifactId><version>4.13.2</version></dependency></dependencies></project>
P
(cd mvn && mvn -q dependency:copy-dependencies -DoutputDirectory="$W/rlib")
for a in monitor/1.8.0/monitor-1.8.0 annotation/1.0.1/annotation-1.0.1; do n=$(basename $a); hol $G/androidx/test/$a.aar $n.aar; unzip -p $n.aar classes.jar > rlib/$n.jar; done
hol $G/androidx/tracing/tracing/1.1.0/tracing-1.1.0.aar tracing.aar; unzip -p tracing.aar classes.jar > rlib/tracing-1.1.0.jar
hol $G/androidx/lifecycle/lifecycle-common/2.6.2/lifecycle-common-2.6.2.jar rlib/lifecycle-common-2.6.2.jar
echo "Fertig: WERKZEUG=$W tools/bauen.sh"

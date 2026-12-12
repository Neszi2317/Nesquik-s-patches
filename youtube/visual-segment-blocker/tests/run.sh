#!/usr/bin/env bash
# JDK 21, Maven, android.jar and json.jar from tools/fetch-toolchain.py.
set -euo pipefail
tools=$(realpath "$1")
root=$(cd "$(dirname "$0")/.." && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
javac -d host -cp "$tools/json.jar" "$root/src/Segments.java" "$root/tests/SegmentsTest.java"
java -cp "host:$tools/json.jar" fr.nesquik.visual.SegmentsTest
mvn -B -ntp -f "$root/tests/pom.xml" org.apache.maven.plugins:maven-dependency-plugin:3.7.1:copy-dependencies -DoutputDirectory="$tmp/lib"
for aar in lib/*.aar; do unzip -p "$aar" classes.jar >"${aar%.aar}.jar"; done
javac --release 17 -cp "lib/*:$tools/android.jar" -d out "$root"/src/*.java "$root"/../../segment-sync/src/*.java "$root"/tests/fakes/*.java \
  "$root"/bindings/LoadVideoPatch.java "$root"/tests/AndroidTest.java
java -Xmx2g -Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2 \
  -cp "out:lib/*:$tools/android.jar" org.junit.runner.JUnitCore fr.nesquik.visual.AndroidTest

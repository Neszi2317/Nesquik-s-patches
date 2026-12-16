#!/bin/bash
set -eu
d=$(cd "$(dirname "$0")/.." && pwd)
tools=$(realpath "$1")
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" "$d/src/Policy.java" "$d/src/Segments.java" "$d/tests/PolicyTest.java" "$d/tests/MixedTest.java"
java -cp "$out" fr.nesquik.tv.PolicyTest
java -cp "$out" fr.nesquik.tv.MixedTest
if [[ -z "${2:-}" ]]; then
  lib="$out/lib"
  mvn -B -ntp -f "$d/../youtube/visual-segment-blocker/tests/pom.xml" org.apache.maven.plugins:maven-dependency-plugin:3.7.1:copy-dependencies -DoutputDirectory="$lib"
  for aar in "$lib"/*.aar; do unzip -p "$aar" classes.jar >"${aar%.aar}.jar"; done
else lib=$(realpath "$2"); fi
javac --release 17 -cp "$tools/android.jar:$lib/*" -d "$out" "$d"/bindings/*.java "$d"/src/*.java "$d"/tests/AndroidTest.java
java -Xmx1500m -Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2 -cp "$out:$lib/*:$tools/android.jar" org.junit.runner.JUnitCore fr.nesquik.tv.AndroidTest

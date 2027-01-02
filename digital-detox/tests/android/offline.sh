#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/../.."
deps=$(realpath "$1")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -source 11 -target 11 -cp "$deps/*" -d "$tmp" $(find stubs runtime -name '*.java') tests/android/SessionTest.java
java -Xmx1000m -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false \
  -Drobolectric.dependency.dir="$deps" -cp "$tmp:$deps/*" org.junit.runner.JUnitCore fr.nesquik.detox.SessionTest

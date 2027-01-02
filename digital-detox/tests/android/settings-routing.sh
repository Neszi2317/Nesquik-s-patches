#!/usr/bin/env bash
# Run android/run.sh first to prepare the Robolectric cache. A clone is optional.
set -euo pipefail
cd "$(dirname "$0")/../.."
tc=$(realpath "${1:?toolchain}"); cache=$(realpath "${2:?Robolectric cache}")
original=$(realpath "${3:?patched APK with original package}")
clone=$(realpath "${4:-$3}")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes"
unzip -q "$tc/dex-tools.zip" -d "$work"
(cd "$work" && bash dex-tools-v2.4/d2j-dex2jar.sh -o host.jar "$clone")
# dex2jar outputs class version 50 for Java 8 interfaces. Fix only the test classpath.
javac -cp "$cache/deps/*" -d "$work/classes" tests/android/JvmInterfaces.java
java -cp "$work/classes:$cache/deps/*" JvmInterfaces "$work/host.jar" "$work/interfaces"
# Use the shipped extension and the host's actual PreferenceInflater and performClick.
javac -source 11 -target 11 -cp "$work/interfaces:$cache/deps/*:$work/host.jar" -d "$work/classes" \
  tests/android/SettingsRoutingTest.java
java -Drobolectric.usePreinstrumentedJars=false -Drobolectric.offline=true -Drobolectric.dependency.dir="$cache/deps" \
  -Dcom.urbandroid.ddc="$original" ${4:+-Dcom.urbandroid.ddc.morphe="$clone"} \
  -cp "$work/classes:$work/interfaces:$cache/deps/*:$work/host.jar" org.junit.runner.JUnitCore fr.nesquik.detox.SettingsRoutingTest

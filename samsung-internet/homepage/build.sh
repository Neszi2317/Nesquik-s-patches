#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
tc=$(realpath "${1:?toolchain directory}")
out=$(realpath -m "${2:?output MPP}")
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
mkdir -p "$build"/{stubs,runtime,dex,bundle/extensions,jvm} "$(dirname "$out")"
find "$base/stubs" -name '*.java' -print0 |
    xargs -0 javac --release 11 -cp "$tc/android.jar" -d "$build/stubs"
javac --release 11 -cp "$tc/android.jar:$build/stubs" -d "$build/runtime" "$base"/runtime/*.java
jar cf "$build/runtime.jar" -C "$build/runtime" .
jar cf "$build/stubs.jar" -C "$build/stubs" .
java -cp "$tc/r8.jar" com.android.tools.r8.D8 --release --min-api 30 --lib "$tc/android.jar" \
    --classpath "$build/stubs.jar" --output "$build/dex" "$build/runtime.jar"
cp "$build/dex/classes.dex" "$build/bundle/extensions/nesquik-sbrowser-homepage.mpe"
java -cp "$tc/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 11 \
    -module-name nesquik_sbrowser_homepage -classpath "$tc/morphe.jar:$tc/kotlin-stdlib-2.4.jar" \
    -d "$build/jvm" "$base"/patch/*.kt
jar cf "$build/patch.jar" -C "$build/jvm" .
java -cp "$tc/r8.jar" com.android.tools.r8.D8 --release --min-api 29 --lib "$tc/android.jar" \
    --classpath "$tc/morphe.jar" --output "$build/bundle" "$build/patch.jar"
cp -r "$build/jvm/." "$build/bundle/"
jar cfm "$out" "$base/MANIFEST.MF" -C "$build/bundle" .

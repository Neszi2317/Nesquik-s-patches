#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
tc=$(realpath "${1:?toolchain directory}")
# Only this module needs the unified patch API of Patcher 2.9.2.
morphe="$tc/morphe-sbrowser.jar"
[[ -f "$morphe" ]] || morphe="$tc/morphe.jar"
out=$(realpath -m "${2:?output MPP}")
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
mkdir -p "$build"/{runtime,dex,bundle/extensions,jvm} "$(dirname "$out")"
javac --release 11 -cp "$tc/android.jar" -d "$build/runtime" "$base"/shared/*.java "$base"/runtime/*.java
jar cf "$build/runtime.jar" -C "$build/runtime" .
java -cp "$tc/r8.jar" com.android.tools.r8.D8 --release --min-api 29 --lib "$tc/android.jar" --output "$build/dex" "$build/runtime.jar"
cp "$build/dex/classes.dex" "$build/bundle/extensions/nesquik-sbrowser-blocker.mpe"
javac --release 11 -d "$build/jvm" "$base"/shared/*.java "$base"/compiler/*.java
java -cp "$tc/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 11 \
  -module-name nesquik_sbrowser_blocker -classpath "$build/jvm:$morphe:$tc/kotlin-stdlib-2.4.jar" \
  -d "$build/jvm" "$base"/patch/*.kt
jar cf "$build/patch.jar" -C "$build/jvm" .
java -cp "$tc/r8.jar" com.android.tools.r8.D8 --release --min-api 29 --lib "$tc/android.jar" \
  --classpath "$morphe" --output "$build/bundle" "$build/patch.jar"
cp -r "$build/jvm/." "$build/bundle/"
jar cfm "$out" "$base/MANIFEST.MF" -C "$build/bundle" .

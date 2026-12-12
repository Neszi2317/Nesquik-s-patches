#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 ]]; then
    echo "Usage: $0 <toolchain-directory> <output.mpp>" >&2
    exit 2
fi
root=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "$1")
output=$(realpath -m "$2")
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
mkdir -p "$scratch"/{runtime,jvm,archive/extensions} "$(dirname "$output")"

# Only the public method signatures are compiled as bindings. Never package them.
mkdir "$scratch/bindings"
javac --release 11 -cp "$tools/android.jar" -d "$scratch/bindings" "$root"/bindings/*.java
javac --release 11 -cp "$tools/android.jar:$scratch/bindings" -d "$scratch/runtime" "$root"/src/*.java "$root"/../segment-sync/src/*.java
jar cf "$scratch/runtime.jar" -C "$scratch/runtime" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 21 \
    --lib "$tools/android.jar" --classpath "$scratch/bindings" \
    --output "$scratch" "$scratch/runtime.jar"
mv "$scratch/classes.dex" "$scratch/archive/extensions/smarttube-segments.dex"

compiler="$tools/kotlin-compiler-embeddable-2.4.jar:$tools/kotlin-stdlib-2.4.jar:$tools/kotlin-reflect.jar"
compiler+=":$tools/kotlin-script-runtime-2.4.jar:$tools/kotlin-coroutines.jar:$tools/annotations.jar"
java -cp "$compiler" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -Xcontext-parameters -jvm-target 17 -module-name smarttube_segments \
    -classpath "$tools/morphe.jar:$tools/kotlin-stdlib-2.4.jar:$tools/annotations.jar" \
    -d "$scratch/jvm" "$root/src/SmartTubePatch.kt"
jar cf "$scratch/patch.jar" -C "$scratch/jvm" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$tools/morphe.jar" \
    --output "$scratch/archive" "$scratch/patch.jar"
cp -r "$scratch/jvm/." "$scratch/archive/"
jar cfm "$output" "$root/MANIFEST.MF" -C "$scratch/archive" .
unzip -tq "$output"

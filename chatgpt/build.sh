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
mkdir -p "$scratch"/{jvm,archive} "$(dirname "$output")"

compiler="$tools/kotlin-compiler-embeddable-2.4.jar:$tools/kotlin-stdlib-2.4.jar:$tools/kotlin-reflect.jar"
compiler+=":$tools/kotlin-script-runtime-2.4.jar:$tools/kotlin-coroutines.jar:$tools/annotations.jar"
java -cp "$compiler" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -jvm-target 17 -module-name universal_add_to_chat \
    -classpath "$tools/morphe.jar:$tools/kotlin-stdlib-2.4.jar:$tools/annotations.jar" \
    -d "$scratch/jvm" "$root/src/UniversalAddToChatPatch.kt"
jar cf "$scratch/patch.jar" -C "$scratch/jvm" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$tools/morphe.jar" \
    --output "$scratch/archive" "$scratch/patch.jar"
cp -r "$scratch/jvm/." "$scratch/archive/"
mkdir -p "$scratch"/{runtime,archive/extensions}
javac --release 11 -proc:none -cp "$tools/kotlin-stdlib-2.4.jar" -d "$scratch/runtime" "$root/runtime/NesQuote.java"
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$tools/kotlin-stdlib-2.4.jar" \
    --output "$scratch/runtime" "$scratch/runtime/NesQuote.class"
mv "$scratch/runtime/classes.dex" "$scratch/archive/extensions/nes-quote.mpe"
jar cfm "$output" "$root/MANIFEST.MF" -C "$scratch/archive" .
unzip -tq "$output"

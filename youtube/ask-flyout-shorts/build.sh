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

# Use the official extension as compile-only bindings. Morphe owns those classes
# at runtime, including the protobuf codec, native row builder and click handler.
unzip -q "$tools/dex-tools.zip" -d "$scratch"
for extension in shared youtube; do
    unzip -p "$tools/official-ask.mpp" "extensions/$extension.mpe" > "$scratch/$extension.dex"
    bash "$scratch/dex-tools-v2.4/d2j-dex2jar.sh" -o "$scratch/$extension.jar" "$scratch/$extension.dex"
done
bindings="$scratch/shared.jar:$scratch/youtube.jar"
javac --release 11 -cp "$tools/android.jar:$bindings:$tools/annotations.jar" \
    -d "$scratch/runtime" "$root/src/AskShortsSupport.java"
jar cf "$scratch/runtime.jar" -C "$scratch/runtime" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$scratch/shared.jar" --classpath "$scratch/youtube.jar" \
    --output "$scratch" "$scratch/runtime.jar"
mv "$scratch/classes.dex" "$scratch/archive/extensions/ask-shorts.dex"

compiler="$tools/kotlin-compiler-embeddable-2.4.jar:$tools/kotlin-stdlib-2.4.jar:$tools/kotlin-reflect.jar"
compiler+=":$tools/kotlin-script-runtime-2.4.jar:$tools/kotlin-coroutines.jar:$tools/annotations.jar"
java -cp "$compiler" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -Xcontext-parameters -jvm-target 17 \
    -classpath "$tools/morphe.jar:$tools/kotlin-stdlib-2.4.jar:$tools/annotations.jar" \
    -d "$scratch/jvm" "$root/src/AskShortsSupportPatch.kt"
jar cf "$scratch/patch.jar" -C "$scratch/jvm" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$tools/morphe.jar" \
    --output "$scratch/archive" "$scratch/patch.jar"
cp -r "$scratch/jvm/." "$scratch/archive/"
jar cfm "$output" "$root/MANIFEST.MF" -C "$scratch/archive" .
unzip -tq "$output"

#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "$1")
output=$(realpath -m "$2")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{jvm,stubs,runtime,dex,archive/extensions} "$(dirname "$output")"
compiler="$tools/kotlin-compiler-embeddable-2.4.jar:$tools/kotlin-stdlib-2.4.jar:$tools/kotlin-reflect.jar"
compiler+=":$tools/kotlin-script-runtime-2.4.jar:$tools/kotlin-coroutines.jar:$tools/annotations.jar"
java -cp "$compiler" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -jvm-target 17 -module-name nes_chatgpt_glass \
    -classpath "$tools/morphe.jar:$tools/kotlin-stdlib-2.4.jar:$tools/annotations.jar" \
    -d "$work/jvm" "$root/GlassPatch.kt"
jar cf "$work/patch.jar" -C "$work/jvm" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 29 \
    --lib "$tools/android.jar" --classpath "$tools/morphe.jar" \
    --output "$work/archive" "$work/patch.jar"
cp -r "$work/jvm/." "$work/archive/"
cp "$root/MORPHE-NOTICE" "$work/archive/extensions/nes-glass-NOTICE"
python3 -c 'import json,sys; print("final class NesShader { static final String CODE="+json.dumps(open(sys.argv[1]).read())+"; }")' "$root/glass.agsl" >"$work/NesShader.java"
cp="$tools/android.jar:$tools/kotlin-stdlib-2.4.jar"
javac --release 11 -proc:none -cp "$cp" -d "$work/stubs" "$root/stubs/Compose.java"
javac --release 11 -proc:none -cp "$cp:$work/stubs" -d "$work/runtime" "$root"/runtime/*.java "$work/NesShader.java"
jar cf "$work/runtime.jar" -C "$work/runtime" .
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --release --min-api 33 --lib "$tools/android.jar" \
    --classpath "$tools/kotlin-stdlib-2.4.jar" --classpath "$work/stubs" --output "$work/dex" "$work/runtime.jar"
mv "$work/dex/classes.dex" "$work/archive/extensions/nes-glass.mpe"
jar cfm "$output" "$root/MANIFEST.MF" -C "$work/archive" .
unzip -tq "$output"

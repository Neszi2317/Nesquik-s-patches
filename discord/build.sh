#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
tc=$(realpath "${1:?toolchain directory}")
hbc=$(realpath "${2:?original Discord assets/index.android.bundle}")
out=$(realpath -m "${3:?output MPP}")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{classes,resources/nesquik/discord} "$(dirname "$out")"
# Preserve the previous build's exact runtime; only the new target is ported here.
unzip -p "$base/../releases/HideUsers_0.5.0.mpp" nesquik/discord/define.bin > "$tmp/resources/nesquik/discord/define.bin"
python3 "$base/encode-runtime.py" "$hbc" "$base/runtime/hide-users.js" \
    "$tmp/resources/nesquik/discord/define-357017.bin" "$base/runtime/modules-357017.json"
java -cp "$tc/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 11 \
    -module-name nesquik_discord_hide -classpath "$tc/morphe.jar:$tc/kotlin-stdlib-2.4.jar" -d "$tmp/classes" "$base"/patch/*.kt
(cd "$tmp/classes" && zip -q -r "$tmp/patch.jar" .)
java -cp "$tc/r8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$tc/android.jar" \
    --classpath "$tc/morphe.jar" --output "$tmp/resources" "$tmp/patch.jar"
mkdir -p "$tmp/resources/META-INF"
cp "$base/MANIFEST.MF" "$tmp/resources/META-INF/"
cp "$base/LICENSE" "$tmp/resources/LICENSE"
cp -r "$tmp/classes/." "$tmp/resources/"
(cd "$tmp/resources" && zip -q -r "$tmp/output.mpp" .)
mv "$tmp/output.mpp" "$out"

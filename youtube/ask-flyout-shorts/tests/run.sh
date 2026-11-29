#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
    echo "Usage: $0 <toolchain-directory> <patched.apk> [player]" >&2
    exit 2
fi
root=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "$1")
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT

java -Xmx1g -cp "$tools/morphe.jar" "$root/VerifyShortsDex.java" "$2" "$scratch/ask.dex" "${3:-}"
unzip -q "$tools/dex-tools.zip" -d "$scratch"
bash "$scratch/dex-tools-v2.4/d2j-dex2jar.sh" -o "$scratch/ask.jar" "$scratch/ask.dex"
mapfile -d '' stubs < <(find "$root/stubs" -name '*.java' -print0)
javac -cp "$scratch/ask.jar:$tools/android.jar" -d "$scratch/tests" \
    "${stubs[@]}" "$root/ShortsMenuTest.java"
java -cp "$scratch/tests:$scratch/ask.jar:$tools/android.jar" \
    app.morphe.extension.youtube.patches.ask.ShortsMenuTest "${3:-}"

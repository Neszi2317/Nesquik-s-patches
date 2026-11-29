#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
tc=$(realpath "${1:?toolchain directory}")
apk=$(realpath "${2:?patched APK}")
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
unzip -q "$tc/dex-tools.zip" -d "$scratch"
d2j="$scratch/dex-tools-v2.4"
asm="$d2j/lib/asm-9.5.jar"
mkdir "$scratch/test"
javac -cp "$tc/morphe.jar:$asm" -d "$scratch/test" "$base/VerifyDex.java" "$base/../../tests/Frames.java"
java -Xmx1200m -cp "$scratch/test:$tc/morphe.jar" VerifyDex "$apk" "$scratch/extension.dex"
bash "$d2j/d2j-dex2jar.sh" -o "$scratch/extension.jar" "$scratch/extension.dex"
find "$base/fakes" -name '*.java' -print0 |
    xargs -0 javac -cp "$scratch/extension.jar" -d "$scratch/test" "$base/HomepageOracle.java"
java -cp "$scratch/test:$asm:$scratch/extension.jar" Frames "$scratch/extension.jar" "$scratch/extension-frames.jar"
java -Xverify:all -cp "$scratch/test:$scratch/extension-frames.jar" HomepageOracle

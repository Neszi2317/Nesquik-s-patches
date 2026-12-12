#!/bin/bash
set -eu
d=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "$1")
dest=$(realpath -m "$2")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir assets classes
ffmpeg -v error -f lavfi -i color=c=0x22BB99:s=320x180:r=15:d=25 -f lavfi -i sine=frequency=340:duration=25 -c:v libx264 -g 15 -pix_fmt yuv420p -c:a aac -shortest assets/test.mp4
javac --release 11 -cp "$tools/android.jar" -d classes "$d"/../../bindings/*.java "$d"/*Probe.java
jar cf test.jar -C classes fr
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --min-api 24 --lib "$tools/android.jar" --classpath classes --output . test.jar
aapt2 link -I "$tools/android.jar" --manifest "$d/AndroidManifest.xml" -A assets -0 mp4 -o input.apk
zip -q input.apk classes.dex
zipalign -f 4 input.apk "$dest"

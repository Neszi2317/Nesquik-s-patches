#!/usr/bin/env bash
# Standalone renderer experiment. Use a disposable Android 11 test device.
set -euo pipefail
D=$(cd "$(dirname "$0")/../.." && pwd)
T=$(realpath "$1")
out=$(realpath -m "$2")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir code assets
ffmpeg -v error -f lavfi -i color=c=0x22BB99:s=320x180:r=15:d=16 \
    -f lavfi -i sine=frequency=340:duration=16 -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest assets/movie.mp4
javac --release 11 -cp "$T/android.jar" -d code "$D"/src/*.java "$D"/../../segment-sync/src/*.java \
  "$D"/tests/fakes/{Utils,ThemeUtils,AddOnApi,FlyoutUtils,PlayerFlyoutMenuComponentsFilter}.java \
  "$D"/bindings/LoadVideoPatch.java "$D"/tests/surface/{VideoInformation,Harness}.java
jar cf code.jar -C code .
java -cp "$T/r8.jar" com.android.tools.r8.D8 --min-api 29 --lib "$T/android.jar" --output . code.jar
aapt2 link -I "$T/android.jar" --manifest "$D/tests/surface/AndroidManifest.xml" -A assets -0 mp4 -o smoke.apk
zip -q smoke.apk classes.dex
keytool -genkeypair -keystore test.p12 -alias smoke -storepass testonly -keyalg RSA -dname CN=Test -validity 10
jarsigner -keystore test.p12 -storepass testonly smoke.apk smoke
cp smoke.apk "$out"

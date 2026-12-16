#!/usr/bin/env bash
# Produce an aligned, unsigned ST Local+ from a verified 32.97s release.
set -euo pipefail
d=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "${1:?toolchain directory}")
source_apk=$(realpath "${2:?original apk}")
dest=$(realpath -m "${3:?output apk}")
test ! -e "$dest" || { echo "Output already exists" >&2; exit 1; }
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
cd "$scratch"
case "$(sha256sum "$source_apk" | cut -d' ' -f1)" in
 0942e84feef8beb3e1c31e6e03bfe403eaaa1b8b0e6dd203bedb42a9808d397a|c2bba5df736e749d560e809e48ac55cd4ba097ee10e68759e937945786a8b637) ;;
 *) echo 'Expected original 32.97s universal or x86 APK' >&2; exit 1;;
esac
apksigner verify --print-certs "$source_apk" >cert
grep -Fx 'Signer #1 certificate SHA-256 digest: 109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a' cert
java -jar "$tools/morphe.jar" patch -p "$d/SmartTube-Local-0.3.0.mpp" --exclusive \
  -e "SmartTube Visual Segments" --unsigned -o out.apk -r patch.json "$source_apk"
javac -cp "$tools/morphe.jar" -d . "$d/tests/CheckDex.java"
java -cp ".:$tools/morphe.jar" CheckDex out.apk
python3 "$d/preview.py" out.apk local.apk
zipalign -P 16 4 local.apk "$dest"
zipalign -c -P 16 4 "$dest"

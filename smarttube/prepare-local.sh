#!/usr/bin/env bash
# Produce an aligned, unsigned ST Local+ from a verified 32.80s release.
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
 a91a1412dc43a2ae4fd2a1ab836fcbb9a0196cf45df17d3ee5d69ef491a4f28a|bc0457a71df784febebf74735c1e0b2db272da65a23d5708e0e50f09d6911282) ;;
 *) echo 'Expected original 32.80s universal or x86 APK' >&2; exit 1;;
esac
apksigner verify --print-certs "$source_apk" >cert
grep -Fx 'Signer #1 certificate SHA-256 digest: 109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a' cert
java -jar "$tools/morphe.jar" patch -p "$d/SmartTube-Local-0.2.0.mpp" --exclusive \
  -e "SmartTube Visual Segments" --unsigned -o out.apk -r patch.json "$source_apk"
javac -cp "$tools/morphe.jar" -d . "$d/tests/CheckDex.java"
java -cp ".:$tools/morphe.jar" CheckDex out.apk
python3 "$d/preview.py" out.apk local.apk
zipalign -P 16 4 local.apk "$dest"
zipalign -c -P 16 4 "$dest"

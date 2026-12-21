#!/usr/bin/env bash
set -euo pipefail
# Usage: port-1253.sh TOOLCHAIN EXACT_12.53_XAPK EXACT_12.43_XAPK OUTPUT_DIR
dir=$(cd "$(dirname "$0")/.." && pwd)
kit=$(realpath "$1")
apk1253=$(realpath "$2")
apk1243=$(realpath "$3")
mkdir -p "$4"
out=$(realpath "$4")
version=$(sed -n 's/^Version: //p' "$dir/MANIFEST.MF")
patch="$dir/Permanently-Hide-Posts-$version.mpp"
(
  cd "$out"
  for profile in 1253-minimal 1253-options 1243-minimal; do
    input=$apk1253
    upstream="$kit/piko-dev3.mpp"
    extra=()
    verify=(1253)
    case "$profile" in
      1253-options)
        extra=(-e 'NewX: Browse tweet object' -e 'NewX: Customize post menu items')
        verify+=(browse)
        ;;
      1243-minimal)
        input=$apk1243
        upstream="$kit/piko-dev6.mpp"
        verify=()
        ;;
    esac
    java -XX:ActiveProcessorCount=4 -Xmx3g -jar "$kit/morphe-new.jar" patch --exclusive \
      -p "$upstream" -e 'NewX: Filter posts by keyword' "${extra[@]}" \
      -p "$patch" -e 'NewX: Permanently Hide Posts' \
      -o "$profile.apk" -r "$profile.json" "$input" >"$profile.log" 2>&1
    python3 -c 'import json,sys; assert json.load(open(sys.argv[1]))["success"]' "$profile.json"
    java -XX:ActiveProcessorCount=2 -Xmx2g -cp "$kit/morphe-new.jar:$kit/apksig.jar:$kit/android.jar" \
      "$dir/tests/InspectApk.java" "$profile.apk" "${verify[@]}" | tee "$profile-dex.txt"
  done
)

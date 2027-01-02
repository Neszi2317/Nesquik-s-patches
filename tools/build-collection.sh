#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Usage: $0 <version> <toolchain-directory>" >&2
    exit 2
fi
root=$(cd "$(dirname "$0")/.." && pwd)
version=$1
toolchain=$(realpath "$2")
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || exit 2
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
"$root/x/build.sh" "$toolchain/piko.mpp" "$toolchain/morphe.jar" "$toolchain" "$scratch/x.mpp"
hidden="$root/Piko-NewX/Permanently-Hide-Posts"
"$hidden/build.sh" "$toolchain"
hidden_version=$(sed -n 's/^Version: //p' "$hidden/MANIFEST.MF")
"$root/youtube/playlist-date-filter/build.sh" "$toolchain" "$scratch/playlist-date-filter.mpp"
"$root/youtube/rounded-captions/build.sh" "$toolchain" "$scratch/rounded-captions.mpp"
"$root/youtube/ask-flyout-shorts/build.sh" "$toolchain" "$scratch/ask-flyout-shorts.mpp"
"$root/youtube/visual-segment-blocker/build.sh" "$toolchain" "$scratch/visual-segments.mpp"
"$root/digital-detox/build.sh" "$toolchain" "$scratch/digital-detox.mpp"
"$root/samsung-internet/build.sh" "$toolchain" "$scratch/samsung-blocker.mpp"
"$root/samsung-internet/homepage/build.sh" "$toolchain" "$scratch/samsung-homepage.mpp"
"$root/chatgpt/build.sh" "$toolchain" "$scratch/chatgpt.mpp"
"$root/chatgpt/glass/build.sh" "$toolchain" "$scratch/chatgpt-glass.mpp"
releases=()
for release in "$root"/releases/*.mpp; do
    if [[ "$release" != */HideUsers_0.4.4.mpp && "$release" != */HideUsers_0.5.0.mpp && "$release" != */Rounded-Captions-1.0.0-dev.6.mpp && "$release" != */Samsung-Internet-Local-Website-Blocker-*.mpp && "$release" != */Cross-Device-Detox-Sync-*.mpp && "$release" != */Native-Cross-Device-Sync-*.mpp ]]; then
        releases+=("$release")
    fi
done
python3 "$root/tools/merge-bundles.py" \
    --version "$version" --r8 "$toolchain/r8.jar" --android-jar "$toolchain/android.jar" \
    --morphe-jar "$toolchain/morphe.jar" --output "$root/dist/Nesquiks-patches-$version.mpp" \
    "$scratch/x.mpp" "$scratch/chatgpt.mpp" "$scratch/chatgpt-glass.mpp" "${releases[@]}" "$scratch/rounded-captions.mpp" "$scratch/samsung-blocker.mpp" \
    "$scratch/samsung-homepage.mpp" "$scratch/ask-flyout-shorts.mpp" \
    "$hidden/Permanently-Hide-Posts-$hidden_version.mpp" "$scratch/playlist-date-filter.mpp" "$scratch/digital-detox.mpp" "$scratch/visual-segments.mpp"

#!/usr/bin/env bash
# Run from the repository root with a JDK 21. Only aggregate results go to stdout.
set -eu
tc=$(realpath "$1")
mpp=$(realpath "$2")
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
base=samsung-internet/bench
cp="$dir:$mpp:$tc/morphe.jar:$tc/kotlin-stdlib-2.4.jar"
git show 6d82ab8:samsung-internet/runtime/WebsiteFilter.java | sed 's/WebsiteFilter/LegacyFilter/g' > "$dir/LegacyFilter.java"
javac -cp "$cp" -d "$dir" "$dir/LegacyFilter.java" "$base/Benchmark.java"
python3 "$base/generate.py" "$dir"
if [[ -n ${3:-} ]]; then ln -s "$(realpath "$3")" "$dir/316789.txt"; fi
for n in 1000 10000 100000 316789 500000 1000000; do
    [[ -s $dir/$n.txt ]] || continue
    java -Xms512m -Xmx1g -XX:+UseSerialGC -cp "$cp" fr.nesquik.sbrowser.blocker.Benchmark "$dir/$n.txt" "$dir/index.bin"
done

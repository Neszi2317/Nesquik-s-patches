#!/bin/bash
set -eu
d=$(cd "$(dirname "$0")/.." && pwd)
tools=$(realpath "$1")
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -cp "$tools/json.jar" -d "$out" "$d"/src/{Replica,Remote}.java "$d"/../smarttube/src/Segments.java "$d"/tests/SyncTest.java
SYNC_CP="$out:$tools/json.jar" python3 "$d/tests/db.py"

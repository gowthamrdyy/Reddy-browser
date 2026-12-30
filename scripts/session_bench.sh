#!/usr/bin/env bash
# Run with the same JDK and workload for both revisions. No WebView or emulator.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
dir=android/src/org/reddybrowser/mobile
for rev in "$@"; do
    for name in Session Navigation LibraryData; do git show "$rev:$dir/$name.java" > "$out/$name.java"; done
    javac -d "$out" "$out"/*.java tests/performance/SessionBench.java
    echo "$rev  tabs  first_decode_ns  warmed_mean_ns"
    for tabs in 1 10; do
        for i in 1 2 3 4 5; do java -cp "$out" SessionBench "$tabs"; done
    done
done

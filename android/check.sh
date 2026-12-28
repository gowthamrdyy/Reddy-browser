#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" src/org/reddybrowser/mobile/Navigation.java test/NavigationTest.java
java -cp "$out" NavigationTest

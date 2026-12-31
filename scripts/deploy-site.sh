#!/usr/bin/env bash
# Publish only the website, excluding repository documentation and local builds.
set -euo pipefail
cd "$(dirname "$0")/.."
target="$PWD/build/reddy-browser"
mkdir -p "$target"
node --check docs/site.js
for file in index.html site.js site.css tiger.svg lantern.webp meadow.webp zenith.webp gowtham-1.jpg gowtham-2.jpg gowtham-3.jpg pointer.svg bengal.webp inter.woff2 Inter-LICENSE.txt; do
    cp "docs/$file" "$target/"
done
cd "$target"
if command -v vercel >/dev/null; then
    vercel deploy --prod --yes
else
    npx --yes vercel@69.10.0 deploy --prod --yes
fi

#!/usr/bin/env bash
# Publish only the website, excluding repository documentation and local builds.
set -euo pipefail
cd "$(dirname "$0")/.."
target="$PWD/build/reddy-browser"
mkdir -p "$target"
node --check docs/site.js
node --check docs/flight.js
node --check docs/kingfisher.js
for file in index.html site.js site.css mark.svg flight.js kingfisher.js flight.mp3 mac-first-launch.mp4 social.jpg dawn.webp lantern.webp meadow.webp zenith.webp gowtham-3.jpg pointer.svg inter.woff2 Inter-LICENSE.txt; do
    cp "docs/$file" "$target/"
done
cd "$target"
if command -v vercel >/dev/null; then
    vercel deploy --prod --yes
else
    npx --yes vercel@69.10.0 deploy --prod --yes
fi

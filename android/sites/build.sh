# Called from android/build.sh using the same ephemeral signer as the browser.
set -euo pipefail
mkdir -p "$tmp/sites/src" "$tmp/sites/classes" "$tmp/sites/dex"
"$tools/aapt2" link --manifest sites/AndroidManifest.xml -I "$platform" \
    --custom-package org.reddybrowser.mobile --java "$tmp/sites/src" \
    -o "$tmp/sites/app.apk" "$tmp/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$tmp/sites/classes" \
    sites/SitesActivity.java src/org/reddybrowser/mobile/{Navigation,Protection,SiteFilters,PreviewPolicy,SiteRoute}.java \
    "$tmp/sites/src/org/reddybrowser/mobile/R.java"
jar cf "$tmp/sites/classes.jar" -C "$tmp/sites/classes" .
"$tools/d8" --min-api 26 --lib "$platform" --output "$tmp/sites/dex" "$tmp/sites/classes.jar"
(cd "$tmp/sites/dex" && zip -q -X "$tmp/sites/app.apk" classes*.dex)
"$tools/zipalign" -f 4 "$tmp/sites/app.apk" "$tmp/sites/aligned.apk"
sites_apk="$out/Reddy-Sites-test.apk"
"$tools/apksigner" sign --ks "$tmp/preview.p12" --ks-pass env:REDDY_BUILD_PASS \
    --out "$sites_apk" "$tmp/sites/aligned.apk"
"$tools/apksigner" verify "$sites_apk"
"$tools/zipalign" -c 4 "$sites_apk"
echo "Created $sites_apk"

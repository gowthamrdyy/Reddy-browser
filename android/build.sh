#!/usr/bin/env bash
# Developer-only APK. The one-use key remains outside the source and artifact.
set -euo pipefail
cd "$(dirname "$0")"
if ! javac -version 2>&1 | grep -q '^javac 17[.]'; then
    echo 'Use JDK 17 on PATH. Android Build Tools 33.0.1 may fail with newer compilers.' >&2
    exit 1
fi
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME to the Android SDK root}"
platform="$sdk/platforms/android-34/android.jar"
tools="$sdk/build-tools/${REDDY_BUILD_TOOLS:-33.0.1}"
test -f "$platform" && test -x "$tools/d8" || { echo 'Install SDK platform 34 and Build Tools 33.0.1.' >&2; exit 1; }
out="$PWD/build"
mkdir -p "$out"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/src" "$tmp/classes" "$tmp/dex"
bash check.sh
test "$(find ../themes -maxdepth 1 -name '*.webp' | wc -l)" -eq 22
cp -R res "$tmp/res"
cp ../browser/desktop/page_tools.js "$tmp/res/raw/page_tools.js"
rm -f "$tmp/res/drawable-nodpi/hills.webp" "$tmp/res/drawable-nodpi/evening.webp"
"$tools/aapt2" compile --dir "$tmp/res" -o "$tmp/resources.zip"
mkdir -p "$tmp/assets/themes"
if [[ -d ../themes ]]; then
  for photo in ../themes/*.webp; do
    [[ ! -f "$photo" ]] || cp "$photo" "$tmp/assets/themes/"
  done
fi
"$tools/aapt2" link -A "$tmp/assets" --manifest AndroidManifest.xml -I "$platform" --java "$tmp/src" \
    -o "$tmp/app.apk" "$tmp/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$tmp/classes" \
    src/org/reddybrowser/mobile/*.java "$tmp/src/org/reddybrowser/mobile/R.java"
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
"$tools/d8" --min-api 26 --lib "$platform" --output "$tmp/dex" "$tmp/classes.jar"
(cd "$tmp/dex" && zip -q -X "$tmp/app.apk" classes*.dex)
"$tools/zipalign" -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
export REDDY_BUILD_PASS
REDDY_BUILD_PASS=$(openssl rand -hex 22)
keytool -genkeypair -alias preview -dname "CN=Reddy Temporary Development Build" \
    -validity 90 -keyalg RSA -keysize 3072 -storetype PKCS12 -keystore "$tmp/preview.p12" \
    -storepass:env REDDY_BUILD_PASS -keypass:env REDDY_BUILD_PASS >/dev/null
apk="$out/Reddy-Android-test.apk"
"$tools/apksigner" sign --ks "$tmp/preview.p12" --ks-pass env:REDDY_BUILD_PASS \
    --out "$apk" "$tmp/aligned.apk"
if [[ -f sites/build.sh ]]; then source sites/build.sh; fi
unset REDDY_BUILD_PASS
"$tools/apksigner" verify --verbose "$apk"
test "$(unzip -Z1 "$apk" | grep -c '^assets/themes/.*[.]webp$')" -eq 22
"$tools/zipalign" -c 4 "$apk"
echo "Created $apk"

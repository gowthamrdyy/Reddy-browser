#!/usr/bin/env bash
# Only used on the protected publication path, after emulator checks.
set -euo pipefail
umask 077
: "${REDDY_KEYSTORE_B64:?Configure the release PKCS12 secret}"
: "${REDDY_KEY_PASSWORD:?Configure the release key password}"
: "${REDDY_CERT_SHA256:?Pin the signing certificate SHA256 digest}"
signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
printf '%s' "$REDDY_KEYSTORE_B64" | base64 --decode > "$tmp/release.p12"
unset REDDY_KEYSTORE_B64
for app in Android Sites; do
  src="packages/Reddy-$app-test.apk"
  dest="packages/Reddy-$app.apk"
  "$signer" verify "$src"
  "$signer" sign --ks "$tmp/release.p12" --ks-pass env:REDDY_KEY_PASSWORD --out "$dest" "$src"
  "$signer" verify --verbose --print-certs "$dest" > "$tmp/report"
  actual=$(awk '/certificate SHA-256 digest:/{print $NF}' "$tmp/report")
  [[ "$actual" =~ ^[a-f0-9]{64}$ && "$actual" == "${REDDY_CERT_SHA256,,}" ]] || { echo "Signing identity mismatch"; exit 1; }
done

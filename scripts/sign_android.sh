#!/usr/bin/env bash
# Run in an isolated signing job after emulator checks. Never upload the keystore.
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
  manifest=android/AndroidManifest.xml
  if [[ "$app" == Sites ]]; then manifest=android/sites/AndroidManifest.xml; fi
  "$ANDROID_HOME/build-tools/35.0.0/aapt2" dump badging "$src" > "$tmp/metadata"
  python3 - "$manifest" "$tmp/metadata" <<'PYCODE'
import json,sys,xml.etree.ElementTree as ET
from pathlib import Path
manifest=ET.parse(sys.argv[1]).getroot()
attr="{http://schemas.android.com/apk/res/android}"
version=json.loads(Path("package.json").read_text())["version"]
code=manifest.get(attr+"versionCode")
expected=f"package: name='{manifest.get('package')}' versionCode='{code}' versionName='{version}' "
badging=Path(sys.argv[2]).read_text()
if not badging.startswith(expected) or "application-debuggable" in badging or "application-testOnly" in badging:
    raise SystemExit("Unexpected Android build identity")
PYCODE
  "$signer" sign --ks "$tmp/release.p12" --ks-pass env:REDDY_KEY_PASSWORD --out "$dest" "$src"
  "$signer" verify --verbose --print-certs "$dest" > "$tmp/report"
  grep -Fxq 'Number of signers: 1' "$tmp/report"
  grep -Fq 'Verified using v2 scheme (APK Signature Scheme v2): true' "$tmp/report"
  "$ANDROID_HOME/build-tools/35.0.0/zipalign" -c 4 "$dest"
  actual=$(awk '/certificate SHA-256 digest:/{print $NF}' "$tmp/report")
  [[ "$actual" =~ ^[a-f0-9]{64}$ && "$actual" == "${REDDY_CERT_SHA256,,}" ]] || { echo "Signing identity mismatch"; exit 1; }
  echo "Verified $app package, version, alignment and pinned signing certificate"
done

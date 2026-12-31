#!/usr/bin/env bash
# Run on the owner's Mac, outside CI. No credentials in arguments or checkout.
set +x
set -euo pipefail
umask 077
repo=gowthamrdyy/Reddy-browser
for cmd in gh keytool openssl; do command -v "$cmd" >/dev/null || { echo "Missing $cmd"; exit 1; }; done
[[ -z ${CI:-} ]] || exit 1
gh auth status --hostname github.com >/dev/null
export GH_HOST=github.com
dir="$HOME/.reddy-signing"
mkdir -p "$dir"
file="$dir/release.p12"
vars=$(gh variable list --repo "$repo" --limit 1000 --json name,value --jq '.[]|select(.name=="REDDY_CERT_SHA256")|.value')
keys=$(gh secret list --repo "$repo" --limit 1000 --json name --jq '.[].name')
if [[ ! -f "$file" ]]; then
  if [[ -n "$vars" ]] || grep -Eq '^REDDY_(KEYSTORE_B64|KEY_PASSWORD)$' <<<"$keys"; then
    echo "An identity exists on GitHub. Restore the original keystore from backup."; exit 1
  fi
  echo "Choose a unique store password and save it in your password manager."
  keytool -genkeypair -alias reddy -keystore "$file" -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Reddy Browser"
fi
read -rsp "Confirm store password: " PASS
echo
export PASS
digest=$(keytool -exportcert -alias reddy -keystore "$file" -storepass:env PASS | openssl dgst -sha256 | awk '{print $NF}')
[[ "$digest" =~ ^[0-9a-f]{64}$ ]]
[[ -z "$vars" || "$vars" == "$digest" ]] || { echo "Signing identity mismatch"; exit 1; }
export -n PASS
echo "Keep two secure backups of $file. Certificate SHA256 $digest"
read -rp "After backup, type UPLOAD to configure $repo Actions: " consent
[[ "$consent" == UPLOAD ]] || exit 1
gh variable set REDDY_CERT_SHA256 --body "$digest" --repo "$repo"
openssl base64 -A -in "$file" | gh secret set REDDY_KEYSTORE_B64 --repo "$repo"
printf %s "$PASS" | gh secret set REDDY_KEY_PASSWORD --repo "$repo"
unset PASS
echo "Configured. Verify the signer on both release APKs."

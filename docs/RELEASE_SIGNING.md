# Android release signing

First publication on a trusted Mac with a JDK, OpenSSL and authenticated GitHub CLI:
run `bash scripts/setup_android_signing.sh` from a reviewed checkout. The script keeps
the keystore under `~/.reddy-signing/`. Back it up and record its password separately
before approving the upload. Reuse the same file on subsequent runs. The manual
alternative below is for a separate first setup only. Never use both to create keys.

The manual Publish alpha workflow signs the tested browser and Sites APKs using the same persistent PKCS12 identity. Test workflow artifacts remain disposable. Distribution stops if the required values are missing or the certificate differs. Only run publication from reviewed main commits.

Use an existing release key if one exists. Never replace a production identity to fix a build. For a first publication only, create a dedicated single-key PKCS12 outside the checkout on a trusted machine. Keep two independent secure backups and protect the password in a password manager. Do not paste keys or passwords in chat, issues or source files.

```bash
umask 077
keytool -genkeypair -alias reddy -storetype PKCS12 -keystore "$HOME/reddy-release.p12" -keyalg RSA -keysize 3072 -validity 10000
```

On a trusted machine with GitHub CLI authenticated to this repository, upload the PKCS12 as a GitHub Actions secret. Use the hidden prompt for the same password used by the store and key.

```bash
repo=gowthamrdyy/Reddy-browser
base64 < "$HOME/reddy-release.p12" | tr -d '\n' | gh secret set REDDY_KEYSTORE_B64 --repo "$repo"
gh secret set REDDY_KEY_PASSWORD --repo "$repo"
keytool -list -v -keystore "$HOME/reddy-release.p12"
```

Verify the SHA-256 certificate fingerprint independently. Set the Actions **variable** REDDY_CERT_SHA256 to its 64 hexadecimal digits without colons. Keep the fingerprint in your release records. Check the published APK with apksigner verify --print-certs before installing.

For every release, raise both manifest version codes and test installation over the previous published version on a test device. Confirm profile, bookmark and session persistence. CI also runs a same-build reinstall check with a temporary signer. It does not prove upgrade compatibility with an older published version. An earlier one-use test key cannot be recreated from its certificate.

#!/usr/bin/env bash
# Creates the KASHO release signing key ONCE and prints the values for GitHub secrets.
# Keep the .jks file and passwords safe forever: every future update must be signed
# with this same key, otherwise Android refuses to install it over the existing app.
set -euo pipefail

OUT="${1:-kasho-release.jks}"
ALIAS="${KASHO_KEY_ALIAS:-kasho}"
if [ -e "$OUT" ]; then echo "Refusing to overwrite $OUT"; exit 1; fi

PASS="$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"

keytool -genkeypair -v -keystore "$OUT" -storetype PKCS12 -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 36500 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=KASHO, O=KASHO, C=LB"

echo
echo "Keystore created: $OUT"
echo "Add these repository secrets (Settings › Secrets and variables › Actions):"
echo "  KASHO_KEYSTORE_BASE64 = (contents of $OUT.base64.txt)"
echo "  KASHO_KEYSTORE_PASSWORD = $PASS"
echo "  KASHO_KEY_ALIAS = $ALIAS"
echo "  KASHO_KEY_PASSWORD = $PASS"
base64 -w0 "$OUT" > "$OUT.base64.txt"
echo
echo "For local release builds create keystore.properties (never commit it):"
echo "  storeFile=$(realpath "$OUT")"
echo "  storePassword=$PASS"
echo "  keyAlias=$ALIAS"
echo "  keyPassword=$PASS"

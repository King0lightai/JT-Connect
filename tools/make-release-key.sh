#!/usr/bin/env bash
# One-time: makes the signing key for published APKs and prints the four GitHub secrets to add
# (repo Settings → Secrets and variables → Actions). Keep release.jks and the password somewhere safe.
# Every future release must be signed with this same key or phones won't accept the update.
set -euo pipefail
PASS="${1:-$(openssl rand -base64 18)}"
keytool -genkeypair -keystore release.jks -alias connect -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" -dname "CN=Connect Companion"
echo
echo "KEYSTORE_BASE64        = $(base64 -w0 release.jks)"
echo "SIGNING_STORE_PASSWORD = $PASS"
echo "SIGNING_KEY_ALIAS      = connect"
echo "SIGNING_KEY_PASSWORD   = $PASS"

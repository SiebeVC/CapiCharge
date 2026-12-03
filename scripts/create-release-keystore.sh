#!/usr/bin/env bash
# Creates the release signing key once (P6.1, ADR-4) with a long random password.
#
#   ~/.capicharge/capicharge-release.jks    the key (PKCS12)
#   ~/.capicharge/BACKUP-README.txt         password and what to do with this folder
#   ~/.capicharge/github-secrets.txt        the 4 values for the GitHub Actions secrets
#   <repo>/keystore.properties              points Gradle at the key (git-ignored)
#
# Back up the whole ~/.capicharge folder in two places (risk R5): without this key, updates
# are only possible by uninstalling CapiCharge, which deletes its tabs and logins.
# Never run it a second time for the same app: it refuses to overwrite an existing key.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
dir="$HOME/.capicharge"
store="$dir/capicharge-release.jks"
alias="capicharge"

if [[ -z "${JAVA_HOME:-}" && -d "/c/Program Files/Android/Android Studio/jbr" ]]; then
  export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
fi
keytool="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"

if [[ -e "$store" ]]; then
  echo "A release key already exists at $store; not creating a new one." >&2
  exit 1
fi

mkdir -p "$dir"
chmod 700 "$dir" 2>/dev/null || true
# PKCS12 uses one password for the store and the key.
password="$(head -c 32 /dev/urandom | base64 | tr -d '/+=' | head -c 32)"

# The key path as Java on this machine reads it (C:/Users/... on Windows).
store_for_java="$store"
if command -v cygpath >/dev/null; then store_for_java="$(cygpath -m "$store")"; fi

"$keytool" -genkeypair -v \
  -keystore "$store_for_java" -storetype PKCS12 -storepass "$password" \
  -alias "$alias" -keyalg RSA -keysize 4096 -validity 36500 \
  -dname "CN=CapiCharge" >/dev/null 2>&1

cat > "$root/keystore.properties" <<EOF
# Release signing (P6.2). Git-ignored: never commit this file.
storeFile=$store_for_java
storePassword=$password
keyAlias=$alias
keyPassword=$password
EOF

cat > "$dir/BACKUP-README.txt" <<EOF
CapiCharge release signing key
==============================

Back up this whole folder in two places, e.g. a USB stick and your password manager.
Every CapiCharge update must be signed with this key. If it's lost, updates are only
possible by uninstalling the app, which deletes its open tabs and logins.

Key file:   capicharge-release.jks (PKCS12)
Alias:      $alias
Password:   $password   (store and key)
Created:    $(date -u +%Y-%m-%d)

To build on a new PC, put a keystore.properties next to settings.gradle.kts:
  storeFile=<path to capicharge-release.jks>
  storePassword=$password
  keyAlias=$alias
  keyPassword=$password
EOF

{
  echo "Add these as repository secrets on GitHub:"
  echo "Settings > Secrets and variables > Actions > New repository secret"
  echo
  echo "CAPI_KEYSTORE_BASE64"
  base64 -w0 "$store"
  echo
  echo
  echo "CAPI_KEYSTORE_PASSWORD"
  echo "$password"
  echo
  echo "CAPI_KEY_ALIAS"
  echo "$alias"
  echo
  echo "CAPI_KEY_PASSWORD"
  echo "$password"
} > "$dir/github-secrets.txt"

echo "Release key created in $dir"
echo "Now back up that folder in two places (see BACKUP-README.txt)."

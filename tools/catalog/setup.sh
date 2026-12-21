#!/usr/bin/env bash
# Run once as the repository owner, from a trusted checkout with gh authenticated.
set -euo pipefail
cd "$(dirname "$0")/../.."
pin=core/game-data/src/main/res/values/catalog.xml
grep -q 'translatable="false"></string>' "$pin" || { echo "A public key is already pinned" >&2; exit 1; }
repo=i30mb1/AD2
existing=$(gh secret list --repo "$repo" --json name --jq '.[].name')
if grep -qx AD2_CATALOG_PRIVATE_KEY <<<"$existing"; then
    echo "Existing signing key found. Restore its public key instead of replacing it." >&2
    exit 1
fi
umask 077
private=$(openssl ecparam -name prime256v1 -genkey -noout)
public=$(openssl pkey -pubout -outform DER <<<"$private" | openssl base64 -A)
test -n "$public"
sed "s|></string>|>$public</string>|" "$pin" > "$pin.new"
gh secret set AD2_CATALOG_PRIVATE_KEY --repo "$repo" <<<"$private"
unset private
mv "$pin.new" "$pin"
echo "Commit $pin and build the app with that public key."

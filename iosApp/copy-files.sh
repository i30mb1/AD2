#!/bin/sh
# Puts the files the common code reads by itself into the app: the catalog of the hints, the page for the computer, the pictures.
# $1 - the folder of the app
set -e
root="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$1/companion" "$1/assets/images"
cp "$root"/feature/companion/engine/src/commonMain/resources/companion/* "$1/companion/"
cp "$root"/feature/companion/server/src/commonMain/resources/companion/* "$1/companion/"
from="$root/core/database/src/main/assets"
cp -R "$from/images/abilities" "$1/assets/images/"
cd "$from"
find heroes items \( -path 'heroes/*/full.webp' -o -path 'heroes/*/description.json' -o -path 'items/*/full.webp' \) | while read -r file; do
    mkdir -p "$1/assets/$(dirname "$file")"
    cp "$file" "$1/assets/$file"
done

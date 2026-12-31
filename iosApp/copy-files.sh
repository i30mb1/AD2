#!/bin/sh
# Puts the files the common code reads by itself into the app: the hints and the page for the computer, the heroes, the items, the patches, the pictures.
# $1 - the folder of the app
set -e
root="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$1/companion" "$1/assets/items"
cp "$root"/feature/companion/engine/src/commonMain/resources/companion/* "$1/companion/"
cp "$root"/feature/companion/server/src/commonMain/resources/companion/* "$1/companion/"
cp "$root/feature/heroes/domain/impl/src/main/assets/matchups.json" "$1/assets/"
cp "$root/feature/items/domain/data/src/iosMain/resources/items/shop.json" "$1/assets/items/"
tar -cf - -C "$root/core/database/src/main/assets" heroes images items patches | tar -xf - -C "$1/assets"

#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tag=catalog-v1
out=build/catalog
if ! gh release view "$tag" > /dev/null; then
    gh release create "$tag" --prerelease --target "$GITHUB_SHA" --title 'AD2 game catalog' --notes 'Signed data for the AD2 offline catalog.'
fi
# Archives are immutable. Publish the pointer only after both archives are downloadable.
existing=$(gh release view "$tag" --json assets --jq '.assets[].name')
for asset in "$out"/*.zip; do
    if ! grep -Fxq "$(basename "$asset")" <<<"$existing"; then
        gh release upload "$tag" "$asset"
    fi
done
gh release upload "$tag" "$out/manifest.json" --clobber

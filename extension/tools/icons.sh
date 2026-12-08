#!/usr/bin/env bash
# Renders the toolbar and store icons from the Monolith mark. Needs ImageMagick (magick).
# Lit: pearl rings and a white core on midnight, like the stone locked in. Unlit: grey on graphite.
set -euo pipefail
cd "$(dirname "$0")/.."
mark() { # tile ring core
  cat <<SVG
<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="-9 -9 64 64">
<rect x="-9" y="-9" width="64" height="64" rx="14" fill="$1"/>
<path fill="$2" fill-rule="evenodd" d="M0,0H46V46H0Z M6,6H40V40H6Z M10,10H36V36H10Z M16,16H30V30H16Z"/>
<rect x="20" y="20" width="6" height="6" fill="$3"/></svg>
SVG
}
tmp=$(mktemp -d)
mark "#111626" "#D8D7EE" "#FFFFFF" > "$tmp/lit.svg"
mark "#26282F" "#8A8D96" "#8A8D96" > "$tmp/unlit.svg"
for name in lit unlit; do
  for size in 16 32 48 128; do
    magick -background none -density 384 "$tmp/$name.svg" -resize "${size}x${size}" "icons/mark-$name-$size.png"
  done
done
rm -rf "$tmp"
echo "icons written"

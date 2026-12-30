#!/usr/bin/env bash
# Renders the toolbar and store icons from the Monolith mark, Cut. Needs ImageMagick (magick).
# Lit: the app's icon, a dark slab on pearl. Unlit: a grey slab on graphite.
# On a 16 grid the legs are 2 wide and the grooves 1, so every edge lands on a pixel at 16 and 32.
set -euo pipefail
cd "$(dirname "$0")/.."
mark() { # top-colour bottom-colour slab slab-top
  cat <<SVG
<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 16 16">
<defs><linearGradient id="t" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="$1"/><stop offset="1" stop-color="$2"/></linearGradient></defs>
<rect width="16" height="16" rx="3.5" fill="url(#t)"/>
<path transform="translate(4 $4)" fill="$3" d="M0 0H8V11H6V4H5V11H3V4H2V11H0Z"/></svg>
SVG
}
tmp=$(mktemp -d)
for size in 16 32 48 128; do
  # Centred, but on a whole pixel.
  case $size in 16) top=2 ;; 48) top=2.6667 ;; *) top=2.5 ;; esac
  mark "#ECEBF8" "#C9C8E4" "#11162A" "$top" > "$tmp/lit.svg"
  mark "#26282F" "#26282F" "#8A8D96" "$top" > "$tmp/unlit.svg"
  for name in lit unlit; do
    magick -background none "$tmp/$name.svg" -filter box -resize "${size}x${size}" "icons/mark-$name-$size.png"
  done
done
rm -rf "$tmp"
echo "icons written"

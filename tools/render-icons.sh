#!/usr/bin/env bash
# Renders the PNG icons from tools/icon.svg, which tools/make_icon.py writes.
# Needs rsvg-convert (librsvg) and ImageMagick 7 (`magick`).
#
# tools/icon.svg is the square area a launcher shows. Launchers before
# Android 8 show the PNG as it is, so ic_launcher.png gets rounded corners
# (about 18%, close to the adaptive icon's rounded square) and
# ic_launcher_round.png gets a circle. Google Play takes the square icon at
# 512 px and rounds it itself.
set -euo pipefail
cd "$(dirname "$0")/.."

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

render() {  # density size
  local density=$1 size=$2 r
  local dir="app/src/main/res/mipmap-$density"
  r=$(python3 -c "print(round($size * 0.18))")
  rsvg-convert -w "$size" -h "$size" tools/icon.svg -o "$tmp/$density.png"
  magick "$tmp/$density.png" \
    \( -size "${size}x${size}" xc:none -fill white \
       -draw "roundrectangle 0,0,$((size - 1)),$((size - 1)),$r,$r" \) \
    -compose DstIn -composite "$dir/ic_launcher.png"
  magick "$tmp/$density.png" \
    \( -size "${size}x${size}" xc:none -fill white \
       -draw "circle $((size / 2)),$((size / 2)) $((size / 2)),0" \) \
    -compose DstIn -composite "$dir/ic_launcher_round.png"
  echo "rendered $dir ($size px)"
}

render mdpi 48
render hdpi 72
render xhdpi 96
render xxhdpi 144
render xxxhdpi 192

rsvg-convert -w 512 -h 512 tools/icon.svg -o tools/play-store-icon-512.png
echo "rendered tools/play-store-icon-512.png"

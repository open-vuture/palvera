#!/usr/bin/env bash
# Usage: ./tools/frame-screenshot.sh <screenshot.png> <output.png>
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "usage: $0 <screenshot.png> <output.png>" >&2
  exit 2
fi
if [[ ! -f "$1" ]]; then
  echo "screenshot not found: $1" >&2
  exit 1
fi

browser="$(command -v chromium || command -v google-chrome-stable || command -v google-chrome || true)"
if [[ -z "$browser" ]]; then
  echo "needs chromium or google-chrome on PATH" >&2
  exit 1
fi
if ! command -v magick >/dev/null; then
  echo "needs ImageMagick (magick) on PATH" >&2
  exit 1
fi

repo_root="$(cd "$(dirname "$0")/.." && pwd)"
frame="$repo_root/assets/dev/phone-frame/frame.html"
shot="$(realpath "$1")"
output="$(realpath -m "$2")"

# The frame's screen is 9:20 and crops anything else, so refuse other shapes.
read -r shot_width shot_height < <(magick identify -format '%w %h\n' "$shot")
if (( shot_width * 20 != shot_height * 9 )); then
  echo "screenshot is ${shot_width}x${shot_height}, frame B needs 9:20 (e.g. 1080x2400): $shot" >&2
  exit 1
fi

# Encoded twice: as a file URL, then as a query value that URLSearchParams decodes once.
frame_url="file://$(python3 -I -c 'import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))' "$frame")"
shot_url="$(python3 -I -c 'import sys, urllib.parse as u; print(u.quote("file://" + u.quote(sys.argv[1]), safe=""))' "$shot")"

work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT

# Page about 802 x 1462 at --screen 540px; the window leaves margin and the PNG is trimmed.
if ! "$browser" --headless --disable-gpu --hide-scrollbars \
    --default-background-color=00000000 --force-device-scale-factor=2 \
    --window-size=860,1520 \
    --screenshot="$work_dir/raw.png" \
    "$frame_url?shot=$shot_url" >"$work_dir/browser.log" 2>&1 \
  || [[ ! -s "$work_dir/raw.png" ]]; then
  echo "$browser produced no screenshot for $shot; its log:" >&2
  cat "$work_dir/browser.log" >&2
  exit 1
fi

# frame.html sets data-shot="failed" on the body when the image does not load; it paints red then.
if [[ "$(magick "$work_dir/raw.png" -crop 1x1+40+40 -format '%[fx:r>0.9 && g<0.1 && b<0.1]' info:)" == 1 ]]; then
  echo "the frame could not load the screenshot: $shot" >&2
  exit 1
fi

magick "$work_dir/raw.png" -trim +repage "$output"
echo "$output"

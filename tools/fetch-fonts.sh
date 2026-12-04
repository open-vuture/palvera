#!/usr/bin/env bash
# Fetches, pins and subsets the bundled OFL fonts reproducibly; needs python-fonttools.
set -euo pipefail

cd "$(dirname "$0")/.."

# Fixed date, or fontTools stamps the build time and output changes per run.
export SOURCE_DATE_EPOCH=1764201600

FONT_DIR="app/src/main/res/font"
LICENCE_DIR="app/src/main/assets/licences"
UPSTREAM="https://raw.githubusercontent.com/google/fonts/main/ofl"

# Latin-1 plus date punctuation: what a clock and month/weekday names need.
UNICODES="U+0020-007E,U+00A0-00FF,U+2013,U+2014,U+2018,U+2019,U+201C,U+201D,U+2026,U+00B7,U+2022"
# Text faces also set names and labels: adds Latin Extended-A and common signs.
TEXT_UNICODES="$UNICODES,U+0100-017F,U+201A,U+201E,U+2039,U+203A,U+20AC,U+2122"

# name:upstream-directory:source-file:axis-values:output[:mode] (mode: verbatim or text)
FONTS=(
  "Bagel Fat One:bagelfatone:BagelFatOne-Regular.ttf::bagel_fat_one.ttf"
  "Space Mono:spacemono:SpaceMono-Regular.ttf::space_mono.ttf"
  "Fraunces:fraunces:Fraunces[SOFT,WONK,opsz,wght].ttf:wght=600 opsz=72 SOFT=100 WONK=0:fraunces.ttf"
  "Syne:syne:Syne[wght].ttf:wght=700:syne.ttf"
  "Comfortaa:comfortaa:Comfortaa[wght].ttf::comfortaa.ttf:verbatim"
  "Federo:federo:Federo-Regular.ttf::federo.ttf:verbatim"
  "Barlow:barlow:Barlow-Regular.ttf::barlow.ttf:text"
)

command -v pyftsubset >/dev/null || { echo "pyftsubset not found: pacman -S python-fonttools" >&2; exit 1; }

mkdir -p "$FONT_DIR" "$LICENCE_DIR"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

for entry in "${FONTS[@]}"; do
  IFS=':' read -r name dir source axes output mode <<<"$entry"

  echo "== $name"
  # Brackets percent-encoded, or curl reads them as its globbing syntax.
  encoded="${source//\[/%5B}"
  encoded="${encoded//\]/%5D}"

  curl -sfL --retry 3 -o "$work/raw.ttf" "$UPSTREAM/$dir/$encoded" \
    || { echo "  cannot fetch $source" >&2; exit 1; }
  curl -sfL --retry 3 -o "$LICENCE_DIR/OFL-$dir.txt" "$UPSTREAM/$dir/OFL.txt" \
    || { echo "  cannot fetch the licence for $name" >&2; exit 1; }

  case "$mode" in
    "" | text) ;;
    verbatim)
      [[ -z "$axes" ]] \
        || { echo "  $name: a verbatim face cannot pin axes ($axes)" >&2; exit 1; } ;;
    *) echo "  $name: unknown mode '$mode'" >&2; exit 1 ;;
  esac
  # Every OFL defines the term in its body; a reservation is only in the copyright lines above it.
  copyright_lines="$(sed '/This Font Software is licensed/q' "$LICENCE_DIR/OFL-$dir.txt")"
  if [[ "$mode" != verbatim ]] && grep -q "Reserved Font Name" <<<"$copyright_lines"; then
    echo "  $name reserves its name; subsetting would need a rename. Mark it verbatim." >&2
    exit 1
  fi

  if [[ "$mode" == "verbatim" ]]; then
    cp "$work/raw.ttf" "$FONT_DIR/$output"
    printf '   %-22s %6s bytes, as published\n' "$output" "$(stat -c%s "$FONT_DIR/$output")"
    continue
  fi

  # One style per family, so every variable axis is pinned here, not at runtime.
  if [[ -n "$axes" ]]; then
    # shellcheck disable=SC2086 # one argument per axis
    fonttools varLib.instancer -q --update-name-table -o "$work/static.ttf" "$work/raw.ttf" $axes
  else
    cp "$work/raw.ttf" "$work/static.ttf"
  fi

  # Name IDs 0, 13, 14 kept: OFL's machine-readable licence condition.
  pyftsubset "$work/static.ttf" \
    --unicodes="$([[ "$mode" == text ]] && echo "$TEXT_UNICODES" || echo "$UNICODES")" \
    --name-IDs='0,1,2,3,4,5,6,13,14' \
    --drop-tables+=DSIG,MVAR,STAT \
    --output-file="$FONT_DIR/$output"

  printf '   %-22s %6s bytes -> %6s bytes\n' \
    "$output" "$(stat -c%s "$work/raw.ttf")" "$(stat -c%s "$FONT_DIR/$output")"
done

echo
echo "total in $FONT_DIR: $(du -sh --apparent-size "$FONT_DIR" | cut -f1)"

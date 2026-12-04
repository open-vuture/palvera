#!/usr/bin/env bash
# Builds the Palicons pack (glyphs.tsv, appfilter.tsv) in app/src/main/assets/palicons/ from Lawnicons.
set -euo pipefail

cd "$(dirname "$0")/.."

VERSION="2.19.0"
SHA256="128f7b438d181421562d7fa215b7d4077045dafca0e5974963c8c676db7fb217"
URL="https://github.com/LawnchairLauncher/lawnicons/archive/refs/tags/v${VERSION}.tar.gz"
OUT_DIR="app/src/main/assets/palicons"
LICENCE="app/src/main/assets/licences/APACHE-lawnicons.txt"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

curl -fsSL -o "$work/lawnicons.tgz" "$URL"
actual="$(sha256sum "$work/lawnicons.tgz")"
if [[ "${actual%% *}" != "$SHA256" ]]; then
  echo "checksum mismatch for $URL: ${actual%% *}" >&2
  exit 1
fi
mkdir "$work/x"
tar -xzf "$work/lawnicons.tgz" -C "$work/x"
source_dir="$work/x/lawnicons-${VERSION}"

mkdir -p "$OUT_DIR"
python3 -I - "$source_dir" "$OUT_DIR" <<'PY'
import os, re, sys
source, target = sys.argv[1], sys.argv[2]

DROPPED = re.compile(r'\s(?:xmlns(?::\w+)?|xml:space|stroke-linecap|stroke-linejoin|id)="[^"]*"')

glyphs = {}
for file in sorted(os.listdir(os.path.join(source, "svgs"))):
    if not file.endswith(".svg"):
        continue
    text = open(os.path.join(source, "svgs", file), encoding="utf-8").read()
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    text = re.sub(r"<\?xml.*?\?>", "", text, flags=re.S)
    text = DROPPED.sub("", text)
    text = re.sub(r">\s+<", "><", re.sub(r"\s+", " ", text)).strip()
    if "\t" in text:
        raise SystemExit(f"{file} contains a tab after cleaning")
    glyphs[file[:-4]] = text

with open(os.path.join(target, "glyphs.tsv"), "w", encoding="utf-8", newline="\n") as out:
    for name, svg in glyphs.items():
        out.write(f"{name}\t{svg}\n")

mapped, missing = {}, set()
appfilter = open(os.path.join(source, "app", "assets", "appfilter.xml"), encoding="utf-8").read()
for match in re.finditer(r'<item\s+component="ComponentInfo\{([^}/]+)/([^}]+)\}"\s+drawable="([^"]+)"', appfilter):
    package, activity, drawable = match.groups()
    if activity.startswith("."):
        activity = package + activity
    if drawable not in glyphs:
        missing.add(drawable)
        continue
    mapped.setdefault(f"{package}/{activity}", drawable)

# Dynamic calendars get the static calendar glyph rather than falling back to their colour icon.
for match in re.finditer(r'<calendar\s+component="ComponentInfo\{([^}/]+)/([^}]+)\}"', appfilter):
    package, activity = match.groups()
    if activity.startswith("."):
        activity = package + activity
    static = "google_calendar" if package == "com.google.android.calendar" else "calendar"
    mapped.setdefault(f"{package}/{activity}", static)

with open(os.path.join(target, "appfilter.tsv"), "w", encoding="utf-8", newline="\n") as out:
    for component in sorted(mapped):
        out.write(f"{component}\t{mapped[component]}\n")

print(f"{len(glyphs)} glyphs, {len(mapped)} components -> {target}")
if missing:
    print(f"{len(missing)} appfilter drawables have no SVG, skipped: {sorted(missing)[:5]}")
PY

{
  echo "Lawnicons ${VERSION} (https://github.com/LawnchairLauncher/lawnicons), bundled as Palvera's"
  echo "built-in icon pack \"Palicons\". Lawnicons ships no NOTICE file."
  echo
  echo "Changes made to the SVG files: all of them are merged into one file, glyphs.tsv, one line"
  echo "each; whitespace is collapsed; comments, the XML declaration and the xmlns, xml:space, id,"
  echo "stroke-linecap and stroke-linejoin attributes are removed. The glyphs are recoloured when"
  echo "they are drawn. The appfilter is reduced to component and drawable name (appfilter.tsv),"
  echo "with the dynamic calendar entries pointed at a static calendar glyph."
  echo
  cat "$source_dir/LICENSE"
} > "$LICENCE"

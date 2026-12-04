#!/usr/bin/env bash
# Builds app/src/main/assets/lucide/icons.tsv from a pinned lucide-static release.
set -euo pipefail

cd "$(dirname "$0")/.."

VERSION="1.61.0"
SHA256="62773cd2ee411ad2e37c1973d1e4c4b49f9a6c57da6b5d5d0abca08756ba75f1"
URL="https://registry.npmjs.org/lucide-static/-/lucide-static-${VERSION}.tgz"
OUT_DIR="app/src/main/assets/lucide"
LICENCE="app/src/main/assets/licences/ISC-lucide.txt"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

curl -fsSL -o "$work/lucide.tgz" "$URL"
actual="$(sha256sum "$work/lucide.tgz")"
if [[ "${actual%% *}" != "$SHA256" ]]; then
  echo "checksum mismatch for $URL: ${actual%% *}" >&2
  exit 1
fi
mkdir "$work/x"
tar -xzf "$work/lucide.tgz" -C "$work/x"

mkdir -p "$OUT_DIR"
python3 -I - "$work/x/package" "$OUT_DIR/icons.tsv" <<'PY'
import json, os, re, sys
package, target = sys.argv[1], sys.argv[2]
tags = json.load(open(os.path.join(package, "tags.json"), encoding="utf-8"))
lines = []
for file in sorted(os.listdir(os.path.join(package, "icons"))):
    if not file.endswith(".svg"):
        continue
    name = file[:-4]
    text = open(os.path.join(package, "icons", file), encoding="utf-8").read()
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    inner = re.search(r"<svg[^>]*>(.*)</svg>", text, re.S).group(1)
    inner = re.sub(r"\s+", " ", inner).strip()
    terms = ",".join(t.replace("\t", " ").replace(",", " ") for t in tags.get(name, []))
    lines.append(f"{name}\t{terms}\t{inner}")
open(target, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
print(f"{len(lines)} icons -> {target}")
PY

{
  echo "lucide-static ${VERSION} (https://lucide.dev), used for the corner button's glyph picker."
  echo
  cat "$work/x/package/LICENSE"
} > "$LICENCE"

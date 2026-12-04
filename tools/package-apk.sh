#!/usr/bin/env bash
# Usage: ./tools/package-apk.sh [--debug]  (release default; needs .secrets/release.properties)
set -euo pipefail

cd "$(dirname "$0")/.."

if [[ -z "${JAVA_HOME:-}" ]] || ! "${JAVA_HOME}/bin/java" -version 2>&1 | grep -qE '"(17|21)\.'; then
  for candidate in "$HOME/.local/jdk" /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-17-openjdk; do
    [[ -x "$candidate/bin/java" ]] && export JAVA_HOME="$candidate" && break
  done
fi
[[ -n "${JAVA_HOME:-}" ]] || { echo "No JDK 17 or 21 found. sudo pacman -S jdk21-openjdk" >&2; exit 1; }

variant=release
[[ "${1:-}" == "--debug" ]] && variant=debug

version=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
[[ -n "$version" ]] || { echo "Cannot read versionName from app/build.gradle.kts" >&2; exit 1; }

application_id=$(grep -oP 'applicationId = "\K[^"]+' app/build.gradle.kts)

if [[ "$variant" == "release" ]]; then
  ./gradlew --quiet assembleRelease
  source_apk=app/build/outputs/apk/release/app-release.apk
else
  ./gradlew --quiet assembleDebug
  source_apk=app/build/outputs/apk/debug/app-debug.apk
  application_id="${application_id}.debug"
fi

mkdir -p dist
target="dist/palvera-${version}-${variant}.apk"
cp "$source_apk" "$target"

echo "$target"
echo "  size:    $(du -h "$target" | cut -f1)"
echo "  package: $application_id"
echo "  sha256:  $(sha256sum "$target" | cut -d' ' -f1)"
echo
echo "On the phone: allow installs from whichever app you shared it with, open the file,"
echo "then Settings > Apps > Default apps > Home app to switch to Palvera."

#!/usr/bin/env bash
# Usage: ./tools/package-apk.sh [--debug]  (release default; needs .secrets/release.properties; also packs the F-Droid APK)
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
  ./gradlew --quiet assembleGithubRelease assembleFdroidRelease
  source_apk=app/build/outputs/apk/github/release/app-github-release.apk
else
  ./gradlew --quiet assembleGithubDebug
  source_apk=app/build/outputs/apk/github/debug/app-github-debug.apk
  application_id="${application_id}.debug"
fi

# A test build asks another server for updates; its own name keeps it from ever being published as the release APK.
source_flag="${ORG_GRADLE_PROJECT_palveraUpdateSource:-github}"
suffix="$variant"
[[ "$source_flag" == "test" ]] && suffix="${variant}-test"

mkdir -p dist
target="dist/palvera-${version}-${suffix}.apk"
cp "$source_apk" "$target"
# The update check reads this beside the APK where the release server publishes no digest of its own.
(cd dist && sha256sum "$(basename "$target")" > "$(basename "$target").sha256")

# The F-Droid build, signed with the same key: F-Droid rebuilds it and publishes this very file (docs/fdroid.md).
if [[ "$suffix" == "release" ]]; then
  fdroid_target="dist/palvera-${version}-fdroid.apk"
  cp app/build/outputs/apk/fdroid/release/app-fdroid-release.apk "$fdroid_target"
  echo "$fdroid_target"
fi

echo "$target"
echo "  size:    $(du -h "$target" | cut -f1)"
echo "  package: $application_id"
echo "  sha256:  $(sha256sum "$target" | cut -d' ' -f1)"
echo
echo "On the phone: allow installs from whichever app you shared it with, open the file,"
echo "then Settings > Apps > Default apps > Home app to switch to Palvera."

# F-Droid build

Palvera is built in two flavours from the same source and with the same application id.

| | `github` (default) | `fdroid` |
|---|---|---|
| Where it goes | GitHub releases, the website, Obtainium | the F-Droid repository |
| Update check, download and install of new versions | yes, switch in Settings, About | none: F-Droid brings the updates |
| `REQUEST_INSTALL_PACKAGES` and `UpdateInstallReceiver` | in the manifest | removed in `app/src/fdroid/AndroidManifest.xml` |
| Release signature | the project's key, required | the project's key; built without one on F-Droid's server |

`BuildConfig.HAS_UPDATE_CHECK` tells the two apart; R8 drops the unused update code from the
`fdroid` release.

## One key for both

Both APKs carry the project's key, so either installs over the other and keeps the settings, as long
as the version is the same or newer. That works because F-Droid does not sign its own build: it
rebuilds the `fdroid` flavour from the public tag, compares it with `palvera-<version>-fdroid.reference`
from the GitHub release, and publishes that file only if everything but the signature is identical.

The reference file is an ordinary APK; its name does not end in `.apk` on purpose. Obtainium lists
every `.apk` of a release and remembers the position of the one it installed, so a second one would
have handed its users the F-Droid build. The release therefore shows one APK to people.

What keeps the build reproducible (`app/build.gradle.kts`):

- `vcsInfo.include = false`: the commit id differs between the development and the public repo.
- `keepDebugSymbols`: native libraries are never stripped, with or without an NDK installed.
- `dependenciesInfo` is off: that block is encrypted and different in every build.
- `signingConfigs.findByName`: F-Droid's server removes the `signingConfigs` block before it builds.

A version whose build differs is not published on F-Droid until that is fixed. Never replace the
`-fdroid.reference` of a published release, and never move its tag.

## Build it

```sh
./tools/package-apk.sh                                      # both signed APKs, needs the key
JAVA_HOME=<a JDK 17 or 21> ./gradlew assembleFdroidRelease  # F-Droid only, unsigned without the key
```

## What F-Droid reads

- `packaging/fdroid/com.openvuture.palvera.yml`: the build recipe, handed in as a merge request to
  [fdroiddata](https://gitlab.com/fdroid/fdroiddata). F-Droid keeps its own copy from then on.
- `fastlane/metadata/android/en-US/`: name, descriptions, icon, screenshots, and one
  `changelogs/<versionCode>.txt` per release, at most 500 characters.

New versions are found by their tag (`v0.6.3`), so a published tag must never be moved.

## Open before the first submission

- 0.6.3 (versionCode 69), the first release under AGPL-3.0, has to be public first; the recipe names it.
- F-Droid's inclusion policy asks for six months of public development unless the app has proven
  users. The first public release was 2026-12-04, so the submission names the downloads and issues.
- Whether F-Droid accepts LiteRT's prebuilt native library and the bundled model
  ([dependencies.md](dependencies.md)) is decided in its review.

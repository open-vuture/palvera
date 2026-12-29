# Releasing

How Palvera's versions are numbered and named. The steps of a release (verify, changelog, tag,
upload) follow the release skill; this page holds the rules that are Palvera's own.

## Numbers

`MAJOR.MINOR.PATCH`, decided by the user on 2026-12-02.

| Part | Goes up when | Example |
|---|---|---|
| Major | An update asks something of the user or takes something away: settings, widgets or the home screen cannot be carried over, the minimum Android version rises, or the app is rebuilt so that one has to find one's way again | `1.x` → `2.0.0` |
| Minor | A step the user notices straight away: a whole area rebuilt or a new one of that weight (gestures reworked from the ground up, for example), or settings that are reset. The rule of thumb: you would tell someone about it as a new version | `0.6.3` → `0.7.0` |
| Patch | Every other test release: fixes, polish, small options, reworded text, and additions inside an existing area such as a new widget or a new menu (decided 2026-12-10: the update check ships as a patch) | `0.6.0` → `0.6.1` |

- Patch falls back to 0 when minor goes up, minor when major goes up.
- A major step is never marketing and never "a lot was added". With clean migrations Palvera can
  stay at 1.x for years.
- `versionCode` counts on by one with every build that is released and never resets, whatever
  the version name does; Android and Obtainium refuse an update with a lower code.

## Test builds

Decided by the user on 2026-12-16. A test build for the phone is named after the release it leads
to, as a SemVer pre-release: `0.6.2-preview.1`, `0.6.2-preview.2`, and so on, then `0.6.2` itself.
A preview sorts below its release, so the name alone says which release is coming. Its tag is
`v0.6.2-preview.1` in the development repository; `versionCode` counts on as for every build.
Earlier test builds carried a topic instead (`0.6.4-slideshow`) and ran ahead of the release.

## Schedule

Decided by the user on 2026-12-14. The next public release goes out on Friday 2026-12-18; from
then on a new version ships every second Friday (2027-01-01, 2027-01-15, and so on). Fixes and
features that are not checked on the phone by then wait for the next date.

## Beta and 1.0

- `0.5.x` is the last private round, for the changes still planned before the public beta.
- `0.6.0` is the first public release, a beta.
- The beta stays at `0.x` through the feedback rounds. Only after them does Palvera go to
  `1.0.0`. This is Palvera's exception to the general rule that publishing starts at 1.0.

## Release names

Every minor step from 0.6 on carries a flower name, in alphabetical order, so the name alone tells
which release is newer. Patches keep the name: 0.6.3 is still Azalea. 0.5 has none.

| Version | Name |
|---|---|
| 0.6 | Azalea |

The next one starts with B. The names are English, like everything else in the release notes.

The name goes into `RELEASE_NAME` in `app/build.gradle.kts`, next to `versionName`, and into the
release title and the CHANGELOG heading (`## 0.6.0 Azalea — <date>`). Settings, About shows it
after the version number; with a blank name it shows the number alone.

## The public repo

Everything public lives in one GitHub repo, `open-vuture/palvera`: the source of each public release
(the private development files filtered out), its page, a downloads page and the releases with
their APK. The page, the downloads page and their pictures are kept in `release-repo/` and laid
over the root when the repo is built, so the developer README stays here. The public repo is built
and kept in a private place first and looked at there; once it is right, it goes to GitHub as it
stands, with its tags and releases.

The changelog is written once, in `CHANGELOG.md`. Its section for a version becomes the release
notes of the public repo's release, which GitHub receives unchanged; the website reads them from
GitHub's releases, and the app's update note links to that changelog page
(`openvuture.com/en/projects/palvera/changelog/`).

Each release adds one row to `release-repo/DOWNLOADS.md`, newest on top, with a card picture
rendered by `assets/dev/readme/downloads.cjs` (run from `release-repo/`, entry added to its
`RELEASES`). The link names the asset the release uploads: `palvera-<version>.apk`. The release also carries
`palvera-<version>-fdroid.reference`, the APK F-Droid compares its own build with ([fdroid.md](fdroid.md)).

For F-Droid each release also gets `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`,
at most 500 characters, committed before the tag ([fdroid.md](fdroid.md)).

## Two APKs, one signature

Decided by the user on 2026-12-29: anyone can switch between the GitHub and the F-Droid version in
both directions and keep the settings. Therefore, for every release:

- Both APKs come from the same tag, carry the same key, version and `versionCode`, and are attached
  to the same GitHub release, the F-Droid one as `-fdroid.reference` so that people see one APK.
- Before anything goes public, the tag is rebuilt in F-Droid's own build image and has to match the
  F-Droid APK byte for byte. The publishing step refuses a release that has not passed.
- A public tag never moves and a published APK is never replaced. A mistake gets a new version.
- The signing key and the application id never change.

How it works and what keeps the build reproducible: [fdroid.md](fdroid.md).

## What a release build hides

A release APK is signed and shrunk by R8, never encrypted; Android has to read the code. R8
renames classes and members, and `app/proguard-rules.pro` adds `-repackageclasses ''` on top,
which flattens every renamed class into one package, so the source tree is not visible.
Log calls are deliberately not stripped: the opt-in turn trace (`setprop log.tag.PalveraTurnTrace
DEBUG`, `logcat -s PalveraTurnTrace PalveraTurn`, see docs/debug/) runs on release builds on
the Pixel and needs `Log.d` and `Log.i`. Log messages therefore stay readable in the APK.
Comments never reach the APK. Keep secrets such as API keys out of the app entirely: anything
inside the APK can be extracted.

The R8 mapping for a release sits in `app/build/outputs/mapping/githubRelease/mapping.txt` and is
needed to read a stack trace from that build.

## Licence of the public repo

Palvera is licensed under AGPL-3.0-only with the additional terms in `ADDITIONAL-TERMS.md` (name and
logo stay reserved), decided on 2026-12-29. It applies from the first release after 0.6.2; the
releases up to 0.6.2 went out under the terms of use they carry.
`LICENSE`, `ADDITIONAL-TERMS.md` and `NOTICE` go into the public repo with every release.

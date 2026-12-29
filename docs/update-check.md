# Update check

Palvera is installed from an APK (GitHub release, the website's download page, or Obtainium). An APK
installed by hand has no store behind it, so without a check its user never learns that a new
version is out.

The F-Droid build has none of this ([fdroid.md](fdroid.md)): F-Droid brings its updates.

## What it does

- On every return to the home screen and when the first start or the note after an update
  closes, never before the first start is through (nothing goes out before the user has seen
  Palvera), and at most once every 6 hours, `UpdateController` asks
  `https://api.github.com/repos/open-vuture/palvera/releases/latest` for the newest release
  (`launcher/update/ReleaseCheck.kt`). `releases/latest` leaves out drafts and pre-releases.
- The tag (for example `v0.6.2`) is compared with the installed `versionName` number by number; a suffix such as
  `-debug` is ignored, an unreadable version is never newer.
- A newer version shows the card "A new version is out" (`ui/onboarding/UpdateAvailableNote.kt`,
  the same card as the note after an update). It shows only on the bare home screen, never over the
  first start, settings or the drawer. Back counts as Later.
  - **Later**: this version is not announced again; the next one is.
  - **Download**: Palvera fetches the release's APK itself (see below). A release without an APK
    or without a published SHA-256 opens `https://openvuture.com/en/projects/palvera/download/` instead and counts as Later.
- Where the system denies Palvera the network (a revoked permission or a firewall rule), every check fails as "not reachable";
  the first start's Network card and the note after an update ask for it (docs/first-start.md).
- After an update that came another way (Obtainium, an APK by hand) the check is due at once:
  the store keeps the installed version of the last check, and the stored answer may name the
  version now running.
- A failed check (offline, GitHub refusing) also waits 6 hours, so a phone without network does not
  ask on every return home. A clock set back makes the check due at once.
- The request carries the User-Agent `Palvera` instead of Android's default, which names the phone
  model and build.

## Download and install

`launcher/update/UpdateInstaller.kt`, driven by `UpdateController.download()`:

1. The check stores the release's APK (`palvera-<version>.apk`, else the only `.apk` attached) and
   the SHA-256 GitHub publishes for it (`digest` of the asset).
2. Download writes to `cache/updates/` while the card's main button shows the percentage. Cancel
   (and Back) stops it and leaves the card at Download; the version is not dismissed. A wrong
   SHA-256 throws the file away.
3. The APK goes into a `PackageInstaller` session pinned to Palvera's own package name, so an APK
   of any other app fails instead of being installed beside it. Android shows its own dialog; the first time it
   first asks to allow Palvera as a source (`REQUEST_INSTALL_PACKAGES` in the manifest, granted by
   the user in system settings). Back from there, the card shows **Install**, which opens the dialog
   again.
4. Android installs the new version over the running one; settings and the home screen stay,
   because both builds are signed with the same key. Not tested yet with a real release over a
   release (first possible from 0.6.1 to the next version); the emulator run used a debug build.

`UpdateInstallReceiver` gets the session's answer. Android's dialog is opened by `HomeActivity`
while it is in front (a receiver may not start it from the background); left unanswered, Install
brings it back. Cancel in it returns the card to Install; a refused install
(another signature, no space) turns the card to "Android could not install it." with a button to
the download page. A failed download offers **Try again**. Old APKs in the cache are deleted once
per start when nothing newer is offered.

## About

While a newer version is known, **Settings, About** shows the row "New version available" with
its number under the version row. It stays after Later; tapping it closes the settings and brings
the card back.

## Test builds

`app/build.gradle.kts` reads the Gradle property `palveraUpdateSource`: `github` (default, every
public build) or `test`, which asks the server named in `palveraTestReleasesUrl` instead. That
property lives only in the local `~/.gradle/gradle.properties`, never in the repo. Build one with
`ORG_GRADLE_PROJECT_palveraUpdateSource=test ./tools/package-apk.sh`: it lands as
`dist/palvera-<version>-release-test.apk` with its `.sha256` beside it, for a server that publishes
no digest of its own. A test build is never published as a release.

## Setting

**Settings, About, Update check** (on by default). Its popout says what is asked and that GitHub sees
the IP address. Turned on again, it checks at once.

The state lives in its own `SharedPreferences` file `update_check` (`data/UpdateCheckStore.kt`), not
in the settings: a backup from another phone must not carry its check time or dismissed version.

## What it does not do

It never installs without the user: Android asks before every install, and nothing is fetched until
Download is tapped.

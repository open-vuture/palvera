# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.6.1] Azalea - 2026-12-11

From this version on, Palvera tells you itself when a new one is out. It also fixes the first
reports from the beta. Thank you for sending them.

### Added

- Palvera now tells you when a new version is out and installs it for you when you tap Download.
  About shows it too. Palvera asks GitHub every six hours; you can turn that off under About.
- If Palvera's network access is blocked, Palvera asks you to allow it, so updates can reach you.

### Fixed

- Tablets on Android 11 and older no longer get stuck in portrait after you turn on the live
  wallpaper, and the portrait and landscape wallpapers no longer keep swapping while you hold
  the tablet sideways.
- If your phone does not turn the screen, the wallpaper turns back once and then stays put,
  instead of trying again and again.
- Music players and other slim widgets no longer show up as an empty bar. One you already
  placed comes back fully when you make it a little taller.
- The outline transition now also plays on phones with navigation buttons, like many Samsung
  phones, once Palvera has prepared your pictures again after the update.
- While the live wallpaper is off, the outline transition says "Waiting" and shows a button to
  turn the live wallpaper on.

### Coming soon

- An app blocker: chosen apps ask first whether you really want to open them, or stay closed
  during the hours you set.
- Screen time, to see how long you spend in which apps.
- Apps on the home screen, in groups you put together yourself.
- More gestures and more ways to set them up.
- New menus, for example a drawer just for your favourite apps.

## [0.6.0] Azalea - 2026-12-04

The first public release of Palvera, a beta.

### What's in it

- Palvera finds the subject of your wallpaper and lays it over your widgets, on the phone itself.
- Portrait and landscape each have their own wallpaper, slideshow and home screen.
- Your pictures lie in a deck sorted by colour, and each card shows the whole home screen for it.
  Live wallpapers work too.
- Big widgets for the clock, weather, agenda, timer, next alarm, battery and a countdown, with seven
  fonts built in or one of your own.
- A corner button with your pinned apps, an alphabet strip at the edge, and an app drawer with
  search for apps, contacts and the web.
- Palicons, based on Lawnicons, coloured to match your wallpaper.
- Every gesture can open what you choose.

### Known issues

- The island is experimental. It is a first, rough version and not yet what it is meant to be.
- Palvera has been tested on a Google Pixel 8 Pro. Other devices, above all unusual formats, may
  still show rough edges. Please tell us through the feedback form or GitHub issues.

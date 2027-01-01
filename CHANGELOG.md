# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.6.4] Azalea - 2027-01-01

Palvera now has a chat, and three bugs from the F-Droid review are fixed. Thank you to the tester
who found them.

### Added

- Palvera has a chat on Matrix. Come by, ask questions, share your ideas and show us your home
  screen. You find it in Settings, About and on the support card after an update.

### Changed

- The card after an update is shorter and only links to what's new.
- The support card has larger, clearer buttons for the chat, the shop and Ko-fi.

### Fixed

- Palvera no longer crashes when dark mode switches while you rename an app or edit its tags.
- The agenda leaves out calendars you have switched off and events you have declined.
- Web search works without the Google app: if nothing on the phone handles it, DuckDuckGo opens in
  your browser.

## [0.6.3] Azalea - 2026-12-30

Palvera is now free software, and gets ready for F-Droid.

### Added

- Settings, About shows the license, a link to the source code and the copyright line.
- A build for F-Droid. It leaves out Palvera's own update check, because F-Droid brings the updates.
  Once Palvera is listed there, you can move between the two versions and keep your settings.

### Changed

- Palvera is licensed under AGPL-3.0: you may use, study, share and change it, and whoever passes on
  a changed version shares its source code too. The Palvera and OpenVuture names and logos stay
  reserved.

## [0.6.2] Azalea - 2026-12-20

Gestures can now run your phone, your wallpaper changes in many new ways, and the app list
learned a few things you asked for.

### Added

- A new gesture action, Random wallpaper: another picture of the kind you have up, brought in by
  one of your transitions.
- Gestures can switch the torch and set its brightness, change the volume, switch between ring
  and vibrate, play, pause and skip music, open alarms and timers, start a timer of the length
  you pick, and lock the screen.
- Double tap and drag: tap twice, keep your finger down and drag up, down, left or right. Volume
  and torch brightness follow your finger. You feel each tap, a firm pulse and one large ring show
  when you hold, and the drag clicks into place.
- Swipe in from any of the four corners, each with its own action. A bubble opens out of the
  corner and shows what the swipe will do.
- Changed your mind halfway through a swipe from a side or a corner? Push it back where it came
  from and nothing opens.
- Notification dots: a dot on an app's icon while it has a notification waiting.
- The app list can be sorted by name, newest first, or in your own order: Arrange apps opens the
  app list full screen, where you hold an app and drag it wherever you like. Your order is kept
  when you switch to another one.
- The list that opens from the alphabet strip has a setting for icon size and spacing, and it
  is bigger and roomier than before.
- Many new wallpaper transitions: Slide, Push, Zoom, Wipe, Flicker, Grow, Close in, Loading
  screen, special effects like Sponge, Contours, Dust and Tear, and ASCII effects like Decode,
  Type, Flap, Ripple and Crumble. You choose which ones play and how fast.
- Transitions have their own page. Tap an effect and it plays on your own wallpaper before you
  switch it on.
- Slideshow: "New picture when turned" brings a different picture every time you turn the phone.
- Shuffle now shows every picture once before any comes up again.

### Changed

- Gestures are sorted into sections, and the ones you have set carry a check mark.
- The slideshow has its own page, where you turn it on or off and choose how it changes. While it
  is off, its row on the Wallpaper page explains it and turns it on instead; the island's tile works
  the same way.
- The live wallpaper can be turned off in Settings: Palvera puts your current picture up as a
  normal wallpaper instead.
- The island is black like your phone's own, thinner, and has flat, quiet buttons for music.
  Opened, it spans the width of the screen. When something new arrives, a line in your accent
  colour runs around it.
- Over other apps and on the lock screen, the island rests as a thin ring around your camera.
  News comes out of it, and a tap opens it.
- On the home screen, the island shrinks into your camera while the status bar or the
  notification shade is out, so the clock and your notifications stay clear.
- A tap outside the opened island closes it and never reaches the app behind it.
- The island has pages: one for the player, one for a running timer or alarm, one for charging,
  and one for each app with a new notification. Swipe the island left or right to switch; dots
  under the opened island show where you are. The page you picked stays until you switch it, and
  something new runs a line around the island instead of taking over.
- Tap the camera is now Double tap the camera, and it also works on the island: tap twice where
  the camera is. Torch, music and the other phone controls work right over any app.
- Opened, the island's play button sits on your accent colour.
- Outline transitions come with the depth effect, so there is one switch less. Finding the
  subject again now sits in the depth effect's popout.
- After an update, Palvera asks whether you would like to support it.
- Turn on buttons are always in your accent colour, Turn off buttons always red with a cross.
- The slideshow changes the picture without a transition, so home is ready at once. Pictures you
  pick yourself still play one.

### Fixed

- Wallpapers use less memory: pictures are read only as large as needed, and the live wallpaper
  frees what it holds for turns while it is hidden.
- The preview of a transition shows your wallpaper sooner instead of staying empty for a few
  seconds.
- Settings show on and off as a switch you can tell apart at a glance, and features still being
  worked on carry a small flask next to their name.
- A widget from another app that breaks no longer closes Palvera over and over; it shows a short
  notice instead, and you can remove it.
- Picking an icon from an icon pack no longer closes Palvera when you scroll far down the list.
- The island stays on your home screen while it is turned on, also when nothing is going on.
  Before, it could vanish there after Palvera came back, when nothing was playing, or when
  Android briefly refused it or cut off its notification access.
- The resting island has room for 100% instead of cutting it short.
- The island shows music only while the player's notification is there, so a paused app no
  longer leaves it behind.

### Coming soon

- A new home screen style with a dock, and app list spaces you swipe through.
- An app blocker: chosen apps ask first whether you really want to open them.
- Screen time, to see how long you spend in which apps.
- Apps on the home screen, in groups you put together yourself.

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

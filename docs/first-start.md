# First start

What Palvera shows the first time it runs, and once after every update. Code: `ui/onboarding/`
(flow, cards, tour), `FirstStartLaunchers.kt` (what it asks Android for), `data/FirstStartStore.kt`
(what has been shown). Look: `docs/style-guide.md`, "First start".

## What opens when

| Situation | Shown |
|---|---|
| Fresh install (`firstInstallTime == lastUpdateTime`), never ran | Setup, then the tour |
| Relaunched in the middle, also of a run started again from About (Android restarts a new home app after the role is granted) | The card that was showing, moved past a question Android has answered meanwhile |
| Updated from a build without a first start | The update note only: its user knows the launcher |
| Updated to a version whose note was not seen yet | The update note |
| Settings, About, "Start onboarding again" | The whole first start: Welcome, the questions not answered yet, the tour |

The state lives in its own `SharedPreferences` file (`first_start`), not in the settings: a backup
carried to a new phone, or a reset, must not decide whether that phone sees its first start.

## Setup

Welcome, then three choices, then one card per thing Android must allow, each with Not now. Skip setup on the
Welcome card leaves the choices and the questions out (theme, icons and side keep their
defaults) and goes straight to the tour. A question is sent once: a
second tap while Android is asking does nothing, and an answer that arrives for a card the flow has
already left (the process was restarted meanwhile) moves nothing. A question already answered
(Palvera already holds the home role, the live wallpaper is already Palvera's, contacts already
allowed, notifications already allowed or not needed) is left out and not counted in "1 of 3".

| Card | What it asks |
|---|---|
| Light or dark | Theme: Auto, Light or Dark |
| Your app icons | Palicons (themed) or each app's own icon (no pack, themed icons off) |
| Menu button side | Hand: the corner button and the alphabet strip, left or right |
| Home screen | `RoleManager.ROLE_HOME` (Android 10+), else Android's home settings page |
| Wallpaper engine | Android's live wallpaper preview with Palvera's service chosen |
| Contacts | `READ_CONTACTS`; the answer also sets "Search contacts" |
| Notifications | `POST_NOTIFICATIONS` (Android 13+, left out below): the progress while pictures are prepared, and the timer's end |

The three choices are always shown and not counted in "1 of 3"; a pick is written on Next (only when it
changed), and Back, the card's or the system's, goes to the card before. Everything else is left to settings (user, 2026-12-02).

The island is not asked while it is experimental. There is no storage question: the wallpaper and
font library is app-internal since 0.4.18 (`docs/wallpaper-library.md`).

## Tour

Corner button (skipped while it is hidden), swipe up, hold to edit, the alphabet strip, gestures.
A tap on the lit corner button counts as Next. Skip tour and Done end the first start for good.

## Update note

"Palvera got an update" with the version and a thank-you, and
What's new, which opens the release page on GitHub. Closing it records the version as seen.

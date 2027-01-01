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
allowed, notifications already allowed or not needed, network not taken away) is left out and not counted in "1 of 3".

| Card | What it asks |
|---|---|
| Light or dark | Theme: Auto, Light or Dark |
| Your app icons | Palicons (themed) or each app's own icon (no pack, themed icons off) |
| Menu button side | Hand: the corner button and the alphabet strip, left or right |
| Home screen | `RoleManager.ROLE_HOME` (Android 10+), else Android's home settings page |
| Wallpaper engine | Android's live wallpaper preview with Palvera's service chosen |
| Contacts | `READ_CONTACTS`; the answer also sets "Search contacts" |
| Notifications | `POST_NOTIFICATIONS` (Android 13+, left out below): the progress while pictures are prepared, and the timer's end |
| Network | Only where the system denies Palvera the network (`launcher/NetworkAccess.kt`): a revoked `INTERNET` (GrapheneOS's Network toggle) or a firewall rule against Palvera. GrapheneOS answers `checkSelfPermission` with granted even when the toggle is off, so Palvera reads the `REQUESTED_PERMISSION_GRANTED` flag of its own package info (verified on a Pixel 8 Pro with GrapheneOS: 3 with the toggle on, 1 with it off). A firewall rule leaves the permission alone; Android reports the app's own active network as `BLOCKED` instead. Verified on the API 35 emulator with the OEM deny chain (`cmd connectivity set-package-networking-enabled false`); the per-app switches of Samsung, Xiaomi and others are not verified on a device and may use another mechanism. A firewall rule is only noticed while a network is connected, and not when it covers only the transport not in use. An always-on VPN that blocks traffic while it is down reports `BLOCKED` too, so the text names a firewall or VPN app beside Palvera's page. Facts are read once the activity is resumed, so background limits (data saver, standby) do not count. Open settings goes to Palvera's app page, since no dialog exists for it. Without it neither the update check nor the weather reaches the internet |

The three choices are always shown and not counted in "1 of 3"; a pick is written on Next (only when it
changed), and Back, the card's or the system's, goes to the card before. Everything else is left to settings (user, 2026-12-02).

The island is not asked while it is experimental. There is no storage question: the wallpaper and
font library is app-internal since 0.4.18 (`docs/wallpaper-library.md`).

## Tour

Corner button (skipped while it is hidden), swipe up, hold to edit, the alphabet strip, gestures.
A tap on the lit corner button counts as Next. Skip tour and Done end the first start for good.

## Update note

"Palvera got an update" with the version and a thank-you. One button: What's new (page icon, the
changelog page on openvuture.com), which leaves the card open behind the page. A square X in the
card's top corner leads on to the support note; the version counts as seen once that one is closed.
Nothing else is asked here: support and the chat have the next card (user, 2027-01-01).

## Support note

When the update note closes, "Palvera is built for the people" follows: Palvera is free and without
ads, only possible with support on Ko-fi or in the shop, and there is a chat. Join the chat (speech
bubble, Palvera's Matrix room, `CHAT_URL`) leads, large and in the accent; Shop (the OpenVuture
shop) and Support (coffee cup, Ko-fi) stand side by side under it in the ink colour. On a phone held
sideways all three share one row. When the labels do not fit, they stack at full width (`EqualCells`
in `ui/components/Popout.kt`). The X counts ten seconds down before it closes the card; the buttons
work at once.

## Network note

Someone past the first start never sees the Network setup card. So when the support note closes
(any of its buttons) and the system denies Palvera the network (as for the Network card), one
more card follows: "Allow network access", saying that from now on Palvera can tell about new
versions and needs the network for that, with Not now and Open settings (Palvera's app page). It
is shown after every update while the network stays denied and the update check is on. It is not
saved as progress: if the process dies while a page these cards opened is in front, the
note waits for the next update.

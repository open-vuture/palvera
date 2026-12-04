# Shot list

Every image the README references, and how it was captured. A file listed here without a capture
command is a placeholder that still needs real artwork.

## Capture setup

Both reference AVDs, created from `system-images;android-35;google_apis;x86_64`:

```sh
avdmanager create avd -n palvera-phone  -k "system-images;android-35;google_apis;x86_64" -d pixel_8
avdmanager create avd -n palvera-tablet -k "system-images;android-35;google_apis;x86_64" -d pixel_tablet

emulator -avd palvera-phone  -port 5556 -no-snapshot-save -no-boot-anim -gpu swiftshader_indirect
emulator -avd palvera-tablet -port 5558 -no-snapshot-save -no-boot-anim -gpu swiftshader_indirect
```

Phone reports 411dp wide at 420dpi, tablet 1280dp at 320dpi. Same wallpaper on both, the emulator
default, so the set reads as one launcher rather than a collection.

```sh
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <serial> shell cmd package set-home-activity \
  com.openvuture.palvera.debug/com.openvuture.palvera.HomeActivity
adb -s <serial> exec-out screencap -p > docs/img/<name>.png
magick docs/img/<name>.png -resize x900 docs/img/<name>.png    # same height across the row
```

### Showcase AVD

Screenshots for the README and the website come from a third AVD, `palvera-showcase`, kept apart
from `palvera-phone` so test leftovers never reach a picture. Phone only for the first beta.

```sh
avdmanager create avd -n palvera-showcase -k "system-images;android-35;google_apis;x86_64" -d pixel_8
# config.ini: hw.ramSize = 4096M, disk.dataPartition.size = 12G
emulator -avd palvera-showcase -port 5560 -no-boot-anim -gpu swiftshader_indirect
adb -s emulator-5560 shell cmd uimode night yes
adb -s emulator-5560 shell pm disable-user --user 0 com.android.stk   # SIM toolkit, shows up in the drawer as "TMoble"
```

Its app drawer is filled from official sources only, so every app shown can be named: the Google
apps the image ships, Firefox (ftp.mozilla.org), Signal (updates.signal.org), Telegram
(telegram.org), WhatsApp (whatsapp.com), and from f-droid.org: VLC, Element, Nextcloud,
Wikipedia, Organic Maps, NewPipe, AntennaPod, Aegis, Thunderbird, DuckDuckGo, Proton VPN,
Jellyfin, Home Assistant, LocalSend, Termux, Tasks, Feeder, Joplin, KeePassDX. Install with
`adb install -r -g`. Apps sold only through the Play Store (Instagram and the like) are missing
because this image has no Play Store.

### Showcase wallpapers

The chosen set and its credits are in [docs/wallpapers.md](../wallpapers.md); the list the scripts
work from, with every crop box and colour, is `assets/dev/showcase-wallpapers/tools/showcase_set.py`.
Every file lands in a subfolder of `assets/dev/showcase-wallpapers/`, which git ignores. Needs
Pillow from the system Python (`python3 -I` skips user site-packages) and ffmpeg (with
`minterpolate`).

```sh
D=assets/dev/showcase-wallpapers
python3 -I $D/tools/make_still_set.py $D     # paintings -> flowers-src/, flowers-phone/p-*.jpg, l-*.jpg
python3 -I $D/tools/make_calm_loops.py $D    # soap films -> fluid-src/, calm-live/calm-*.mp4
```

They go onto `palvera-showcase` through the photo picker: Palvera keeps wallpapers only in
app-internal storage, so they are pushed into the shared Pictures folder and then added in
Settings, Wallpaper, Add (the sort dialog asks portrait or landscape for each). `adb push` keeps
the `p-`/`l-` prefix out of the names only if the target names are given, so push one by one:

```sh
A="adb -s emulator-5560"
$A shell mkdir -p /sdcard/Pictures/Showcase
for f in $D/flowers-phone/p-*.jpg $D/flowers-phone/l-*.jpg; do n=$(basename $f); $A push $f /sdcard/Pictures/Showcase/${n#?-}; done
$A push $D/calm-live/*.mp4 /sdcard/Pictures/Showcase/
# Lets the photo picker see the new files without a reboot.
$A shell content call --method scan_volume --uri content://media --arg external_primary
```

Not yet run since the `/Palvera` folder was dropped (2026-12-02); the old way pushed into
`/sdcard/Palvera/Wallpaper/...`, which Palvera no longer reads. Once the set is in, an export
(Settings, About Palvera) gives a backup archive that restores the whole set in one import.

The outline clip uses the portrait `heade-orchid-hummingbird`: Palvera's subject model traces the
whole orchid as one clean contour, which busier pictures do not give.

### Phone frame

README and website shots go into frame B, "bezel with metal rim" (chosen 2026-11-27). It is drawn
in CSS in `assets/dev/phone-frame/frame.html`, so there is no third-party artwork to credit.
`sample-home.jpg` beside it is only the preview shown when the page is opened without a shot.

```sh
./tools/frame-screenshot.sh docs/img/<name>-raw.png docs/img/<name>.png   # transparent PNG, ~1570x2890
```

Needs `chromium` (or Google Chrome) and ImageMagick. The output is twice the frame's CSS size,
so a 1080px capture keeps its full sharpness. The screenshot must be 9:20 (1080x2400); the
script refuses other shapes, a missing file and a picture the frame could not load.

### Two traps

**`adb install -r` silently drops the home-activity assignment.** The screenshot then shows the
Pixel Launcher, which looks close enough to a working launcher to slip past a quick glance. Re-run
`set-home-activity` after every install and confirm before capturing:

```sh
adb -s <serial> shell dumpsys window | grep -m1 mCurrentFocus    # must name palvera
```

**`connectedDebugAndroidTest` uninstalls the app** and takes the placed icons with it. Run the
instrumented tests before capturing, not between shots.

**The emulator's floating IME toolbar lands in the screenshot** whenever the soft keyboard has
been open, and neither ESC nor disabling every IME removes it. That is why there is no phone
search screenshot yet: every attempt carried the artefact.

## Branding

| File | What it shows | Status |
|---|---|---|
| `assets/icons/palvera_banner-black.png` | Logo (blossom + `PALVERA`) in night blue for light backgrounds, 1900x1000, transparent | Generated by `tools/icon/wordmark.py`, see `docs/app-icon.md`. |
| `assets/icons/palvera_banner-white.png` | Same logo in pale blue for dark backgrounds | Generated, same as above. |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | Launcher icon, forget-me-not blossom | Generated by `tools/icon/blossom.py`, see `docs/app-icon.md`. |

## Phone and tablet

| File | What it shows | Captured |
|---|---|---|
| `phone-home.png` | Phone home, three placed icons, scrimmed labels, search button | palvera-phone, after `am force-stop` to prove the layout persists |
| `phone-edit-mode.png` | Same screen in edit mode: icons carry the tinted cell that marks them draggable | palvera-phone, long press on empty space |
| `tablet-two-pane.png` | Both panes at once: search left with the full app list, home right with placed icons | palvera-tablet |

## The island

Captured on `palvera-phone` with `cutout.emulation.emu01`, which is a circle 27.6dp across centred
25dp from the top - within a dp of a Pixel 8 Pro's real hole, and the reason it is used rather than
`tall` (a 96dp notch, which makes the capsule collide with the system clock) or `hole` (positioned
at the left edge). The reference AVD has no cutout of its own, and a capsule wrapping a camera that
is not there shows nothing about the feature. The overlay is
switched on for the capture and off again afterwards; leaving it on changes every other shot.

```sh
adb -s <serial> shell cmd overlay enable com.android.internal.display.cutout.emulation.tall
# ... capture ...
adb -s <serial> shell cmd overlay disable com.android.internal.display.cutout.emulation.tall
```

The island has to be switched on, and both grants made, before it draws anything:

```sh
adb -s <serial> shell appops set com.openvuture.palvera SYSTEM_ALERT_WINDOW allow
adb -s <serial> shell cmd notification allow_listener \
  com.openvuture.palvera/com.openvuture.palvera.launcher.PalveraNotificationListener
```

Each state is driven rather than waited for, and cropped to the top 700px because a capsule 80dp
tall in a 2400px screenshot shows nothing at README size:

```sh
adb -s <serial> shell dumpsys battery set ac 1                      # resting: charging
adb -s <serial> shell dumpsys battery set level 67
adb -s <serial> shell cmd notification post -S bigtext -t 'Anna' isl 'Text'   # widened
adb -s <serial> shell input tap 540 170                             # opened
magick <name>.png -crop 1080x700+0+0 -resize 800 docs/img/<name>.png
```

| File | What it shows | Captured |
|---|---|---|
| `island-idle.png` | The resting capsule around the camera: a charging glyph on one side, the level on the other | Charger attached, past the widened window so it has settled |
| `island-compact.png` | Widened for an arriving notification: the app's own icon, the sender, the app's name | A posted notification, within its four seconds |
| `island-expanded.png` | Opened into a panel: the notification's title and its text, the capsule unchanged above it | **Stale.** Captured before the capsule's height became a constant, so it shows a pill half again too tall. Needs recapturing; the emulator died mid-round. |

## Still missing

| Group | Planned shots | Blocked on |
|---|---|---|
| Search | empty state, ranked app results, mixed results with contacts and settings | The IME artefact above, and contacts/files search does not exist yet |
| Home layout | widget placement, folder open, gesture hint | Widgets and folders do not exist yet |
| Icon packs | stock icons, third party pack applied, monochrome themed icons | Icon pack support does not exist yet |
| The island's player | the capsule and the panel with a real track | No app on either reference AVD will start a media session; the only sessions on them are the telecom and Bluetooth ghosts the source filters out. `IslandCapsuleTest` covers the drawing instead |

Each README feature group needs exactly three images, so a group stays out of the README until all
three exist.

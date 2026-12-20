# Wallpaper per orientation, and video

Every wallpaper belongs to one orientation, Portrait or Landscape, and is a still picture or a
video (`WallpaperEntry.orientation`, `.kind`). Each orientation has its own choice
(`WallpaperSettings.currentId` for portrait, kept under its old name, and `landscapeId`), its own
slideshow and its own home layout (layouts are per wallpaper already). Where the files live is in
[wallpaper-library.md](wallpaper-library.md).

## Adding

The photo picker takes pictures and videos. Each picked file is inspected (`WallpaperMedia`):
its shape suggests the orientation, its type the kind; the sort dialog then asks, with the
suggestion preselected, and the user may put any file into the other orientation. MP4 and WebM
are the only videos taken, as those are what the shelves hold.

## Putting it up

`WallpaperRotation.apply` decides what can go up now:

| Palvera live wallpaper | Entry | Home screen | Lock screen (for Both / Lock) |
|---|---|---|---|
| Not active | Picture of the current orientation | `setBitmap` | `setBitmap` |
| Not active | Picture of the other orientation | Chosen only; written on the next turn | `setBitmap` |
| Not active | Video | Refused, the user is told to turn the live wallpaper on | Refused |
| Active | Picture | Store only; the engine draws it | `setBitmap` |
| Active | Video | Store only; the engine plays it | Refused (a video plays on home only) |

**The lock screen shows the device's natural orientation's picture** (user, 2026-11-30): Android
keeps one lock-screen picture for every orientation, so a phone's lock screen always gets the
portrait choice, fitted to the portrait canvas, also when a landscape picture is set for "Home and
lock" or the phone is held sideways. A tablet made to be held sideways gets its landscape choice.
A lock screen that turns crops that one picture by the system's rule; showing each orientation's
own picture there would need Palvera's live wallpaper on the lock screen (Android 14 and up), not
built.

While the live wallpaper is up the home screen is never written with `setBitmap`: that would
replace it with a still. Turning the screen (`HomeActivity.onConfigurationChanged`, and every
`onStart`) writes the new orientation's choice without the live wallpaper, or only records which
entry is behind the widgets with it. An orientation without a choice leaves the wall as it is: the system's
picture as long as Palvera has not written one, otherwise the last picture Palvera put up (a
written bitmap cannot be taken back). The live wallpaper fits the other orientation's choice in.
The depth effect is off while a picture of the other orientation is up: its cutout belongs to
the other shape.

## New picture when turned

A slideshow switch (`WallpaperSettings.newOnTurn`, Settings > Wallpaper > Slideshow, alongside At
home or Timer). Right after every turn (`WallpaperController.onOrientationChanged` ->
`WallpaperRotation.pickForNextTurn`) the side the screen is *not* on gets a random picture from
its slideshow, never its current one and regardless of Shuffle (`pickedForNextTurn`). Random
means rounds, shared with Shuffle: every picture of a side comes up once before any repeats
(`shownPortrait` / `shownLandscape`), then the round starts over, never with the picture just up.
The pool is the side's own library in Palvera, stills and, with Include videos and Palvera's live
wallpaper, videos; each side draws from its own. It is only
recorded, not written, so the next turn already crosses to it: the live wallpaper reloads its turn
stills when that pair changes (`PalveraWallpaperService`), and without the live wallpaper the turn
writes it like any choice. The first turn after switching it on, and the first after a process
start, still shows the old choice: the first call only notes the orientation, since `onStart` calls
it on every visit home. Picked once per orientation change (`pickedAfter`): a static write
relaunches the activity, which reports the same turn again. Nothing is picked when either side has
no choice of its own (the arrived side shows the other's picture, which must not change under the
eye; a side without a choice is left to the wall as it is), and
`lastChangedAt` is left alone so the timer keeps its pace. The lock screen is not rewritten by a
turn; it takes the natural orientation's new choice at the next regular slideshow change.

## The live wallpaper

`launcher/live/PalveraWallpaperService` is an ordinary `WallpaperService` the user picks once in
the system's preview (Settings, Wallpaper, Live wallpaper). It reads the store and redraws on a
change or when its surface turns, in the same frame. Everything is drawn through OpenGL ES 2
(`WallpaperGl`): a surface a canvas has drawn on stays connected to the CPU, and a video decoder
could not attach to it afterwards. Pictures are fitted by `WallpaperSetter.render`, the same code
`setBitmap` uses, so the depth effect's cutout lines up either way. A video goes from `MediaPlayer`
into a `SurfaceTexture`, looping and muted, through the same crop window a picture of its shape
gets, and pauses while the wallpaper is not visible. Its first frame goes up as a still before the
player starts, so the surface is never empty: after the app process dies, Android can restart the
engine as hidden although the home screen shows it, and the player would not draw until the next
return home. The system's colours come from the entry's still (`onComputeColors`).

The depth effect skips videos; landscape pictures are cut out at the landscape canvas
(`WallpaperSetter.canvasFor`).

Memory: every fit reads the stored picture only as large as its crop needs at the entry's zoom,
plus a quarter so it still scales down (`WallpaperLibrary.loadFor`, `neededSourceEdge`), not at a
fixed twice the screen. The two turn pictures are screen-sized textures, so they leave the GPU
once the home screen has been hidden for 30 seconds and are loaded again when it shows
(`TURN_PICTURES_IDLE_MS`); until that load is done, about a second, the picture does not turn.

## Turning with the hand

With the live wallpaper up and auto-rotate on, a turn is drawn while it happens
(`launcher/live/TurnTransition`, approved mockup QFvby162UpsNm5ZnDXFQmC, variant A "Level", user
2026-11-29). The gravity sensor's roll drives it on vsync: both orientations' pictures, each fitted
to its own shape ahead of time (`TurnPictures`), are drawn turned against the phone so they stay
level, grown just enough to cover the screen (`TiltAngle.cover`, 2.3x at 45 degrees), and the
landscape picture fades through the portrait one between 27 and 63 degrees. The change is done
when the hand stops; nothing plays afterwards.

Nothing moves until the phone leans the engage angle away from where the picture rests
(`TiltAngle.engages`), set in Settings > Wallpaper > Turn sensitivity (`TurnSensitivity`: Low 58,
Normal 50, High 42 degrees). A phone held askew to reach an app at the top stays still: a plain
dead zone of 15, 25 and then 40 degrees still caught that (user, 2026-11-30). Android's own switch,
tried as the trigger instead, came only near the end of the turn and read as too late.

Once engaged, the picture follows the hand from where it rests (`TiltAngle.turned`): unturned at
the engage angle and fully turned 8 degrees short of the side, so nothing jumps when it starts.
Catching up at once with how far the hand already leaned read as a jolt (user, 2026-11-30). The
picture does not take each reading as it comes: a critically damped spring (`TiltAngle.follow`,
settled in about a quarter of a second, never overshooting) pulls it towards the hand, so the
sensor's jitter and a quick twitch pass without the picture fidgeting, which easing over 28 ms
did (user, 2026-11-30). The
side it heads for is fixed when it engages. Android does not switch the display mid-turn: while the
picture moves (`TurnAngle.holdOrientation`) `HomeActivity` (its `OrientationFollower`) locks the orientation, and only once the
picture rests at the new side does it let go, so Android switches under a still picture that looks
the same before and after. A switch mid-turn holds the screen for 100 ms or more while every window
redraws (a seamless rotation is refused while a wallpaper takes part), and a screen recording
showed the moving picture freeze there and jump on by 17 degrees, the stutter of a normal-speed
turn (2026-12-01). From 70 degrees of lean (`TiltAngle.commits`, past where Android switches on its own; if it still
does not follow within a second the picture turns back to where the display stands) the
picture keeps following the hand until the hand arrives, slows below half its top speed in this
turn, or has not moved it on for 160 ms (`TurnTransition.followUntilStill`). Then it finishes into
the side with the speed it has: an ease-out cubic that starts at the picture's speed and only
slows, so it neither stops short nor passes the side, which the spring did when handed a fast
picture close to it (`TiltAngle.glide`, at most 0.45 s; a picture too slow to arrive in that time,
or moving away, starts from rest and speeds up gently first). It runs on the spring's capped frame
clock, so a late frame does not jump it. Waiting for the hand to stand still let the spring catch up and stop short of the side,
then set off again, a stutter right before it settled (user 2026-12-01, simulated in
`docs/debug/turn-end-stutter.md`); a glide from a standstill stuttered the same way (2026-11-30). So
a hand that stops short of the side
does not leave the picture tilted; back within 15 degrees inside the engage angle of where the
display still stands, the turn is called off the same way, and so it is when the phone is laid
flat or a sheet opens mid-turn. A hand held between the engage angle and Android's switch keeps
the picture partly turned, level with the hand, until it moves on. From a side only a lean
towards upright engages: over upside down the picture would spin against the hand. A switch of
the display without an engaged turn springs the picture into the new orientation, or snaps it
there with an overlay open, where the screen turned with the phone. The roll counts only with
the phone raised about 38 degrees from flat.

While a turned frame is up the engine holds back the plain still it draws for a new surface
size (`TurnTransition.turningNow`, at most 1.5 s): drawn at the display switch, it showed the
picture flat for a frame right before the turn settled (user, 2026-11-30). When the surface takes the new
display's size the engine draws the turned frame in `onSurfaceRedrawNeeded`, before the system
shows the surface (`TurnTransition.drawForNewSurface`, at most 100 ms of waiting).

While off rest the transition clock is up, so the launcher hides its widgets, the closed corner
button and the depth cutout, which belong to one orientation. The sensor runs only while the home
screen is visible and there are two stills to turn between, slowly at rest and at game rate while
turning; the system's wallpaper preview never runs it. A video turns too: the frame on screen is
copied into the turn's picture for each orientation it plays in, the player pauses on it, and
after the turn it plays on from there (a video the other side starts from its first frame, which
is its stored still). Auto-rotate off (followed live), the lock screen, the system's wallpaper preview, and a
device whose natural orientation is not portrait (tablets, unfolded inner screens: the roll is
read against a portrait phone's axes) leave the turn a plain cut. A turn cut short, by opening an
app mid-turn, puts the plain picture back.

Android's own rotation animation, a turned screenshot settling into place, played on top of the
level picture as a second jump (user, 2026-11-29). Whenever a level turn will be drawn
(`TurnAngle.available`) `HomeActivity` (its `OrientationFollower`) asks for a jump cut instead (`ROTATION_ANIMATION_JUMPCUT`);
otherwise the system's rotation stays. A turn alone does not move the clock's `endedAtMs`, so the
widgets come back straight away rather than after the pause a newly picked picture gets
(`WallpaperChangeFade`), and a pause still running from a pick is kept. They fade in at their new
place: any changed raster (a turn, a fold, a resized window) snaps the board's positions
(`rememberSlotPosition`) instead of sliding them there (user, 2026-11-30). Every switch of the
screen's orientation also hides them in the very composition that lays them out anew, whether a
turn was drawn or not: a quick turn switches the display before the engine raises the clock, and
for those frames the widgets showed moving into their new places (user, 2026-11-30). They come
back once the clock comes down (120 ms later only for a quick turn the engine did not draw),
out of a blur into focus, behind the subject: the depth cutouts of the last two pictures stay in
memory (`DepthController`), so after a turn the cutout is there before the widgets. After a turn the
reveal takes 250 ms (`Motion.turnReveal`) and waits at most 150 ms for a cutout still being made;
after a picture change 550 ms and at most 500 ms from the change's end, together with the 250 ms pause. With the long values after a turn the widgets
stood 1.2 s away after the picture had come to rest (user, 2026-12-01; emulator trace).

With an overlay open (drawer, corner menu, settings, alphabet list: `TurnAngle.openSheets`,
reported by `ReportSheetOpen`) no level turn starts and no level picture is drawn under it; the
screen, painting and overlay, turns with the phone (approved mockup ELG7oXcBLzTMG3eJQvpYF1, A7
"Own pace", background "With phone", user 2026-12-01). Below the engage angle nothing changes.
Past it the engine raises `TurnAngle.sheetLeavingFrom` and the overlay's content fades out over an even
300 ms (`Motion.turnFadeOut`, `Modifier.fadesOnTurn`); the veil under it (scrim, blur, settings'
dark veil) stays. `HomeActivity` (its `OrientationFollower`) holds the display until the content is gone
(`TurnAngle.overlayHidden`; from the overlay's opening on, Android never switches on its own, and the sensor reads at game rate), then switches it itself to where the hand leans
(`TurnAngle.sheetLeavingTowards`, `OverlayOrientation`), so the switch is a jump cut between two
empty veils. Left to Android, the empty veil stood 1.25 to 1.8 s on the Pixel and flickered (user's
screen video, 2026-12-01). The engine keeps that side (`TurnAngle.keptUpright`) until the overlay
closes, the phone is laid flat or turned over upside down, or the home screen stops, so Android's
listener, which may still disagree at the end of the fade, cannot turn it back. Upside down from
upright the content does not fade at all: Android never switches there. The veiled
painting crosses from one orientation's picture to the other's in that gap, each picture fixed to
the screen in its own orientation: from halfway through the fade out
to halfway through the fade in (`TurnAngle.overlayMix`, `TiltAngle.paintingSwap`), half before the
switch and half after it. Cut at the switch instead, it popped (user, 2026-12-01). The launcher draws
this crossing itself (`TurnBackdrop`): both stills at half size, opaque, blurred like the window's
blur, faded in and out over 150 ms at its ends. The engine stays still and cuts at the switch,
hidden behind it. Drawn by the engine per frame, its new frame on every vsync under the window's
cross-window blur made the screen alternate between two pictures (Pixel, 0.4.15). The new layout fades in over 300 to 450 ms on an even ease from the switch
(`Motion.turnFadeIn`; 120 to 220 ms on a front-loaded curve read as a pop, user 2026-12-01), started once two frames in a row come on time (at most 60 ms): started at the switch it ran through the frames that lay the turned layout out and popped in on the Pixel (user, 2026-12-01). Back within the release angle before the switch, the old layout fades back;
so it does after 1 s without a switch (Android declined it, the hand stopped short) or when the
phone is laid flat, and then stays until the hand returns. `TurnAngle.sheetLeavingFrom` names the
side the display stood at, so a layout already in the new orientation ignores a leftover reading.
The jump cut applies only while the content is leaving: a switch the engine did not see coming (a
quick flick, side to side over upside down) keeps the system's rotation of the full overlay.
Turning the sheet with the hand ("Level sheet", mockup 8fEo9VkurS7j6pBSDhNjw5) changed its layout
mid-turn and looked cut off however it was faded (user, 2026-11-29 and 2026-11-30); the system's
rotation animation, turning a screenshot of it all, was the build up to 0.4.5. Without a level
turn available (no two stills, auto-rotate off) the system's rotation animation stays.

Emulator recording (2026-12-01): fade out 300 ms at 60 fps, about 120 ms held for the switch, fade
in 350 ms. One recorded frame at the switch shows the painting without its veil; whether that is
the recorder or the screen is open until a Pixel recording. The emulator's gravity readings trail
`adb emu sensor` by up to half a second, so a fast scripted turn switches before the engine sees
the engage angle and the overlay cuts without fading; that is the emulator, not the device.

The colours both orientations' pictures give the launcher are measured ahead of a turn
(`WallpaperColourCache`) and reported the moment the display switches, rather than after the new
surface's picture has loaded: the widgets came back in the old picture's colours first (user,
2026-11-29).

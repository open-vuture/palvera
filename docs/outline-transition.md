# Outline transition

When the wallpaper changes from one picture or video to another, the new picture's subject is drawn first as
a moving outline, in one of four styles, and then the rest of the picture follows in one of five
ways. It runs about 3 s at normal speed (Transition speed scales it). It runs while the depth
effect is on. Its settings are the Outline tab of Settings, Wallpaper, Transitions: "The subject"
(Pen, Cut-out, Ink, Silhouette), "The background" (Outward, Clock hand, Iris, Sweep, Dissolve) and
the special effects, each a row that opens a popout with its preview and Turn on or Turn off. Every
change picks one style and one background that are on; with either group all off it does not run.

It is one kind among the wallpaper transitions ([wallpaper-transitions.md](wallpaper-transitions.md)):
each change picks a kind at random from those that can run, so with the plain transitions on as
well, an outline comes about every second change. Turn every plain transition off to get only
outlines. A change whose picture has no maps yet picks from the plain transitions alone.

While the outline is on and Palvera's live wallpaper is off, the row reads "Waiting" instead of
"On", and a row "Turn on the live wallpaper" right under it opens the system's chooser.

## When it runs

All of these must hold, otherwise the change is a plain transition or a cut (`changeBlocker` in
`launcher/live/ChangeGate.kt` for every transition, then `PalveraWallpaperService.prepareChange`):

- Palvera's live wallpaper draws it. Only the engine can draw the change itself.
- The same orientation and the same surface size before and after.
- The pictures differ (the depth effect itself may be off).
- An outgoing video has drawn at least one frame.
- Somebody is looking (the engine is visible).
- The new picture's maps exist and their shape matches the surface. Maps are built at the
  display's real size (`WallpaperSetter.canvasSize`), navigation bar included; built at
  `displayMetrics` they missed the surface by the bar's height on Android 14 and older with
  navigation buttons, and every change was a cut.
- The context is GLES 3. Without it `WallpaperGl` falls back to ES 2 and every change is a cut; it
  also falls back when the driver gives an ES 3 context but refuses it a window surface.

## Videos

A video takes part both ways. Its maps are built from its first frame, which the library stores
beside the video and which `WallpaperSetter.render` fits exactly as the player crops the video.

- **To a video:** the outline runs onto that first frame. The player is prepared meanwhile but held
  (`VideoPlayback.held`): it neither starts nor draws until the outline has ended on the first frame,
  so its own first frame replaces an identical picture.
- **From a video:** the video pauses, and `WallpaperGl.freezeVideo` renders its current frame through
  a framebuffer into the still on screen, top row first like an uploaded bitmap. The outline then
  runs over that frozen frame as over any old picture.

Checked on the emulator (2026-12-03): still to video, video to still and video to video all play
the outline; the frozen frame stays upright and in place. A video without a subject is a plain cut.

## The maps

They are built in `SubjectSegmenter.prepare`, right after the subject's mask, and kept beside it in
`files/depth/` under the same key: `<key>.field.png`, `<key>.order.png` and `<key>.center`
(`launcher/depth/OutlineMapFiles.kt`). The channel layout is documented in
`launcher/outline/TransitionMaps.kt`; this page does not repeat it. Both PNGs are opaque ARGB, so
the numbers survive; they are decoded without premultiplication, in sRGB, as software bitmaps.

Cost, measured on the emulator: about 3.5 s of CPU per picture to build, `.field.png` about
100-130 KB and `.order.png` about 0.45-0.73 MB per picture.

Heap: at a phone's map size (575 x 1280, one float map about 2.9 MB) the build peaks at roughly 20
float maps, in the guided filter (`MatteRefine`). Each distance transform lives only inside the step
that reads it. A picture whose build still runs out of memory is remembered for the rest of the
process (`SubjectSegmenter.MAPS_OUT_OF_MEMORY`) and not tried again on every settings change.

While pictures are prepared, a quiet notification shows how many are through ("Preparing your
pictures, 3 of 12", `launcher/depth/PreparingNotice.kt`). It counts only pictures with work left,
does not show when there is none, and goes once the run ends or a newer settings change restarts
it. Without the notification permission the run is the same, just unseen. Every time the outline is
turned on from the Outline tab while that permission is missing, Palvera asks for it, since that starts the longest run;
once Android stops showing the dialog (refused twice), nothing more appears.

The maps are kept while the depth effect is on, whatever single effects are switched: switching the
depth effect off deletes every picture's maps (`SubjectSegmenter.clearOutlineMaps`), and a forced recompute
deletes the picture's maps with its mask so they are built again from the new one.

## The shader

`app/src/main/assets/shaders/outline.frag`, GLES 3 (`#version 300 es`). It receives the old picture,
the new picture and the two maps, all fitted to the surface, plus `progress` 0..1. It is ported from
Velumeron's `quickshell/wallpaper/shaders/slot.frag` (mode 5), which follows WallpaperFx by Diego
Malagrida (pocket-dots, GPL-3.0). The line takes its colour from the wallpaper palette
(`outlineInk`).

Every front ends past its own soft edge (Velumeron's fix of 2026-11-23, ported 2026-11-27): the
Ink and Pen fronts reach `1.20 - depth`, the outside's `1.14 - arrival`, the Cut-out's `1.05`. Ending
at `1.04 - depth` left the deepest, last-filled pixels ink-tinted and part transparent, a bright
patch inside the subject that stayed until the plain draw after the last frame.

On the emulator the AVD `palvera-showcase` runs with `-gpu swiftshader_indirect`, a software
renderer: a frame of this shader then takes about 56 ms (about 20 fps) and the first about 0.5 s.
Judge smoothness with `-gpu host` or on a device.

## The launcher steps aside

The launcher draws the wallpaper and the subject's cutout itself (depth effect), over the live
wallpaper. Both would cover the transition. `WallpaperTransitionClock` is a counter of running
outlines (a preview engine and the home engine can overlap; each engine calls from its own
thread, so begin and end are synchronized); `DepthController.onScreen` reports `DepthState.Off`
while it is above zero.

The engine raises the clock at the very start of every animated change, outline or plain (cheap
checks only: GLES 3, visible, the same size, another picture), before loading and fitting the new picture, which takes about a second.
Raised only when the outline starts, the launcher resolved the new picture's cutout meanwhile and
drew it over the old picture. When no change follows after all (a rolled cut, surface lost,
cancelled), the clock comes down in a `finally`: one begin and one end per change on
every path, so the depth layers blink off for that second and come back with the plain cut. The
wallpaper service runs in the launcher's process, which this relies on.

A change picked by the user starts earlier: `WallpaperController.set` calls
`WallpaperTransitionClock.announce(id)` before the pick is stored, so the widgets (which belong to
the new picture's layout) vanish at once instead of showing over the old picture while it loads.
It does not announce a pick that changes nothing on the home screen now (the picture already
shown, or one for the other orientation), since the engine would never redraw. The engine calls
`settle(id)` after every drawn target, by outline or plain cut, and only the announced picture
clears the announcement: the Pixel's redraw requests right after a pick redraw the old one. The
clock runs while announced or while an outline counts. Without the live wallpaper, if the engine
never draws the pick within 8 s, or if the pick's coroutine is cancelled, the controller gives the
announcement up by its ticket, so an older timeout never clears a newer pick. The slideshow does
not announce; its changes hide the widgets from `begin()`.

Once the clock is down the widgets wait 250 ms, and for the new cutout at most 500 ms counted from
the same moment, then fade in over 550 ms (`widgetRevealDuringWallpaperChange`), so the new picture
stands alone for a moment. One after the other the two waits made 1.2 s of standstill (user,
2026-12-02). The time the clock came down lives in the clock (`endedAtMs`) and the reveal's start
in `RevealMemory`, so an activity recreated by the system's new colours (about 300 ms after the
clock on the emulator) picks the reveal up where the old one left it. A cutout new to the process
that arrives after the widgets fades in over 550 ms instead of cutting in front of them; one composed
again (after settings, the editor, a turn) is drawn at once (`CutoutFadeMemory`).
`DepthController` also waits for the clock before it
decodes the new cutout: that decode ran beside the outline and cost it frames. It sets
`DepthState.Working` first, so the old picture's cutout cannot reappear meanwhile.

The engine reports the new picture's colours (`notifyColorsChanged`) only after the change is
drawn. Reported before, the system applied a new Material You theme to every app a few hundred
milliseconds into the outline, relaunching the home activity, and the outline stood still for a
moment (Pixel 8 Pro, 2026-11-25). Now that relaunch falls into the pause before the widgets return.

After an outline the old picture's texture and both map textures are shrunk to 1 x 1, so three
screen-sized textures do not stay in graphics memory until the next outline. While an outline runs,
the home's window blur takes its source from the on-screen state, so the blur switches source for
the transition. That is not checked visually on a device.

## Not yet exercised

Line width and timings on the Pixel 8 Pro; the handover to the depth layers on the Pixel (emulator:
maximum difference 1); a change picked in the wallpaper deck, whose card covers the start; the ES 2
fallback, a lost surface mid-transition, landscape, and video under the ES 3 context.

## Credits

Velumeron (the original port source) and WallpaperFx by Diego Malagrida (pocket-dots, GPL-3.0).

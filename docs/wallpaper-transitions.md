# Wallpaper transitions

Every change of picture that Palvera's live wallpaper draws comes in with a transition, rolled at
random for each change. The catalogue follows Velumeron's (`WallpaperEffects.qml`), grouped in kinds:

| Kind | Effects | Needs |
|---|---|---|
| Normal | Fade, Slide, Push, Zoom, Wipe, Flicker, Grow, Close in, Loading screen, Cut | the live wallpaper |
| Outline | a subject style and a background style ([outline-transition.md](outline-transition.md)) | the depth effect on and the picture's maps |
| Special effects | Sponge, Contours, Dust, Tear: one mechanic brings subject and background in together | the same |
| ASCII | Recompute, Decode, Type, Flap, Ripple, Crumble: the new picture is built from glyphs, coarse to fine, then locks in | the live wallpaper; the picture's maps, when there, put the subject first |

## Settings

Settings, Wallpaper, under Effects, shown while the live wallpaper is on:

- **Transitions**: how many are on; opens its own page.
- **Transition speed**: Slow (x1.6), Normal, Fast (x0.6), for every kind.

The Transitions page (`ui/settings/TransitionsPage.kt`) has the settings hero, then tabs Normal,
Outline and ASCII. Each effect is a row with its on/off switch and a chevron; a tap anywhere on it opens a popout that plays it over and
over and holds Turn on or Turn off. The Outline tab lists The subject, The background and Special
effects. While the depth effect is off it lists nothing and says the outline needs the depth
effect, with Turn on: that switches the depth effect on, and every picture's subject is found.

The preview (`launcher/live/TransitionPreviewPlayer.kt`) runs the live wallpaper's own shaders on a
`TextureView` in the popout, between the picture up now and the next one of the same orientation
(a plain dark ground when there is only one). A subject style plays with the first background
(Outward), a background with the first style (Pen). Where a change cannot run (no maps yet for the
next picture, a shader that did not build) the preview cuts. To show the first still quickly, the
preview compiles only the shader its effect needs and decodes the first picture while GL starts;
the second picture loads after the first still is up. Logcat `TransitionPreview` reports the time to
the first still and the GL share of it.

The store keeps what is off (`wallpaper_fx_off`, `wallpaper_transition_speed`), so an effect added
later starts on. A kind takes part while one of its effects is on. A depth change needs one effect
of each group; a group switched off entirely lends its first effect. The outline kinds run only with
the depth effect, and the subject's maps are made only while the depth effect and one outline effect
are on (`WallpaperSettings.outline`).

Migrations: the single subject and background choice of 0.6.1 and earlier is read once: the chosen
style stays the only one on in its group; Random leaves all on. The outline switch of 0.6.2
(`wallpaper_outline`) is read once: off beside the depth effect turns every outline effect off, so
nothing new plays; the key goes with the next write.

## The roll

`TransitionChoice.roll` (`data/WallpaperTransitions.kt`): one kind at random from those that can
run (something on in each of its lists; Outline and Special only when this picture's maps fit,
Normal only when `change.frag` built, ASCII only when `ascii.frag` built), then one effect of it.
Kinds are drawn with equal weight, as in Velumeron: with all four running, each comes up in one
change of four.

Nothing runnable: when only the outline kinds are on and this picture has no maps yet, a fade stands
in; when everything is off, the change is a cut.

## Lengths and curves

From Velumeron's `WallSlot.qml`, times the speed:

| Effect | Length | Curve |
|---|---|---|
| Fade, Slide, Push, Zoom | 700 ms | in-out quad |
| Grow, Close in | 700 ms | in cubic |
| Wipe, Flicker | 700 ms | linear |
| Loading screen | 2600 ms | linear |
| Outline, Special effects | 3000 ms | linear (the shader eases) |
| Recompute | 4500 ms | linear (the shader times itself in ms) |
| Decode | 5700 ms | the same |
| Type, Flap, Ripple, Crumble | 5750 ms | the same |

Per change, Slide, Push and Wipe roll a side (left, right, top, bottom); Grow and Close in roll a
centre away from the outer fifth, the loading screen anywhere but the outer 5 %.

## Drawing

`assets/shaders/change.frag` (GLES 3) draws the Normal effects: the old and the new picture, both
fitted to the surface, and the eased progress. Slide, push and zoom move the pictures in the
shader; Velumeron moves whole windows instead. The loading screen's lines take the outline's ink.
`launcher/live/ChangeProgram.kt` runs it, `ChangePlan.kt` holds the rolled sides, centres, lengths
and curves. The engine (`PalveraWallpaperService.playChange`) steps one frame per vsync for every
kind; when and why a change falls back to a plain cut is the same gate as the outline's
(`ChangeGate.kt`, listed in outline-transition.md).

## ASCII

`launcher/live/AsciiCells.kt` ports Velumeron's `assets/scripts/ascii-art.py` and runs before each
ASCII change, off the GL thread, on the picture as it will be drawn: five grids of cells, coarse to
fine (the fine cell 6 dp wide, each coarser one 1.7 times wider, every cell 1.8 times as tall as
wide, so the glyphs keep their size in both orientations; Velumeron counts columns on a desktop
screen instead). Per grid it measures each cell's colour, brightness and strongest edge, picks a
glyph from the ramp ` .:-=+itvxzcunoaYXZO0Q8&%#B@$` or a line `-/|\` on a strong edge, and an even
settle order: the subject first when the outline maps exist, else from the centre out. The result
is one cell sheet (three rows of cells per grid: glyph colour, glyph index and order, raw colour).
`AsciiAtlas.kt` draws every glyph once per grid in Space Mono, the bundled mono face, made bold.
`assets/shaders/ascii.frag` is slot.frag's modes 7-12 in GLSL ES 3.00, minus the live ASCII
wallpaper that Velumeron plays from a video's frames. Both textures are read texel by texel.

Only a picture the user picks plays a transition (user, 2026-12-16): the controller announces it
(`WallpaperTransitionClock.announce`) and the gate (`ChangeFacts.userPicked`) cuts every other change,
the slideshow's "At home", a due timer, a deleted or refitted picture. Such a change is also drawn at
once, even while the wallpaper is still hidden, so home comes back already showing the new picture.
The announcement is one for the process and the first engine that draws the pick settles it; a
second engine (the system's preview, or one on the lock screen) drawing the same pick then cuts.
That is accepted: only the home screen's engine is seen at that moment. A pick whose picture arrives while the wallpaper is hidden waits up to 2.5 s for it to show before
the gate decides; the wait is bounded because Android can report the engine hidden after a process
death although the home screen shows it.

Videos take part in both directions as with the outline: an outgoing video is frozen into the old
still, an incoming one is held on its first frame until the change ends.

## Checked

- `ChangeProgramTest` (instrumented, palvera-phone emulator, GLES 3): every effect starts on the old
  picture and ends on the new one, no GL error.
- Mid-frames of every effect rendered on the emulator and looked at (2026-12-12).
- Live wallpaper on the emulator: 20 changes between two stills, every effect but Flicker came up,
  43 frames per 700 ms change and 157 per loading screen, 0 missed frames; still to video and back;
  outline-only (normal list off) rolls subject and background, 181 frames in 3 s.
- `OutlineProgramTest` (instrumented): all eight outline styles, the four mechanics included, start
  on the old picture and end on the new one.
- `AsciiProgramTest` (instrumented): all six ASCII effects start on the old picture and end on the
  new one; `AsciiCellsTest` covers the grids, the sheet layout, empty black and the settle order.
- ASCII on the emulator (2026-12-12): mid-frames of all six rendered and looked at; live, all six
  came up, 0 missed frames, the cells took 107-195 ms for 1080x2400.

Not yet checked on the Pixel 8 Pro.

## Random wallpaper gesture

"Random wallpaper" sits among the Palvera actions of every gesture. It puts up another picture of
the orientation on screen and of the same kind as the one up now (a still for a still, a video for
a video), never the same one, and sets it like a pick from the deck, so one of the chosen
transitions plays. With nothing else of that kind the home screen says so in one line.
`WallpaperSettings.randomOfSameKind` picks; `WallpaperController.showRandom` sets it.

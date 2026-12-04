# Wallpaper and font library

Every wallpaper and every uploaded font lives only in app-internal storage, like in other
launchers. Nothing is kept in shared storage and Palvera asks for no storage permission.

| What | Where (under the app's `filesDir`) | Written by |
|---|---|---|
| Picture, or a video's first frame | `wallpapers/<id>.jpg` | `launcher/WallpaperLibrary.kt` |
| Video | `wallpapers/<id>.mp4` or `.webm` | `WallpaperLibrary.importVideo` |
| Name shown on the card | `wallpapers/<id>.name` | `WallpaperLibrary` |
| Depth answers and outline maps | `depth/<depth key>...` | `launcher/depth/SubjectSegmenter.kt` |
| Uploaded font | `fonts/<id>/<name>.ttf` or `.otf` | `launcher/FontLibrary.kt` |
| Own menu glyph | `menu/glyph.svg` | `ui/MenuGlyphController.kt` |

Fitting, crop, depth on/off and the home layout of each wallpaper are settings, not files
(`wallpaper_entries` and the layout book). The settings backup carries both the settings and
these files; see [settings-backup.md](settings-backup.md).

A picture is copied in downscaled to twice the screen's long edge, about 1.5 MB with its mask; a
video is copied whole. The library has no cap. Which picked file is a picture and which a video
is decided by its extension (`launcher/WallpaperFileKinds.kt`).

## Galleries

Settings, Wallpaper lists one row per orientation, Portrait and Landscape, with its picture count.
Each opens a full-screen gallery (`ui/settings/WallpaperGallery.kt`, sections `PortraitGallery`
and `LandscapeGallery`): Static / Live on top, the pictures below (three across for portrait,
one per row for landscape), Add in the top bar. Add sends what is picked straight into that
orientation (`WallpaperController.addFor`); the sort dialog only asks for files added from the
picker's deck. A tap sets a picture, a long press opens its fit dialog, and a picture just added
opens there too.

## Deleting

- **Wallpaper:** long-press it in its gallery (Settings, Wallpaper, Portrait or Landscape), then Delete in the fit dialog and confirm.
  `WallpaperController.delete` removes the entry, its files, and its home layout
  (`HomeLayoutController.forgetWallpaper`). If it was on the wall, the next picture of its
  orientation goes up. Its depth answers are pruned the next time the depth effect or outline prepares answers (`SubjectSegmenter.prepare`).
- **Font:** in any font list, pick an uploaded font, then "Delete this font" and confirm.
  `FontController.delete` removes `fonts/<id>`, then `PalveraStore.forgetUploadedFont` empties
  every stored mention of it (`UploadedFontReferences`), so each slot reads as its own default
  (Barlow for text, Federo for headings and figures). A font id that went missing any other way
  still draws in the system face and reads "Missing font".

## The old `/Palvera` folder

Up to 0.4.17, Palvera could mirror the library into `/storage/emulated/0/Palvera/Wallpaper` and
`/Palvera/Fonts` with "All files access" and sync it on every visit home. That is gone, together
with the `MANAGE_EXTERNAL_STORAGE` and `WRITE_EXTERNAL_STORAGE` permissions. Files a user already
has there are never touched or deleted; Palvera just no longer reads them. The `.source` link
files the sync kept next to each copy (`wallpapers/<id>.source`, `fonts/<id>/source`) are deleted
on start (`WallpaperLibrary.removeLegacyLinks`, `FontLibrary.loadAll`) and never exported.

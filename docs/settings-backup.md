# Settings backup

Settings, About Palvera exports, imports and resets the settings (`data/SettingsBackup.kt`,
`data/BackupArchive.kt`, `data/BackupFileSwap.kt`, `ui/SettingsTransferController.kt`, page
`ui/settings/PalveraSection.kt`). An export carries the settings and every wallpaper and font, so
importing it on a new phone restores all of them.

## Format (version 2)

A ZIP, saved as `palvera-backup.zip` (`application/zip`):

```
settings.json                     the settings JSON below, always the first entry
files/wallpapers/<id>.jpg         picture, or a video's first frame
files/wallpapers/<id>.mp4|webm    video
files/wallpapers/<id>.name        the name shown on its card
files/fonts/<id>/<name>.ttf|otf   uploaded font
files/depth/...                   depth answers and outline maps (a cache; rebuilt when missing)
files/menu/glyph.svg              own menu glyph
```

`files/<dir>/` mirrors the app's `filesDir/<dir>/` one to one (see
[wallpaper-library.md](wallpaper-library.md)). Pictures and videos are stored without
compression, everything else deflated. Half-written files (`.part` from the font library, `.tmp`
from the depth cache) and the old `.source` links are left out. A library larger than the import
limit (8 GB) is refused at export, so no file is written that could never come back.

`settings.json`:

```json
{
  "format": "palvera-settings",
  "formatVersion": 2,
  "appVersion": "0.4.17",
  "values": {
    "icon_pack": { "type": "string", "value": "com.openvuture.palvera.palicons" },
    "schema_version": { "type": "int", "value": 5 }
  }
}
```

`values` is every DataStore preference by its key name, with its type (`boolean`, `int`, `long`,
`float`, `double`, `string`, `stringSet`), so an import writes back exactly what was exported.

## Version 1

The plain JSON file older builds exported (`palvera-settings.json`, `formatVersion` 1, no
wallpaper library keys) still imports. It replaces the settings and keeps this phone's wallpapers,
fonts and library choices. The format is told from the first bytes (`BackupArchive.detectFormat`:
`PK\3\4` is an archive, `{` after optional BOM and whitespace is JSON). A plain JSON file with a
version above 1 and an archive with version 1 are refused, as is any higher version than this
build knows.

## What stays on the phone

| Key | Exported | Import v2 | Import v1 | Reset |
|---|---|---|---|---|
| `wallpaper_entries`, `wallpaper_current`, `wallpaper_landscape` | yes | replaced | kept | kept |
| `wallpaper_home_id`, `wallpaper_home_entry`, `wallpaper_last_changed` | no | kept | kept | kept |
| `timer_ends_at` | no | kept | kept | kept |

The second row is what this phone's wallpaper manager last reported, the third a running timer
belonging to this moment. Everything else, including the weather city and its coordinates
(`weather_place`, `weather_latitude`, `weather_longitude`), is exported. Mind that before passing a
file on.

A reset keeps the library files too; a version 2 import replaces `wallpapers/`, `fonts/`,
`depth/` and `menu/` as a whole with the archive's (a directory missing from the archive ends up
empty, as the settings it came with expect).

Home layouts travel with their native widgets (clock, weather, ...), and since the wallpapers
travel too, each layout finds its wallpaper again. Other apps' widgets do not: their ids belong to
one phone's widget host, so an import and a reset drop them from every layout and hand their ids
back to the host. They have to be added again.

## Checks before writing

The archive is streamed, not read into memory, into `filesDir/backup-import/`. Every entry name is
checked first (`BackupArchive.requireSafeEntry`): no absolute path, no `.` or `..` segment, no
backslash or control character, only `settings.json` or `files/<wallpapers|fonts|depth|menu>/`
at most two levels deep; the resolved target must also stay inside the staging directory.
Duplicate names, more than 100 000 entries, a `settings.json` over 1 MB and a total over 8 GB
refuse the file. So do a missing `settings.json`, a wrong format marker, and a value whose type
differs from the same key's type on this phone (written, it would throw on every read). Should a
wrong type reach the store anyway, the store shows defaults instead of crashing
(`PalveraStore.orOnWrongType`), and a reset repairs it. After
unpacking, every `wallpaper_entries` entry must have its still (`wallpapers/<id>.jpg`) in the
archive, and a video entry its `<id>.mp4` or `.webm` too
(`BackupArchive.requireLibraryComplete`); otherwise the file is refused with "That backup is
missing some of its pictures" and nothing changes.

Before unpacking, the space Android can allocate in `filesDir` (`StorageManager.getAllocatableBytes`, free plus clearable cache) must be at least twice the archive's size
(`BackupArchive.requiredFreeBytes`), else the import stops with "Not enough free storage". A
provider that does not report the size is let through; a write that fails with `ENOSPC` while
unpacking shows the same message. A full disk that surfaces otherwise (a directory that cannot be
created, the swap or the settings write) still reads "could not be read" or "could not be
imported"; nothing is half imported either way.

While an export or import runs, its row in Settings > About shows the turning blossom and the
three rows take no tap (`SettingsTransferController.running`); a reset holds them the same way.
An export leaves out library entries whose files are gone on this phone
(`BackupArchive.withoutDanglingEntries`), so its own backup always passes the check above.

## Swapping the files in

Only once the whole archive was unpacked and its settings checked does `BackupFileSwap.swapIn`,
holding the wallpaper and font library locks (no add or delete runs meanwhile), move each current library directory to `filesDir/backup-previous/` and the staged one into its
place (renames within `filesDir`). Then the settings are written. If that write fails, the old
directories are put back (`rollBack`); if it succeeds, a `filesDir/backup-committed` mark is written
(beside `backup-previous`, so deleting that cannot take the mark first), the old copies are
deleted, then the mark (`commit`). `PalveraApplication.onCreate` calls `recover()`: a
`backup-previous` without the mark (the process died mid-import) is rolled back, one with it is
deleted, and a left-over staging directory goes. The one window left is a process death between
the settings write and the mark: the old files come back under the new settings, and importing
the file again fixes it.

## Migrations

The store migrates only when it opens. An import therefore writes the file's own migration marks
(`schema_version` and the three layout flags) and restarts the process, so an older file is
migrated on the next start. A reset keeps the current marks: the defaults it leaves are already
in today's format.

## Verified

- Unit tests: `BackupArchiveTest` (format detection, entry name checks, export/unpack round trip,
  traversal refused), `BackupFileSwapTest` (commit, roll back, recovery after a crash),
  `SettingsBackupKeysTest` (which keys travel and which stay).
- Not yet verified on a device or emulator: a full export and import of a version 2 archive
  through the system file picker, and an import of a version 1 file.
- Version 1, emulator (palvera-phone, 2026-11-30): export, reset, import of that export, export
  again: the two files' values are identical (91 keys).

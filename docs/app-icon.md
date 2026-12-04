# App icon

Palvera's icon is a forget-me-not drawn as a simple doodle: one brush line round five rounded
petals and a small eye, slightly uneven like a quick drawing by hand, flat in two colours: a pale blue blossom
(`ic_launcher_mark`, `#E9EEF7`) on a deep night plate (`ic_launcher_background`, `#16213A`).
Both colours live in `app/src/main/res/values/ic_launcher_background.xml`.

## Rules

- **Two flat colours, never more.** No gradient, no shading, no second tone in the blossom.
- **The doodle is one filled path.** The brush lines are widened into outlines, not drawn as
  strokes, and the inside of the flower is the plate showing through. That is what lets the same path serve as the monochrome layer:
  Android's themed icons (13+) tint a drawable by its alpha alone, so painted seams would vanish.

## Files

| File | What it is |
|---|---|
| `drawable/ic_launcher_foreground.xml` | The blossom in `ic_launcher_mark` |
| `drawable/ic_launcher_monochrome.xml` | The same path in white, for themed icons |
| `mipmap-anydpi-v26/ic_launcher*.xml` | The adaptive icon putting both layers on the plate |
| `tools/icon/blossom.py` | Builds both drawables; edit the shape here, never the path |

## Changing the shape

```bash
python3 -m venv /tmp/blossom-venv && /tmp/blossom-venv/bin/pip install 'shapely>=2'
/tmp/blossom-venv/bin/python tools/icon/blossom.py   # writes both drawables and build/blossom-preview.svg
```

`shapely` is only needed to regenerate the path; the app has no dependency on it.

The default portrait wallpaper is drawn from the same path: after a new shape, run
`python3 tools/icon/blossom_wallpaper.py` too (`docs/wallpapers.md`).

The mark was chosen on 2026-11-27 after constructed geometric blossoms (circle petals, seams,
eyes) were rejected in four rounds; the user asked for a very simple hand-drawn flower instead.

## Logo

The logo is the blossom with the name: `PALVERA` in the Art Deco caps of Limelight, slanted 10° to
the right, in one colour on any ground (`#16213A` on light, `#E9EEF7` on dark).

- **Drawn, not set.** Each letter is one outline, filled as the font fills it, slid under the letter
  before it until they touch and 2 units (cap height = 100) further; no letter loses more than 4 %
  of its area, so Limelight's hairlines stay whole.
- **Stacked front to back.** The blossom lies in front on the P, then P on A, A on L and so on.
  Every shape is cut along the exact outline of what lies in front of it, with a 4-unit seam. Never
  along a hull (it swallows the open side of an L and cuts the next letter's arm), and nothing is
  rounded afterwards (that would erase the hairlines).
- **Blossom.** The icon's doodled flower; letters are cut by its whole silhouette, so none shows inside the outline; 1.4 cap heights tall, centred on the
  capitals; its front petal reaches a quarter of the way into the P's stem.

| File | What it is |
|---|---|
| `assets/icons/palvera_logo-night.svg` | The logo in `#16213A`, for light grounds |
| `assets/icons/palvera_logo-pale.svg` | The logo in `#E9EEF7`, for dark grounds |
| `assets/icons/palvera_banner-{black,white}.png` | README banners, 1900x1000, transparent |
| `tools/icon/wordmark.py` | Builds all four; change spacing, size and overlap here |
| `tools/icon/logo_drawable.py` | Converts `palvera_logo-pale.svg` into the app's `res/drawable/palvera_logo.xml`; run it after every `wordmark.py` |
| `tools/icon/fonts/Limelight-Regular.ttf` | Source outlines, the unmodified upstream file; SIL Open Font License (`OFL-limelight.txt` beside it) |

```bash
/tmp/blossom-venv/bin/pip install fonttools   # in addition to shapely
/tmp/blossom-venv/bin/python tools/icon/wordmark.py   # needs rsvg-convert for the PNGs
```

The lettering was chosen on 2026-11-27. Palvera is an artistic launcher that stylises art and
culture, so its name is set in a face from that history: Art Deco, after rounds of calm serifs,
generic grotesks, a fat round face (Bagel Fat One) and heavy angular display faces. The blossom
keeps its drawn curves; faceting it to match the Deco letters was rejected.

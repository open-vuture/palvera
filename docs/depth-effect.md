# Depth effect: from model answer to cutout

The depth effect draws the wallpaper's subject in front of the widgets. Everything lives in
`app/src/main/kotlin/com/openvuture/palvera/launcher/depth/`, runs once per picture and fitting
off the main thread, and is cached in `files/depth/` under the picture's depth key
(`SubjectSegmenter`). The model itself is described in [dependencies.md](dependencies.md).
While new pictures are prepared, a notification shows the progress; see
[outline-transition.md](outline-transition.md#the-maps).

## Steps

1. **First look** (`SubjectModel`). The fitted wallpaper, squashed into the model's 320 x 320
   square, gives a probability per cell.
2. **Second look** (`SubjectCrop`). The box around what the first look shows at least half opaque,
   padded by 12 % of its size on every side, is cut from the fitted picture and run through the
   model again. A tall phone picture is squashed far less this way, so the subject gets more cells
   and fewer missing parts. Inside the box the second answer counts, outside the first, handed
   over across 5 % of the box along each edge that is not the picture's edge. The combined grid
   is fine enough to keep the second answer's detail (at most 1024 cells per axis). No second
   look when the box covers 85 % or more of the picture both ways, and the first answer stays
   when the second finds no subject.
3. **Opacity per cell** (`SubjectMask`). Sure cells (0.8 and up) are the core. Cells from 0.14
   that hang together with the core count as subject, fully opaque from 0.2, and holes inside are
   filled, so an unsure head on a sure body stays whole. Everything else gets the plain feather
   from 0.35 to 0.65. The combined answer is stored deflated as `<key>.mask`, a few dozen
   kilobytes.
4. **Edge** (`CutoutRefiner`, `GuidedFilter`). A guided filter with the picture's colour as guide
   (He et al., in its fast form) is fitted on a picture a quarter the size each way, window radius
   4 cells (16 screen pixels), eps 5e-4 on 0..1 colours. Its linear model is applied to every
   full-size pixel, so the edge lands on the picture's own contour. Output from 0.25 to 0.75 is
   stretched to 0..1, which makes the edge crisp and clears the faint film of texture next to it.
5. **Edge colour** (`ForegroundEstimate`). Edge pixels are a mix of subject and background. Blur
   fusion (Forte and Pitie 2021) estimates the subject's own colour there, from alpha-weighted
   local means on the small grid (radius 11, then 1 cell), so no background colour fringes the
   cutout over the clock.
6. **Glow** (`GlowReach`). Bright smoke or light next to the subject is added with the picture's
   own colour.

`CutoutPainter` runs steps 4 to 6 row by row, so the full-size picture is never held as an array.
`MODEL_VERSION` in `SubjectMask.kt` is part of every depth key; bump it whenever any of this
changes, and every cached answer is computed again.

The outline transition's maps are built from the same mask, with their own edge refinement
(`launcher/outline/MatteRefine.kt`) on a smaller map, so the line runs close to the cutout's edge
but not on exactly the same pixels; see [outline-transition.md](outline-transition.md).

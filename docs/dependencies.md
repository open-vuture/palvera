# Dependencies

Why each dependency beyond AndroidX and Kotlin is in the build. A dependency without a reason here
is the next cleanup candidate.

## LiteRT 1.4.2

`com.google.ai.edge.litert:litert`, from Google's Maven repository. Apache License 2.0 (POM).
Runs the depth effect's segmentation model on the device.

- **Why this version.** 2.3.2 is newer but pulls in Guava, `lifecycle-runtime` 2.10.0,
  `kotlinx-coroutines-guava` and an alpha `ai-delivery` artifact. 1.4.2 depends on its own
  `litert-api` and nothing else.
- **Cost.** Its native library ships uncompressed for four ABIs, about 20 MB of the release APK
  (arm64 4.5 MB, armeabi-v7a 2.6, x86 6.6, x86_64 6.3). Accepted by the user on 2026-11-07
  ("25 MB ist ok"); the release APK went from 2.11 MB to 24.5 MB with the model.
- **Not chosen.** ML Kit Subject Segmentation: proprietary, beta, and dead without Google Play
  services. Painting the mask by hand: no dependency, but asked of the user every time.

## U²-Net, u2netp (bundled model)

`app/src/main/assets/models/u2netp_fp16.tflite`, 2,351,420 bytes,
sha256 `a7e5136001ac05a83f82e8b7d2fe1076e1ece9983d24c48b0fb4ccb7e171eeac`.

- **Upstream.** <https://github.com/xuebinqin/U-2-Net>, Apache License 2.0 (repository licence;
  last push 2024-06). Weights: u2netp, 4.7 MB.
- **Source of the file converted.** rembg's mirror of the same weights as ONNX,
  <https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx>,
  sha256 `309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8`.
- **Conversion.** Constants folded with onnxslim, then onnx2tf 1.27.10 (TensorFlow 2.19) with a
  static input of 1 x 3 x 320 x 320; the float16 output is the one bundled. Checked against the
  ONNX model on a test picture: largest difference 0.071 on a 0..1 map, the same mask by eye.
- **Input and output.** NHWC float32, RGB divided by the brightest channel and then normalised
  with ImageNet's mean and deviation. Output 0 is the fused probability map; the six side outputs
  are training aids and are ignored.
- **Runs per picture.** One or two: the whole picture, then the subject's padded box for more
  detail unless that box is nearly the whole picture. When, and what happens to the answer, is in
  [depth-effect.md](depth-effect.md).
- The licence text and this provenance ship in the APK as
  `assets/licences/APACHE-u2netp-litert.txt`.

## Lawnicons 2.19.0, bundled as Palicons (bundled data)

`app/src/main/assets/palicons/glyphs.tsv` (10,240 glyphs, 4.5 MB, 1.3 MB compressed in the APK)
and `appfilter.tsv` (22,779 components), built by `tools/fetch-lawnicons.sh` from
<https://github.com/LawnchairLauncher/lawnicons/archive/refs/tags/v2.19.0.tar.gz>, pinned by
sha256 `128f7b438d181421562d7fa215b7d4077045dafca0e5974963c8c676db7fb217`. Apache License 2.0
(Lawnchair Launcher and the Lawnicons contributors); the licence ships as
`assets/licences/APACHE-lawnicons.txt`.

- **Why.** The themed icon looks need a glyph for every app, and most apps ship no monochrome
  layer. Lawnicons is that glyph set (decided 2026-11-27). Data, not code: no Gradle dependency,
  read through `parseSvgGlyph` and drawn by `launcher/palicons/GlyphDrawable`.
- **Changes.** Whitespace collapsed; `xmlns`, `id`, line caps and joins dropped (every stroke is
  drawn round). Dynamic calendar entries point at a static calendar glyph. `PaliconsPackTest` parses every glyph and
  checks every filter entry points at one. `PaliconsPathTest` (instrumented) runs every path through the platform's `PathParser`.
- **Cost.** Read on first use, off the main thread (about 180 ms on the emulator); the SVG text
  stays as bytes, about 4.5 MB of heap, plus the component map.

## Lucide icons, lucide-static 1.61.0 (bundled data)

`app/src/main/assets/lucide/icons.tsv`, 2171 icons, built by `tools/fetch-lucide.sh` from
<https://registry.npmjs.org/lucide-static/-/lucide-static-1.61.0.tgz>, pinned by
sha256 `62773cd2ee411ad2e37c1973d1e4c4b49f9a6c57da6b5d5d0abca08756ba75f1`. ISC License (Lucide
Icons and Contributors); the licence ships as `assets/licences/ISC-lucide.txt`.

- **Why.** Glyphs for the corner button, picked by search (round 23, approved by the user on
  2026-11-08). Data, not code: no Gradle dependency, drawn through the same `parseSvgGlyph` that
  checks an imported SVG, and `LucideCatalogTest` parses every icon.
- **Cost.** The TSV (557 KB) is the only addition to the APK; nothing is loaded until the picker or a
  chosen Lucide glyph asks for it.

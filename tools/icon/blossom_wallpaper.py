"""Renders Palvera's default wallpapers, portrait and landscape, into the app's bundled assets.

Takes the blossom path from the launcher icon, draws blossom_wallpaper.js on a canvas in headless
Chromium (1080x2400 and 2400x1080) and saves each screenshot as a JPEG.

    python3 tools/icon/blossom_wallpaper.py    # needs chromium and ImageMagick (magick)
"""

import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ICON = ROOT / "app/src/main/res/drawable/ic_launcher_foreground.xml"
SCRIPT = Path(__file__).with_name("blossom_wallpaper.js")
ASSETS = ROOT / "app/src/main/assets/wallpapers"
LAYOUTS = {"portrait": (1080, 2400), "landscape": (2400, 1080)}

PAGE = """<!doctype html><meta charset="utf-8">
<style>html, body {{ margin: 0; background: #000 }} canvas {{ display: block }}</style>
<svg width="0" height="0" style="position: absolute"><path id="blossom" d="{path}"/></svg>
<canvas id="wallpaper" width="{width}" height="{height}"></canvas>
<script>window.LAYOUT_NAME = "{layout}";</script>
<script>{script}</script>
"""


def main() -> int:
    match = re.search(r'android:pathData="([^"]+)"', ICON.read_text())
    if not match:
        print(f"no pathData in {ICON}", file=sys.stderr)
        return 1
    browser = shutil.which("chromium") or shutil.which("google-chrome-stable")
    if not browser or not shutil.which("magick"):
        print("needs chromium (or google-chrome-stable) and magick on PATH", file=sys.stderr)
        return 1

    for layout, (width, height) in LAYOUTS.items():
        output = ASSETS / f"blossom-{layout}.jpg"
        render(browser, match.group(1), layout, width, height, output)
        print(f"wrote {output.relative_to(ROOT)}")
    return 0


def render(browser: str, path: str, layout: str, width: int, height: int, output: Path) -> None:
    with tempfile.TemporaryDirectory() as work:
        page = Path(work, "wallpaper.html")
        shot = Path(work, "wallpaper.png")
        page.write_text(PAGE.format(path=path, width=width, height=height, layout=layout, script=SCRIPT.read_text()))
        subprocess.run(
            [browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
             f"--window-size={width},{height}", "--virtual-time-budget=6000", f"--screenshot={shot}", page.as_uri()],
            check=True, capture_output=True,
        )
        # 4:4:4 keeps the pink buds from bleeding at their soft edges.
        subprocess.run(["magick", str(shot), "-quality", "92", "-sampling-factor", "4:4:4", str(output)], check=True)


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""Converts the logo SVG into the app's vector drawable, res/drawable/palvera_logo.xml.

    python3 tools/icon/logo_drawable.py

The logo SVG (built by wordmark.py) is one path. Compose's vector parser fails on a path string
that long ("Unknown command for: R"), so it is split into one path per outline, each hole kept in
the path of the outline around it so that even-odd filling still cuts it out.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets/icons/palvera_logo-pale.svg"
TARGET = ROOT / "app/src/main/res/drawable/palvera_logo.xml"
# The blossom's eye on its own, so settings can draw it in the accent over the logo (user, 2026-12-02).
EYE_TARGET = ROOT / "app/src/main/res/drawable/palvera_logo_eye.xml"
DP_PER_UNIT = 0.5

HEADER = """<?xml version="1.0" encoding="utf-8"?>
<!--
  The Palvera logo: blossom and PALVERA wordmark in Limelight caps, one colour, for dark grounds.
  Generated from assets/icons/palvera_logo-pale.svg by tools/icon/logo_drawable.py; regenerate,
  never edit the paths by hand. One path per outline with its holes: Compose's vector parser fails
  on a single path string this long. Its fill is replaced by a tint where it is drawn.
  VectorPath is ignored: the outlines carry the logo's seams, and it is drawn once, in the settings
  hero, never animated, so the long paths cost one parse.
-->
"""

EYE_HEADER = """<?xml version="1.0" encoding="utf-8"?>
<!--
  The blossom's eye of the Palvera logo alone, on the logo's own canvas, so settings can draw it in
  the accent exactly over palvera_logo.xml, which leaves it out. Generated with palvera_logo.xml by
  tools/icon/logo_drawable.py; regenerate, never edit the path by hand.
-->
"""


def bounds(subpath):
    numbers = [float(n) for n in re.findall(r"-?\d+(?:\.\d+)?", subpath)]
    xs, ys = numbers[0::2], numbers[1::2]
    return min(xs), min(ys), max(xs), max(ys)


def inside(inner, outer):
    return inner[0] >= outer[0] and inner[1] >= outer[1] and inner[2] <= outer[2] and inner[3] <= outer[3]


def main():
    svg = SOURCE.read_text()
    view_x, view_y, view_w, view_h = (float(v) for v in re.search(r'viewBox="([^"]+)"', svg).group(1).split())
    data = re.search(r' d="([^"]+)"', svg).group(1)
    subpaths = ["M" + part.strip() for part in data.split("M") if part.strip()]
    boxes = [bounds(p) for p in subpaths]
    # Commands are absolute M/L/C/Z only, so splitting at M keeps every subpath self-contained.
    assert not re.search(r"[a-z]", data.replace("e-", "")), "relative commands would break the split"

    outlines = []
    for index, box in enumerate(boxes):
        if not any(other != index and inside(box, outer) for other, outer in enumerate(boxes)):
            outlines.append([index])
    for index, box in enumerate(boxes):
        if any(index in group for group in outlines):
            continue
        holder = next(group for group in outlines if inside(box, boxes[group[0]]))
        holder.append(index)

    lines = [
        HEADER,
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    xmlns:tools="http://schemas.android.com/tools"',
        '    tools:ignore="VectorPath"',
        f'    android:width="{view_w * DP_PER_UNIT:.1f}dp"',
        f'    android:height="{view_h * DP_PER_UNIT:.1f}dp"',
        f'    android:viewportWidth="{view_w:.1f}"',
        f'    android:viewportHeight="{view_h:.1f}">',
        "",
        "    <group",
        f'        android:translateX="{-view_x:.1f}"',
        f'        android:translateY="{-view_y:.1f}">',
    ]
    # An island inside a hole (two boxes round it) is the blossom's eye; the letters have none.
    eye = [i for i, box in enumerate(boxes) if sum(inside(box, other) for j, other in enumerate(boxes) if j != i) == 2]
    assert eye, "no eye found in the blossom"

    def paths(groups):
        out = []
        for group in groups:
            path = " ".join(subpaths[i] for i in group)
            out += [
                "        <path",
                '            android:fillColor="#FFE9EEF7"',
                '            android:fillType="evenOdd"',
                f'            android:pathData="{path}" />',
            ]
        return out

    body = paths([[i for i in group if i not in eye] for group in outlines])
    TARGET.write_text("\n".join(lines + body + ["    </group>", "</vector>", ""]))
    print(f"{TARGET.relative_to(ROOT)}: {len(outlines)} paths from {len(subpaths)} outlines")
    eye_lines = [EYE_HEADER] + lines[1:]
    EYE_TARGET.write_text("\n".join(eye_lines + paths([eye]) + ["    </group>", "</vector>", ""]))
    print(f"{EYE_TARGET.relative_to(ROOT)}: {len(eye)} outline(s)")


if __name__ == "__main__":
    main()

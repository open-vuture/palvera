#!/usr/bin/env python3
"""Converts the mark of the OpenVuture logo SVG (the fox, without the word) into
res/drawable/openvuture_mark.xml.

    python3 tools/icon/openvuture_drawable.py

The logo (assets/icons/openvuture-logo.svg, the house mark from the OpenVuture site) nests groups
whose transforms are only translations and uniform scales, so each becomes a vector <group>
with the same translate and scale; nothing is flattened or rounded.
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets/icons/openvuture-logo.svg"
MARK_TARGET = ROOT / "app/src/main/res/drawable/openvuture_mark.xml"

# The mark's box in the logo's viewBox, measured on a render of the mark group alone, with a hair
# of air: x 33.2-181.1, y 1.2-98.1.
MARK_BOX = (32.0, 0.5, 150.0, 99.0)
SVG = "{http://www.w3.org/2000/svg}"
DP_PER_UNIT = 0.5

HEADER = """<?xml version="1.0" encoding="utf-8"?>
<!--
  The OpenVuture logo, one colour, tinted where it is drawn. Generated from
  assets/icons/openvuture-logo.svg by tools/icon/openvuture_drawable.py; regenerate, never edit by hand.
  VectorPath is ignored: drawn once, on the Palvera settings page, never animated.
-->
"""


def group_attributes(transform):
    if not transform:
        return []
    translate = re.fullmatch(r"translate\(([-\d.e]+),([-\d.e]+)\)", transform)
    if translate:
        return [f'android:translateX="{translate[1]}"', f'android:translateY="{translate[2]}"']
    matrix = re.fullmatch(r"matrix\(([-\d.e]+),0,0,([-\d.e]+),([-\d.e]+),([-\d.e]+)\)", transform)
    if matrix and matrix[1] == matrix[2]:
        # SVG matrix(s,0,0,s,x,y) is translate(x,y) after scale(s), which is the order a group applies.
        return [
            f'android:scaleX="{matrix[1]}"', f'android:scaleY="{matrix[2]}"',
            f'android:translateX="{matrix[3]}"', f'android:translateY="{matrix[4]}"',
        ]
    raise SystemExit(f"unsupported transform {transform!r}: only translate and uniform matrix")


def walk(element, depth, lines):
    indent = "    " * depth
    for child in element:
        if child.tag == SVG + "g":
            lines.append(f"{indent}<group {' '.join(group_attributes(child.get('transform')))}>")
            walk(child, depth + 1, lines)
            lines.append(f"{indent}</group>")
        elif child.tag == SVG + "path":
            lines.append(
                f'{indent}<path android:fillColor="#FF000000" android:fillType="evenOdd" '
                f'android:pathData="{child.get("d")}" />'
            )


def write(target, width, height, body, header_name):
    lines = [
        HEADER.replace("The OpenVuture logo", header_name).rstrip(),
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    xmlns:tools="http://schemas.android.com/tools"',
        '    tools:ignore="VectorPath"',
        f'    android:width="{width * DP_PER_UNIT:.1f}dp"',
        f'    android:height="{height * DP_PER_UNIT:.1f}dp"',
        f'    android:viewportWidth="{width}"',
        f'    android:viewportHeight="{height}">',
    ] + body + ["</vector>", ""]
    target.write_text("\n".join(lines))
    print(f"{target.relative_to(ROOT)} written")


def write_mark(svg):
    """The root group holds the word first and the mark second; only the mark, cropped to MARK_BOX."""
    outer = next(child for child in svg if child.tag == SVG + "g")
    word, mark = [child for child in outer if child.tag == SVG + "g"]
    left, top, width, height = MARK_BOX
    body = [f'    <group android:translateX="{-left}" android:translateY="{-top}">',
            f"        <group {' '.join(group_attributes(outer.get('transform')))}>",
            f"            <group {' '.join(group_attributes(mark.get('transform')))}>"]
    walk(mark, 4, body)
    body += ["            </group>", "        </group>", "    </group>"]
    write(MARK_TARGET, width, height, body, "The OpenVuture mark (the fox, no word)")


def main():
    # Only the mark is drawn in the app (Settings, About); the full logo with its word is not.
    write_mark(ET.parse(SOURCE).getroot())

if __name__ == "__main__":
    main()

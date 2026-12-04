"""Builds Palvera's logo: the launcher icon's blossom with the name in Limelight's Art Deco caps.

The word is drawn as outlines, not set as text. Each letter is one clean shape (filled as the font
fills it), slanted, and slid under the letter before it until they touch and then a little
further. The blossom lies in front on the P. Every shape is cut wherever a shape in front of it lies,
with a seam of SEAM units, so the logo is flat in one colour on any ground.

Writes assets/icons/palvera_logo-{night,pale}.svg and the README banners
assets/icons/palvera_banner-{black,white}.png (transparent, 1900x1000, rendered with rsvg-convert).

    python3 -m venv /tmp/blossom-venv && /tmp/blossom-venv/bin/pip install 'shapely>=2' fonttools
    /tmp/blossom-venv/bin/python tools/icon/wordmark.py
"""
import subprocess
import sys
from pathlib import Path

from fontTools.pens.basePen import BasePen
from fontTools.ttLib import TTFont
from shapely import affinity
from shapely.geometry import LineString, Polygon
from shapely.ops import polygonize, unary_union

WORD = "PALVERA"
SLANT_DEG = 10
SEAM = 4.0          # in units where the cap height is 100
CAP = 100.0
MAX_HIDDEN = 0.04   # a letter may lose at most this share of its area under the one in front
BLOOM = 1.4         # blossom diameter, in cap heights
TUCK = 2            # how far each letter slides under the one in front, past touching
REACH = 0.25        # how far the front petal reaches into the P's stem, as a share of its width

ROOT = Path(__file__).resolve().parents[2]
# Unmodified upstream file (SIL OFL, Reserved Font Name "Limelight"): only its outlines are used.
FONT = ROOT / "tools/icon/fonts/Limelight-Regular.ttf"
ICONS = ROOT / "assets/icons"
NIGHT = "#16213A"
PALE = "#E9EEF7"
BANNER = (1900, 1000)


class FlattenPen(BasePen):
    """Collects each contour as a list of points, curves flattened."""

    def __init__(self, glyphset):
        super().__init__(glyphset)
        self.contours, self.current = [], []

    def _moveTo(self, p):
        self.current = [p]

    def _lineTo(self, p):
        self.current.append(p)

    def _curveToOne(self, p1, p2, p3):
        p0 = self.current[-1]
        for i in range(1, 17):
            t = i / 16
            u = 1 - t
            self.current.append(tuple(u**3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t**3 * d
                                      for a, b, c, d in zip(p0, p1, p2, p3)))

    def _qCurveToOne(self, p1, p2):
        p0 = self.current[-1]
        for i in range(1, 13):
            t = i / 12
            u = 1 - t
            self.current.append(tuple(u * u * a + 2 * u * t * b + t * t * c for a, b, c in zip(p0, p1, p2)))

    def _closePath(self):
        if len(self.current) > 2:
            self.contours.append(self.current)
        self.current = []

    _endPath = _closePath


def glyph_shape(font, ch, scale):
    """One letter as a single clean polygon, filled as the font fills it, y pointing down."""
    gs = font.getGlyphSet()
    pen = FlattenPen(gs)
    gs[font.getBestCmap()[ord(ch)]].draw(pen)
    # Filled is what the font's nonzero rule fills: the plane is cut into faces along every
    # contour, and a face is ink when the contours around it do not cancel out. This holds for
    # TrueType and CFF winding alike and for contours that overlap.
    rings = [[(x * scale, -y * scale) for x, y in c] for c in pen.contours]
    def signed_area(ring):
        return sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(ring, ring[1:] + ring[:1]))
    contours = [(Polygon(r).buffer(0), 1 if signed_area(r) > 0 else -1) for r in rings]
    faces = polygonize(unary_union([LineString(r + r[:1]) for r in rings]))
    ink = [f for f in faces
           if sum(sign for poly, sign in contours if poly.contains(f.representative_point())) != 0]
    shape = unary_union(ink).buffer(0.01).buffer(-0.01)
    return affinity.skew(shape, xs=-SLANT_DEG, origin=(0, 0))


def slide_under(front, back, tuck):
    """x shift that puts `back` just touching `front` from the right, then `tuck` further under it."""
    gap = front.bounds[2] - back.bounds[0] + 5
    s = gap
    while not affinity.translate(back, s, 0).intersects(front) and s > gap - 400:
        s -= 0.5
    s -= tuck
    cover = front.buffer(SEAM)
    while affinity.translate(back, s, 0).intersection(cover).area / back.area > MAX_HIDDEN:
        s += 0.5
    return s


def ring_d(ring):
    pts = list(ring.coords)
    return "M" + " L".join(f"{x:.2f} {y:.2f}" for x, y in pts[:-1]) + " Z"


def shape_d(shape):
    polys = getattr(shape, "geoms", [shape])
    out = []
    for p in polys:
        if p.is_empty:
            continue
        out.append(ring_d(p.exterior))
        out += [ring_d(r) for r in p.interiors]
    return " ".join(out)


def lockup(font, blossom_shape):
    os2 = font["OS/2"]
    scale = CAP / os2.sCapHeight
    letters = []
    for ch in WORD:
        g = glyph_shape(font, ch, scale)
        if letters:
            g = affinity.translate(g, slide_under(letters[-1], g, TUCK), 0)
        letters.append(g)

    # Blossom: centred on the capitals, left of the P.
    minx, miny, maxx, maxy = blossom_shape.bounds
    size = CAP * BLOOM
    b = affinity.scale(blossom_shape, size / (maxx - minx), size / (maxx - minx), origin=(0, 0))
    bx0, by0, bx1, by1 = b.bounds
    b = affinity.translate(b, -bx1 + letters[0].bounds[0], -CAP / 2 - (by0 + by1) / 2)
    # The blossom's furthest petal tip reaches `reach` of the way across the P's stem, at the tip's height.
    tip_x = b.bounds[2]
    tip_y = max(b.exterior.coords if hasattr(b, "exterior") else [c for g in b.geoms for c in g.exterior.coords],
                key=lambda c: c[0])[1]
    row = LineString([(-1000, tip_y), (1000, tip_y)])
    p_row = letters[0].intersection(row)
    stem = min(getattr(p_row, "geoms", [p_row]), key=lambda g: g.bounds[0])
    b = affinity.translate(b, stem.bounds[0] + (stem.bounds[2] - stem.bounds[0]) * REACH - tip_x, 0)

    # Front to back: blossom, P, A, ... Each piece loses what lies in front of it, plus the seam,
    # cut along the exact outline. No rounding afterwards: it would erase Limelight's hairlines.
    # The doodle is an outline; the letters are cut by its whole silhouette, so none shows inside it.
    silhouette = unary_union([Polygon(g.exterior) for g in getattr(b, "geoms", [b])])
    pieces, front = [b], silhouette
    for shape in letters:
        pieces.append(shape.difference(front.buffer(SEAM, join_style="round")))
        front = unary_union([front, shape])
    union = unary_union(pieces)
    x0, y0, x1, y1 = union.bounds
    return (x0, y0, x1 - x0, y1 - y0), " ".join(shape_d(p) for p in pieces)


def svg(box, path, colour, width=None, height=None):
    x, y, w, h = box
    size = f' width="{width}" height="{height}"' if width else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x:.1f} {y:.1f} {w:.1f} {h:.1f}"{size}>'
            f'<path fill="{colour}" fill-rule="evenodd" d="{path}"/></svg>\n')


def main():
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import blossom
    box, path = lockup(TTFont(FONT), blossom.blossom())
    for name, colour in (("night", NIGHT), ("pale", PALE)):
        (ICONS / f"palvera_logo-{name}.svg").write_text(svg(box, path, colour))
    # Banners: the logo at 84 % of the width, centred on a transparent canvas of BANNER size.
    x, y, w, h = box
    bw, bh = BANNER
    view_w = w / 0.84
    view_h = view_w * bh / bw
    canvas = (x - (view_w - w) / 2, y - (view_h - h) / 2, view_w, view_h)
    for name, colour in (("black", NIGHT), ("white", PALE)):
        out = ICONS / f"palvera_banner-{name}.png"
        subprocess.run(["rsvg-convert", "-w", str(bw), "-h", str(bh), "-o", str(out)],
                       input=svg(canvas, path, colour, bw, bh).encode(), check=True)
    print("wrote", ", ".join(sorted(p.name for p in ICONS.glob("palvera_*"))))


if __name__ == "__main__":
    main()

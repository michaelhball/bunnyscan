"""Writes every bunnyscan launcher icon file from one set of shapes.

The icon is the bunny family's ears on a page with a folded corner, crossed by a scan line. Shapes are drawn on
the family's 512 x 512 grid, the area a launcher shows.

Run from the repo root, then render the PNGs:
    python3 tools/make_icon.py
    tools/render-icons.sh

To change the background colour, set PALETTE to another key of PALETTES and run both commands again.
"""

import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# bg1 and bg2 run diagonally from the top left. accent fills the inner ears and the folded corner and tints the
# scan line; ink draws the text lines on the page.
PALETTES = {
    "graphite": {"bg1": "#334155", "bg2": "#0F172A", "accent": "#6EE7B7", "ink": "#34D399", "splash": "#1E293B"},
    "teal": {"bg1": "#0D9488", "bg2": "#115E59", "accent": "#99F6E4", "ink": "#2DD4BF", "splash": "#0F766E"},
    "green": {"bg1": "#16A34A", "bg2": "#14532D", "accent": "#BBF7D0", "ink": "#4ADE80", "splash": "#15803D"},
}
PALETTE = "graphite"
WHITE = "#FFFFFF"

# The family's ear outlines and inner ears, shared with bunnypod, discogs alert and bunny doctor.
EARS = [
    "M205.43,253.03 C147.93,198.18 93.13,92.12 146.98,69.26 C200.83,46.41 239.06,159.5 238.57,238.97 Z",
    "M273.43,238.97 C272.94,159.5 311.17,46.41 365.02,69.26 C418.87,92.12 364.07,198.18 306.57,253.03 Z",
]
INNER_EARS = [
    "M202.46,199.97 C194.73,203.26 168.97,172.25 153.88,136.71 C145.3,116.5 146.59,96.59 156.75,92.28 "
    "C166.91,87.96 182.12,100.87 190.7,121.08 C205.79,156.62 210.2,196.69 202.46,199.97 Z",
    "M309.54,199.97 C301.8,196.69 306.21,156.62 321.3,121.08 C329.88,100.87 345.09,87.96 355.25,92.28 "
    "C365.41,96.59 366.7,116.5 358.12,136.71 C343.03,172.25 317.27,203.26 309.54,199.97 Z",
]

# Page geometry: left edge, top edge, width, height, corner radius, size of the folded corner.
X0, Y0, W, H, R, FOLD = 152, 214, 208, 248, 20, 52
X1, Y1 = X0 + W, Y0 + H
# Text lines: centre height and length as a share of the space between the page margins.
LINES = [(284, 0.6), (322, 1.0), (400, 1.0), (434, 0.72)]
LINE_H, LINE_MARGIN = 16, 32
# Scan line: centre height, how far it reaches past each side of the page, and its thickness.
BEAM_Y, BEAM_REACH, BEAM_H = 361, 42, 13
# Soft bands either side of the scan line: thickness and opacity.
GLOW = [(46, 0.22), (28, 0.4)]
# The monochrome icon has no colours, so its parts are separated by gaps of this size.
MONO_GAP, MONO_BEAM_H = 8, 16

TOP, BOTTOM = 52, Y1
SCALE = min(1.0, 405 / (BOTTOM - TOP))
SHIFT = 256 - (TOP + BOTTOM) / 2


def num(v, places=2):
    return f"{v:.{places}f}".rstrip("0").rstrip(".")


def exact(v):
    """Scale and offset values, which need more places than coordinates."""
    return num(v, 6)


def stadium(x1, x2, y, h):
    """A bar with round ends, centred on height y."""
    r = h / 2
    return (f"M{num(x1 + r)},{num(y - r)} H{num(x2 - r)} A{num(r)},{num(r)} 0 0 1 {num(x2 - r)},{num(y + r)} "
            f"H{num(x1 + r)} A{num(r)},{num(r)} 0 0 1 {num(x1 + r)},{num(y - r)} Z")


def page_body():
    """The page with its top-right corner cut off along the fold."""
    return (f"M{num(X0 + R)},{Y0} H{X1 - FOLD} L{X1},{Y0 + FOLD} V{Y1 - R} A{R},{R} 0 0 1 {X1 - R},{Y1} "
            f"H{X0 + R} A{R},{R} 0 0 1 {X0},{Y1 - R} V{Y0 + R} A{R},{R} 0 0 1 {X0 + R},{Y0} Z")


def fold_flap():
    """The folded-down corner, a triangle under the cut with a rounded inner corner."""
    x, y = X1 - FOLD, Y0 + FOLD
    return f"M{x},{Y0} V{y - 10} Q{x},{y} {x + 10},{y} H{X1} Z"


def text_lines():
    x1, x2 = X0 + LINE_MARGIN, X1 - LINE_MARGIN
    return [stadium(x1, x1 + (x2 - x1) * share, y, LINE_H) for y, share in LINES]


def beam(h):
    return stadium(X0 - BEAM_REACH, X1 + BEAM_REACH, BEAM_Y, h)


def colour_shapes(p):
    """Every shape of the colour icon, back to front, as (path, colour, opacity)."""
    shapes = [(d, WHITE, 1) for d in EARS] + [(d, p["accent"], 1) for d in INNER_EARS]
    shapes += [(page_body(), WHITE, 1), (fold_flap(), p["accent"], 1)]
    shapes += [(d, p["ink"], 1) for d in text_lines()]
    shapes += [(beam(h), p["accent"], a) for h, a in GLOW] + [(beam(BEAM_H), WHITE, 1)]
    return shapes


def mono_shapes():
    """One-colour shapes for Android's themed icons. Each path fills its first outline and cuts out the rest."""
    gap = MONO_GAP
    beam_top, beam_bottom = BEAM_Y - MONO_BEAM_H / 2 - gap, BEAM_Y + MONO_BEAM_H / 2 + gap
    # The page above the scan line has a square notch where the folded corner sits, so a gap outlines the fold.
    upper = (f"M{X0 + R},{Y0} H{X1 - FOLD - gap} V{Y0 + FOLD + gap} H{X1} V{num(beam_top)} H{X0} V{Y0 + R} "
             f"A{R},{R} 0 0 1 {X0 + R},{Y0} Z")
    lower = (f"M{X0},{num(beam_bottom)} H{X1} V{Y1 - R} A{R},{R} 0 0 1 {X1 - R},{Y1} H{X0 + R} "
             f"A{R},{R} 0 0 1 {X0},{Y1 - R} Z")
    lines = text_lines()
    upper_lines = [d for d, (y, _) in zip(lines, LINES) if y < BEAM_Y]
    lower_lines = [d for d, (y, _) in zip(lines, LINES) if y > BEAM_Y]
    return [
        *(outer + " " + inner for outer, inner in zip(EARS, INNER_EARS)),
        " ".join([upper, *upper_lines]),
        " ".join([lower, *lower_lines]),
        fold_flap(),
        beam(MONO_BEAM_H),
    ]


def write(path, text):
    with open(os.path.join(ROOT, path), "w") as fh:
        fh.write(text)


def svg(p):
    """The whole icon as a square, as Google Play and pre-Android 8 launchers show it."""
    body = "".join(f'<path d="{d}" fill="{c}"' + (f' opacity="{a}"' if a != 1 else "") + "/>"
                   for d, c, a in colour_shapes(p))
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">\n'
            f'<!-- Written by tools/make_icon.py. -->\n'
            f'<defs><linearGradient id="bg" x2="1" y2="1"><stop offset="0" stop-color="{p["bg1"]}"/>'
            f'<stop offset="1" stop-color="{p["bg2"]}"/></linearGradient></defs>\n'
            f'<rect width="512" height="512" fill="url(#bg)"/>\n'
            f'<g transform="translate(256 256) scale({exact(SCALE)}) translate(-256 {exact(SHIFT - 256)})">{body}</g>\n'
            f'</svg>\n')


VECTOR_HEAD = """<?xml version="1.0" encoding="utf-8"?>
<!-- Written by tools/make_icon.py; edit that script, not this file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
"""

# An adaptive icon is 108 units wide and a launcher shows the middle 72, so the 512 grid is scaled to 72 units
# and moved 18 units in from each edge.
GRID = (f'    <group android:scaleX="{exact(72 / 512)}" android:scaleY="{exact(72 / 512)}" '
        f'android:translateX="18" android:translateY="18">\n'
        f'        <group android:scaleX="{exact(SCALE)}" android:scaleY="{exact(SCALE)}" '
        f'android:translateX="{exact(256 - 256 * SCALE)}" android:translateY="{exact(256 + SCALE * (SHIFT - 256))}">\n')
GRID_END = "        </group>\n    </group>\n</vector>\n"


def argb(hex_colour, alpha=1.0):
    return "#" + f"{round(alpha * 255):02X}" + hex_colour.lstrip("#").upper()


def foreground(p):
    paths = "".join(f'            <path android:fillColor="{argb(c, a)}" android:pathData="{d}" />\n'
                    for d, c, a in colour_shapes(p))
    return VECTOR_HEAD + GRID + paths + GRID_END


def monochrome():
    paths = "".join(f'            <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" '
                    f'android:pathData="{d}" />\n' for d in mono_shapes())
    return VECTOR_HEAD + GRID + paths + GRID_END


def background(p):
    return VECTOR_HEAD + f"""    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="18"
                android:startY="18"
                android:endX="90"
                android:endY="90">
                <item android:offset="0" android:color="{p["bg1"]}" />
                <item android:offset="1" android:color="{p["bg2"]}" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
"""


def colors(p):
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Written by tools/make_icon.py. The splash screen needs one solid colour, so it takes the middle of the
     icon's gradient. -->
<resources>
    <color name="splash_background">{p["splash"]}</color>
</resources>
"""


def main():
    p = PALETTES[PALETTE]
    write("tools/icon.svg", svg(p))
    write("app/src/main/res/drawable/ic_launcher_foreground.xml", foreground(p))
    write("app/src/main/res/drawable/ic_launcher_monochrome.xml", monochrome())
    write("app/src/main/res/drawable/ic_launcher_background.xml", background(p))
    write("app/src/main/res/values/colors.xml", colors(p))


if __name__ == "__main__":
    main()

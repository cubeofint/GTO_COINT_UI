"""Normalises one menu icon: re-centres its glyph and scales it to a target glyph width.

Usage: python src/tools/icon_tune.py icon_discord.png 89
The width is in the 128 px source grid; the tile draws the whole square at ~52% of its side,
so +1 source px is roughly +0.3 screen px at 100% UI scale.
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ICONS = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_ui",
                     "textures", "gui", "menu", "icons")
SIZE = 128


def normalise(name: str, glyph_width: int) -> None:
    path = os.path.join(ICONS, name)
    img = Image.open(path).convert("RGBA")
    alpha = img.split()[3]
    bbox = alpha.getbbox()
    glyph = img.crop(bbox)
    ratio = glyph_width / float(glyph.width)
    glyph = glyph.resize((glyph_width, max(1, round(glyph.height * ratio))), Image.LANCZOS)

    out = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    x = (SIZE - glyph.width) / 2.0
    y = (SIZE - glyph.height) / 2.0
    out.alpha_composite(glyph, (round(x), round(y)))
    out.save(path)
    print(name, "glyph", glyph.size, "bbox", out.split()[3].getbbox())


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: icon_tune.py <icon.png> <glyph width in 128 grid>")
    normalise(sys.argv[1], int(sys.argv[2]))

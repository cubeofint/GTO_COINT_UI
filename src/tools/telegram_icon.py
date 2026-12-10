"""Renders the Telegram paper-plane glyph as a white 128x128 menu icon.

The plane shape is the second subpath of the Simple Icons 'telegram' mark,
lifted out so the tile matches the other glyph-only icons (no filled circle).
"""
import io
import os

from PIL import Image

PLANE = (
    "M16.906 7.224c.1-.002.321.023.465.14a.506.506 0 0 1 .171.325"
    "c.016.093.036.306.02.472-.18 1.898-.962 6.502-1.36 8.627"
    "-.168.9-.499 1.201-.82 1.23-.696.065-1.225-.46-1.9-.902"
    "-1.056-.693-1.653-1.124-2.678-1.8-1.185-.78-.417-1.21.258-1.91"
    ".177-.184 3.247-2.977 3.307-3.23.007-.032.014-.15-.056-.212"
    "s-.174-.041-.249-.024c-.106.024-1.793 1.14-5.061 3.345"
    "-.48.33-.913.49-1.302.48-.428-.008-1.252-.241-1.865-.44"
    "-.752-.245-1.349-.374-1.297-.789.027-.216.325-.437.893-.663"
    " 3.498-1.524 5.83-2.529 6.998-3.014 3.332-1.386 4.025-1.627 4.476-1.635z"
)

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_ui",
                   "textures", "gui", "menu", "icons", "icon_telegram.png")

SVG = (
    '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" '
    'viewBox="0 0 24 24">'
    f'<path d="{PLANE}" fill="#ffffff"/></svg>'
)


def render_svglib() -> Image.Image:
    from reportlab.graphics import renderPM
    from svglib.svglib import svg2rlg

    drawing = svg2rlg(io.BytesIO(SVG.encode("utf-8")))
    data = renderPM.drawToString(drawing, fmt="PNG", dpi=72, bg=None)
    return Image.open(io.BytesIO(data)).convert("RGBA")


def main():
    img = render_svglib()
    print("raw", img.size)
    # renderPM leaves an opaque black plate behind the white path: rebuild the icon from
    # luminance so only the glyph survives, with clean straight alpha.
    rgb = img.convert("RGB")
    mask = rgb.convert("L").point(lambda v: 255 if v > 40 else 0)
    glyph = Image.new("RGBA", img.size, (255, 255, 255, 0))
    glyph.putalpha(mask)
    bbox = mask.getbbox()
    glyph = glyph.crop(bbox)
    side = max(glyph.size)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(glyph, ((side - glyph.width) // 2, (side - glyph.height) // 2))
    target = 112  # slightly larger than the sibling icons so the plane reads well
    scaled = square.resize((target, target), Image.LANCZOS)
    out = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    out.paste(scaled, ((128 - target) // 2, (128 - target) // 2))
    out.save(OUT)
    print("saved", OUT, out.size, out.split()[3].getextrema())


if __name__ == "__main__":
    main()

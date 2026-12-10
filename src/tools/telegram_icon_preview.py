"""Renders reference Telegram marks for review (official circle mark + our glyph)."""
import io
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_ui",
                   "textures", "gui", "menu", "icons")

OFFICIAL = (
    "M11.944 0A12 12 0 0 0 0 12a12 12 0 0 0 12 12 12 12 0 0 0 12-12A12 12 0 0 0 12 0"
    "a12 12 0 0 0-.056 0zm4.962 7.224c.1-.002.321.023.465.14a.506.506 0 0 1 .171.325"
    "c.016.093.036.306.02.472-.18 1.898-.962 6.502-1.36 8.627-.168.9-.499 1.201-.82 1.23"
    "-.696.065-1.225-.46-1.9-.902-1.056-.693-1.653-1.124-2.678-1.8"
    "-1.185-.78-.417-1.21.258-1.91.177-.184 3.247-2.977 3.307-3.23"
    ".007-.032.014-.15-.056-.212s-.174-.041-.249-.024c-.106.024-1.793 1.14-5.061 3.345"
    "-.48.33-.913.49-1.302.48-.428-.008-1.252-.241-1.865-.44-.752-.245-1.349-.374-1.297-.789"
    ".027-.216.325-.437.893-.663 3.498-1.524 5.83-2.529 6.998-3.014"
    " 3.332-1.386 4.025-1.627 4.476-1.635z"
)


def render(path_d, fill_rule="nonzero"):
    from reportlab.graphics import renderPM
    from svglib.svglib import svg2rlg

    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" '
           f'viewBox="0 0 24 24"><path d="{path_d}" fill="#ffffff" '
           f'fill-rule="{fill_rule}"/></svg>')
    drawing = svg2rlg(io.BytesIO(svg.encode("utf-8")))
    data = renderPM.drawToString(drawing, fmt="PNG", dpi=72, bg=None)
    return Image.open(io.BytesIO(data)).convert("RGBA")


def main():
    official = render(OFFICIAL).resize((256, 256), Image.LANCZOS)
    ours = Image.open(os.path.join(OUT, "icon_telegram.png")).resize((256, 256), Image.LANCZOS)

    canvas = Image.new("RGBA", (256 * 2 + 24, 256), (12, 20, 36, 255))
    canvas.alpha_composite(official, (0, 0))
    canvas.alpha_composite(ours, (280, 0))
    dst = os.path.join(os.environ.get("TEMP", "."), "opencode", "tg_compare.png")
    canvas.save(dst)
    print(dst)


if __name__ == "__main__":
    main()

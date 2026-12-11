"""Stargate Foundry GT design generator.

Writes:
  docs/design/stargate_foundry.md                       (design document)
  src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/*.png
  src/main/resources/assets/coint_recipes/models/block/stargate_foundry_casing.json
  src/main/resources/assets/coint_recipes/blockstates/stargate_foundry_casing.json
  src/main/resources/assets/coint_recipes/models/item/stargate_foundry_casing.json
  src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/*.png
  src/main/resources/assets/coint_recipes/models/block/machines/stargate_foundry/controller_base.json
  docs/design/previews/stargate_foundry/*.png

No Java, no geo/animation, no other machine's files.
"""
from __future__ import annotations

import json
import math
import os
from collections import Counter
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]  # .../src/tools -> repo root
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "coint_recipes"
DOC = ROOT / "docs" / "design"
PREV = DOC / "previews" / "stargate_foundry"

CASING = "stargate_foundry_casing"
CONTROLLER = "stargate_foundry"
NS = "coint_recipes"

# ---------------------------------------------------------------------------
# palette
# ---------------------------------------------------------------------------
DEEP = (11, 17, 24, 255)
DARK = (22, 33, 44, 255)
MID = (34, 48, 62, 255)
LIGHT = (51, 70, 90, 255)
EDGE = (74, 100, 128, 255)
SHINE = (112, 142, 168, 255)
BLACK = (8, 11, 15, 255)
CYAN_D = (42, 127, 158, 255)
CYAN = (79, 195, 217, 255)
CYAN_L = (159, 243, 255, 255)
CYAN_W = (232, 255, 255, 255)
RED_D = (90, 22, 32, 255)
RED = (163, 38, 56, 255)
RED_L = (224, 68, 79, 255)
RED_W = (255, 138, 138, 255)
GOLD_D = (138, 90, 30, 255)
GOLD = (217, 154, 43, 255)
GOLD_L = (255, 211, 107, 255)


def new(w=16, h=16, color=(0, 0, 0, 0)):
    return Image.new("RGBA", (w, h), color)


def rect(d, x0, y0, x1, y1, c):
    d.rectangle([x0, y0, x1, y1], fill=c)


def px(d, x, y, c):
    d.point((x, y), fill=c)


def bolts(d, positions, light=GOLD_L, base=GOLD, dark=GOLD_D):
    for x, y in positions:
        px(d, x, y, dark)
        px(d, x + 1, y, base)
        px(d, x, y + 1, base)
        px(d, x + 1, y + 1, light)


def border(im):
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 15, 15], outline=BLACK)


# ---------------------------------------------------------------------------
# casing textures
# ---------------------------------------------------------------------------


def _casing_base():
    """Common 16x16 frame, panel, bolts and symmetric wear."""
    im = new(16, 16, DARK)
    d = ImageDraw.Draw(im)
    # outer frame
    rect(d, 0, 0, 15, 15, DARK)
    d.rectangle([0, 0, 15, 15], outline=DEEP)
    # inner panel
    rect(d, 1, 1, 14, 14, MID)
    d.line([(1, 1), (14, 1)], fill=EDGE)
    d.line([(1, 1), (1, 14)], fill=EDGE)
    d.line([(1, 14), (14, 14)], fill=DARK)
    d.line([(14, 1), (14, 14)], fill=DARK)
    # recessed field
    rect(d, 4, 4, 11, 11, DARK)
    d.line([(4, 4), (11, 4)], fill=EDGE)
    d.line([(4, 4), (4, 11)], fill=EDGE)
    d.line([(4, 11), (11, 11)], fill=BLACK)
    d.line([(11, 4), (11, 11)], fill=BLACK)
    # corner bolts
    bolts(d, [(2, 2), (12, 2), (2, 12), (12, 12)])
    # symmetric wear
    for x, y, c in ((3, 2, LIGHT), (12, 2, LIGHT),
                    (3, 7, LIGHT), (12, 7, LIGHT),
                    (7, 2, DEEP), (8, 2, DEEP),
                    (2, 9, DEEP), (13, 9, DEEP),
                    (3, 13, DEEP), (12, 13, DEEP)):
        px(d, x, y, c)
    return im, d


def casing_side_centered():
    """Variant 1: symmetric V, 2 px apex on columns 7-8."""
    im, d = _casing_base()
    # filled chevron band with a 2 px flat apex
    poly = [(3, 10), (7, 6), (8, 6), (12, 10),
            (12, 12), (8, 8), (7, 8), (3, 12)]
    d.polygon(poly, fill=RED)
    d.line([(3, 10), (7, 6)], fill=RED_L)
    d.line([(8, 6), (12, 10)], fill=RED_L)
    d.line([(3, 12), (7, 8)], fill=RED_D)
    d.line([(8, 8), (12, 12)], fill=RED_D)
    # cyan core, centered
    d.line([(5, 9), (7, 7)], fill=CYAN)
    d.line([(8, 7), (10, 9)], fill=CYAN)
    px(d, 7, 7, CYAN_L)
    px(d, 8, 7, CYAN_L)
    # tips
    px(d, 3, 10, RED_W)
    px(d, 12, 10, RED_W)
    border(im)
    return im


def casing_side_diamond():
    """Variant 2: centered solid diamond / gate arrowhead with a cyan bar."""
    im, d = _casing_base()
    # diamond inside the panel, symmetric about x=7.5
    poly = [(7, 4), (8, 4), (11, 7), (11, 8),
            (8, 11), (7, 11), (4, 8), (4, 7)]
    d.polygon(poly, fill=RED, outline=RED_D)
    # lit upper edges / dark lower edges
    d.line([(4, 7), (7, 4)], fill=RED_L)
    d.line([(8, 4), (11, 7)], fill=RED_L)
    d.line([(4, 8), (7, 11)], fill=RED_D)
    d.line([(8, 11), (11, 8)], fill=RED_D)
    # cyan horizontal core through the middle
    d.line([(5, 7), (10, 7)], fill=CYAN_D)
    d.line([(5, 8), (10, 8)], fill=CYAN)
    px(d, 7, 8, CYAN_L)
    px(d, 8, 8, CYAN_L)
    # bright tips
    px(d, 4, 7, RED_W)
    px(d, 4, 8, RED_W)
    px(d, 11, 7, RED_W)
    px(d, 11, 8, RED_W)
    border(im)
    return im


def casing_side_conduit():
    """Variant 3: vertical energy conduit, red edge accents, no triangle."""
    im, d = _casing_base()
    # red edge stripes (mirrored)
    d.rectangle([2, 3, 3, 12], fill=RED_D)
    d.line([(2, 3), (2, 12)], fill=RED)
    d.line([(3, 3), (3, 12)], fill=BLACK)
    d.rectangle([12, 3, 13, 12], fill=RED_D)
    d.line([(13, 3), (13, 12)], fill=RED)
    d.line([(12, 3), (12, 12)], fill=BLACK)
    # conduit channel
    d.rectangle([6, 2, 9, 13], fill=DEEP)
    d.rectangle([6, 2, 9, 13], outline=BLACK)
    # cyan core
    d.rectangle([7, 3, 8, 12], fill=CYAN)
    d.line([(7, 3), (7, 12)], fill=CYAN_L)
    d.line([(8, 3), (8, 12)], fill=CYAN_L)
    # clamps
    for y in (4, 8, 12):
        d.rectangle([5, y, 10, y + 1], fill=EDGE)
        d.line([(5, y), (10, y)], fill=SHINE)
        d.line([(5, y + 1), (10, y + 1)], fill=BLACK)
    border(im)
    return im


def casing_side():
    """The shipped side texture: centered diamond (variant 2)."""
    return casing_side_diamond()


def casing_top():
    im = new(16, 16, DARK)
    d = ImageDraw.Draw(im)
    rect(d, 0, 0, 15, 15, DARK)
    d.rectangle([0, 0, 15, 15], outline=DEEP)
    rect(d, 1, 1, 14, 14, MID)
    d.line([(1, 1), (14, 1)], fill=EDGE)
    d.line([(1, 1), (1, 14)], fill=EDGE)
    d.line([(1, 14), (14, 14)], fill=DARK)
    # vent well
    d.ellipse([3, 3, 12, 12], fill=DEEP, outline=BLACK)
    d.ellipse([4, 4, 11, 11], fill=DARK)
    # red ring + cyan inner ring
    d.ellipse([4, 4, 11, 11], outline=RED)
    d.ellipse([5, 5, 10, 10], outline=CYAN_D)
    # spokes
    d.line([(8, 4), (8, 5)], fill=LIGHT)
    d.line([(8, 10), (8, 11)], fill=LIGHT)
    d.line([(4, 8), (5, 8)], fill=LIGHT)
    d.line([(10, 8), (11, 8)], fill=LIGHT)
    # hub
    px(d, 8, 8, GOLD)
    px(d, 7, 8, GOLD_D)
    px(d, 8, 7, GOLD_L)
    # corner bolts and bevel
    bolts(d, [(2, 2), (12, 2), (2, 12), (12, 12)])
    px(d, 1, 1, SHINE)
    px(d, 14, 14, BLACK)
    border(im)
    return im


def casing_bottom():
    im = new(16, 16, DEEP)
    d = ImageDraw.Draw(im)
    rect(d, 0, 0, 15, 15, DEEP)
    d.rectangle([0, 0, 15, 15], outline=BLACK)
    rect(d, 1, 1, 14, 14, DARK)
    d.line([(1, 1), (14, 1)], fill=MID)
    d.line([(1, 1), (1, 14)], fill=MID)
    d.line([(1, 14), (14, 14)], fill=BLACK)
    # X brace
    for (x0, y0, x1, y1) in ((3, 3, 12, 12), (12, 3, 3, 12)):
        d.line([(x0, y0), (x1, y1)], fill=MID)
        d.line([(x0, y0 + 1), (x1, y1 + 1)], fill=BLACK)
        d.line([(x0 + 1, y0), (x1 + 1, y1)], fill=LIGHT)
    # central pad
    rect(d, 6, 6, 9, 9, DARK)
    d.rectangle([6, 6, 9, 9], outline=BLACK)
    px(d, 7, 7, GOLD)
    px(d, 8, 7, GOLD_L)
    # corner bolts (plain steel, no gold on the underside)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        px(d, x, y, BLACK)
        px(d, x + 1, y, MID)
        px(d, x, y + 1, MID)
        px(d, x + 1, y + 1, LIGHT)
    border(im)
    return im


# ---------------------------------------------------------------------------
# controller overlay
# ---------------------------------------------------------------------------


def overlay_frame(active=False, frame=0):
    """Returns (base, emissive) 16x16 for one overlay frame.

    A 12x12 control plate inset by 2 px so the casing border stays visible.
    """
    base = new(16, 16, (0, 0, 0, 0))
    em = new(16, 16, (0, 0, 0, 0))
    d = ImageDraw.Draw(base)
    de = ImageDraw.Draw(em)

    # plate 2..13, frame and bevel
    d.rectangle([2, 2, 13, 13], fill=DEEP)
    d.rectangle([3, 3, 12, 12], fill=DARK)
    d.line([(3, 3), (12, 3)], fill=LIGHT)
    d.line([(3, 3), (3, 12)], fill=LIGHT)
    d.line([(3, 12), (12, 12)], fill=BLACK)
    d.line([(12, 3), (12, 12)], fill=BLACK)
    # frame gold bolts
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px(d, x, y, GOLD_D)
        px(d, x + 1 if x == 2 else x - 1, y, GOLD)
        px(d, x, y + 1 if y == 2 else y - 1, GOLD)
    # status LED
    d.rectangle([3, 3, 4, 4], fill=BLACK)
    led = CYAN_L if active else CYAN_D
    px(d, 3, 3, led)
    px(de, 3, 3, led)
    if active:
        px(d, 4, 3, CYAN_W)
        px(de, 4, 3, CYAN_W)
    # left status bars
    for k in range(2 if active else 1):
        y = 5 + k
        c = CYAN_L if active else CYAN_D
        d.line([(3, y), (5, y)], fill=c)
        de.line([(3, y), (5, y)], fill=c)
    # screen 7x4 at x=6..12, y=3..6
    d.rectangle([6, 3, 12, 6], fill=(5, 14, 20, 255))
    d.rectangle([6, 3, 12, 6], outline=(10, 34, 42, 255))
    for gx in (8, 10):
        d.line([(gx, 4), (gx, 5)], fill=(10, 40, 50, 255))
    if active:
        # waveform (1 px), shifts with the frame
        wave = [(7, 5), (8, 4), (9, 5), (10, 4), (11, 5)] if frame % 2 == 0 else \
               [(7, 4), (8, 5), (9, 4), (10, 5), (11, 4)]
        for i in range(len(wave) - 1):
            x0, y0 = wave[i]
            x1, y1 = wave[i + 1]
            d.line([(x0, y0), (x1, y1)], fill=CYAN)
            de.line([(x0, y0), (x1, y1)], fill=CYAN_L)
        sy = 4 + (frame % 2)
        d.line([(7, sy), (11, sy)], fill=CYAN_L)
        de.line([(7, sy), (11, sy)], fill=CYAN_L)
    else:
        # standby: one dim trace, no animation
        d.line([(7, 5), (11, 5)], fill=CYAN_D)
        de.line([(7, 5), (11, 5)], fill=CYAN_D)
    # red alarm pixel
    px(d, 11, 5, RED_L if active else RED_D)
    if active:
        px(de, 11, 5, RED_L)

    # central chevron: apex (8,7), legs to (4,9)/(11,9)
    d.line([(4, 9), (8, 7)], fill=RED_L if active else RED)
    d.line([(8, 7), (11, 9)], fill=RED_L if active else RED)
    d.line([(4, 10), (8, 8), (11, 10)], fill=RED if active else RED_D)
    d.line([(5, 10), (8, 9), (10, 10)], fill=RED_D)
    core = CYAN_L if active else CYAN_D
    d.line([(5, 10), (8, 9), (10, 10)], fill=core)
    de.line([(5, 10), (8, 9), (10, 10)], fill=core)
    px(d, 8, 9, CYAN_W if active else CYAN)
    px(de, 8, 9, CYAN_W if active else CYAN)
    px(d, 4, 9, RED_W)
    px(d, 11, 9, RED_W)

    # progress bar y=11..12
    d.rectangle([3, 11, 12, 12], fill=(7, 13, 18, 255))
    d.rectangle([3, 11, 12, 12], outline=BLACK)
    fill = 1 + (frame * 2 if active else 0)
    fill = min(fill, 9)
    d.line([(4, 11), (3 + fill, 11)], fill=RED if active else RED_D)
    de.line([(4, 11), (3 + fill, 11)], fill=RED_L if active else RED_D)
    lx = 3 + fill
    if lx <= 11:
        px(d, lx, 11, CYAN_L if active else CYAN)
        px(de, lx, 11, CYAN_L if active else CYAN)
    # bottom rail
    d.line([(3, 13), (12, 13)], fill=EDGE if active else MID)
    # grime
    px(d, 12, 7, BLACK)
    px(d, 3, 8, DEEP)
    return base, em


def overlay_idle():
    return overlay_frame(False, 0)


def overlay_active_strip():
    bases, ems = [], []
    for f in range(6):
        b, e = overlay_frame(True, f)
        bases.append(b)
        ems.append(e)
    strip = new(16, 96)
    estrip = new(16, 96)
    for i, (b, e) in enumerate(zip(bases, ems)):
        strip.paste(b, (0, i * 16))
        estrip.paste(e, (0, i * 16))
    return strip, estrip


# ---------------------------------------------------------------------------
# models
# ---------------------------------------------------------------------------


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def write_models():
    side = f"{NS}:block/{CASING}/side"
    top = f"{NS}:block/{CASING}/top"
    bottom = f"{NS}:block/{CASING}/bottom"

    casing_model = {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "particle": side,
            "side": side,
            "top": top,
            "bottom": bottom,
        },
    }
    write_json(ASSETS / "models" / "block" / f"{CASING}.json", casing_model)
    write_json(ASSETS / "blockstates" / f"{CASING}.json", {
        "variants": {"": {"model": f"{NS}:block/{CASING}"}}
    })
    write_json(ASSETS / "models" / "item" / f"{CASING}.json", {
        "parent": f"{NS}:block/{CASING}"
    })

    base = {
        "parent": "block/block",
        "textures": {
            "particle": side,
            "side": side,
            "top": top,
            "bottom": bottom,
        },
        "elements": [
            {
                "from": [0, 0, 0],
                "to": [16, 16, 16],
                "faces": {
                    "down": {"texture": "#bottom", "cullface": "down"},
                    "up": {"texture": "#top", "cullface": "up"},
                    "north": {"texture": "#side", "cullface": "north"},
                    "south": {"texture": "#side", "cullface": "south"},
                    "west": {"texture": "#side", "cullface": "west"},
                    "east": {"texture": "#side", "cullface": "east"},
                },
            }
        ],
    }
    write_json(ASSETS / "models" / "block" / "machines" / CONTROLLER / "controller_base.json", base)


# ---------------------------------------------------------------------------
# preview renderer
# ---------------------------------------------------------------------------


def _font(size=20):
    for name in ("arial.ttf", "segoeui.ttf", "consola.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except Exception:
            pass
    return ImageFont.load_default()


def _quad(dst, tex, quad, uv, shade=1.0):
    """Rasterise a 16x16 texture into a screen-space quad (two triangles)."""
    p = [tuple(q) for q in quad]
    u = [tuple(q) for q in uv]
    xs = [q[0] for q in p]
    ys = [q[1] for q in p]
    x0, x1 = int(math.floor(min(xs))), int(math.ceil(max(xs)))
    y0, y1 = int(math.floor(min(ys))), int(math.ceil(max(ys)))
    x0, y0 = max(0, x0), max(0, y0)
    x1, y1 = min(dst.width - 1, x1), min(dst.height - 1, y1)
    if x1 < x0 or y1 < y0:
        return
    tex = tex.convert("RGBA")
    tp = tex.load()
    dp = dst.load()
    for tri in ((0, 1, 2), (0, 2, 3)):
        a, b, c = tri
        xa, ya = p[a]; xb, yb = p[b]; xc, yc = p[c]
        den = (yb - yc) * (xa - xc) + (xc - xb) * (ya - yc)
        if abs(den) < 1e-9:
            continue
        bx0 = max(x0, int(math.floor(min(xa, xb, xc))))
        bx1 = min(x1, int(math.ceil(max(xa, xb, xc))))
        by0 = max(y0, int(math.floor(min(ya, yb, yc))))
        by1 = min(y1, int(math.ceil(max(ya, yb, yc))))
        for yy in range(by0, by1 + 1):
            py = yy + 0.5
            for xx in range(bx0, bx1 + 1):
                pxx = xx + 0.5
                w0 = ((yb - yc) * (pxx - xc) + (xc - xb) * (py - yc)) / den
                w1 = ((yc - ya) * (pxx - xc) + (xa - xc) * (py - yc)) / den
                w2 = 1.0 - w0 - w1
                if w0 < -1e-6 or w1 < -1e-6 or w2 < -1e-6:
                    continue
                tx = w0 * u[a][0] + w1 * u[b][0] + w2 * u[c][0]
                ty = w0 * u[a][1] + w1 * u[b][1] + w2 * u[c][1]
                ix = max(0, min(15, int(tx)))
                iy = max(0, min(15, int(ty)))
                r, g, bb, aa = tp[ix, iy]
                if aa == 0:
                    continue
                r = int(r * shade); g = int(g * shade); bb = int(bb * shade)
                if aa == 255:
                    dp[xx, yy] = (r, g, bb, 255)
                else:
                    dr, dg, db, da = dp[xx, yy]
                    al = aa / 255.0
                    dp[xx, yy] = (int(r * al + dr * (1 - al)),
                                  int(g * al + dg * (1 - al)),
                                  int(bb * al + db * (1 - al)), 255)


def render_block(side, top, bottom, overlay=None, size=640, scale=17.0):
    bg = Image.new("RGBA", (size, size), (0, 0, 0, 255))
    # studio gradient
    d = ImageDraw.Draw(bg)
    for y in range(size):
        t = y / (size - 1)
        c = (int(10 + 12 * t), int(15 + 18 * t), int(20 + 24 * t), 255)
        d.line([(0, y), (size - 1, y)], fill=c)
    # soft shadow
    sh = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ds = ImageDraw.Draw(sh)
    cx, cy = size // 2, int(size * 0.73)
    ds.ellipse([cx - 160, cy - 34, cx + 160, cy + 34], fill=(0, 0, 0, 120))
    sh = sh.filter(ImageFilter.GaussianBlur(18))
    bg.alpha_composite(sh)

    # projection: unit = scale px
    ox, oy = size / 2, size * 0.66
    s = scale

    def P(x, y, z):
        return (ox + (x - z) * 0.8660254 * s,
                oy - y * s + (x + z) * 0.5 * s)

    front_tex = side
    if overlay is not None:
        base = side.copy()
        base.alpha_composite(overlay)
        front_tex = base

    # top
    _quad(bg, top,
          [P(0, 16, 0), P(16, 16, 0), P(16, 16, 16), P(0, 16, 16)],
          [(0, 0), (16, 0), (16, 16), (0, 16)], 1.0)
    # right (+X)
    _quad(bg, side,
          [P(16, 0, 0), P(16, 0, 16), P(16, 16, 16), P(16, 16, 0)],
          [(0, 16), (16, 16), (16, 0), (0, 0)], 0.70)
    # front (+Z)
    _quad(bg, front_tex,
          [P(0, 0, 16), P(16, 0, 16), P(16, 16, 16), P(0, 16, 16)],
          [(0, 16), (16, 16), (16, 0), (0, 0)], 0.88)

    # silhouette outline
    d = ImageDraw.Draw(bg)
    sil = [P(0, 0, 16), P(16, 0, 16), P(16, 0, 0), P(16, 16, 0),
           P(0, 16, 0), P(0, 16, 16), P(0, 0, 16)]
    d.line(sil, fill=(4, 7, 10, 255), width=2, joint="curve")
    return bg.convert("RGB")


def labelled(img, title, sub="", size=20):
    im = img.convert("RGBA")
    d = ImageDraw.Draw(im)
    f = _font(size)
    fs = _font(max(12, size - 5))
    d.rectangle([0, 0, im.width, 46], fill=(5, 9, 13, 200))
    d.text((14, 6), title, font=f, fill=(200, 240, 250, 255))
    if sub:
        d.text((14, 28), sub, font=fs, fill=(130, 170, 190, 255))
    return im.convert("RGB")


def previews():
    side = casing_side()
    top = casing_top()
    bottom = casing_bottom()
    PREV.mkdir(parents=True, exist_ok=True)

    # texture sheet
    tex_sheet = Image.new("RGB", (3 * 256 + 4 * 20, 256 + 70), (10, 15, 20))
    for i, (name, tex) in enumerate((("side", side), ("top", top), ("bottom", bottom))):
        big = tex.resize((256, 256), Image.NEAREST)
        x = 20 + i * (256 + 20)
        tex_sheet.paste(big.convert("RGB"), (x, 50))
        d = ImageDraw.Draw(tex_sheet)
        d.text((x, 20), name, font=_font(20), fill=(200, 240, 250))
    tex_sheet.save(PREV / "casing_textures.png")

    # single block
    img = render_block(side, top, bottom)
    labelled(img, "Stargate Foundry Casing", "block preview, 16x16 textures").save(
        PREV / "casing_block.png")

    # 3x3 tiled side
    tile = Image.new("RGBA", (48, 48))
    for x in range(3):
        for y in range(3):
            tile.paste(side, (x * 16, y * 16))
    grid = tile.resize((480, 480), Image.NEAREST).convert("RGB")
    d = ImageDraw.Draw(grid)
    for i in range(1, 3):
        d.line([(i * 160, 0), (i * 160, 480)], fill=(5, 8, 12), width=2)
        d.line([(0, i * 160), (480, i * 160)], fill=(5, 8, 12), width=2)
    labelled(grid, "Casing side, 3x3 tiling", "16 px per block").save(
        PREV / "casing_tiling.png")

    # side variants (studies; the chosen one is shipped as side.png)
    variants = [
        ("1. Centered V", casing_side_centered(), "symmetric V, 2 px apex"),
        ("2. Diamond (chosen)", casing_side_diamond(), "arrowhead + cyan bar"),
        ("3. Conduit / Ring", casing_side_conduit(), "GT energy channel"),
    ]
    for i, (name, tex, sub) in enumerate(variants):
        tex.save(PREV / f"casing_side_variant_{i + 1}.png")
    cell = 12
    tw = 16 * cell
    sheet_w = 3 * (tw + 24) + 24
    sheet_h = 40 + tw + 18 + 128 + 24
    vsheet = Image.new("RGB", (sheet_w, sheet_h), (10, 15, 20))
    dv = ImageDraw.Draw(vsheet)
    for i, (name, tex, sub) in enumerate(variants):
        x = 24 + i * (tw + 24)
        dv.text((x, 8), name, font=_font(16), fill=(200, 240, 250))
        dv.text((x, 28), sub, font=_font(11), fill=(130, 170, 190))
        big = tex.resize((tw, tw), Image.NEAREST).convert("RGB")
        vsheet.paste(big, (x, 44))
        dv.rectangle([x - 1, 43, x + tw, 44 + tw], outline=(40, 56, 72))
        # 2x2 tiling below
        t2 = Image.new("RGB", (32, 32))
        for tx in range(2):
            for ty in range(2):
                t2.paste(tex.convert("RGB"), (tx * 16, ty * 16))
        t2 = t2.resize((128, 128), Image.NEAREST)
        vsheet.paste(t2, (x + (tw - 128) // 2, 44 + tw + 18))
        dv.line([(x + (tw - 128) // 2 + 64, 44 + tw + 18),
                 (x + (tw - 128) // 2 + 64, 44 + tw + 18 + 128)], fill=(5, 8, 12))
        dv.line([(x + (tw - 128) // 2, 44 + tw + 18 + 64),
                 (x + (tw - 128) // 2 + 128, 44 + tw + 18 + 64)], fill=(5, 8, 12))
    vsheet.save(PREV / "casing_side_variants.png")

    # structure palette (existing GTOCore blocks are chips, not generated textures)
    pal = Image.new("RGB", (760, 220), (10, 15, 20))
    dp = ImageDraw.Draw(pal)
    items = [
        ("F", "gtocore:photonium_frame", (92, 112, 132), "existing GTOCore"),
        ("B", "stargate_foundry_casing", None, "generated side texture"),
        ("G", "gtocore:infinity_glass", (64, 162, 186), "existing GTOCore"),
        ("D", "gtocore:space_elevator_support", (48, 62, 78), "existing GTOCore"),
    ]
    for i, (ch, name, color, note) in enumerate(items):
        x = 20 + i * 180
        dp.text((x, 12), ch, font=_font(26), fill=(220, 245, 255))
        if color is None:
            chip = side.resize((96, 96), Image.NEAREST).convert("RGB")
        else:
            chip = Image.new("RGB", (96, 96), color)
            dc = ImageDraw.Draw(chip)
            for yy in range(0, 96, 8):
                dc.line([(0, yy), (95, yy)], fill=tuple(min(255, c + 10) for c in color))
        pal.paste(chip, (x, 48))
        dp.rectangle([x - 1, 47, x + 96, 48 + 96], outline=(40, 56, 72))
        dp.text((x, 154), name, font=_font(9), fill=(200, 240, 250))
        dp.text((x, 174), note, font=_font(8), fill=(130, 170, 190))
    pal.save(PREV / "structure_palette.png")

    # overlays
    idle, idle_em = overlay_idle()
    active_strip, active_em_strip = overlay_active_strip()
    pre = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # preview controller with overlay idle / active frame 3
    c_idle = render_block(side, top, bottom, overlay=idle)
    labelled(c_idle, "Controller - idle", "casing + overlay_front.png").save(
        PREV / "controller_idle.png")
    frame3 = active_strip.crop((0, 3 * 16, 16, 4 * 16))
    c_act = render_block(side, top, bottom, overlay=frame3)
    labelled(c_act, "Controller - active", "casing + overlay_front_active.png (frame 3/6)").save(
        PREV / "controller_active.png")

    # overlay sheet: idle + 6 active frames
    cell = 8
    sheet = Image.new("RGB", (7 * (16 * cell + 16) + 16, 16 * cell + 90), (10, 15, 20))
    d = ImageDraw.Draw(sheet)
    frames = [("idle", idle), ("a0", active_strip.crop((0, 0, 16, 16))),
              ("a1", active_strip.crop((0, 16, 16, 32))),
              ("a2", active_strip.crop((0, 32, 16, 48))),
              ("a3", active_strip.crop((0, 48, 16, 64))),
              ("a4", active_strip.crop((0, 64, 16, 80))),
              ("a5", active_strip.crop((0, 80, 16, 96)))]
    for i, (name, tex) in enumerate(frames):
        x = 16 + i * (16 * cell + 16)
        y = 56
        # checkerboard for transparency
        for cy in range(16):
            for cx in range(16):
                c = (28, 36, 44) if (cx + cy) % 2 else (20, 28, 36)
                d.rectangle([x + cx * cell, y + cy * cell,
                             x + (cx + 1) * cell - 1, y + (cy + 1) * cell - 1], fill=c)
        big = tex.resize((16 * cell, 16 * cell), Image.NEAREST)
        sheet.paste(big.convert("RGB"), (x, y), big)
        d.text((x, 30), name, font=_font(18), fill=(200, 240, 250))
    sheet.save(PREV / "overlay_frames.png")

    # emissive sheet
    esheet = Image.new("RGB", (7 * (16 * cell + 16) + 16, 16 * cell + 90), (4, 8, 12))
    d = ImageDraw.Draw(esheet)
    eframes = [("idle_em", idle_em)] + [
        (f"a{i}_em", active_em_strip.crop((0, i * 16, 16, (i + 1) * 16)))
        for i in range(6)]
    for i, (name, tex) in enumerate(eframes):
        x = 16 + i * (16 * cell + 16)
        y = 56
        d.rectangle([x, y, x + 16 * cell - 1, y + 16 * cell - 1], fill=(4, 8, 12))
        big = tex.resize((16 * cell, 16 * cell), Image.NEAREST)
        esheet.paste(big.convert("RGB"), (x, y), big)
        d.text((x, 30), name, font=_font(18), fill=(200, 240, 250))
    esheet.save(PREV / "overlay_emissive_frames.png")


# ---------------------------------------------------------------------------
# pattern (abstract, for the doc)
# ---------------------------------------------------------------------------

W, H, D = 15, 11, 15


def build_pattern():
    g = [[['.' for _ in range(W)] for _ in range(H)] for _ in range(D)]

    def S(x, y, z, c):
        g[x][y][z] = c

    # floor ring y=0
    for x in range(W):
        for z in range(D):
            if x in (0, W - 1) or z in (0, D - 1):
                S(x, 0, z, 'F')
    for (x, z) in [(0, 0), (W - 1, 0), (0, D - 1), (W - 1, D - 1),
                   (2, 2), (W - 3, 2), (2, D - 3), (W - 3, D - 3)]:
        S(x, 0, z, 'D')
    S(7, 0, 14, 'C')

    # vertical columns
    for (x, z) in [(0, 0), (W - 1, 0), (0, D - 1), (W - 1, D - 1),
                   (0, 7), (W - 1, 7), (7, 0)]:
        for y in range(1, H):
            S(x, y, z, 'F')
    for x in (3, 11):
        for y in range(3, H):
            S(x, y, 14, 'F')

    # roof ring y=10
    for x in range(W):
        for z in range(D):
            if x in (0, W - 1) or z in (0, D - 1):
                S(x, 10, z, 'F')

    # mid ring y=5, opening left in the front arch
    for x in range(W):
        for z in range(D):
            if x in (0, W - 1) or z in (0, D - 1):
                if z == 14 and 4 <= x <= 10:
                    continue
                S(x, 5, z, 'F')

    # side casing + glass
    for x in (0, W - 1):
        for z in list(range(2, 5)) + list(range(10, 13)):
            for y in (1, 2):
                S(x, y, z, 'B')
            for y in (3, 4):
                S(x, y, z, 'G')

    # back casing + glass
    for x in list(range(2, 5)) + list(range(10, 13)):
        for y in (1, 2):
            S(x, y, 0, 'B')
        for y in (3, 4):
            S(x, y, 0, 'G')

    # front casing + glass
    for x in list(range(3, 6)) + list(range(9, 12)):
        for y in (1, 2):
            S(x, y, 14, 'B')
    for x in list(range(1, 3)) + list(range(12, 14)):
        for y in (1, 2):
            S(x, y, 14, 'B')
        for y in (3, 4):
            S(x, y, 14, 'G')

    # roof cross beams + glass quadrants
    for z in range(1, 14):
        S(7, 10, z, 'F')
    for x in range(1, 14):
        S(x, 10, 7, 'F')
    for x in range(1, 14):
        for z in range(1, 14):
            if x == 7 or z == 7:
                continue
            S(x, 10, z, 'G')

    # gantry crane beam
    for x in range(1, 14):
        S(x, 8, 7, 'F')

    # hatches
    S(3, 2, 0, 'E')
    S(11, 2, 0, 'E')
    S(4, 1, 0, 'M')
    return g


def pattern_counts(g):
    return Counter(c for layer in g for row in layer for c in row)


def layer_text(g):
    out = []
    for y in range(H - 1, -1, -1):
        out.append(f"#### Y = {y}")
        out.append("")
        out.append("```")
        for z in range(D):
            row = ''.join(g[x][y][z] for x in range(W))
            out.append(f"z={-14 + z:>3}  {row}")
        out.append("```")
        out.append("")
    return "\n".join(out)


def pattern_java(g):
    """Java String[][] in FactoryBlockPattern order: LEFT / UP / BACK."""
    lines = [
        "// Stargate Foundry 15x11x15",
        "// aisles = LEFT (X -7..+7, 15 aisles)",
        "// strings = UP (Y 10..0, 11 strings, top first)",
        "// chars = BACK (Z -14..0, 15 chars, back first)",
        "// controller = aisle 7, string 10, char 14",
        "// F frame, B casing, G infinity glass, D support,",
        "// E energy hatch, M maintenance, C controller, . air",
        "public static final String[][] STARGATE_FOUNDRY_PATTERN = {",
    ]
    for x in range(W):
        lines.append("    {")
        for y in range(H - 1, -1, -1):
            row = ''.join(g[x][y][z] for z in range(D))
            lines.append(f'        "{row}",')
        lines.append("    },")
    lines.append("};")
    return "\n".join(lines)


def write_doc(g, cnt):
    counts = {k: v for k, v in cnt.items() if k != '.'}
    nonair = sum(counts.values())
    layers = layer_text(g)
    pattern_array = pattern_java(g)
    doc = f"""# Stargate Foundry — GT-style multiblock design

Status: **design proposal**, 3D models are canceled. The machine is a normal
GTCEu multiblock: visible casing/frame/glass structure + controller with a
front overlay. No GeckoLib, no BER, no 3D overlay.

Machine ID: `coint_recipes:stargate_foundry`
Casing ID: `coint_recipes:stargate_foundry_casing`
Controller ID: `coint_recipes:stargate_foundry`

---

## 1. Names

| Role | EN | RU |
|---|---|---|
| Machine | Stargate Foundry | Литейня звёздных врат |
| Casing | Stargate Foundry Casing | Корпус литейни звёздных врат |
| Controller | Stargate Foundry Controller | Контроллер литейни звёздных врат |
| Main pattern | Chevron Gantry Hall | Шевронная эстакада |
| Simple pattern | Simple Cage | Простая клетка |

---

## 2. Structure

### 2.1. Footprint and controller

| Axis | From | To | Blocks |
|---|---|---|---|
| X | -7 | +7 | 15 |
| Y | 0 | +10 | 11 |
| Z | -14 | 0 | 15 |

- Controller: **front bottom centre**, world `(0, 0, 0)`, facing **+Z**.
  In the layer tables this is the **bottom row centre** cell.
- The body extends to **-Z** (back). The front face is world `Z = 0` (last row
  of every layer table); the back wall is world `Z = -14` (first row).
- The controller block is a normal GT multiblock controller; the structure is
  built around it. There is no hidden 3D model and no block hiding.

### 2.2. Pattern legend

| Char | Block / predicate | Count |
|---|---|---|
| `F` | `gtocore:photonium_frame` — structural frame | {counts.get('F', 0)} |
| `B` | `coint_recipes:stargate_foundry_casing` | {counts.get('B', 0)} |
| `G` | `gtocore:infinity_glass` (fallback `gtocore:chaos_infinity_glass`) | {counts.get('G', 0)} |
| `D` | `gtocore:space_elevator_support` — foundation pads | {counts.get('D', 0)} |
| `E` | casing + `PartAbility.INPUT_ENERGY` (2 placed, max 3) | {counts.get('E', 0)} |
| `M` | casing + `PartAbility.MAINTENANCE` | {counts.get('M', 0)} |
| `C` | controller | {counts.get('C', 0)} |
| `.` | air — `Predicates.any()` | — |

Non-air blocks: **{nonair}** (of 2475 cells, ~{100.0 * nonair / 2475:.1f} %).

Pattern predicates:

```java
.where('F', Predicates.blocks(rl("gtocore", "photonium_frame")))
.where('B', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get()))
.where('G', Predicates.blocks(rl("gtocore", "infinity_glass")))
// fallback for the glass: rl("gtocore", "chaos_infinity_glass")
.where('D', Predicates.blocks(rl("gtocore", "space_elevator_support")))
.where('E', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get())
        .or(Predicates.abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(3)))
.where('M', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get())
        .or(Predicates.abilities(PartAbility.MAINTENANCE)))
.where('C', Predicates.controller(definition))
.where('.', Predicates.any())
```

### 2.3. Layer-by-layer pattern

Read each layer from top to bottom as **Z = -14 (back) … 0 (front)**.
Inside a row, the 15 characters are **X = -7 … +7** (left to right).
`Y = 10` is the roof, `Y = 0` is the floor/controller layer.

{layers}

### 2.4. Key cells (world, relative to the controller)

| Cell | World | Notes |
|---|---|---|
| Controller | `(0, 0, 0)` | front bottom centre, facing +Z |
| Energy hatch 1 | `(-4, 2, -14)` | back wall, left casing panel |
| Energy hatch 2 | `(+4, 2, -14)` | back wall, right casing panel |
| Maintenance | `(-3, 1, -14)` | back wall, left of centre |
| Front arch opening | X `-3…+3`, Y `3…9`, Z `0` | 7×7 decorative mouth |
| Roof skylight | 4 quadrants around the central frame cross | Y=10 |

All hatches are on the **back** wall. The front arch is decorative; do not put
energy/maintenance there.

### 2.5. Buildability / structural notes

- The floor ring at `Y=0` is the foundation. The lower casing panels at
  `Y=1…2` stand on it; the glass at `Y=3…4` stands on the casing.
- The front arch columns at `X=±4, Z=0` stand on the front casing at `Y=1…2`
  and meet the roof ring at `Y=10`.
- The mid ring at `Y=5` ties the columns and caps the lower glass band.
- The roof glass quadrants are supported by the perimeter frame ring and the
  central frame cross (`X=7` / `Z=-7` in pattern coordinates).
- The gantry crane beam at `Y=8` is anchored into the side columns at `Z=-7`;
  no floating blocks.
- The four inner `D` pads sit on the ground inside the hall. They are not
  connected to the shell, but they are placed on the world floor and are
  buildable.
- The upper cage (`Y=6…9`) is intentionally open: a foundry hall, not a sealed
  box. It keeps the structure readable in EMI and lets the controller/overlay
  read from the front. If a sealed box is required, fill the upper bays with
  casing (about +80 `B`), but that is not recommended.

### 2.6. Simple variant (budget)

If {counts.get('F', 0)} frames is too expensive for the pack, use **Simple Cage**:

- remove the `Y=5` mid ring (`-49 F`);
- remove the crane beam (`-13 F`);
- remove the roof cross beams (`-25 F`) and the four glass quadrants; keep a
  7×7 central skylight with its own frame;
- keep the casing band, side/back windows, front arch, energy/maintenance
  positions, and the controller.

Approximate result: ~175 `F`, ~90 `G`, 53 `B`, 8 `D`, 3 hatches, 1 controller.
Same 15×11×15 footprint; same controller position and overlay.

### 2.7. Java pattern (`FactoryBlockPattern` order)

`docs/design/pattern_java.txt` contains the same array. Order:

- **aisles = LEFT** — X `-7…+7`, 15 aisles, left to right;
- **strings = UP** — Y `10…0`, 11 strings, top first;
- **chars = BACK** — Z `-14…0`, 15 chars, back first;
- controller: **aisle 7, string 10, char 14**;
- every string is exactly **15 characters**; `.` is air
  (`.where('.', Predicates.any())`).

The coder must verify the array with `/coint structure export`. If the export
comes out mirrored, reverse only the aisle order; do not flip the strings or
the chars.

```java
{pattern_array}
```

---

## 3. Casing — `coint_recipes:stargate_foundry_casing`

### 3.1. Block properties

| Property | Value |
|---|---|
| ID | `coint_recipes:stargate_foundry_casing` |
| Appearance | full cube, tileable casing |
| Hardness / resistance | `5.0F` / `6.0F` |
| Tool | pickaxe, diamond tier (`mineable/pickaxe`, `needs_diamond_tool`) |
| Sound | `SoundType.METAL` |
| Map color | `MapColor.COLOR_BLACK` |
| `noOcclusion` | `false` (full solid cube) |
| Flammable | no |
| Wrench | optional `gtceu:wrench_pickup` if the pack supports it |

Suggested Java shape (not implemented here; the coder owns registration):

```java
new Block(BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK)
        .strength(5.0F, 6.0F)
        .sound(SoundType.METAL)
        .requiresCorrectToolForDrops());
```

### 3.2. Textures

All 16×16, nearest-neighbour, one palette:

- `side.png` — dark blue-gray plate, gold corner bolts, recessed panel,
  **centered chevron diamond** (red, cyan horizontal core). This is the shipped
  variant. Three studies were generated: centered V, chevron diamond (shipped),
  and conduit/ring; see `casing_side_variants.png`.
- `top.png` — circular vent: dark well, red ring, cyan inner ring, gold hub,
  four gold corner bolts.
- `bottom.png` — darker service face, X-brace, plain steel bolts, small gold
  centre pad. No glow.

Palette anchors: `#0B1118`, `#16212C`, `#22303E`, `#33465A`, `#4A6480`,
`#2A7F9E`, `#4FC3D9`, `#9FF3FF`, `#5A1620`, `#A32638`, `#E0444F`,
`#8A5A1E`, `#D99A2B`, `#FFD36B`.

### 3.3. Model and assets

```
assets/coint_recipes/textures/block/stargate_foundry_casing/side.png
assets/coint_recipes/textures/block/stargate_foundry_casing/top.png
assets/coint_recipes/textures/block/stargate_foundry_casing/bottom.png
assets/coint_recipes/models/block/stargate_foundry_casing.json
assets/coint_recipes/blockstates/stargate_foundry_casing.json   (bonus)
assets/coint_recipes/models/item/stargate_foundry_casing.json    (bonus)
```

The block model is `minecraft:block/cube_bottom_top` with `side` / `top` /
`bottom` and `particle = side`. The blockstate is the default single variant.
The item model parents to the block model.

### 3.4. Casing recipe (proposal)

Type: `gtceu:assembler` — MAX EU/t — **600 ticks** — output **6**.

| Input | Count |
|---|---|
| `gtocore:photonium_frame` | 2 |
| `gtocore:photonium_plate` | 4 |
| `gtocore:infinity_plate` | 2 |
| `gtocore:eternity_plate` | 2 |
| `gtocore:spacetime_plate` | 1 |
| `gtocore:chaos_infinity_alloy_plate` | 1 |
| `gtocore:bedrockium_plate` | 1 |
| `gtocore:space_elevator_support` | 2 |
| `coint_recipes:chevron_actuator` | 1 |
| `#gtceu:circuits/max` | 2 |
| `gtocore:spacetime` fluid | 2000 mB `TODO(verify in EMI)` |
| `gtocore:chaos` fluid | 1000 mB `TODO(verify in EMI)` |

Why 6: the structure uses **53** casings. 53 / 6 = 9 crafts, which is a
reasonable endgame batch. Output 4 would need 14 crafts; output 8 would need 7.
All inputs are existing GTOCore / Loom (Tier 1) materials — **no Foundry
outputs**, so there is no crafting circle.

---

## 4. Controller — `coint_recipes:stargate_foundry`

### 4.1. Registration

- `GTRegistrate.multiblock("stargate_foundry", ...)`
- `RotationState.NON_Y_AXIS` (4 horizontal facings; no up/down).
- `appearanceBlock(coint_recipes:stargate_foundry_casing)`.
- The controller is a normal `MetaMachineBlock`; no GeckoLib, no BER.
- The base model is a full cube with the casing textures; the front overlay is
  a quad rendered by `WorkableCasingMachineRenderer`.

### 4.2. Renderer and models

Base model:
`assets/coint_recipes/models/block/machines/stargate_foundry/controller_base.json`
— a full 0…16 cube with `side` / `top` / `bottom` casing textures.

Overlay directory:
`assets/coint_recipes/textures/block/machines/stargate_foundry/`

```
overlay_front.png                    16×16, idle, transparent background
overlay_front_active.png             16×96, 6 frames, active
overlay_front_emissive.png           16×16, idle full-bright
overlay_front_active_emissive.png    16×96, 6 frames, active full-bright
overlay_front_active.png.mcmeta      frametime 4, interpolate false
overlay_front_active_emissive.png.mcmeta
```

Renderer proposal:

```java
public class StargateFoundryRenderer extends WorkableCasingMachineRenderer {{
    public StargateFoundryRenderer() {{
        super(new ResourceLocation("coint_recipes",
                      "block/machines/stargate_foundry/controller_base"),
              new ResourceLocation("coint_recipes",
                      "block/machines/stargate_foundry"),
              false); // not tinted
    }}
}}
```

GT selects `_active` while the machine is working and `_emissive` for the
full-bright pass. The overlay is on the **front** face only; the other five
faces are the casing.

### 4.3. Overlay design

A **12×12 control plate** inset by 2 px, so the casing border stays visible.

- **Idle:** dim cyan status LED, standby screen with one dim trace, dark red
  chevron with a dim cyan core, empty progress bar, gold corner bolts.
- **Active:** bright cyan LED, waveform + moving scanline, bright red/cyan
  chevron, progress bar filling over 6 frames, red alarm pixel.
- **Emissive:** only the LED, status bars, screen traces, chevron core and
  progress bar. The rest is transparent, so the casing does not glow.

The red chevron is the COINT identity; the cyan core ties it to the Stargate
palette. The active strip loops every 24 ticks (6 frames × 4 ticks).

### 4.4. Key recipe — `coint_recipes:stargate_key`

The key is a **non-consumable catalyst** for the controller. Per review, the
key is made first; its recipe does **not** require the controller. It stays per
`COINT_RECIPES.md` (Tier 3, `stargate_assembly`, 12,000 ticks).

Type: `coint_recipes:stargate_assembly` — MAX EU/t — **12,000 ticks** — output **1**.

| Input | Count |
|---|---|
| `coint_recipes:dialing_core` | 1 |
| `coint_recipes:wormhole_stabilizer` | 1 |
| `coint_recipes:zero_point_initiator` | 1 |
| `coint_recipes:gate_address_matrix` | 1 |
| `gtocore:chaos_shard` | 4 |
| `gtocore:infinity_catalyst` | 1 |
| `gtocore:eternity_catalyst` | 1 |
| `gtocore:spacetime_catalyst` | 1 |
| `gtocore:microwormhole_generator` | 1 |
| `gtocore:spacetime` fluid | 4000 mB `TODO(verify in EMI)` |

The key recipe contains **no controller**. It is a Foundry recipe type (or the
later 13×13 Foundry variant, per review); the key is a prerequisite for the
controller, not the other way around.

### 4.5. Controller recipe (proposal)

Type: `gtceu:assembler` — MAX EU/t — **72,000 ticks** (1 hour) — output **1**.

| Input | Count |
|---|---|
| `coint_recipes:stargate_foundry_casing` | 6 |
| `coint_recipes:stargate_key` | 1 (`not_consumable: true`) |
| `coint_recipes:chevron_actuator` | 4 |
| `gtocore:annihilation_constrainer` | 1 |
| `gtocore:graviton_field_constraint_casing` | 1 |
| `gtocore:max_field_generator` | 4 |
| `gtocore:max_emitter` | 4 |
| `gtocore:max_sensor` | 4 |
| `#gtceu:circuits/max` | 8 |
| `gtocore:spacetime` fluid | 16,000 mB `TODO(verify in EMI)` |
| `gtocore:chaos` fluid | 8,000 mB `TODO(verify in EMI)` |

The key is **not consumed**; it remains in the controller as the “key of the
finale”. The key's own recipe (4.4) does not require the controller, so the
chain is **key → controller**, not a circle.

---

## 5. Progression / no-circle check

```
Photonic Loom (Tier 1)  →  Spacetime Chamber (Tier 2)  →  Key (12,000 ticks)
        chevron_actuator        dialing_core                 no controller
                                gate_address_matrix                 |
                                wormhole_stabilizer                 v
                                zero_point_initiator   Controller (72,000 ticks)
                                                       + casing (Loom actuator)
```

- Casing inputs: GTOCore endgame materials + Loom `chevron_actuator`; no
  Foundry output.
- Key inputs: Chamber systems + GTOCore catalysts; no controller.
- Controller inputs: casing + key (non-consumable) + GTOCore endgame parts.
- The controller uses a Foundry output (the key), but the key recipe does not
  require the controller; the review accepts this ordering. The player makes
  the key first, then the controller.

---

## 6. Assets and previews

Textures:
```
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/side.png
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/top.png
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/bottom.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_active.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_emissive.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_active_emissive.png
```

Models:
```
src/main/resources/assets/coint_recipes/models/block/stargate_foundry_casing.json
src/main/resources/assets/coint_recipes/models/block/machines/stargate_foundry/controller_base.json
```

Previews:
- `docs/design/previews/stargate_foundry/casing_block.png`
- `docs/design/previews/stargate_foundry/casing_tiling.png`
- `docs/design/previews/stargate_foundry/casing_textures.png`
- `docs/design/previews/stargate_foundry/casing_side_variants.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_1.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_2.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_3.png`
- `docs/design/previews/stargate_foundry/structure_palette.png`
- `docs/design/previews/stargate_foundry/controller_idle.png`
- `docs/design/previews/stargate_foundry/controller_active.png`
- `docs/design/previews/stargate_foundry/overlay_frames.png`
- `docs/design/previews/stargate_foundry/overlay_emissive_frames.png`

Pattern:
- `docs/design/pattern_java.txt` — code-ready `String[][]` (LEFT / UP / BACK).

---

## 7. Open questions / assumptions

### Verified IDs (per review)

`gtocore:infinity_plate`, `eternity_plate`, `spacetime_plate`,
`chaos_infinity_alloy_plate`, `bedrockium_plate`, `max_field_generator`,
`max_emitter`, `max_sensor`, `infinity_catalyst`, `eternity_catalyst`,
`spacetime_catalyst`, `chaos_shard`, `microwormhole_generator`,
`annihilation_constrainer`, `graviton_field_constraint_casing`,
`infinity_glass`; `coint_recipes:*` IDs per `COINT_RECIPES.md`.

### TODO(verify in EMI)

- `gtocore:photonium_frame`, `gtocore:photonium_plate`,
  `gtocore:space_elevator_support` — used by the old Stargate, re-check.
- `gtocore:spacetime` and `gtocore:chaos` fluids.
- `gtocore:chaos_infinity_glass` fallback.
- New block IDs `coint_recipes:stargate_foundry_casing` and
  `coint_recipes:stargate_foundry` — registration/lang names owned by the coder.

1. **Key.** Included in the controller as `not_consumable: true`; key recipe
   stays per `COINT_RECIPES.md` (12,000 ticks) and must not require the
   controller. Confirm the 13×13 Foundry availability and the recipe editor's
   non-consumable flag.
2. **Energy hatches.** Two placed at `(±4, 2, -14)`; the predicate allows up to
   three (`setMaxGlobalLimited(3)`). Back strip only.
3. **Glass.** `gtocore:infinity_glass` primary; `gtocore:chaos_infinity_glass`
   fallback. The 188 glass cells are unchanged.
4. **Controller occlusion/render type.** The base is a full cube, so
   `noOcclusion` is not required. If GT culls the front face under the overlay,
   add `noOcclusion()` on the controller block and keep the base model solid.
5. **Pattern choice.** Rich (262 F / 188 G / 53 B) is the final machine; the
   simple variant is a fallback only.
6. **Pattern export.** `pattern_java.txt` is in `FactoryBlockPattern` order
   (LEFT / UP / BACK). Verify with `/coint structure export`; mirror = reverse
   only the aisle order.
7. **Roof glass and rain.** The roof is infinity glass; if the pack’s glass is
   not `noOcclusion` or the machine must be weather-sealed, use a solid casing
   roof variant.
8. **Wrench / dismantling.** Decide whether the casing is wrench-pickable and
   whether the controller uses GT’s standard wrench behavior.
9. **Tier gating.** The casing uses the Loom’s `chevron_actuator`; the key uses
   Chamber systems. If the Foundry must be independent, replace them with
   GTOCore parts (for example `gtocore:max_emitter` or
   `gtocore:photonium_plate`).
10. **Casing side variant.** Chevron Diamond is shipped as `side.png`. Centered
    V and Conduit studies are in `casing_side_variants.png`; if art review
    prefers Conduit, swap `side.png` and regenerate `casing_block.png`,
    `casing_tiling.png`, `casing_textures.png`.

---

## 8. Hand-off checklist

- [x] 15×11×15 footprint, controller front bottom centre.
- [x] Layer-by-layer pattern with legend and counts.
- [x] `pattern_java.txt` in FactoryBlockPattern order (15-char rows).
- [x] Energy/maintenance on the back, not the front.
- [x] Casing ID, textures, model, block properties.
- [x] Casing side variants (centered V, diamond, conduit); diamond shipped.
- [x] Controller ID, appearance, base model, 4 overlays + active mcmeta.
- [x] Key recipe (12,000 ticks) + controller recipe (72,000 ticks, key
      non-consumable, no controller in the key recipe).
- [x] Previews for casing, tiling, variants, controller idle/active, overlays.
- [ ] Coder: register blocks, renderer, pattern, shapeInfo, recipes.
- [ ] Reviewer: confirm TODO(verify) IDs, key/13×13 availability, casing
      variant choice.
"""
    (DOC / "stargate_foundry.md").write_text(doc, encoding="utf-8")
    (DOC / "pattern_java.txt").write_text(pattern_array + "\n", encoding="utf-8")
    print("wrote docs/design/stargate_foundry.md")
    print("wrote docs/design/pattern_java.txt")


def main():
    # textures
    tex_dir = ASSETS / "textures" / "block" / CASING
    tex_dir.mkdir(parents=True, exist_ok=True)
    side = casing_side()
    top = casing_top()
    bottom = casing_bottom()
    side.save(tex_dir / "side.png")
    top.save(tex_dir / "top.png")
    bottom.save(tex_dir / "bottom.png")

    ov_dir = ASSETS / "textures" / "block" / "machines" / CONTROLLER
    ov_dir.mkdir(parents=True, exist_ok=True)
    idle, idle_em = overlay_idle()
    active, active_em = overlay_active_strip()
    idle.save(ov_dir / "overlay_front.png")
    idle_em.save(ov_dir / "overlay_front_emissive.png")
    active.save(ov_dir / "overlay_front_active.png")
    active_em.save(ov_dir / "overlay_front_active_emissive.png")
    for name in ("overlay_front_active.png", "overlay_front_active_emissive.png"):
        write_json(ov_dir / (name + ".mcmeta"), {
            "animation": {"frametime": 4, "interpolate": False}
        })

    write_models()
    previews()

    g = build_pattern()
    cnt = pattern_counts(g)
    print("pattern counts:", dict(cnt))
    print("non-air:", sum(v for k, v in cnt.items() if k != '.'))
    print("layers:")
    for y in range(H - 1, -1, -1):
        c = Counter(g[x][y][z] for x in range(W) for z in range(D))
        print(y, dict(c))
    write_doc(g, cnt)
    print("wrote assets + previews + design doc")


if __name__ == "__main__":
    main()

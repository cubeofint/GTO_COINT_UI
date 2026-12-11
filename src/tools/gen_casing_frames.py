"""Framed grey casing textures with CTM wall seams + controller lenses.

The reference: a light industrial-metal panel with a decorative frame on the
outer contour; when blocks connect, the shared edge becomes a plain dark
divider instead of repeating the frame. One 16x16 sprite is used on all six
sides (cube_all), plus a 32x32 LDLib CTM atlas for the wall seams.

Run from the repository root:
    python src/tools/gen_casing_frames.py
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "src" / "main" / "resources" / "assets" / "coint_recipes" / "textures" / "block"
PREV = ROOT / "docs" / "design" / "previews" / "casing_frames"

# ---------------------------------------------------------------------------
# palette: neutral light industrial metal, no navy
# ---------------------------------------------------------------------------
OUTLINE = (0x3A, 0x40, 0x46)
FRAME_D = (0x5A, 0x62, 0x69)
FRAME = (0x7A, 0x83, 0x8B)
FRAME_L = (0xA4, 0xAD, 0xB5)
PANEL_D = (0x6B, 0x73, 0x7A)
PANEL = (0x86, 0x8F, 0x97)
PANEL_L = (0x9E, 0xA8, 0xB0)
RIVET = (0x2B, 0x30, 0x36)
RIVET_L = (0xB4, 0xBD, 0xC5)
SLOT = (0x24, 0x28, 0x2D)


def h(x: int, y: int, salt: int = 0) -> int:
    n = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFFFFFFFF


def metal(x: int, y: int) -> tuple[int, int, int]:
    v = PANEL
    n = h(x // 2, y // 2, 7) % 29
    if n == 0:
        v = PANEL_D
    elif n == 1:
        v = PANEL_L
    # faint horizontal brushed grain
    if y % 4 == 0 and h(x, y, 13) % 3 == 0:
        v = PANEL_D
    return v


CASES = {
    "photonic_loom": {
        "casing": "photonic_loom_casing",
        "machine": "photonic_loom",
        "accent_d": (0x2C, 0x75, 0x84),
        "accent": (0x55, 0xC6, 0xD8),
        "accent_l": (0xAD, 0xF1, 0xFA),
    },
    "spacetime_compression_chamber": {
        "casing": "spacetime_compression_casing",
        "machine": "spacetime_compression_chamber",
        "accent_d": (0x4B, 0x34, 0x78),
        "accent": (0x88, 0x66, 0xC8),
        "accent_l": (0xBE, 0xA6, 0xFF),
    },
    "stargate_foundry": {
        "casing": "stargate_foundry_casing",
        "machine": "stargate_foundry",
        "accent_d": (0x82, 0x4A, 0x26),
        "accent": (0xD2, 0x8A, 0x45),
        "accent_l": (0xF0, 0xC0, 0x74),
    },
}

DIRS = ("up", "down", "left", "right")


def tile(case: dict, conn: dict[str, bool]) -> Image.Image:
    """16x16 full tile for a given connection set.

    Unconnected sides keep the decorative frame. Connected sides let the
    raised panel grow into the former frame band, so two neighbours meet as a
    thin dark divider with only a small panel bevel, not a doubled frame.
    """
    top = not conn.get("up", False)
    bottom = not conn.get("down", False)
    left = not conn.get("left", False)
    right = not conn.get("right", False)

    px0 = 3 if left else 1
    px1 = 12 if right else 14
    py0 = 3 if top else 1
    py1 = 12 if bottom else 14

    im = Image.new("RGBA", (16, 16))

    for y in range(16):
        for x in range(16):
            c = metal(x, y)

            # raised panel, growing into connected edges
            if px0 <= x <= px1 and py0 <= y <= py1:
                if y == py0 or x == px0:
                    c = PANEL_L
                elif y == py1 or x == px1:
                    c = PANEL_D
                else:
                    c = metal(x, y)

            # decorative frame only on unconnected edges
            if top and y <= 2 and 1 <= x <= 14:
                c = OUTLINE if y == 0 else FRAME_L if y == 1 else FRAME_D
            if bottom and y >= 13 and 1 <= x <= 14:
                c = OUTLINE if y == 15 else FRAME_L if y == 14 else FRAME_D
            if left and x <= 2 and 1 <= y <= 14:
                c = OUTLINE if x == 0 else FRAME_L if x == 1 else FRAME_D
            if right and x >= 13 and 1 <= y <= 14:
                c = OUTLINE if x == 15 else FRAME_L if x == 14 else FRAME_D

            # connected edge: plain 1px divider, no frame decoration
            if conn.get("up") and y == 0:
                c = OUTLINE
            if conn.get("down") and y == 15:
                c = OUTLINE
            if conn.get("left") and x == 0:
                c = OUTLINE
            if conn.get("right") and x == 15:
                c = OUTLINE

            im.putpixel((x, y), (*c, 255))

    # corner rivets, only where both adjacent sides are outer contour
    corners = [
        (top and left, 1, 1),
        (top and right, 13, 1),
        (bottom and left, 1, 13),
        (bottom and right, 13, 13),
    ]
    for active, cx, cy in corners:
        if not active:
            continue
        for yy in range(2):
            for xx in range(2):
                im.putpixel((cx + xx, cy + yy), (*RIVET, 255))
        im.putpixel((cx, cy), (*RIVET_L, 255))

    # horizontal grooves in top/bottom frame
    for gy, active in ((2, top), (13, bottom)):
        if active:
            for x in range(5, 11):
                im.putpixel((x, gy), (*SLOT, 255))

    # side vents + accent squares (only on outer contour)
    for side, sx, active in (("left", 1, left), ("right", 13, right)):
        if not active:
            continue
        for y in (3, 7, 11):
            for x in (sx, sx + 1):
                im.putpixel((x, y), (*SLOT, 255))
                im.putpixel((x, y + 1), (*SLOT, 255))
        for y in (5, 9):
            im.putpixel((sx, y), (*case["accent_d"], 255))
            im.putpixel((sx + 1, y), (*case["accent_d"], 255))
            im.putpixel((sx, y + 1), (*case["accent"], 255))
            im.putpixel((sx + 1, y + 1), (*case["accent_l"], 255))

    # tiny rivets at panel corners
    for rx, ry in ((px0, py0), (px1, py0), (px0, py1), (px1, py1)):
        im.putpixel((rx, ry), (*RIVET, 255))

    return im


# ---------------------------------------------------------------------------
# LDLib CTM atlas: 4x4 patches of 8x8, indexed by quadrant and state
# ---------------------------------------------------------------------------
QUADS = {
    3: (0, 0, ("up", "left")),
    2: (8, 0, ("up", "right")),
    0: (0, 8, ("down", "left")),
    1: (8, 8, ("down", "right")),
}
SLOTS = {
    3: [(0, 0), (2, 0), (0, 2)],
    2: [(1, 0), (3, 0), (1, 2)],
    0: [(0, 1), (2, 1), (0, 3)],
    1: [(1, 1), (3, 1), (1, 3)],
}
UNUSED_MIRROR = {(2, 2): (0, 0), (3, 2): (1, 0), (2, 3): (0, 1), (3, 3): (1, 1)}


def quadrant_of(x: int, y: int) -> int:
    if x < 8 and y < 8:
        return 3
    if x >= 8 and y < 8:
        return 2
    if x < 8 and y >= 8:
        return 0
    return 1


def atlas(case: dict) -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    for q, (dx, dy, sides) in QUADS.items():
        for state, (sc, sr) in enumerate(SLOTS[q]):
            if state == 0:
                conn = {sides[0]: True, sides[1]: True}
            elif state == 1:
                conn = {sides[0]: True, sides[1]: False}
            else:
                conn = {sides[0]: False, sides[1]: True}
            src = tile(case, conn)
            for yy in range(8):
                for xx in range(8):
                    im.putpixel((sc * 8 + xx, sr * 8 + yy),
                                src.getpixel((dx + xx, dy + yy)))
    for dst, (sc, sr) in UNUSED_MIRROR.items():
        for yy in range(8):
            for xx in range(8):
                im.putpixel((dst[0] * 8 + xx, dst[1] * 8 + yy),
                            im.getpixel((sc * 8 + xx, sr * 8 + yy)))
    return im


# ---------------------------------------------------------------------------
# controller front lens overlays
# ---------------------------------------------------------------------------
def overlay(case: dict, active: bool, emissive: bool, frame: int = 0) -> Image.Image:
    """Controller front.

    The opaque pass keeps the full decorative frame, so the controller still
    reads as a framed panel when its sides are CTM-connected to casings. A
    recessed 10x10 port and the accent lens sit on top of the casing face.
    The emissive pass contains only the glowing ring/centre.
    """
    cx = cy = 7.5
    pulse = [0.0, 0.35, 0.7, 1.0, 0.7, 0.35][frame % 6] if active else 0.0

    if emissive:
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    else:
        im = tile(case, {}).copy()
        # recessed square port, 10x10, before the circular lens
        for x in range(3, 13):
            for y in range(3, 13):
                if x in (3, 12) or y in (3, 12):
                    im.putpixel((x, y), (*OUTLINE, 255))
                elif x in (4, 11) or y in (4, 11):
                    im.putpixel((x, y), (*FRAME_D, 255))

    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= 3.2:
                if emissive:
                    if d >= 2.2:
                        im.putpixel((x, y), (*case["accent_l"], 255))
                    elif active and pulse > 0.5:
                        im.putpixel((x, y), (*case["accent"], 120))
                else:
                    c = (0x18, 0x1C, 0x21) if not active else (0x20, 0x28, 0x2E)
                    if active:
                        c = tuple(int(c[i] + (case["accent"][i] - c[i]) * 0.25 * pulse)
                                  for i in range(3))
                    im.putpixel((x, y), (*c, 255))
            elif d <= 4.2:
                if emissive:
                    im.putpixel((x, y), (*case["accent_l"], 255))
                else:
                    col = case["accent"] if active else case["accent_d"]
                    if active:
                        col = tuple(int(col[i] + (case["accent_l"][i] - col[i]) * pulse)
                                    for i in range(3))
                    im.putpixel((x, y), (*col, 255))
            elif d <= 4.7:
                im.putpixel((x, y), (*OUTLINE, 255))
    return im


def scale(im: Image.Image, n: int) -> Image.Image:
    return im.resize((im.width * n, im.height * n), Image.NEAREST)


def wall(case: dict, w: int, h: int) -> Image.Image:
    im = Image.new("RGBA", (w * 16, h * 16))
    for y in range(h):
        for x in range(w):
            conn = {
                "up": y > 0,
                "down": y < h - 1,
                "left": x > 0,
                "right": x < w - 1,
            }
            im.paste(tile(case, conn), (x * 16, y * 16))
    return im


def write(case: dict) -> None:
    key = case["machine"]
    casing_dir = TEX / case["casing"]
    casing_dir.mkdir(parents=True, exist_ok=True)
    tile(case, {}).save(casing_dir / "all.png")
    atlas(case).save(casing_dir / "all_ctm.png")
    (casing_dir / "all.png.mcmeta").write_text(
        json.dumps({"ldlib": {"connection": f"coint_recipes:block/{case['casing']}/all_ctm"}},
                   indent=2) + "\n",
        encoding="utf-8")

    ov_dir = TEX / "machines" / key
    ov_dir.mkdir(parents=True, exist_ok=True)
    overlay(case, False, False).save(ov_dir / "overlay_front.png")
    overlay(case, False, True).save(ov_dir / "overlay_front_emissive.png")
    active = Image.new("RGBA", (16, 96), (0, 0, 0, 0))
    active_em = Image.new("RGBA", (16, 96), (0, 0, 0, 0))
    for f in range(6):
        active.paste(overlay(case, True, False, f), (0, f * 16))
        active_em.paste(overlay(case, True, True, f), (0, f * 16))
    active.save(ov_dir / "overlay_front_active.png")
    active_em.save(ov_dir / "overlay_front_active_emissive.png")
    for fn in ("overlay_front_active.png", "overlay_front_active_emissive.png"):
        (ov_dir / fn).with_suffix(".png.mcmeta").write_text(
            json.dumps({"animation": {"frametime": 4, "interpolate": False}}, indent=2) + "\n",
            encoding="utf-8")

    pdir = PREV / key
    pdir.mkdir(parents=True, exist_ok=True)
    scale(tile(case, {}), 12).save(pdir / "single_12x.png")
    scale(wall(case, 2, 1), 12).save(pdir / "wall_2x1_12x.png")
    scale(wall(case, 3, 3), 12).save(pdir / "wall_3x3_12x.png")
    scale(atlas(case), 10).save(pdir / "ctm_atlas_10x.png")
    scale(overlay(case, False, False), 12).save(pdir / "controller_idle_12x.png")
    scale(overlay(case, True, False, 3), 12).save(pdir / "controller_active_12x.png")

    # validation: atlas patches must equal the tile function quadrants
    errors = []
    a = atlas(case)
    for q, (dx, dy, sides) in QUADS.items():
        for state, (sc, sr) in enumerate(SLOTS[q]):
            if state == 0:
                conn = {sides[0]: True, sides[1]: True}
            elif state == 1:
                conn = {sides[0]: True, sides[1]: False}
            else:
                conn = {sides[0]: False, sides[1]: True}
            ref = tile(case, conn)
            for yy in range(8):
                for xx in range(8):
                    if a.getpixel((sc * 8 + xx, sr * 8 + yy)) != ref.getpixel((dx + xx, dy + yy)):
                        errors.append(f"q{q} state{state} at {xx},{yy}")
                        break
                if errors:
                    break
            if errors:
                break
        if errors:
            break
    # base quadrants must equal the no-connection tile
    base = tile(case, {})
    for q, (dx, dy, _) in QUADS.items():
        for yy in range(8):
            for xx in range(8):
                if base.getpixel((dx + xx, dy + yy)) != tile(case, {}).getpixel((dx + xx, dy + yy)):
                    errors.append(f"base q{q}")
                    break
    if errors:
        raise SystemExit(f"{key}: {errors[:5]}")


def main() -> None:
    for case in CASES.values():
        write(case)
    print("casing frames generated:", len(CASES))


if __name__ == "__main__":
    main()

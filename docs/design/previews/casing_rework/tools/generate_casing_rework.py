#!/usr/bin/env python3
"""Deterministic generator for COINT casing + controller textures.

Outputs to a staging tree (default: ./out) mirroring the mod resources.
No AI images, no noise libraries: every pixel is computed from the palette.
"""
from PIL import Image, ImageDraw, ImageFont
from pathlib import Path
import json, os, sys, math, warnings

warnings.filterwarnings("ignore", category=DeprecationWarning)

# ----------------------------------------------------------------------------
# palette (user anchors + two in-ramp tones for soft seams)
# ----------------------------------------------------------------------------
C0    = (0x0B, 0x11, 0x18)
C1    = (0x16, 0x21, 0x2C)
SEAM  = (0x1F, 0x2B, 0x37)
BASE  = (0x22, 0x30, 0x3E)
P3    = (0x33, 0x46, 0x5A)
P4    = (0x4A, 0x64, 0x80)
PAL = [C0, C1, SEAM, BASE, P3, P4]
C0_I, C1_I, SEAM_I, BASE_I, P3_I, P4_I = range(6)

# ----------------------------------------------------------------------------
# deterministic hash / metal surface
# ----------------------------------------------------------------------------
def h(x, y, salt=0):
    n = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFFFFFFFF

def surface_idx(x, y):
    """Seamless graphite metal, soft 8 px panel grid at local x/y = 4,12."""
    v = BASE_I
    n = h(x // 2, y // 2, 11) % 24
    if n == 0:
        v = C1_I
    elif n == 1:
        v = P3_I
    hv = h(x, y, 3) % 64
    if hv == 0:
        v = C1_I
    elif hv == 1:
        v = P3_I
    if x % 8 == 4 or y % 8 == 4:
        v = SEAM_I
    return v

def bevel_idx(v, x, y, connected):
    """Thin 1 px bevel on outer edges that are NOT connected."""
    if y == 0 and not connected.get('up'):
        v = P3_I
        if x == 0 and not connected.get('left'):
            v = P4_I
    elif x == 0 and not connected.get('left'):
        v = P3_I
    if y == 15 and not connected.get('down'):
        v = C1_I
        if x == 15 and not connected.get('right'):
            v = C0_I
    elif x == 15 and not connected.get('right'):
        v = C1_I
    if x == 0 and y == 0 and not connected.get('up') and not connected.get('left'):
        v = P4_I
    if x == 15 and y == 15 and not connected.get('down') and not connected.get('right'):
        v = C0_I
    return v

def rgba(idx):
    c = PAL[idx]
    return (c[0], c[1], c[2], 255)

# ----------------------------------------------------------------------------
# case definitions
# ----------------------------------------------------------------------------
CASES = {
    "photonic_loom": {
        "casing": "photonic_loom_casing",
        "machine": "photonic_loom",
        "accent": {
            "cyan_d": (0x2A, 0x7F, 0x9E),
            "cyan":   (0x4F, 0xC3, 0xD9),
            "cyan_l": (0x9F, 0xF3, 0xFF),
            "gold":   (0xD9, 0x9A, 0x2B),
        },
        # x, y, colour key
        "casing_accents": [
            (5, 4, "cyan"), (6, 4, "cyan"), (7, 4, "cyan_l"),
            (10, 10, "cyan"), (11, 10, "cyan_l"),
            (10, 11, "cyan_l"), (11, 11, "cyan"),
            (11, 12, "gold"),
            (2, 12, "gold"), (2, 13, "gold"), (3, 13, "gold"),
            (13, 5, "cyan"), (12, 4, "cyan"),
        ],
        "icon": "loom",
    },
    "spacetime_compression_chamber": {
        "casing": "spacetime_compression_casing",
        "machine": "spacetime_compression_chamber",
        "accent": {
            "violet_d": (0x4B, 0x2E, 0x7A),
            "violet":   (0x7D, 0x5B, 0xC6),
            "violet_l": (0xB7, 0x9B, 0xFF),
            "cyan":     (0x4F, 0xC3, 0xD9),
        },
        "casing_accents": [
            (4, 5, "violet_d"), (4, 6, "violet"), (4, 7, "violet_d"),
            (10, 10, "violet_d"), (11, 10, "violet"),
            (10, 11, "violet"), (11, 11, "violet_l"),
            (11, 12, "cyan"),
            (2, 12, "violet_d"), (2, 13, "violet"), (3, 13, "violet_d"),
            (13, 5, "violet_d"), (12, 4, "violet"),
        ],
        "icon": "chamber",
    },
    "stargate_foundry": {
        "casing": "stargate_foundry_casing",
        "machine": "stargate_foundry",
        "accent": {
            "red_d":  (0xA3, 0x26, 0x38),
            "red":    (0xE0, 0x44, 0x4F),
            "gold":   (0xD9, 0x9A, 0x2B),
            "gold_d": (0x8A, 0x5A, 0x1E),
            "gold_l": (0xFF, 0xD3, 0x6B),
            "cyan":   (0x4F, 0xC3, 0xD9),
        },
        "casing_accents": [
            (5, 4, "red_d"), (6, 4, "gold"), (7, 4, "red_d"),
            (10, 10, "gold_d"), (11, 10, "red_d"),
            (10, 11, "red_d"), (11, 11, "red"),
            (11, 12, "gold_d"),
            (2, 12, "red_d"), (2, 13, "gold_d"), (3, 13, "red_d"),
            (13, 5, "red_d"), (12, 4, "red_d"),
            (13, 12, "cyan"),
        ],
        "icon": "foundry",
    },
}

# quadrant index -> (dest x, dest y, sides)
QUADS = {
    3: (0, 0, ('up', 'left')),
    2: (8, 0, ('up', 'right')),
    0: (0, 8, ('down', 'left')),
    1: (8, 8, ('down', 'right')),
}
# q -> [both, first-side-only, second-side-only] atlas slots (col,row)
SLOTS = {
    3: [(0, 0), (2, 0), (0, 2)],
    2: [(1, 0), (3, 0), (1, 2)],
    0: [(0, 1), (2, 1), (0, 3)],
    1: [(1, 1), (3, 1), (1, 3)],
}
UNUSED_MIRROR = {(2, 2): (0, 0), (3, 2): (1, 0), (2, 3): (0, 1), (3, 3): (1, 1)}

def quadrant_of(x, y):
    if x < 8 and y < 8:
        return 3
    if x >= 8 and y < 8:
        return 2
    if x < 8 and y >= 8:
        return 0
    return 1

# ----------------------------------------------------------------------------
# casing textures
# ----------------------------------------------------------------------------
def make_casing_all(case):
    im = Image.new('RGBA', (16, 16))
    acc = case["accent"]
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), rgba(bevel_idx(surface_idx(x, y), x, y, {})))
    for (x, y, key) in case["casing_accents"]:
        c = acc[key]
        im.putpixel((x, y), (c[0], c[1], c[2], 255))
    return im

def make_casing_ctm(case):
    im = Image.new('RGBA', (32, 32))
    acc = case["accent"]
    for q, (dx, dy, sides) in QUADS.items():
        for state, (sc, sr) in enumerate(SLOTS[q]):
            if state == 0:
                conn = {sides[0]: True, sides[1]: True}
            elif state == 1:
                conn = {sides[0]: True, sides[1]: False}
            else:
                conn = {sides[0]: False, sides[1]: True}
            for yy in range(8):
                for xx in range(8):
                    gx, gy = dx + xx, dy + yy
                    v = bevel_idx(surface_idx(gx, gy), gx, gy, conn)
                    im.putpixel((sc * 8 + xx, sr * 8 + yy), rgba(v))
    # unused slots mirror the fully-connected tiles (never flat)
    for dst, src in UNUSED_MIRROR.items():
        for yy in range(8):
            for xx in range(8):
                im.putpixel((dst[0] * 8 + xx, dst[1] * 8 + yy),
                            im.getpixel((src[0] * 8 + xx, src[1] * 8 + yy)))
    # apply accents to every state of the owning quadrant
    for (x, y, key) in case["casing_accents"]:
        c = acc[key]
        q = quadrant_of(x, y)
        lx, ly = x % 8, y % 8
        for (sc, sr) in SLOTS[q]:
            im.putpixel((sc * 8 + lx, sr * 8 + ly), (c[0], c[1], c[2], 255))
    return im

def expected_tile(case, q, state):
    """Reference tile used by validation and previews."""
    dx, dy, sides = QUADS[q]
    if state == 3:
        conn = {}
    elif state == 0:
        conn = {sides[0]: True, sides[1]: True}
    elif state == 1:
        conn = {sides[0]: True, sides[1]: False}
    else:
        conn = {sides[0]: False, sides[1]: True}
    im = Image.new('RGBA', (8, 8))
    for yy in range(8):
        for xx in range(8):
            gx, gy = dx + xx, dy + yy
            im.putpixel((xx, yy), rgba(bevel_idx(surface_idx(gx, gy), gx, gy, conn)))
    for (x, y, key) in case["casing_accents"]:
        if quadrant_of(x, y) == q:
            c = case["accent"][key]
            im.putpixel((x % 8, y % 8), (c[0], c[1], c[2], 255))
    return im

# ----------------------------------------------------------------------------
# controller overlay
# ----------------------------------------------------------------------------
ICON_RING = [(2, 0), (1, 1), (3, 1), (0, 2), (4, 2), (1, 3), (3, 3), (2, 4)]
ICON_CENTER = (2, 2)

def overlay_metal(x, y):
    v = BASE_I
    if h(x, y, 71) % 13 == 0:
        v = C1_I
    elif h(x, y, 71) % 19 == 0:
        v = P3_I
    return v

def screen_tint(case):
    if case["icon"] == "loom":
        return (0x12, 0x25, 0x2C, 255)
    if case["icon"] == "chamber":
        return (0x17, 0x12, 0x24, 255)
    return (0x24, 0x12, 0x14, 255)

def make_overlay_plate(case, active=False):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    # 12 x 12 inset plate, x/y = 2..13
    for y in range(2, 14):
        for x in range(2, 14):
            v = overlay_metal(x, y)
            if x in (2, 13) or y in (2, 13):
                # raised plate: light top/left bevel, dark bottom/right
                v = P3_I if (x == 2 or y == 2) else C1_I
            if y == 12 and 4 <= x <= 11:
                v = C1_I
            if x == 12 and 4 <= y <= 11:
                v = C1_I
            im.putpixel((x, y), rgba(v))
    # screen 8 x 8, x=4..11 y=3..10
    for y in range(3, 11):
        for x in range(4, 12):
            if x in (4, 11) or y in (3, 10):
                im.putpixel((x, y), rgba(C0_I))
            elif y == 4 and 5 <= x <= 10:
                im.putpixel((x, y), rgba(SEAM_I))
            elif active:
                im.putpixel((x, y), screen_tint(case))
            else:
                im.putpixel((x, y), rgba(C1_I))
    # vents y=11,12 x=5..10: solid slits, no checkerboard
    for x in range(5, 11):
        im.putpixel((x, 11), rgba(C0_I))
        im.putpixel((x, 12), rgba(SEAM_I))
    # screws
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        im.putpixel((x, y), rgba(P3_I))
        im.putpixel((x + (1 if x == 2 else -1), y), rgba(C0_I))
    # status LED socket
    im.putpixel((3, 3), rgba(C0_I))
    return im

def icon_colors(case, active, frame):
    key = case["icon"]
    acc = case["accent"]
    if key == "loom":
        dim, mid, bright = acc["cyan_d"], acc["cyan"], acc["cyan_l"]
    elif key == "chamber":
        dim, mid, bright = acc["violet_d"], acc["violet"], acc["violet_l"]
    else:
        dim, mid, bright = acc["red_d"], acc["red"], acc["gold_l"]
    pulse = [0, 1, 2, 3, 2, 1][frame % 6] if active else 0
    if not active:
        return dim, dim, acc["gold"] if key != "chamber" else acc["cyan"]
    if pulse <= 1:
        return mid, bright, acc["gold"] if key != "chamber" else acc["cyan"]
    return mid, bright, acc["gold"] if key != "chamber" else acc["cyan"]

def second_pixel(case, active, frame, ring_rgb):
    key = case["icon"]
    acc = case["accent"]
    if key == "loom":
        return (acc["gold"], [(0, 4), (1, 4), (2, 4), (3, 4), (4, 4), (2, 4)][frame % 6] if active else (2, 4))
    if key == "chamber":
        pos = [(2, 0), (3, 1), (4, 2), (3, 3), (2, 4), (1, 3)][frame % 6] if active else (4, 2)
        return (acc["cyan"], pos)
    pos = [(2, 0), (2, 1), (2, 2), (2, 3), (2, 4), (2, 3)][frame % 6] if active else (2, 4)
    return (acc["gold"], pos)

def make_overlay(case, frame=0, active=False, emissive=False):
    if emissive:
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    else:
        im = make_overlay_plate(case, active)
    ring, center, _ = icon_colors(case, active, frame)
    ox, oy = 5, 5
    # ring
    for (dx, dy) in ICON_RING:
        col = ring
        if active and [0, 1, 2, 3, 2, 1][frame % 6] == 3 and (dx + dy) % 2 == 0:
            col = center
        im.putpixel((ox + dx, oy + dy), (col[0], col[1], col[2], 255))
    im.putpixel((ox + ICON_CENTER[0], oy + ICON_CENTER[1]), (center[0], center[1], center[2], 255))
    # second colour (shuttle / spark / scan)
    second, (sx, sy) = second_pixel(case, active, frame, ring)
    # for loom the second pixel is on the bottom row of the icon
    if case["icon"] == "loom":
        im.putpixel((5 + sx, 9), (second[0], second[1], second[2], 255))
    else:
        im.putpixel((5 + sx, 5 + sy), (second[0], second[1], second[2], 255))
    # status LED
    led = case["accent"]["gold"] if case["icon"] != "chamber" else case["accent"]["cyan"]
    if active and frame % 2 == 1:
        led = case["accent"]["cyan"] if case["icon"] == "loom" else (
            case["accent"]["violet_l"] if case["icon"] == "chamber" else case["accent"]["gold_l"])
    im.putpixel((3, 3), (led[0], led[1], led[2], 255))
    return im

# ----------------------------------------------------------------------------
# previews
# ----------------------------------------------------------------------------
def scale(im, n):
    return im.resize((im.width * n, im.height * n), Image.NEAREST)

def preview_single(case, out):
    im = make_casing_all(case)
    bg = Image.new('RGBA', (im.width + 2, im.height + 2), (0x0E, 0x14, 0x1A, 255))
    bg.paste(im, (1, 1))
    scale(bg, 10).save(out)

def render_face(all_im, ctm_im, conn):
    im = Image.new('RGBA', (16, 16))
    for q in range(4):
        sides = QUADS[q][2]
        a, b = sides
        ha, hb = a in conn, b in conn
        if not ha and not hb:
            qx = 0 if q in (0, 3) else 8
            qy = 0 if q in (2, 3) else 8
            src = all_im.crop((qx, qy, qx + 8, qy + 8))
        else:
            state = 0 if (ha and hb) else (1 if ha else 2)
            sc, sr = SLOTS[q][state]
            src = ctm_im.crop((sc * 8, sr * 8, sc * 8 + 8, sr * 8 + 8))
        qx = 0 if q in (0, 3) else 8
        qy = 0 if q in (2, 3) else 8
        im.paste(src, (qx, qy))
    return im

def preview_wall(case, out, ctm, size=5):
    all_im = make_casing_all(case)
    ctm_im = make_casing_ctm(case)
    W = H = size
    im = Image.new('RGBA', (16 * W, 16 * H))
    for by in range(H):
        for bx in range(W):
            if not ctm:
                im.paste(all_im, (bx * 16, by * 16))
                continue
            conn = set()
            if by > 0: conn.add('up')
            if by < H - 1: conn.add('down')
            if bx > 0: conn.add('left')
            if bx < W - 1: conn.add('right')
            im.paste(render_face(all_im, ctm_im, conn), (bx * 16, by * 16))
    # thin outer matte so the wall edge reads
    bg = Image.new('RGBA', (im.width + 4, im.height + 4), (0x0E, 0x14, 0x1A, 255))
    bg.paste(im, (2, 2))
    scale(bg, 10).save(out)

def preview_controller_in_wall(case, out, active=False):
    """5x5 casing wall with the controller in the centre.

    The controller edges are treated as CTM-connected to the casing, i.e. the
    preview assumes the JAVA_CHANGES_NEEDED predicate fix. Without it the
    controller draws a frame against every casing block.
    """
    all_im = make_casing_all(case)
    ctm_im = make_casing_ctm(case)
    W = H = 5
    cx, cy = 2, 2
    im = Image.new('RGBA', (16 * W, 16 * H))
    for by in range(H):
        for bx in range(W):
            is_ctrl = (bx, by) == (cx, cy)
            conn = set()
            if by > 0: conn.add('up')
            if by < H - 1: conn.add('down')
            if bx > 0: conn.add('left')
            if bx < W - 1: conn.add('right')
            if is_ctrl:
                conn = {'up', 'down', 'left', 'right'}
            else:
                # The controller counts as a connected neighbour: this is what
                # the JAVA predicate fix must make true on the casing side.
                if bx == cx and by == cy - 1:
                    conn.add('down')
                if bx == cx and by == cy + 1:
                    conn.add('up')
                if by == cy and bx == cx - 1:
                    conn.add('right')
                if by == cy and bx == cx + 1:
                    conn.add('left')
            face = render_face(all_im, ctm_im, conn)
            if is_ctrl:
                ov = make_overlay(case, frame=2 if active else 0, active=active)
                em = make_overlay(case, frame=2 if active else 0, active=active, emissive=True)
                face = Image.alpha_composite(face, ov)
                face = Image.alpha_composite(face, em)
            im.paste(face, (bx * 16, by * 16))
    bg = Image.new('RGBA', (im.width + 4, im.height + 4), (0x0E, 0x14, 0x1A, 255))
    bg.paste(im, (2, 2))
    scale(bg, 10).save(out)

def preview_controller(case, out, active=False):
    base = make_casing_all(case)
    ov = make_overlay(case, frame=2 if active else 0, active=active)
    em = make_overlay(case, frame=2 if active else 0, active=active, emissive=True)
    im = Image.alpha_composite(base, ov)
    im = Image.alpha_composite(im, em)
    bg = Image.new('RGBA', (im.width + 2, im.height + 2), (0x0E, 0x14, 0x1A, 255))
    bg.paste(im, (1, 1))
    scale(bg, 10).save(out)

# ----------------------------------------------------------------------------
# validation
# ----------------------------------------------------------------------------
def validate_case(case, casing_dir):
    errors = []
    all_p = casing_dir / "all.png"
    ctm_p = casing_dir / "all_ctm.png"
    if not all_p.exists() or Image.open(all_p).size != (16, 16):
        errors.append("all.png must be 16x16")
    if not ctm_p.exists() or Image.open(ctm_p).size != (32, 32):
        errors.append("all_ctm.png must be 32x32")
    if not errors:
        ctm = Image.open(ctm_p).convert('RGBA')
        for q in range(4):
            for state in range(3):
                sc, sr = SLOTS[q][state]
                tile = ctm.crop((sc * 8, sr * 8, sc * 8 + 8, sr * 8 + 8))
                exp = expected_tile(case, q, state)
                if list(tile.getdata()) != list(exp.getdata()):
                    errors.append(f"CTM tile mismatch q{q} state{state} slot{sc},{sr}")
        # no slot may be flat
        for idx in range(16):
            sc, sr = idx % 4, idx // 4
            tile = ctm.crop((sc * 8, sr * 8, sc * 8 + 8, sr * 8 + 8))
            if len(set(tile.getdata())) < 3:
                errors.append(f"flat CTM slot {sc},{sr}")
        # the base sprite quadrants must equal the no-connection tiles
        all_im0 = Image.open(all_p).convert('RGBA')
        for q in range(4):
            dx, dy, _ = QUADS[q]
            tile = all_im0.crop((dx, dy, dx + 8, dy + 8))
            exp = expected_tile(case, q, 3)
            if list(tile.getdata()) != list(exp.getdata()):
                errors.append(f"all.png quadrant {q} != no-connection tile")
        # accent ratio
        all_im = Image.open(all_p).convert('RGB')
        base_colors = set(PAL)
        accent_px = 0
        for px in all_im.getdata():
            if px not in base_colors:
                accent_px += 1
        ratio = accent_px / 256.0
        if not (0.045 <= ratio <= 0.10):
            errors.append(f"accent ratio {ratio:.3f} outside 4.5-10%")
    mc = casing_dir / "all.png.mcmeta"
    if not mc.exists():
        errors.append("all.png.mcmeta missing")
    else:
        try:
            data = json.loads(mc.read_text(encoding='utf-8'))
            if data.get("ldlib", {}).get("connection") != f"coint_recipes:block/{case['casing']}/all_ctm":
                errors.append("mcmeta connection path wrong")
        except Exception as e:
            errors.append(f"mcmeta invalid: {e}")
    return errors

def build_wall_image(case, size, ctm, controller=False):
    all_im = make_casing_all(case)
    ctm_im = make_casing_ctm(case)
    W = H = size
    im = Image.new('RGBA', (16 * W, 16 * H))
    cx = cy = size // 2
    for by in range(H):
        for bx in range(W):
            is_ctrl = controller and (bx, by) == (cx, cy)
            conn = set()
            if by > 0: conn.add('up')
            if by < H - 1: conn.add('down')
            if bx > 0: conn.add('left')
            if bx < W - 1: conn.add('right')
            if is_ctrl:
                conn = {'up', 'down', 'left', 'right'}
            elif controller:
                if bx == cx and by == cy - 1: conn.add('down')
                if bx == cx and by == cy + 1: conn.add('up')
                if by == cy and bx == cx - 1: conn.add('right')
                if by == cy and bx == cx + 1: conn.add('left')
            if ctm:
                face = render_face(all_im, ctm_im, conn)
            else:
                face = all_im
            if is_ctrl:
                ov = make_overlay(case, frame=0, active=False)
                face = Image.alpha_composite(face, ov)
            im.paste(face, (bx * 16, by * 16))
    return im

def seam_score(case, ctm=True, size=5):
    im = build_wall_image(case, size, ctm)
    def col_diff(x1, x2):
        total = 0
        for y in range(16 * size):
            a = im.getpixel((x1, y)); b = im.getpixel((x2, y))
            total += sum(abs(a[i] - b[i]) for i in range(3))
        return total / (16 * size)
    boundary = sum(col_diff(bx * 16 - 1, bx * 16) for bx in range(1, size)) / (size - 1)
    interior = sum(col_diff(bx * 16 + 7, bx * 16 + 8) for bx in range(size)) / size
    return round(boundary, 3), round(interior, 3)

def preview_atlas(case, out):
    ctm = make_casing_ctm(case)
    scale_n = 10
    im = ctm.resize((ctm.width * scale_n, ctm.height * scale_n), Image.NEAREST)
    dr = ImageDraw.Draw(im)
    for i in range(9):
        dr.line([(i * 80, 0), (i * 80, 320)], fill=(90, 110, 130, 255), width=1)
        dr.line([(0, i * 80), (320, i * 80)], fill=(90, 110, 130, 255), width=1)
    for idx in range(16):
        col, row = idx % 4, idx // 4
        dr.text((col * 80 + 3, row * 80 + 2), str(idx), fill=(255, 255, 255, 255))
    im.save(out)

def preview_overlay_frames(case, out, emissive):
    frames = Image.new('RGBA', (6 * 16 + 5 * 2, 16), (14, 20, 26, 255))
    for f in range(6):
        fr = make_overlay(case, f, True, emissive)
        frames.paste(fr, (f * 18, 0), fr)
    scale(frames, 8).save(out)

# ----------------------------------------------------------------------------
# main (staging)
# ----------------------------------------------------------------------------
def main(root):
    root = Path(root)
    assets = root / "src/main/resources/assets/coint_recipes"
    previews = root / "docs/design/previews/casing_rework"
    manifest = {"cases": {}, "validation": {}}
    for name, case in CASES.items():
        casing_dir = assets / "textures/block" / case["casing"]
        casing_dir.mkdir(parents=True, exist_ok=True)
        make_casing_all(case).save(casing_dir / "all.png")
        make_casing_ctm(case).save(casing_dir / "all_ctm.png")
        (casing_dir / "all.png.mcmeta").write_text(json.dumps(
            {"ldlib": {"connection": f"coint_recipes:block/{case['casing']}/all_ctm"}},
            indent=2) + "\n", encoding='utf-8')
        # models
        model_dir = assets / "models/block"
        model_dir.mkdir(parents=True, exist_ok=True)
        (model_dir / f"{case['casing']}.json").write_text(json.dumps({
            "parent": "minecraft:block/cube_all",
            "textures": {
                "all": f"coint_recipes:block/{case['casing']}/all",
                "particle": f"coint_recipes:block/{case['casing']}/all",
            }
        }, indent=2) + "\n", encoding='utf-8')
        ctrl_model = assets / "models/block/machines" / case["machine"] / "controller_base.json"
        ctrl_model.parent.mkdir(parents=True, exist_ok=True)
        ctrl_model.write_text(json.dumps({
            "parent": "minecraft:block/cube_all",
            "textures": {
                "all": f"coint_recipes:block/{case['casing']}/all",
                "particle": f"coint_recipes:block/{case['casing']}/all",
            }
        }, indent=2) + "\n", encoding='utf-8')
        # overlays
        ov_dir = assets / "textures/block/machines" / case["machine"]
        ov_dir.mkdir(parents=True, exist_ok=True)
        make_overlay(case, 0, False, False).save(ov_dir / "overlay_front.png")
        make_overlay(case, 0, False, True).save(ov_dir / "overlay_front_emissive.png")
        active = Image.new('RGBA', (16, 96))
        active_em = Image.new('RGBA', (16, 96))
        for f in range(6):
            active.paste(make_overlay(case, f, True, False), (0, f * 16))
            active_em.paste(make_overlay(case, f, True, True), (0, f * 16))
        active.save(ov_dir / "overlay_front_active.png")
        active_em.save(ov_dir / "overlay_front_active_emissive.png")
        for fn in ("overlay_front_active.png", "overlay_front_active_emissive.png"):
            (ov_dir / (fn + ".mcmeta")).write_text(json.dumps(
                {"animation": {"frametime": 4, "interpolate": False}}, indent=2) + "\n",
                encoding='utf-8')
        # previews
        pdir = previews / name
        pdir.mkdir(parents=True, exist_ok=True)
        preview_single(case, pdir / "block_single_10x.png")
        preview_wall(case, pdir / "wall_5x5_no_ctm_10x.png", ctm=False)
        preview_wall(case, pdir / "wall_5x5_ctm_10x.png", ctm=True)
        preview_controller(case, pdir / "controller_idle_10x.png", active=False)
        preview_controller(case, pdir / "controller_active_10x.png", active=True)
        preview_controller_in_wall(case, pdir / "controller_in_wall_idle_10x.png", active=False)
        preview_controller_in_wall(case, pdir / "controller_in_wall_active_10x.png", active=True)
        preview_atlas(case, pdir / "ctm_atlas_annotated_10x.png")
        preview_overlay_frames(case, pdir / "overlay_active_frames_8x.png", False)
        preview_overlay_frames(case, pdir / "overlay_active_emissive_frames_8x.png", True)
        # validation
        errors = validate_case(case, casing_dir)
        ctm_seam, ctm_inner = seam_score(case, True)
        no_seam, no_inner = seam_score(case, False)
        if ctm_seam > ctm_inner * 2.0 + 4.0:
            errors.append(f"CTM seam score too high: boundary {ctm_seam} vs interior {ctm_inner}")
        manifest["cases"][name] = {
            "casing": case["casing"],
            "machine": case["machine"],
            "errors": errors,
            "seam_score_ctm": {"boundary": ctm_seam, "interior": ctm_inner},
            "seam_score_no_ctm": {"boundary": no_seam, "interior": no_inner},
        }
    manifest_path = previews / "validation.json"
    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding='utf-8')
    print(json.dumps(manifest, indent=2))
    return 0 if all(not v["errors"] for v in manifest["cases"].values()) else 1

if __name__ == "__main__":
    if len(sys.argv) > 1:
        root = sys.argv[1]
    else:
        root = str(Path(__file__).resolve().parents[5])
    sys.exit(main(root))

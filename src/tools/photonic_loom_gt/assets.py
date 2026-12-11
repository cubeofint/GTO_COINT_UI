"""Photonic Loom - GT-style 16x16 assets + previews.

    python assets.py

Writes:
    assets/coint_recipes/textures/block/photonic_loom_casing/{side,top,bottom}.png
    assets/coint_recipes/models/block/photonic_loom_casing.json
    assets/coint_recipes/textures/block/machines/photonic_loom/overlay_front*.png   (4)
    assets/coint_recipes/models/block/machines/photonic_loom/controller_base.json
    docs/design/previews/photonic_loom/*.png

Hard pixels only: everything is painted at 16x16 and zoomed with NEAREST.
"""
import json
import os

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_recipes")
CASE_ID = "photonic_loom_casing"
MACHINE = "photonic_loom"
CASE_TEX = "coint_recipes:block/%s" % CASE_ID
PREVIEW = os.path.join(ROOT, "docs", "design", "previews", "photonic_loom")

# --------------------------------------------------------------------------
# palette (docs/GT_MULTIBLOCK_DESIGN_BRIEF.md section 2)
# --------------------------------------------------------------------------
C = {
    "outline": (7, 10, 15),
    "dark": (11, 17, 24),
    "deep": (16, 22, 30),
    "plate": (22, 33, 44),
    "plate2": (34, 48, 62),
    "edge": (51, 70, 90),
    "edge_l": (74, 100, 128),
    "cyan_d": (42, 127, 158),
    "cyan": (79, 195, 217),
    "cyan_l": (159, 243, 255),
    "white": (232, 255, 255),
    "gold_d": (138, 90, 30),
    "gold": (217, 154, 43),
    "gold_l": (255, 211, 107),
    "red": (163, 38, 56),
    "red_l": (224, 68, 79),
    "green": (86, 168, 96),
    "green_l": (150, 232, 150),
}


def canvas(w=16, h=16, color=(0, 0, 0), alpha=255):
    a = np.zeros((h, w, 4), np.uint8)
    a[..., 0:3] = color
    a[..., 3] = alpha
    return a


def rect(img, x0, y0, x1, y1, color, alpha=255):
    img[max(0, y0):y1, max(0, x0):x1, 0:3] = color
    img[max(0, y0):y1, max(0, x0):x1, 3] = alpha


def px(img, x, y, color, alpha=255):
    if 0 <= x < img.shape[1] and 0 <= y < img.shape[0]:
        img[y, x, 0:3] = color
        img[y, x, 3] = alpha


def bevel(img, x0, y0, x1, y1, hi, lo):
    rect(img, x0, y0, x1, y0 + 1, hi)
    rect(img, x0, y0, x0 + 1, y1, hi)
    rect(img, x0, y1 - 1, x1, y1, lo)
    rect(img, x1 - 1, y0, x1, y1, lo)


def bolt(img, x, y):
    """2x2 rivet with a lit top-left pixel"""
    px(img, x, y, C["edge_l"])
    px(img, x + 1, y, C["edge"])
    px(img, x, y + 1, C["edge"])
    px(img, x + 1, y + 1, C["deep"])


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)
    return path


def zoom(img, k):
    im = Image.fromarray(img, "RGBA") if isinstance(img, np.ndarray) else img
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


# --------------------------------------------------------------------------
# casing: 16x16, tileable
# --------------------------------------------------------------------------
def plate_base(field=None, top_hint=True):
    img = canvas()
    rect(img, 0, 0, 16, 16, C["outline"])
    rect(img, 1, 1, 15, 15, C["edge"])
    rect(img, 2, 2, 14, 14, field or C["plate"])
    if top_hint:
        rect(img, 2, 2, 14, 3, C["plate2"])
        rect(img, 2, 2, 3, 14, C["plate2"])
    rect(img, 2, 13, 14, 14, C["dark"])
    rect(img, 13, 2, 14, 14, C["dark"])
    return img


def casing_side():
    """GT plate: 2x2 beveled panels, dark grid, photonic node in the middle"""
    img = canvas(16, 16, C["edge"])
    for x0, y0 in ((1, 1), (9, 1), (1, 9), (9, 9)):
        rect(img, x0, y0, x0 + 6, y0 + 6, C["edge"])
        rect(img, x0, y0, x0 + 6, y0 + 1, C["edge_l"])
        rect(img, x0, y0, x0 + 1, y0 + 6, C["edge_l"])
        rect(img, x0, y0 + 5, x0 + 6, y0 + 6, C["plate"])
        rect(img, x0 + 5, y0, x0 + 6, y0 + 6, C["plate"])
    # dark grid: block border + the cross between the panels
    rect(img, 0, 0, 16, 1, C["deep"])
    rect(img, 0, 0, 1, 16, C["deep"])
    rect(img, 0, 15, 16, 16, C["deep"])
    rect(img, 15, 0, 16, 16, C["deep"])
    rect(img, 7, 1, 8, 15, C["deep"])
    rect(img, 1, 7, 15, 8, C["deep"])
    # photonic node over the cross
    rect(img, 7, 7, 9, 9, C["cyan_d"])
    px(img, 8, 8, C["cyan_l"])
    px(img, 7, 7, C["cyan"])
    return img


def casing_top():
    """top plate: photonic port, lit bevel, rivets"""
    img = canvas(16, 16, C["edge"])
    rect(img, 0, 0, 16, 1, C["edge_l"])
    rect(img, 0, 0, 1, 16, C["edge_l"])
    rect(img, 0, 15, 16, 16, C["plate"])
    rect(img, 15, 0, 16, 16, C["plate"])
    # port: dark eye with a cyan ring (subtle, the roof is 40 of these)
    rect(img, 5, 5, 11, 11, C["deep"])
    rect(img, 6, 6, 10, 10, C["cyan_d"])
    rect(img, 7, 7, 9, 9, C["deep"])
    px(img, 8, 8, C["cyan"])
    px(img, 7, 7, C["cyan_d"])
    px(img, 9, 9, C["cyan_d"])
    for x, y in ((6, 6), (9, 6), (6, 9), (9, 9)):
        px(img, x, y, C["deep"])
    # port frame
    rect(img, 4, 4, 12, 5, C["plate2"])
    rect(img, 4, 4, 5, 12, C["plate2"])
    rect(img, 4, 11, 12, 12, C["plate"])
    rect(img, 11, 4, 12, 12, C["plate"])
    for bx, by in ((2, 2), (12, 2), (2, 12), (12, 12)):
        bolt(img, bx, by)
    return img


def casing_bottom():
    """structural back: darker plate, cross seam, rivets, no glow"""
    img = canvas(16, 16, C["plate"])
    rect(img, 0, 0, 16, 1, C["plate2"])
    rect(img, 0, 0, 1, 16, C["plate2"])
    rect(img, 0, 15, 16, 16, C["deep"])
    rect(img, 15, 0, 16, 16, C["deep"])
    rect(img, 7, 1, 9, 15, C["deep"])
    rect(img, 1, 7, 15, 9, C["deep"])
    rect(img, 7, 7, 9, 9, C["edge"])
    for bx, by in ((3, 3), (11, 3), (3, 11), (11, 11)):
        px(img, bx, by, C["edge"])
        px(img, bx + 1, by + 1, C["deep"])
    return img


# --------------------------------------------------------------------------
# controller front overlay (16x16, transparent outside the panel)
# --------------------------------------------------------------------------
def overlay_frame(active):
    """machine face: steel frame, black photonic screen, status strip"""
    img = canvas(alpha=0)
    # frame
    rect(img, 1, 1, 15, 15, C["edge"])
    rect(img, 2, 2, 14, 14, C["plate"])
    rect(img, 1, 1, 14, 2, C["edge_l"])
    rect(img, 1, 1, 2, 14, C["edge_l"])
    rect(img, 2, 14, 15, 15, C["dark"])
    rect(img, 14, 2, 15, 15, C["dark"])
    # corner rivets
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        px(img, x, y, C["gold"])
    # screen recess
    rect(img, 3, 4, 13, 11, C["outline"])
    rect(img, 4, 5, 12, 10, C["dark"])
    if active:
        for x in (5, 7, 9, 11):
            rect(img, x, 5, x + 1, 10, C["cyan_l"])
        for y in (6, 9):
            rect(img, 4, y, 12, y + 1, C["cyan"])
        rect(img, 6, 7, 10, 9, C["white"])
        px(img, 6, 7, C["cyan_l"])
        px(img, 9, 8, C["cyan_l"])
    else:
        for x in (5, 7, 9, 11):
            rect(img, x, 5, x + 1, 10, C["cyan_d"])
            px(img, x, 5, C["cyan"])
        for y in (6, 9):
            rect(img, 4, y, 12, y + 1, C["plate2"])
        px(img, 7, 7, C["cyan"])
        px(img, 9, 8, C["cyan_d"])
    # status strip
    rect(img, 3, 12, 13, 14, C["outline"])
    rect(img, 4, 12, 12, 13, C["deep"])
    if active:
        rect(img, 4, 12, 10, 13, C["cyan"])
        rect(img, 4, 12, 8, 13, C["cyan_l"])
        px(img, 11, 12, C["green_l"])
        px(img, 12, 12, C["cyan_l"])
    else:
        rect(img, 4, 12, 7, 13, C["cyan_d"])
        rect(img, 8, 12, 9, 13, C["plate2"])
        px(img, 11, 12, C["green"])
        px(img, 12, 12, C["red"])
    return img


def overlay_emissive(active):
    """only the glowing pixels, everything else transparent"""
    img = canvas(alpha=0)
    if active:
        for x in (5, 7, 9, 11):
            rect(img, x, 5, x + 1, 10, C["cyan_l"])
        for y in (6, 9):
            rect(img, 4, y, 12, y + 1, C["cyan"])
        rect(img, 6, 7, 10, 9, C["white"])
        rect(img, 4, 12, 10, 13, C["cyan"])
        rect(img, 4, 12, 8, 13, C["cyan_l"])
        px(img, 11, 12, C["green_l"])
        px(img, 12, 12, C["cyan_l"])
    else:
        for x in (5, 7, 9, 11):
            rect(img, x, 5, x + 1, 10, C["cyan_d"])
            px(img, x, 5, C["cyan"])
        px(img, 7, 7, C["cyan"])
        rect(img, 4, 12, 7, 13, C["cyan_d"])
        px(img, 11, 12, C["green"])
    return img


# --------------------------------------------------------------------------
# models
# --------------------------------------------------------------------------
def write_models():
    casing = {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": CASE_TEX + "/top",
            "bottom": CASE_TEX + "/bottom",
            "side": CASE_TEX + "/side",
            "particle": CASE_TEX + "/side",
        },
    }
    path = os.path.join(ASSETS, "models", "block", CASE_ID + ".json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(casing, f, indent=2)
        f.write("\n")

    base = {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": CASE_TEX + "/top",
            "bottom": CASE_TEX + "/bottom",
            "side": CASE_TEX + "/side",
            "particle": CASE_TEX + "/side",
        },
    }
    path2 = os.path.join(ASSETS, "models", "block", "machines", MACHINE,
                         "controller_base.json")
    os.makedirs(os.path.dirname(path2), exist_ok=True)
    with open(path2, "w", encoding="utf-8") as f:
        json.dump(base, f, indent=2)
        f.write("\n")
    return path, path2


# --------------------------------------------------------------------------
# isometric preview helpers
# --------------------------------------------------------------------------
W, H, V = 16, 8, 8   # cube width / top diamond height / side height in px


def face_points(kind):
    """parallelogram corners (p0, p1, p3) for the unit cube faces"""
    top = (W / 2, 0)
    right = (W, H / 2)
    bottom = (W / 2, H)
    left = (0, H / 2)
    if kind == "top":
        return (top, right, left)          # p0, u-end, v-end
    if kind == "left":                      # +Z face (front)
        return (left, bottom, (0, H / 2 + V))
    if kind == "right":                     # +X face
        return (right, bottom, (W, H / 2 + V))
    raise ValueError(kind)


def to_img(a):
    return a if isinstance(a, Image.Image) else Image.fromarray(a, "RGBA")


def put_face(dst, tex, kind, offset, shade=1.0):
    """paste a 16x16 texture onto an isometric face"""
    tex = to_img(tex)
    p0, pu, pv = face_points(kind)
    ox, oy = offset
    p0 = (p0[0] + ox, p0[1] + oy)
    m = np.array([[pu[0] - p0[0], pv[0] - p0[0]],
                  [pu[1] - p0[1], pv[1] - p0[1]]], float)
    inv = np.linalg.inv(m)
    tw, th = tex.width, tex.height
    # output (x,y) -> input (u,v)
    coeffs = (inv[0, 0] * tw, inv[0, 1] * tw,
              -inv[0, 0] * p0[0] * tw - inv[0, 1] * p0[1] * tw,
              inv[1, 0] * th, inv[1, 1] * th,
              -inv[1, 0] * p0[0] * th - inv[1, 1] * p0[1] * th)
    warped = tex.transform(dst.size, Image.AFFINE, coeffs, resample=Image.NEAREST)
    arr = np.asarray(warped.convert("RGBA")).astype(np.float32)
    arr[..., :3] *= shade
    warped = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")

    mask = Image.new("L", dst.size, 0)
    ImageDraw.Draw(mask).polygon([(p0[0], p0[1]), (pu[0] + ox, pu[1] + oy),
                                  (pu[0] + pv[0] - p0[0] + ox, pu[1] + pv[1] - p0[1] + oy),
                                  (pv[0] + ox, pv[1] + oy)], fill=255)
    dst.paste(warped, (0, 0), mask)


def put_quad(dst, tex, p0, pu, pv, shade=1.0):
    """map a 16x16 texture onto the parallelogram p0 + s*pu + t*pv (absolute points)"""
    tex = to_img(tex)
    m = np.array([[pu[0] - p0[0], pv[0] - p0[0]],
                  [pu[1] - p0[1], pv[1] - p0[1]]], float)
    inv = np.linalg.inv(m)
    tw, th = tex.width, tex.height
    coeffs = (inv[0, 0] * tw, inv[0, 1] * tw,
              -inv[0, 0] * p0[0] * tw - inv[0, 1] * p0[1] * tw,
              inv[1, 0] * th, inv[1, 1] * th,
              -inv[1, 0] * p0[0] * th - inv[1, 1] * p0[1] * th)
    warped = tex.transform(dst.size, Image.AFFINE, coeffs, resample=Image.NEAREST)
    arr = np.asarray(warped.convert("RGBA")).astype(np.float32)
    arr[..., :3] *= shade
    warped = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")
    mask = Image.new("L", dst.size, 0)
    ImageDraw.Draw(mask).polygon(
        [p0, pu, (pu[0] + pv[0] - p0[0], pu[1] + pv[1] - p0[1]), pv], fill=255)
    dst.paste(warped, (0, 0), mask)


def oblique_cube(front, top, side, scale=1, depth=6):
    """cabinet projection: front face flat, top/right sheared - reads like an item render"""
    w, h = 16 + depth, 16 + depth
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = depth
    # top: from the front's top edge going up-right
    put_quad(img, top, (0, d), (16, d), (d, 0), 1.0)
    # right side
    put_quad(img, side, (16, d), (16 + d, 0), (16, d + 16), 0.88)
    # front
    put_quad(img, front, (0, d), (16, d), (0, d + 16), 1.0)
    if scale > 1:
        img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    return img


def on_bg(img, bg=(46, 48, 52), pad=8):
    out = Image.new("RGBA", (img.width + pad * 2, img.height + pad * 2), bg + (255,))
    out.alpha_composite(img, (pad, pad))
    return out


def overlay_on_side(side, overlay):
    base = to_img(side).copy()
    ov = Image.fromarray(overlay, "RGBA")
    base.alpha_composite(ov)
    return base


# --------------------------------------------------------------------------
# structure preview from the pattern
# --------------------------------------------------------------------------
def structure_grid():
    import importlib.util
    path = os.path.join(HERE, "pattern.py")
    spec = importlib.util.spec_from_file_location("loom_pattern", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return {(x, y, z): ch for x, y, z, ch in mod.cells() if ch != " "}


ISO_COLORS = {
    "A": (150, 186, 204, 255),
    "B": (44, 62, 80, 255),
    "C": (200, 245, 255, 255),
    "G": (127, 224, 240, 150),
    "K": (235, 80, 95, 255),
    "E": (255, 211, 107, 255),
    "M": (176, 132, 214, 255),
    "F": (124, 208, 124, 255),
    "I": (124, 172, 232, 255),
    "O": (232, 156, 96, 255),
}


def iso_voxels(grid, scale=3, pad=10):
    """front-right-top view: the machine front (z=0) faces the viewer"""
    zmax = max(p[2] for p in grid)
    # u = x (screen right), v = distance from the front (front slice is nearest)
    cell = {(p[0], p[1], zmax - p[2]): ch for p, ch in grid.items()}
    ys = [p[1] for p in cell]
    ymax = max(ys)

    def centre(x, y, v):
        return ((x - v) * (W // 2), (x + v) * (H // 2) + (ymax - y) * V)

    pts = [centre(*p) for p in cell]
    min_x = min(p[0] for p in pts) - W // 2
    max_x = max(p[0] for p in pts) + W // 2
    min_y = min(p[1] for p in pts)
    max_y = max(p[1] for p in pts) + H + V
    w = int(max_x - min_x) + pad * 2
    h = int(max_y - min_y) + pad * 2
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    ox, oy = -min_x + pad, -min_y + pad

    for key in sorted(cell, key=lambda p: (p[0] + p[1] + p[2], p[1], p[0])):
        col = ISO_COLORS.get(cell[key], (255, 0, 255, 255))
        sx, sy = centre(*key)
        sx, sy = sx + ox, sy + oy
        top = [(sx, sy), (sx + W // 2, sy + H // 2), (sx, sy + H), (sx - W // 2, sy + H // 2)]
        left = [(sx - W // 2, sy + H // 2), (sx, sy + H), (sx, sy + H + V), (sx - W // 2, sy + H // 2 + V)]
        right = [(sx + W // 2, sy + H // 2), (sx, sy + H), (sx, sy + H + V), (sx + W // 2, sy + H // 2 + V)]
        for poly, k in ((left, 0.74), (right, 0.88), (top, 1.0)):
            fill = (int(col[0] * k), int(col[1] * k), int(col[2] * k), col[3])
            draw.polygon(poly, fill=fill, outline=(10, 14, 20, min(255, col[3] + 40)))
    if scale > 1:
        img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    return on_bg(img, bg=(32, 34, 38), pad=0)


# --------------------------------------------------------------------------
def main():
    side = casing_side()
    top = casing_top()
    bottom = casing_bottom()

    p_side = save(side, os.path.join(ASSETS, "textures", "block", CASE_ID, "side.png"))
    p_top = save(top, os.path.join(ASSETS, "textures", "block", CASE_ID, "top.png"))
    p_bottom = save(bottom, os.path.join(ASSETS, "textures", "block", CASE_ID, "bottom.png"))

    ov = {
        "overlay_front": overlay_frame(False),
        "overlay_front_active": overlay_frame(True),
        "overlay_front_emissive": overlay_emissive(False),
        "overlay_front_active_emissive": overlay_emissive(True),
    }
    ov_dir = os.path.join(ASSETS, "textures", "block", "machines", MACHINE)
    for name, img in ov.items():
        save(img, os.path.join(ov_dir, name + ".png"))

    models = write_models()

    os.makedirs(PREVIEW, exist_ok=True)
    # casing: 3x3 tiled side, plus top and bottom
    tile = np.zeros((16 * 3 + 8 * 2 + 16 * 2 + 24, 16 * 3), np.uint8)
    tiled = canvas(48, 48, (0, 0, 0))
    for ty in range(3):
        for tx in range(3):
            tiled[ty * 16:(ty + 1) * 16, tx * 16:(tx + 1) * 16] = side
    sheet = Image.new("RGBA", (48 * 3 + 8 + 48 + 8 + 48, 48 * 3), (30, 32, 36, 255))
    sheet.alpha_composite(zoom(tiled, 3), (0, 0))
    sheet.alpha_composite(zoom(top, 3), (48 * 3 + 8, 0))
    sheet.alpha_composite(zoom(bottom, 3), (48 * 3 + 8 + 48 + 8, 0))
    sheet.save(os.path.join(PREVIEW, "casing_tiles.png"))

    iso = oblique_cube(side, top, side, scale=12)
    on_bg(iso, pad=18).save(os.path.join(PREVIEW, "casing_block.png"))

    idle_front = overlay_on_side(side, ov["overlay_front"])
    active_front = overlay_on_side(side, ov["overlay_front_active"])
    on_bg(oblique_cube(idle_front, top, side, scale=12), pad=18).save(
        os.path.join(PREVIEW, "controller_idle.png"))
    on_bg(oblique_cube(active_front, top, side, scale=12), pad=18).save(
        os.path.join(PREVIEW, "controller_active.png"))

    # overlays sheet on a checkerboard: idle, active, idle_emissive, active_emissive
    names = ("overlay_front", "overlay_front_active",
             "overlay_front_emissive", "overlay_front_active_emissive")
    TILE, GAP = 16 * 6, 8
    w = len(names) * TILE + (len(names) + 1) * GAP
    h = TILE + GAP * 2
    chk = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            v = 60 if ((x // 8) + (y // 8)) % 2 == 0 else 44
            chk[y, x] = (v, v, v, 255)
    sheet2 = Image.fromarray(chk, "RGBA")
    for i, name in enumerate(names):
        a = np.zeros((16, 16, 4), np.uint8)
        a[..., 0:3] = (18, 21, 26)
        a[..., 3] = 255
        base = Image.fromarray(a, "RGBA")
        base.alpha_composite(Image.fromarray(ov[name], "RGBA"))
        sheet2.alpha_composite(zoom(base, 6), (GAP + i * (TILE + GAP), GAP))
    sheet2.save(os.path.join(PREVIEW, "controller_overlays.png"))

    # flat front views (how the overlay reads on the casing)
    for name, fname in (("overlay_front", "controller_front_idle"),
                        ("overlay_front_active", "controller_front_active")):
        base = to_img(side).copy()
        base.alpha_composite(Image.fromarray(ov[name], "RGBA"))
        on_bg(zoom(base, 14), pad=10).save(os.path.join(PREVIEW, fname + ".png"))

    # structure
    grid = structure_grid()
    iso_voxels(grid, scale=4).save(os.path.join(PREVIEW, "structure_iso.png"))

    # drop debug dumps if any are left from earlier runs
    for f in os.listdir(PREVIEW):
        if f.startswith("_dbg"):
            os.remove(os.path.join(PREVIEW, f))

    print("casing   :", os.path.relpath(p_side, ROOT))
    print("models   :", os.path.relpath(models[0], ROOT), "|",
          os.path.relpath(models[1], ROOT))
    print("overlays :", os.path.relpath(ov_dir, ROOT))
    print("previews :", os.path.relpath(PREVIEW, ROOT), len(os.listdir(PREVIEW)), "files")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())




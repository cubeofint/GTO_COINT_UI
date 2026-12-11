# -*- coding: utf-8 -*-
"""Generate LDLib connected-texture (CTM) atlases for the COINT casing blocks.

For each casing face (side/top/bottom) this writes:
  - <face>_ctm.png      32x32 LDLib CTM atlas (4x4 grid of 8x8 quadrants)
  - <face>.png.mcmeta   LDLib metadata pointing at the atlas

It also writes 5x5 wall previews to docs/design/previews/ctm/.
"""
from __future__ import annotations

import json
import os
from collections import Counter
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX_ROOT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'coint_recipes', 'textures', 'block')
PREVIEW_ROOT = os.path.join(ROOT, 'docs', 'design', 'previews', 'ctm')

CASINGS = ('photonic_loom_casing', 'spacetime_compression_casing', 'stargate_foundry_casing')
FACES = ('side', 'top', 'bottom')
# The Chamber art has a thicker gold/bevel frame than the other two casings.
FRAME_BY_CASING = {
    'photonic_loom_casing': 2,
    'spacetime_compression_casing': 3,
    'stargate_foundry_casing': 2,
}

# LDLib submap layout (see Submap.uvs / Connections):
# quadrant 0 = bottom-left, 1 = bottom-right, 2 = top-right, 3 = top-left.
QUADS = {
    0: ((0, 8), ('bottom', 'left')),
    1: ((8, 8), ('bottom', 'right')),
    2: ((8, 0), ('top', 'right')),
    3: ((0, 0), ('top', 'left')),
}
BOTH = {0: 4, 1: 5, 2: 1, 3: 0}
FIRST = {0: 6, 1: 7, 2: 3, 3: 2}
SECOND = {0: 12, 1: 13, 2: 9, 3: 8}


def luminance(color):
    r, g, b = color[:3]
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def background_color(tile):
    """Most common mid-dark panel colour, so the frame/emblems do not win."""
    colors = Counter(tile.convert('RGB').getdata())
    mid = [(c, n) for c, n in colors.most_common() if 25 <= luminance(c) <= 95]
    return (mid[0][0] if mid else colors.most_common(1)[0][0]) + (255,)


def fill_edge(tile, edge, color, frame):
    tile = tile.copy()
    w, h = tile.size
    d = ImageDraw.Draw(tile)
    if edge == 'left':
        d.rectangle((0, 0, frame - 1, h - 1), fill=color)
    elif edge == 'right':
        d.rectangle((w - frame, 0, w - 1, h - 1), fill=color)
    elif edge == 'top':
        d.rectangle((0, 0, w - 1, frame - 1), fill=color)
    elif edge == 'bottom':
        d.rectangle((0, h - frame, w - 1, h - 1), fill=color)
    return tile


def make_atlas(base, frame):
    atlas = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    # One background colour for the whole face: per-quadrant modes can pick the
    # lighter frame colour in one quadrant and leave visible patches.
    bg = background_color(base)
    for q, ((ox, oy), (first, second)) in QUADS.items():
        tile = base.crop((ox, oy, ox + 8, oy + 8))
        variants = {
            BOTH[q]: fill_edge(fill_edge(tile, first, bg, frame), second, bg, frame),
            FIRST[q]: fill_edge(tile, first, bg, frame),
            SECOND[q]: fill_edge(tile, second, bg, frame),
        }
        for idx, img in variants.items():
            col, row = idx % 4, idx // 4
            atlas.paste(img, (col * 8, row * 8))
    # Unused cells are not selected by Connections for the basic states; fill
    # them with a both-connected variant so they are safe if the code uses them.
    bl = base.crop((0, 8, 8, 16))
    fill = fill_edge(fill_edge(bl, 'bottom', bg, frame), 'left', bg, frame)
    for idx in (10, 11, 14, 15):
        col, row = idx % 4, idx // 4
        atlas.paste(fill, (col * 8, row * 8))
    return atlas


def face_quadrant(base, atlas, q, first_connected, second_connected):
    ox, oy = QUADS[q][0]
    if first_connected and second_connected:
        idx = BOTH[q]
    elif first_connected:
        idx = FIRST[q]
    elif second_connected:
        idx = SECOND[q]
    else:
        return base.crop((ox, oy, ox + 8, oy + 8))
    col, row = idx % 4, idx // 4
    return atlas.crop((col * 8, row * 8, col * 8 + 8, row * 8 + 8))


def make_wall(base, atlas, blocks=5, scale=6):
    size = blocks * 16
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for by in range(blocks):
        for bx in range(blocks):
            connections = {
                0: (by < blocks - 1, bx > 0),
                1: (by < blocks - 1, bx < blocks - 1),
                2: (by > 0, bx < blocks - 1),
                3: (by > 0, bx > 0),
            }
            for q in range(4):
                first, second = connections[q]
                tile = face_quadrant(base, atlas, q, first, second)
                ox, oy = QUADS[q][0]
                img.paste(tile, (bx * 16 + ox, by * 16 + oy))
    return img.resize((size * scale, size * scale), Image.NEAREST)


def make_before(base, blocks=5, scale=6):
    size = blocks * 16
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for y in range(blocks):
        for x in range(blocks):
            img.paste(base, (x * 16, y * 16))
    return img.resize((size * scale, size * scale), Image.NEAREST)


def font(size):
    for path in (r'C:\Windows\Fonts\segoeui.ttf', r'C:\Windows\Fonts\arial.ttf'):
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def main():
    os.makedirs(PREVIEW_ROOT, exist_ok=True)
    compares = []
    for casing in CASINGS:
        frame = FRAME_BY_CASING[casing]
        for face in FACES:
            src = os.path.join(TEX_ROOT, casing, f'{face}.png')
            base = Image.open(src).convert('RGBA')
            assert base.size == (16, 16), (src, base.size)
            atlas = make_atlas(base, frame)
            atlas_path = os.path.join(TEX_ROOT, casing, f'{face}_ctm.png')
            atlas.save(atlas_path)
            meta = {
                'ldlib': {
                    'connection': f'coint_recipes:block/{casing}/{face}_ctm'
                }
            }
            with open(os.path.join(TEX_ROOT, casing, f'{face}.png.mcmeta'), 'w', encoding='utf-8', newline='\n') as f:
                json.dump(meta, f, indent=2)
                f.write('\n')
            print('wrote', atlas_path)
        # preview the side face only (the most visible one in a multiblock)
        src = os.path.join(TEX_ROOT, casing, 'side.png')
        base = Image.open(src).convert('RGBA')
        atlas = Image.open(os.path.join(TEX_ROOT, casing, 'side_ctm.png')).convert('RGBA')
        before = make_before(base)
        after = make_wall(base, atlas)
        before.save(os.path.join(PREVIEW_ROOT, f'{casing}_before.png'))
        after.save(os.path.join(PREVIEW_ROOT, f'{casing}_after.png'))
        compares.append((casing, before, after))

    # combined before/after sheet
    w = compares[0][1].width
    h = compares[0][1].height
    pad = 20
    label_h = 44
    W = pad + w * 2 + pad
    H = label_h + (h + label_h) * len(compares) + pad
    sheet = Image.new('RGB', (W, H), (12, 16, 22))
    d = ImageDraw.Draw(sheet)
    d.text((pad, 10), 'COINT casings · LDLib CTM (5x5 wall)', font=font(22), fill=(235, 245, 250))
    y = label_h
    for casing, before, after in compares:
        d.text((pad, y), f'{casing} · BEFORE', font=font(16), fill=(224, 68, 79))
        d.text((pad + w + pad, y), f'{casing} · AFTER', font=font(16), fill=(80, 220, 120))
        y += 22
        sheet.paste(before.convert('RGB'), (pad, y))
        sheet.paste(after.convert('RGB'), (pad + w + pad, y))
        y += h + 12
    sheet.save(os.path.join(PREVIEW_ROOT, 'ctm_casings_compare.png'))
    print('wrote', os.path.join(PREVIEW_ROOT, 'ctm_casings_compare.png'))


if __name__ == '__main__':
    main()

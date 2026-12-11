# -*- coding: utf-8 -*-
"""COINT casing redesign v2: framed single block + seamless CTM wall.

The base texture is a clean 16x16 panel with a thin 2px bevel and a tileable
interior grid. The CTM atlas contains the frame-less interior quadrants, so
adjacent casing blocks connect seamlessly (even before a multiblock is formed),
while the outer contour keeps the bevel.

Outputs:
  - framed base textures: <casing>/<face>.png
  - LDLib CTM atlases:    <casing>/<face>_ctm.png
  - LDLib metadata:       <casing>/<face>.png.mcmeta
  - previews:             docs/design/previews/casing_redesign/
"""
from __future__ import annotations

import json
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX_ROOT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'coint_recipes', 'textures', 'block')
PREVIEW = os.path.join(ROOT, 'docs', 'design', 'previews', 'casing_redesign')
os.makedirs(PREVIEW, exist_ok=True)

S = 16
FRAME = 2

# LDLib submap layout: quadrant 0=BL, 1=BR, 2=TR, 3=TL.
QUADS = {
    0: (0, 8),
    1: (8, 8),
    2: (8, 0),
    3: (0, 0),
}
BOTH = {0: 4, 1: 5, 2: 1, 3: 0}
FIRST = {0: 6, 1: 7, 2: 3, 3: 2}
SECOND = {0: 12, 1: 13, 2: 9, 3: 8}
UNUSED = (10, 11, 14, 15)

P = {
    'loom': dict(
        bg0=(11, 17, 24), bg1=(22, 33, 44), bg2=(34, 48, 62),
        groove=(16, 22, 30), bevel=(51, 70, 90), hi=(74, 100, 128),
        line=(79, 195, 217), line2=(42, 127, 158),
        node=(159, 243, 255), node2=(217, 154, 43),
    ),
    'chamber': dict(
        bg0=(11, 17, 24), bg1=(22, 33, 44), bg2=(34, 48, 62),
        groove=(16, 22, 30), bevel=(51, 70, 90), hi=(74, 100, 128),
        line=(125, 91, 198), line2=(75, 46, 122),
        node=(183, 155, 255), node2=(79, 195, 217),
    ),
    'foundry': dict(
        bg0=(11, 17, 24), bg1=(22, 33, 44), bg2=(34, 48, 62),
        groove=(16, 22, 30), bevel=(51, 70, 90), hi=(74, 100, 128),
        line=(224, 68, 79), line2=(163, 38, 56),
        node=(255, 211, 107), node2=(224, 68, 79),
    ),
}


def raw_pattern(name, face):
    p = P[name]
    img = Image.new('RGBA', (S, S))
    for y in range(S):
        for x in range(S):
            lx, ly = x % 4, y % 4
            # 4px raised-cell grid, wrapping at the tile edge
            if lx == 0 or ly == 0:
                c = p['groove']
            elif lx == 1 or ly == 1:
                c = p['bevel']
            else:
                c = p['bg1']
            # inner cell highlight / shadow: a clean bevelled panel
            if lx == 2 and ly == 2:
                c = p['bg2']
            elif lx == 3 and ly == 3:
                c = p['bg0']
            # small rivet/light at every 8px: one bright pixel + two dim ones,
            # so the wall reads as a panel grid, not a neon lattice.
            if x % 8 == 2 and y % 8 == 2:
                c = p['node']
            elif (x % 8 == 3 and y % 8 == 2) or (x % 8 == 2 and y % 8 == 3):
                c = p['node2']
            # face identity: only the top gets a very dark X; the side stays clean
            if face == 'top':
                if (x + y) % 16 == 0 or (x - y) % 16 == 0:
                    c = p['line2']
            elif face == 'bottom':
                if (x + y) % 16 == 0 or (x - y) % 16 == 0:
                    c = p['groove']
            img.putpixel((x, y), c + (255,))
    return img


def framed(raw):
    img = raw.copy()
    for i in range(S):
        # top / bottom
        img.putpixel((i, 0), (11, 17, 24, 255))
        img.putpixel((i, 1), (74, 100, 128, 255) if i % 16 != 0 else (34, 48, 62, 255))
        img.putpixel((i, S - 1), (11, 17, 24, 255))
        img.putpixel((i, S - 2), (22, 33, 44, 255))
        # left / right
        img.putpixel((0, i), (11, 17, 24, 255))
        img.putpixel((1, i), (74, 100, 128, 255) if i % 16 != 0 else (34, 48, 62, 255))
        img.putpixel((S - 1, i), (11, 17, 24, 255))
        img.putpixel((S - 2, i), (22, 33, 44, 255))
    return img


def make_ctm_atlas(raw):
    atlas = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for q, (ox, oy) in QUADS.items():
        tile = raw.crop((ox, oy, ox + 8, oy + 8))
        for idx in (BOTH[q], FIRST[q], SECOND[q]):
            col, row = idx % 4, idx // 4
            atlas.paste(tile, (col * 8, row * 8))
    fill = raw.crop((0, 8, 8, 16))
    for idx in UNUSED:
        col, row = idx % 4, idx // 4
        atlas.paste(fill, (col * 8, row * 8))
    return atlas


def make_wall(framed_img, raw_img, blocks=5, scale=6, use_ctm=True):
    size = blocks * 16
    out = Image.new('RGBA', (size, size))
    for by in range(blocks):
        for bx in range(blocks):
            left, right = bx > 0, bx < blocks - 1
            top, bottom = by > 0, by < blocks - 1
            conns = {
                0: (bottom, left),
                1: (bottom, right),
                2: (top, right),
                3: (top, left),
            }
            for q in range(4):
                ox, oy = QUADS[q]
                first, second = conns[q]
                use_raw = use_ctm and (first or second)
                src = raw_img if use_raw else framed_img
                tile = src.crop((ox, oy, ox + 8, oy + 8))
                out.paste(tile, (bx * 16 + ox, by * 16 + oy))
    return out.resize((size * scale, size * scale), Image.NEAREST)


def font(size):
    for path in (r'C:\Windows\Fonts\segoeui.ttf', r'C:\Windows\Fonts\arial.ttf'):
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


CASES = {
    'photonic_loom_casing': 'loom',
    'spacetime_compression_casing': 'chamber',
    'stargate_foundry_casing': 'foundry',
}
FACES = ('side', 'top', 'bottom')


def main():
    rows = []
    for casing, name in CASES.items():
        faces = {}
        for face in FACES:
            raw = raw_pattern(name, face)
            base = framed(raw)
            path = os.path.join(TEX_ROOT, casing, f'{face}.png')
            base.save(path)
            atlas = make_ctm_atlas(raw)
            atlas.save(os.path.join(TEX_ROOT, casing, f'{face}_ctm.png'))
            with open(os.path.join(TEX_ROOT, casing, f'{face}.png.mcmeta'), 'w', encoding='utf-8', newline='\n') as f:
                json.dump({'ldlib': {'connection': f'coint_recipes:block/{casing}/{face}_ctm'}}, f, indent=2)
                f.write('\n')
            faces[face] = (raw, base)
            print('wrote', path)
        rows.append((casing, faces['side'][0], faces['side'][1]))

    # preview sheet: single framed block, tiled framed wall, CTM wall
    cell_single = 160
    cell_wall = 480
    pad = 18
    label = 28
    W = pad + cell_single + pad + cell_wall + pad + cell_wall + pad
    H = label + len(rows) * (cell_wall + label + pad)
    sheet = Image.new('RGB', (W, H), (12, 16, 22))
    d = ImageDraw.Draw(sheet)
    d.text((pad, 8), 'COINT casing redesign v2 · framed block + seamless CTM', font=font(22), fill=(235, 245, 250))
    y = label + 10
    for casing, raw, base in rows:
        d.text((pad, y), casing, font=font(16), fill=(235, 245, 250))
        d.text((pad + cell_single + pad, y), 'framed blocks (no CTM)', font=font(14), fill=(224, 68, 79))
        d.text((pad + cell_single + pad + cell_wall + pad, y), 'CTM wall (adjacent = seamless)', font=font(14), fill=(80, 220, 120))
        single = base.resize((cell_single, cell_single), Image.NEAREST)
        sheet.paste(single.convert('RGB'), (pad, y + 24))
        wall_plain = make_wall(base, raw, 5, 6, use_ctm=False)
        wall_ctm = make_wall(base, raw, 5, 6, use_ctm=True)
        sheet.paste(wall_plain.convert('RGB'), (pad + cell_single + pad, y + 24))
        sheet.paste(wall_ctm.convert('RGB'), (pad + cell_single + pad + cell_wall + pad, y + 24))
        y += cell_wall + label + pad
    out = os.path.join(PREVIEW, 'casing_redesign_v2_sheet.png')
    sheet.save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()

"""COINT Blocks — New Year props: gift boxes and wall wreath (rebuilt).

Run:  python src/tools/xmas_props.py
Supersedes the gift/wreath part of blocks_assets.py.
"""
import json
import math
import os
import random

from PIL import Image

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b'
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'coint_blocks')
TEX = os.path.join(ASSETS, 'textures', 'block')
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
rnd = random.Random(11)


def save(img, name):
    img.save(os.path.join(TEX, name))
    print('texture', name)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(obj, fh, indent=2)
        fh.write('\n')


def box(f, t, tex, rot=None, uv=None):
    el = {'from': [round(v, 3) for v in f], 'to': [round(v, 3) for v in t],
          'faces': {face: {'uv': uv or [0, 0, 16, 16], 'texture': tex} for face in FACES}}
    if rot:
        el['rotation'] = rot
    return el


# ------------------------------------------------------------------ textures
def paper(base, dark, light, dots):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = base
            if (x + y) % 8 == 0:
                c = dark
            if (x - y) % 8 == 0:
                c = light
            px[x, y] = (c >> 16 & 255, c >> 8 & 255, c & 255, 255)
    # аккуратные "звёздочки" узора
    for y in range(3, 15, 4):
        for x in range(3, 15, 4):
            hx, hy = x + (2 if (y // 4) % 2 else 0), y
            if hx < 15:
                px[hx, hy] = (min(255, (light >> 16 & 255) + 30),
                              min(255, (light >> 8 & 255) + 30),
                              min(255, (light & 255) + 30), 255)
                if hy + 1 < 16:
                    px[hx, hy + 1] = (dark >> 16 & 255, dark >> 8 & 255, dark & 255, 255)
    for x in range(16):
        px[x, 15] = (max(0, (base >> 16 & 255) - 40), max(0, (base >> 8 & 255) - 40),
                     max(0, (base & 255) - 40), 255)
    return img


save(paper(0xC23440, 0xA22A35, 0xD84854, 10), 'gift_red_paper.png')
save(paper(0x2F7A3A, 0x22662F, 0x3D8F4B, 10), 'gift_green_paper.png')

# wreath branch texture: dense needles
wreath = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
wp = wreath.load()
for y in range(16):
    for x in range(16):
        c = 0x1B5127
        if (x * 7 + y * 11) % 13 == 0:
            c = 0x247032
        if (x * 5 + y * 3) % 17 == 0:
            c = 0x14401F
        if (x + y) % 29 == 0:
            c = 0x2E7A3C
        wp[x, y] = (c >> 16 & 255, c >> 8 & 255, c & 255, 255)
save(wreath, 'wreath_branch.png')

# ------------------------------------------------------------------- gifts
def gift_model(paper_tex):
    P = '#paper'
    G = '#gold'
    e = []
    # body + lid
    e.append(box([2, 0, 2], [14, 9, 14], P))
    e.append(box([1.5, 9, 1.5], [14.5, 11, 14.5], P))
    # ribbon bands down the body
    e.append(box([7, 0, 1.82], [9, 9, 2.04], G))
    e.append(box([7, 0, 13.96], [9, 9, 14.18], G))
    e.append(box([1.82, 0, 7], [2.04, 9, 9], G))
    e.append(box([13.96, 0, 7], [14.18, 9, 9], G))
    # ribbon on the lid sides
    e.append(box([7, 9, 1.32], [9, 11, 1.54], G))
    e.append(box([7, 9, 14.46], [9, 11, 14.68], G))
    e.append(box([1.32, 9, 7], [1.54, 11, 9], G))
    e.append(box([14.46, 9, 7], [14.68, 11, 9], G))
    # ribbon across the lid
    e.append(box([7, 11, 1.4], [9, 11.28, 14.6], G))
    e.append(box([1.4, 11, 7], [14.6, 11.28, 9], G))
    # bow loops
    e.append(box([4.9, 11.28, 6.7], [7.4, 12.9, 9.3], G,
                 {'origin': [7.6, 11.28, 8], 'axis': 'z', 'angle': -22.5}))
    e.append(box([8.6, 11.28, 6.7], [11.1, 12.9, 9.3], G,
                 {'origin': [8.4, 11.28, 8], 'axis': 'z', 'angle': 22.5}))
    e.append(box([7.1, 11.28, 7.1], [8.9, 12.1, 8.9], G))
    # tails
    e.append(box([6.3, 8.6, 1.34], [7.5, 11.3, 1.5], G,
                 {'origin': [7.5, 11.3, 1.4], 'axis': 'z', 'angle': 8}))
    e.append(box([8.5, 8.6, 1.34], [9.7, 11.3, 1.5], G,
                 {'origin': [8.5, 11.3, 1.4], 'axis': 'z', 'angle': -8}))
    # tag
    e.append(box([10.6, 9.6, 1.2], [12.3, 10.9, 1.34], '#tag'))
    e.append(box([11.2, 10.9, 1.24], [11.6, 11.2, 1.32], G))
    return {
        'credit': 'COINT Blocks',
        'textures': {'particle': paper_tex, 'paper': paper_tex,
                     'gold': 'coint_blocks:block/gold',
                     'tag': 'coint_blocks:block/gift_tag'},
        'elements': e,
    }


write_json(os.path.join(ASSETS, 'models', 'block', 'gift_red.json'),
           gift_model('coint_blocks:block/gift_red_paper'))
write_json(os.path.join(ASSETS, 'models', 'block', 'gift_green.json'),
           gift_model('coint_blocks:block/gift_green_paper'))

# ------------------------------------------------------------------ wreath
def wreath_model():
    e = []
    CX, CY = 8.0, 8.0
    Z0, Z1 = 15.0, 15.6
    N = 16
    for i in range(N):
        ang = 360.0 * i / N
        r = 5.2 + (0.26 if i % 2 else -0.1)
        w = 2 * r * math.tan(math.pi / N) * 1.45
        e.append(box([CX + r - 0.55, CY - w / 2, Z0], [CX + r + 0.55, CY + w / 2, Z1],
                     '#branch', {'origin': [CX, CY, Z0], 'axis': 'z', 'angle': ang}))
        if i % 2 == 0:
            e.append(box([CX + r + 0.4, CY - 0.4, Z0 + 0.12],
                         [CX + r + 1.35, CY + 0.4, Z1 - 0.12],
                         '#branch', {'origin': [CX, CY, Z0], 'axis': 'z', 'angle': ang},
                         uv=[0, 0, 16, 16]))
    for ang, tex in ((25, '#orn_red'), (145, '#orn_gold'), (245, '#orn_blue')):
        a = math.radians(ang)
        x = CX + 5.2 * math.cos(a)
        y = CY + 5.2 * math.sin(a)
        e.append(box([x - 1.0, y - 1.0, Z0 - 1.1], [x + 1.0, y + 1.0, Z0 + 0.25], tex))
        e.append(box([x - 0.3, y - 0.3, Z0 - 1.35], [x + 0.3, y + 0.3, Z0 - 1.05], '#gold'))
    # бант сверху
    BZ = Z0 - 1.05
    e.append(box([5.9, 12.0, BZ], [7.8, 13.9, BZ + 0.6], '#gold',
                 {'origin': [8, 12.0, BZ], 'axis': 'z', 'angle': 22}))
    e.append(box([8.2, 12.0, BZ], [10.1, 13.9, BZ + 0.6], '#gold',
                 {'origin': [8, 12.0, BZ], 'axis': 'z', 'angle': -22}))
    e.append(box([7.2, 12.2, BZ - 0.12], [8.8, 13.5, BZ + 0.68], '#gold'))
    e.append(box([6.7, 9.6, BZ + 0.12], [7.6, 12.4, BZ + 0.5], '#gold',
                 {'origin': [7.6, 12.4, BZ], 'axis': 'z', 'angle': 13}))
    e.append(box([8.4, 9.6, BZ + 0.12], [9.3, 12.4, BZ + 0.5], '#gold',
                 {'origin': [8.4, 12.4, BZ], 'axis': 'z', 'angle': -13}))
    e.append(box([7.7, 13.0, Z1], [8.3, 14.3, Z1 + 0.35], '#branch_d'))
    return {
        'credit': 'COINT Blocks',
        'textures': {'particle': 'coint_blocks:block/wreath_branch',
                     'branch': 'coint_blocks:block/wreath_branch',
                     'branch_d': 'coint_blocks:block/fir_body',
                     'gold': 'coint_blocks:block/gold',
                     'orn_red': 'coint_blocks:block/ornament_red',
                     'orn_gold': 'coint_blocks:block/ornament_gold',
                     'orn_blue': 'coint_blocks:block/ornament_blue'},
        'elements': e,
    }


write_json(os.path.join(ASSETS, 'models', 'block', 'wreath.json'), wreath_model())

# tag texture
tag = Image.new('RGBA', (16, 16), (0xF2E6C8, 0, 0, 0) if False else (242, 230, 200, 255))
tp = tag.load()
for x in range(16):
    tp[x, 0] = (208, 194, 160, 255)
    tp[x, 15] = (208, 194, 160, 255)
save(tag, 'gift_tag.png')

print('props written')

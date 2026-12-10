"""COINT Blocks — Christmas tree v5: stepped low-poly cone.

Run:  python src/tools/xmas_tree.py
"""
import json
import math
import os

from PIL import Image, ImageDraw

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b'
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'coint_blocks')
TEX = os.path.join(ASSETS, 'textures', 'block')
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def save(img, name):
    img.save(os.path.join(TEX, name))
    print('texture', name)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(obj, fh, indent=2)
        fh.write('\n')


# ------------------------------------------------------------------ textures
def needle_texture(size=16, snow=False):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = img.load()
    for y in range(size):
        for x in range(size):
            n = ((x // 2) * 7 + (y // 2) * 5) % 11
            c = 0x246B33
            if n < 3:
                c = 0x174A24
            elif n > 8:
                c = 0x35854C
            px[x, y] = (c >> 16 & 255, c >> 8 & 255, c & 255, 255)
    if snow:
        for x in range(size):
            if (x * 5) % 7 < 4:
                px[x, 0] = (240, 248, 255, 255)
                px[x, 1] = (212, 232, 250, 255)
                if (x * 3) % 5 == 0:
                    px[x, 2] = (200, 222, 244, 255)
    return img


save(needle_texture(), 'fir_body.png')
save(needle_texture(16, True), 'fir_snow.png')


def branch_sprite(size=32, snow=False):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = img.load()
    cx = size / 2.0
    for y in range(size):
        t = y / (size - 1)
        half = (size * 0.46) * (1.0 - 0.7 * t) + 0.6
        for x in range(size):
            dx = abs(x - cx)
            if dx > half:
                continue
            if (x * 7 + y * 3) % 13 == 0 and y > size * 0.5:
                continue
            if dx > half - 1.5 and (y + x) % 3 == 0:
                continue
            edge = dx / max(1.0, half)
            c = 0x246B33
            if edge > 0.76:
                c = 0x174A24
            elif (x * 3 + y) % 9 == 0:
                c = 0x2F7A3B
            elif (x + y * 2) % 17 == 0:
                c = 0x174A24
            if snow and y < 2 and (x * 5) % 7 < 3:
                c = 0xE8F4FF
            px[x, y] = (c >> 16 & 255, c >> 8 & 255, c & 255, 255)
    for x in range(size):
        for y in range(size - 3, size):
            if (x * 3 + y) % 4 != 0:
                px[x, y] = (0, 0, 0, 0)
    return img


save(branch_sprite(), 'fir_branch.png')
save(branch_sprite(snow=True), 'fir_branch_snow.png')

star = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
sd = ImageDraw.Draw(star)
pts = []
for i in range(10):
    ang = -math.pi / 2 + i * math.pi / 5
    rr = 7.4 if i % 2 == 0 else 3.2
    pts.append((7.5 + math.cos(ang) * rr, 7.5 + math.sin(ang) * rr))
sd.polygon(pts, fill=(242, 199, 68, 255), outline=(255, 236, 160, 255))
sd.point((7, 6), fill=(255, 250, 220, 255))
sd.point((8, 5), fill=(255, 250, 220, 255))
save(star, 'star_top.png')

# ------------------------------------------------------------------- helpers
def box(f, t, tex, rot=None, uv=None):
    el = {'from': [round(v, 3) for v in f], 'to': [round(v, 3) for v in t],
          'faces': {face: {'uv': uv or [0, 0, 16, 16], 'texture': tex} for face in FACES}}
    if rot:
        el['rotation'] = rot
    return el


def plane(f, t, tex, uv, rot=None):
    clear = {'uv': [0, 0, 1, 1], 'texture': tex}
    el = {'from': [round(v, 3) for v in f], 'to': [round(v, 3) for v in t],
          'faces': {face: clear for face in FACES}}
    for face in ('north', 'south'):
        el['faces'][face] = {'uv': uv, 'texture': tex}
    if rot:
        el['rotation'] = rot
    return el


def rot_y(a, o):
    return {'origin': o, 'axis': 'y', 'angle': a}


CX, CZ = 8.0, 8.0
elements = []

# ------------------------------------------------------------------- trunk + юбка
elements.append(box([6.9, 0, 6.9], [9.1, 36.0, 9.1], '#bark'))
for k in range(8):
    elements.append(box([CX - 1.5, 0, CZ + 4.4], [CX + 1.5, 1.1, CZ + 5.7],
                        '#skirt', rot_y(45.0 * k, [CX, 0, CZ])))

# ------------------------------------------------------------------- cone of 13 slices
SLICES = 12
BOTTOM_Y = 2.2
STEP_Y = 2.75
H = 3.0
R0, R1 = 7.2, 1.75
for i in range(SLICES):
    t = i / (SLICES - 1)
    R = R0 * (1 - t) + R1 * t
    y = BOTTOM_Y + i * STEP_Y
    snow = i >= SLICES - 4
    plate_tex = '#snow_solid' if snow else '#fir_solid'
    edge_tex = '#snow_b' if snow else '#fir_b'
    ang = 45.0 if i % 2 else 0.0
    # плита-срез (квадрат, чередуем 45°) — сплошная, без альфы
    elements.append(box([CX - R, y, CZ - R], [CX + R, y + H, CZ + R], plate_tex,
                        rot_y(ang, [CX, y, CZ])))
    # свисающие иглы по кромке
    n = 8 if R > 4 else 6
    for k in range(n):
        a = 360.0 * k / n + ang * 0.5
        ww = min(3.6, R * 1.1)
        elements.append(plane([CX - ww / 2, y - 2.4, CZ + R * 0.96 - 0.04],
                              [CX + ww / 2, y + 0.5, CZ + R * 0.96 + 0.04],
                              edge_tex, [0, 0, 32, 32], rot_y(a, [CX, y, CZ])))

# верхушка
elements.append(box([6.9, 36.0, 6.9], [9.1, 39.0, 9.1], '#snow_b'))
for k in range(6):
    elements.append(plane([CX - 1.6, 35.2, CZ + 1.2], [CX + 1.6, 39.0, CZ + 1.3],
                          '#snow_b', [0, 0, 32, 32], rot_y(60.0 * k, [CX, 36.0, CZ])))

# ------------------------------------------------------------------- star
SY = 35.5
elements += [
    {'from': [5.4, SY, 7.94], 'to': [10.6, SY + 5.0, 8.06],
     'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': '#star_tex'},
               'south': {'uv': [0, 0, 16, 16], 'texture': '#star_tex'},
               'east': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'west': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'up': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'down': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'}}},
    {'from': [7.94, SY, 5.4], 'to': [8.06, SY + 5.0, 10.6],
     'faces': {'east': {'uv': [0, 0, 16, 16], 'texture': '#star_tex'},
               'west': {'uv': [0, 0, 16, 16], 'texture': '#star_tex'},
               'north': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'south': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'up': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'},
               'down': {'uv': [0, 0, 1, 1], 'texture': '#star_tex'}}},
    box([7.4, SY + 1.9, 7.4], [8.6, SY + 2.9, 8.6], '#gold'),
]

# ------------------------------------------------------------------- ornaments
ORNS = [
    (1, 30, '#orn_red'), (1, 200, '#orn_gold'), (1, 310, '#orn_blue'),
    (3, 80, '#orn_purple'), (3, 250, '#orn_red'),
    (5, 20, '#orn_gold'), (5, 150, '#orn_blue'), (5, 300, '#orn_red'),
    (7, 100, '#orn_gold'), (7, 240, '#orn_blue'),
    (8, 60, '#orn_red'),
]
for si, ang, tex in ORNS:
    t = si / (SLICES - 1)
    R = R0 * (1 - t) + R1 * t
    y = BOTTOM_Y + si * STEP_Y
    a = math.radians(ang)
    rr = R + 0.75
    x = CX + rr * math.sin(a)
    z = CZ + rr * math.cos(a)
    elements.append(box([x - 0.8, y - 1.5, z - 0.8], [x + 0.8, y + 0.1, z + 0.8], tex))
    elements.append(box([x - 0.28, y + 0.1, z - 0.28], [x + 0.28, y + 0.45, z + 0.28], '#gold'))

model = {
    'credit': 'COINT Blocks',
    'textures': {
        'particle': 'coint_blocks:block/fir_body',
        'fir_b': 'coint_blocks:block/fir_branch',
        'snow_b': 'coint_blocks:block/fir_branch_snow',
        'fir_solid': 'coint_blocks:block/fir_body',
        'snow_solid': 'coint_blocks:block/fir_snow',
        'bark': 'coint_blocks:block/tree_trunk',
        'skirt': 'coint_blocks:block/gift_red_paper',
        'gold': 'coint_blocks:block/gold',
        'star_tex': 'coint_blocks:block/star_top',
        'orn_red': 'coint_blocks:block/ornament_red',
        'orn_blue': 'coint_blocks:block/ornament_blue',
        'orn_gold': 'coint_blocks:block/ornament_gold',
        'orn_purple': 'coint_blocks:block/ornament_purple',
    },
    'elements': elements,
}
write_json(os.path.join(ASSETS, 'models', 'block', 'christmas_tree.json'), model)
print('elements', len(elements))

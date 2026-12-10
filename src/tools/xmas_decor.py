"""COINT Blocks - New Year decor block set.

Generates 16x16 textures, full-cube java models, blockstates, item models,
loot tables and language entries for a pack of festive decorative blocks.

Run:  python src/tools/xmas_decor.py
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b'
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'coint_blocks')
DATA = os.path.join(ROOT, 'src', 'main', 'resources', 'data', 'coint_blocks')
TEX = os.path.join(ASSETS, 'textures', 'block')
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
S = 16


# ------------------------------------------------------------------ helpers
def new():
    return Image.new('RGBA', (S, S), (0, 0, 0, 0))


def put(im, x, y, c):
    if 0 <= x < S and 0 <= y < S:
        if len(c) == 3:
            c = (c[0], c[1], c[2], 255)
        im.putpixel((x, y), c)


def save(im, name):
    im.save(os.path.join(TEX, name))
    print('texture', name)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(obj, fh, indent=2, ensure_ascii=False)
        fh.write('\n')


def stamp(im, rows, palette, ox=0, oy=0):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                put(im, ox + x, oy + y, palette[ch])


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ------------------------------------------------------------------ textures
RED = (172, 48, 40)
RED_D = (126, 30, 24)
RED_L = (214, 82, 70)
GREEN = (36, 105, 60)
GREEN_D = (22, 74, 42)
GREEN_L = (54, 134, 80)
GOLD = (214, 166, 58)
GOLD_D = (150, 108, 26)
GOLD_L = (246, 210, 112)
CREAM = (238, 230, 210)
CREAM_D = (198, 188, 164)
WHITE = (246, 246, 240)
BROWN = (138, 78, 38)
BROWN_D = (98, 50, 20)
BROWN_L = (176, 110, 60)
ICING = (246, 240, 228)
ICING_D = (200, 190, 170)


def paper(base, dark, light):
    im = new()
    for y in range(S):
        for x in range(S):
            t = (x + y) % 4
            c = base
            if t == 0:
                c = dark
            elif t == 3:
                c = light
            if (x * 7 + y * 11) % 29 == 0:
                c = light
            put(im, x, y, c)
    return im


def vribbon(im, band, dark, light):
    for y in range(S):
        put(im, 6, y, dark)
        put(im, 7, y, light)
        put(im, 8, y, band)
        put(im, 9, y, dark)


def bow_top(im, band, dark, light):
    # ribbon cross
    for i in range(S):
        put(im, i, 6, dark)
        put(im, i, 7, light)
        put(im, i, 8, band)
        put(im, i, 9, dark)
    for y in range(S):
        put(im, 6, y, dark)
        put(im, 7, y, light)
        put(im, 8, y, band)
        put(im, 9, y, dark)
    # two loops
    for (x0, x1) in ((2, 4), (11, 13)):
        for y in range(2, 5):
            for x in range(x0, x1 + 1):
                edge = y in (2, 4) or x in (x0, x1)
                put(im, x, y, dark if edge else band)
        put(im, (x0 + x1) // 2, 3, light)
    # knot
    for y in range(4, 6):
        for x in range(7, 9):
            put(im, x, y, band)
    put(im, 7, 4, light)
    # tails
    for i in range(4):
        put(im, 6 - i, 5 + i, dark)
        put(im, 9 + i, 5 + i, dark)


def candy_cane():
    im = new()
    for y in range(S):
        for x in range(S):
            t = (x + y) % 8
            if t < 4:
                c = RED
                if t == 0:
                    c = RED_D
                elif t == 1:
                    c = RED_L
            else:
                c = WHITE
                if t == 4:
                    c = (206, 206, 202)
                elif t == 6:
                    c = (255, 255, 252)
            put(im, x, y, c)
    return im


def snowflake(im, cx, cy, r, col, aux):
    dirs = [(1, 0), (0, 1), (1, 1), (1, -1)]
    for dx, dy in dirs:
        for k in range(1, r + 1):
            put(im, cx + dx * k, cy + dy * k, col)
            put(im, cx - dx * k, cy - dy * k, col)
    for dx, dy in dirs:
        for k in (1, 2):
            put(im, cx + dx * k + dy, cy + dy * k + dx, aux)
            put(im, cx - dx * k - dy, cy - dy * k - dx, aux)


def gingerbread():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 5 + y * 3) % 17
            c = BROWN
            if n < 3:
                c = BROWN_D
            elif n > 14:
                c = BROWN_L
            put(im, x, y, c)
    # icing frame
    for i in range(2, 14):
        put(im, i, 1, ICING)
        put(im, i, 14, ICING)
        put(im, 1, i, ICING)
        put(im, 14, i, ICING)
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(im, x, y, ICING)
        put(im, x, y, ICING)
    # inner dashed border
    for i in range(4, 12, 2):
        put(im, i, 3, ICING_D)
        put(im, i, 12, ICING_D)
        put(im, 3, i, ICING_D)
        put(im, 12, i, ICING_D)
    snowflake(im, 7, 7, 4, ICING, ICING_D)
    for (x, y, c) in ((4, 5, RED), (11, 5, GREEN), (4, 10, GREEN), (11, 10, RED)):
        put(im, x, y, c)
        put(im, x + 1, y, mix(c, WHITE, 0.35))
    return im


def knit_sweater():
    im = new()
    palette = {'K': CREAM, 'k': CREAM_D, 'R': RED, 'r': RED_D,
               'G': GREEN, 'g': GREEN_D, 'W': WHITE}
    rows = [
        'rrrrrrrrrrrrrrrr',
        'RRRRRRRRRRRRRRRR',
        'KKKKKKKKKKKKKKKK',
        'KKRRKKKKKKKKRRKK',
        'KRRRRKKKKKKRRRRK',
        'KKRRKKRRRRKKRRKK',
        'KKKKKRRRRRRKKKKK',
        'KKRRKKRRRRKKRRKK',
        'KRRRRKKKKKKRRRRK',
        'KKRRKKKKKKKKRRKK',
        'KKKKKKKKKKKKKKKK',
        'GgGGgGGgGGgGGgGG',
        'gGGgGGgGGgGGgGGg',
        'GgGGgGGgGGgGGgGG',
        'KKKKKKKKKKKKKKKK',
        'RRRRRRRRRRRRRRRR',
    ]
    stamp(im, rows, palette)
    # knitted stitch shading
    for y in range(S):
        for x in range(S):
            c = im.getpixel((x, y))
            if c[3] == 0:
                continue
            if (x + (y // 2)) % 4 == 0:
                put(im, x, y, mix(c[:3], (0, 0, 0), 0.10))
    return im


def festive_lights():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 3 + y * 7) % 13
            c = (18, 53, 36)
            if n < 3:
                c = (12, 38, 26)
            elif n > 10:
                c = (28, 74, 50)
            put(im, x, y, c)
    wire = (74, 46, 28)

    def path_y(x):
        return int(round(6 + 3 * math.sin((x / 15.0) * math.pi * 2)))

    for x in range(S):
        put(im, x, path_y(x), wire)
        put(im, x, path_y(x) + 1, mix(wire, (0, 0, 0), 0.35))
    bulbs = [(1, RED_L), (5, GOLD_L), (9, (120, 180, 255)), (13, GREEN_L)]
    for x, c in bulbs:
        y = path_y(x)
        put(im, x, y + 1, wire)
        glow = mix(c, (18, 53, 36), 0.55)
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (-1, 1), (1, 1)):
            put(im, x + dx, y + dy + 2, glow)
        for dx, dy in ((0, 2), (0, 3), (-1, 2), (1, 2), (0, 4)):
            put(im, x + dx, y + dy, c)
        put(im, x, y + 3, mix(c, WHITE, 0.7))
        put(im, x, y + 5, mix(c, WHITE, 0.25))
    return im


def frosted_ice():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 5 + y * 9) % 19
            c = (176, 214, 232)
            if n < 4:
                c = (150, 192, 214)
            elif n > 16:
                c = (214, 238, 248)
            put(im, x, y, c)
    rnd = random.Random(3)
    for _ in range(7):
        x, y = rnd.randrange(S), rnd.randrange(S)
        dx, dy = rnd.choice([-1, 0, 1]), rnd.choice([-1, 0, 1])
        if dx == 0 and dy == 0:
            dx = 1
        for _ in range(rnd.randint(3, 7)):
            put(im, x, y, (240, 252, 255))
            x += dx
            y += dy
    for (x, y) in ((3, 4), (12, 3), (6, 12), (13, 11), (9, 8)):
        put(im, x, y, (255, 255, 255))
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            put(im, x + dx, y + dy, (200, 230, 245))
    return im


# ------------------------------------------------------------------ build textures
textures = {}

for key, (pb, pd, pl, band, bd, bl) in {
    'red': (RED, RED_D, RED_L, GOLD, GOLD_D, GOLD_L),
    'green': (GREEN, GREEN_D, GREEN_L, RED, RED_D, RED_L),
    'gold': (GOLD, GOLD_D, GOLD_L, CREAM, CREAM_D, WHITE),
}.items():
    base = paper(pb, pd, pl)
    side = base.copy()
    vribbon(side, band, bd, bl)
    top = base.copy()
    bow_top(top, band, bd, bl)
    textures['gift_wrap_%s_side' % key] = side
    textures['gift_wrap_%s_top' % key] = top
    textures['gift_wrap_%s_bottom' % key] = base.copy()

textures['candy_cane'] = candy_cane()
textures['gingerbread'] = gingerbread()
textures['knit_sweater'] = knit_sweater()
textures['festive_lights'] = festive_lights()
textures['frosted_ice'] = frosted_ice()

for name, im in textures.items():
    save(im, name + '.png')


# ------------------------------------------------------------------ block specs
def all_faces(tex):
    return {f: tex for f in FACES}


SPECS = [
    dict(name='gift_wrap_red', ru='Подарочная упаковка (красная)', en='Gift Wrap (Red)',
         map='COLOR_RED', sound='WOOL',
         faces=dict(north='gift_wrap_red_side', south='gift_wrap_red_side',
                    east='gift_wrap_red_side', west='gift_wrap_red_side',
                    up='gift_wrap_red_top', down='gift_wrap_red_bottom')),
    dict(name='gift_wrap_green', ru='Подарочная упаковка (зелёная)', en='Gift Wrap (Green)',
         map='COLOR_GREEN', sound='WOOL',
         faces=dict(north='gift_wrap_green_side', south='gift_wrap_green_side',
                    east='gift_wrap_green_side', west='gift_wrap_green_side',
                    up='gift_wrap_green_top', down='gift_wrap_green_bottom')),
    dict(name='gift_wrap_gold', ru='Подарочная упаковка (золотая)', en='Gift Wrap (Gold)',
         map='GOLD', sound='WOOL',
         faces=dict(north='gift_wrap_gold_side', south='gift_wrap_gold_side',
                    east='gift_wrap_gold_side', west='gift_wrap_gold_side',
                    up='gift_wrap_gold_top', down='gift_wrap_gold_bottom')),
    dict(name='candy_cane', ru='Карамельная трость', en='Candy Cane',
         map='COLOR_RED', sound='WOOL', faces=all_faces('candy_cane')),
    dict(name='gingerbread', ru='Пряничная плитка', en='Gingerbread Tile',
         map='COLOR_BROWN', sound='WOOD', faces=all_faces('gingerbread')),
    dict(name='knit_sweater', ru='Вязаный свитер', en='Knitted Sweater',
         map='COLOR_RED', sound='WOOL', faces=all_faces('knit_sweater')),
    dict(name='festive_lights', ru='Праздничная гирлянда', en='Festive Lights',
         map='COLOR_YELLOW', sound='GLASS', light=15, faces=all_faces('festive_lights')),
    dict(name='frosted_ice', ru='Морозное стекло', en='Frosted Ice',
         map='ICE', sound='GLASS', faces=all_faces('frosted_ice')),
]


def full_cube_model(spec):
    used = sorted(set(spec['faces'].values()))
    tex = {k: 'coint_blocks:block/' + k for k in used}
    tex['particle'] = 'coint_blocks:block/' + spec['faces']['up']
    faces = {}
    for f in FACES:
        faces[f] = {'uv': [0, 0, S, S], 'texture': '#' + spec['faces'][f], 'cullface': f}
    return {'credit': 'COINT Blocks', 'textures': tex,
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}


for spec in SPECS:
    n = spec['name']
    write_json(os.path.join(ASSETS, 'models', 'block', n + '.json'), full_cube_model(spec))
    write_json(os.path.join(ASSETS, 'blockstates', n + '.json'),
               {'variants': {'': {'model': 'coint_blocks:block/' + n}}})
    write_json(os.path.join(ASSETS, 'models', 'item', n + '.json'),
               {'parent': 'coint_blocks:block/' + n})
    write_json(os.path.join(DATA, 'loot_tables', 'blocks', n + '.json'), {
        'type': 'minecraft:block',
        'pools': [{
            'rolls': 1, 'bonus_rolls': 0,
            'entries': [{'type': 'minecraft:item', 'name': 'coint_blocks:' + n}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}],
        }],
    })
    print('block', n)

# ------------------------------------------------------------------ lang
for lang, key in (('ru_ru', 'ru'), ('en_us', 'en')):
    path = os.path.join(ASSETS, 'lang', lang + '.json')
    with open(path, encoding='utf-8') as fh:
        data = json.load(fh)
    for spec in SPECS:
        data['block.coint_blocks.' + spec['name']] = spec[key]
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(data, fh, indent=2, ensure_ascii=False)
        fh.write('\n')
    print('lang', lang)

# ------------------------------------------------------------------ contact sheet (for review)
SCALE = 8
PAD = 10
LABEL = 14
cols = 6
rows = (len(textures) + cols - 1) // cols
cell = S * SCALE
sheet = Image.new('RGBA', (cols * (cell + PAD) + PAD, rows * (cell + PAD + LABEL) + PAD),
                  (24, 28, 34, 255))
draw = ImageDraw.Draw(sheet)
for i, (name, im) in enumerate(textures.items()):
    cx = PAD + (i % cols) * (cell + PAD)
    cy = PAD + (i // cols) * (cell + PAD + LABEL)
    big = im.resize((cell, cell), Image.NEAREST)
    sheet.alpha_composite(big, (cx, cy))
    draw.text((cx, cy + cell + 2), name, fill=(220, 226, 232, 255))
sheet_path = os.path.join(ROOT, 'src', 'tools', 'xmas_decor_preview.png')
sheet.save(sheet_path)
print('preview', sheet_path)


# ------------------------------------------------------------------ 3D lineup (Blockbench preview)
def lineup_model():
    tex = {}
    els = []
    for i, spec in enumerate(SPECS):
        gx = (i % 4) * 18
        gz = (i // 4) * 18
        faces = {}
        for f in FACES:
            key = spec['faces'][f]
            tex[key] = 'coint_blocks:block/' + key
            faces[f] = {'uv': [0, 0, S, S], 'texture': '#' + key}
        els.append({'from': [gx, 0, gz], 'to': [gx + 16, 16, gz + 16], 'faces': faces})
    tex['particle'] = 'coint_blocks:block/gift_wrap_red_side'
    return {'credit': 'COINT Blocks', 'textures': tex, 'elements': els}


write_json(os.path.join(ROOT, 'source', 'blocks', '_decor_lineup.json'), lineup_model())
print('lineup source/blocks/_decor_lineup.json')

"""COINT Blocks - New Year 3D decor props (not full blocks).

Generates small furniture/shelf/table/floor props with 16x16 material textures,
java block models, blockstates, item models, loot tables and lang entries.

Props: snowman, snow_globe, candle, candy_stick, bell, stocking (wall).

Run:  python src/tools/xmas_props3d.py
"""
import json
import math
import os

from PIL import Image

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


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ------------------------------------------------------------------ textures
def t_snow():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 7 + y * 11) % 17
            c = (247, 251, 255)
            if n < 3:
                c = (205, 228, 243)
            elif n < 5:
                c = (224, 239, 250)
            elif n > 15:
                c = (255, 255, 255)
            put(im, x, y, c)
    for (x, y, w, h) in ((1, 12, 3, 3), (11, 13, 4, 2), (6, 14, 2, 2), (2, 3, 2, 2)):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                put(im, xx, yy, (214, 234, 247))
    return im


def t_coal():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 7 + y * 3) % 11
            c = (30, 30, 37)
            if n < 2:
                c = (12, 12, 16)
            elif n > 9:
                c = (66, 66, 80)
            put(im, x, y, c)
    return im


def t_carrot():
    im = new()
    for y in range(S):
        for x in range(S):
            c = (232, 120, 44)
            if y % 4 == 0:
                c = (255, 158, 82)
            elif (x + y) % 7 == 0:
                c = (176, 78, 20)
            put(im, x, y, c)
    return im


def t_scarf():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 3 + y * 7) % 13
            c = (178, 54, 46)
            if n < 3:
                c = (126, 32, 26)
            elif n > 10:
                c = (214, 82, 70)
            put(im, x, y, c)
    return im


def t_hat():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 5 + y * 2) % 9
            c = (34, 36, 42)
            if n < 2:
                c = (18, 19, 24)
            elif n > 7:
                c = (54, 57, 68)
            put(im, x, y, c)
    return im


def t_wood():
    im = new()
    for y in range(S):
        for x in range(S):
            c = (128, 78, 38)
            if x % 5 == 0:
                c = (100, 58, 26)
            elif (x * 3 + y) % 11 == 0:
                c = (156, 100, 52)
            put(im, x, y, c)
    return im


def t_glass():
    im = new()
    for y in range(S):
        for x in range(S):
            if (x + y) % 6 == 0:
                put(im, x, y, (206, 232, 246))
            elif (x - y) % 7 == 0:
                put(im, x, y, (226, 242, 252))
            elif (x * 3 + y * 5) % 29 == 0:
                put(im, x, y, (236, 248, 255))
    return im


def t_pine():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 7 + y * 5) % 11
            c = (36, 107, 51)
            if n < 3:
                c = (23, 74, 36)
            elif n > 8:
                c = (53, 133, 76)
            put(im, x, y, c)
    return im


def t_wax():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 2 + y * 7) % 13
            c = (243, 233, 207)
            if n < 3:
                c = (214, 200, 168)
            elif n > 10:
                c = (255, 248, 228)
            put(im, x, y, c)
    return im


def t_flame(core=False):
    im = new()
    for y in range(S):
        for x in range(S):
            dx = abs(x - 7.5) / 7.5
            dy = y / 15.0
            if core:
                c = (255, 255, 220) if dx < 0.45 else (255, 226, 120)
            else:
                if dx < 0.25 and dy > 0.3:
                    c = (255, 255, 210)
                elif dx < 0.5:
                    c = (255, 214, 86)
                else:
                    c = (255, 150, 40)
            put(im, x, y, c)
    return im


def t_candy():
    im = new()
    for y in range(S):
        for x in range(S):
            t = (x + y) % 8
            if t < 4:
                c = (198, 46, 40)
                if t == 0:
                    c = (154, 26, 24)
                elif t == 2:
                    c = (228, 78, 68)
            else:
                c = (246, 242, 234)
                if t == 4:
                    c = (206, 200, 190)
                elif t == 6:
                    c = (255, 255, 250)
            put(im, x, y, c)
    return im


def t_knit():
    im = new()
    for y in range(S):
        for x in range(S):
            c = (234, 222, 198)
            if (x + (y // 2)) % 4 == 0:
                c = (200, 186, 158)
            if y < 3 or y > 12:
                c = (178, 54, 46)
                if y in (0, 13):
                    c = (126, 32, 26)
            put(im, x, y, c)
    return im


def t_snow_ball(size=32):
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = im.load()
    c = (size - 1) / 2.0
    R = size / 2.0 - 1.0
    for y in range(size):
        for x in range(size):
            dx, dy = x - c, y - c
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            edge = R + 1.3 * math.sin(ang * 5.0) + 0.7 * math.sin(ang * 9.0 + 1.3)
            if d > edge:
                continue
            t = d / edge
            if t > 0.85:
                col = (212, 228, 243, 255)
            elif t > 0.62:
                col = (231, 241, 250, 255)
            else:
                col = (250, 252, 255, 255)
            if t < 0.5 and dx < 0 and dy < 0:
                col = (255, 255, 255, 255)
            px[x, y] = col
    return im


def t_berry():
    im = new()
    for y in range(S):
        for x in range(S):
            n = (x * 3 + y * 5) % 10
            c = (198, 40, 44)
            if n < 2:
                c = (140, 22, 28)
            elif n > 8:
                c = (255, 140, 140)
            put(im, x, y, c)
    return im


TEXTURES = {
    'prop_snow': t_snow(),
    'prop_coal': t_coal(),
    'prop_carrot': t_carrot(),
    'prop_scarf': t_scarf(),
    'prop_hat': t_hat(),
    'prop_wood': t_wood(),
    'prop_glass': t_glass(),
    'prop_pine': t_pine(),
    'prop_wax': t_wax(),
    'prop_flame': t_flame(),
    'prop_flame_core': t_flame(core=True),
    'prop_candy': t_candy(),
    'prop_knit': t_knit(),
    'prop_berry': t_berry(),
}
for name, im in TEXTURES.items():
    save(im, name + '.png')


# ------------------------------------------------------------------ geometry
def face_size(f, t, face):
    dx, dy, dz = abs(t[0] - f[0]), abs(t[1] - f[1]), abs(t[2] - f[2])
    if face in ('north', 'south'):
        return dx, dy
    if face in ('east', 'west'):
        return dz, dy
    return dx, dz


def cube(frm, to, tex, rot=None, pivot=None):
    f = [round(v, 3) for v in frm]
    t = [round(v, 3) for v in to]
    el = {'from': f, 'to': t, 'faces': {}}
    for face in FACES:
        w, h = face_size(f, t, face)
        el['faces'][face] = {'uv': [0, 0, max(1, round(w)), max(1, round(h))],
                             'texture': '#' + tex}
    if rot:
        axis, angle = rot
        el['rotation'] = {'origin': list(pivot), 'axis': axis, 'angle': angle}
    return el


def ball(cx, cy, cz, r, h, tex, layers=5):
    out = []
    for i in range(layers):
        t0, t1 = i / layers, (i + 1) / layers
        tm = (t0 + t1) / 2
        rr = r * math.sqrt(max(0.1, 1 - (2 * tm - 1) ** 2))
        out.append(cube([cx - rr, cy + h * t0, cz - rr],
                        [cx + rr, cy + h * t1, cz + rr], tex))
    return out


def octa(cx, cz, y0, y1, r, tex):
    """Solid octagonal prism: 8 tangent slabs give a smooth plan silhouette."""
    out = []
    side = 2 * r * math.tan(math.pi / 8)
    thick = r * 1.08
    for k in range(8):
        out.append(cube([cx - side / 2, y0, cz + r - thick],
                        [cx + side / 2, y1, cz + r], tex,
                        ('y', 45.0 * k), [cx, (y0 + y1) / 2, cz]))
    return out


def snow_ball(cx, cy, cz, r, h, bands=8, tex='prop_snow'):
    """Faceted sphere from octagonal bands; radius follows a circular profile."""
    out = []
    for i in range(bands):
        t0, t1 = i / bands, (i + 1) / bands
        tm = (t0 + t1) / 2
        rr = r * math.sqrt(max(0.14, 1 - (2 * tm - 1) ** 2))
        out += octa(cx, cz, cy + h * t0, cy + h * t1, rr, tex)
    return out


def arc_tube(cx, cy, R, t, z0, z1, phi0, phi1, n, tex):
    """Tube following an XY arc. Segment length is computed from the OUTER radius so
    neighbouring outer corners coincide exactly (no sawtooth on the outer edge)."""
    out = []
    step = (phi1 - phi0) / n
    outer = R + t / 2
    length = 2 * outer * math.tan(abs(math.radians(step)) / 2) * 1.004
    for i in range(n):
        pm = math.radians(phi0 + step * (i + 0.5))
        mx = cx + R * math.cos(pm)
        my = cy + R * math.sin(pm)
        ang = math.degrees(math.atan2(-math.cos(pm), math.sin(pm)))
        ang = round(ang / 2.5) * 2.5
        out.append(cube([mx - length / 2, my - t / 2, z0],
                        [mx + length / 2, my + t / 2, z1], tex,
                        ('z', ang), [mx, my, (z0 + z1) / 2]))
    return out


def ring_band(y0, y1, R, w, tex, sides=8):
    out = []
    for k in range(sides):
        out.append(cube([8 - R, y0, 8 + R - w], [8 + R, y1, 8 + R], tex,
                        ('y', 360.0 * k / sides), [8, (y0 + y1) / 2, 8]))
    return out


# ------------------------------------------------------------------ props
def snowman():
    e = []
    # chunky body, slightly tapered
    e.append(cube([3.0, 0.0, 3.0], [13.0, 6.2, 13.0], 'prop_snow'))
    e.append(cube([3.5, 6.2, 3.5], [12.5, 10.6, 12.5], 'prop_snow'))
    # head
    e.append(cube([5.0, 10.0, 5.0], [11.0, 15.4, 11.0], 'prop_snow'))

    # face
    for x in (6.6, 9.0):
        e.append(cube([x, 13.3, 10.95], [x + 0.7, 14.0, 11.1], 'prop_coal'))
    e.append(cube([7.4, 12.6, 10.9], [8.6, 13.4, 12.6], 'prop_carrot'))
    e.append(cube([7.7, 12.8, 12.6], [8.3, 13.2, 13.4], 'prop_carrot'))
    for x in (7.2, 8.0, 8.8):
        e.append(cube([x, 11.9, 11.0], [x + 0.4, 12.3, 11.1], 'prop_coal'))

    # buttons
    for y in (3.6, 5.6, 7.6):
        e.append(cube([7.6, y, 12.95], [8.4, y + 0.6, 13.1], 'prop_coal'))

    # chunky scarf wrapped around the neck
    e.append(cube([3.4, 9.8, 3.4], [12.6, 11.3, 12.6], 'prop_scarf'))
    e.append(cube([3.8, 10.9, 3.8], [12.2, 11.7, 12.2], 'prop_scarf'))
    e.append(cube([4.6, 5.2, 10.4], [6.4, 9.9, 12.0], 'prop_scarf', ('z', 5), [5.5, 9.9, 11.2]))
    for x in (4.7, 5.4, 6.1):
        e.append(cube([x, 4.4, 10.6], [x + 0.5, 5.4, 11.8], 'prop_scarf'))

    # top hat
    e.append(cube([4.2, 15.4, 4.2], [11.8, 16.2, 11.8], 'prop_hat'))
    e.append(cube([5.2, 16.2, 5.2], [10.8, 17.2, 10.8], 'prop_scarf'))
    e.append(cube([5.2, 17.2, 5.2], [10.8, 20.2, 10.8], 'prop_hat'))
    e.append(cube([5.6, 20.2, 5.6], [10.4, 20.6, 10.4], 'prop_hat'))

    # twig arms
    e.append(cube([12.6, 6.2, 7.6], [15.6, 7.2, 8.4], 'prop_wood', ('z', -17.5), [12.6, 6.6, 8.0]))
    e.append(cube([13.6, 7.4, 7.8], [14.4, 8.8, 8.2], 'prop_wood', ('z', -30), [13.6, 7.5, 8.0]))
    e.append(cube([0.4, 6.2, 7.6], [3.4, 7.2, 8.4], 'prop_wood', ('z', 17.5), [3.4, 6.6, 8.0]))
    e.append(cube([1.6, 7.4, 7.8], [2.4, 8.8, 8.2], 'prop_wood', ('z', 30), [2.4, 7.5, 8.0]))
    return e


def snow_globe():
    e = []
    # chunky wooden plinth with a gold rim
    e.append(cube([3.4, 0.0, 3.4], [12.6, 1.6, 12.6], 'prop_wood'))
    e.append(cube([3.9, 1.6, 3.9], [12.1, 2.6, 12.1], 'prop_wood'))
    e.append(cube([4.5, 2.6, 4.5], [11.5, 3.4, 11.5], 'gold'))
    # snow mound
    e.append(cube([4.8, 3.4, 4.8], [11.2, 4.0, 11.2], 'prop_snow'))
    # chunky mini tree
    e.append(cube([7.5, 4.0, 7.5], [8.5, 4.9, 8.5], 'prop_wood'))
    e.append(cube([5.9, 4.9, 5.9], [10.1, 6.5, 10.1], 'prop_pine'))
    e.append(cube([6.5, 6.5, 6.5], [9.5, 7.9, 9.5], 'prop_pine'))
    e.append(cube([7.1, 7.9, 7.1], [8.9, 9.0, 8.9], 'prop_pine'))
    e.append(cube([7.5, 9.0, 7.5], [8.5, 9.7, 8.5], 'gold'))
    # snowflakes inside
    for (x, y, z) in ((5.6, 4.2, 6.4), (9.6, 4.6, 7.2), (6.4, 5.4, 9.4), (9.2, 6.2, 6.2)):
        e.append(cube([x, y, z], [x + 0.6, y + 0.6, z + 0.6], 'prop_snow'))
    # glass dome + finial
    e.append(cube([4.0, 3.4, 4.0], [12.0, 6.9, 12.0], 'prop_glass'))
    e.append(cube([5.0, 6.9, 5.0], [11.0, 9.3, 11.0], 'prop_glass'))
    e.append(cube([6.4, 9.3, 6.4], [9.6, 10.8, 9.6], 'prop_glass'))
    e.append(cube([7.6, 10.8, 7.6], [8.4, 11.4, 8.4], 'gold'))
    return e


def candle():
    e = []
    e.append(cube([5.2, 0.0, 5.2], [10.8, 1.2, 10.8], 'gold'))
    e.append(cube([6.4, 1.2, 6.4], [9.6, 2.6, 9.6], 'gold'))
    e.append(cube([5.6, 2.6, 5.6], [10.4, 3.6, 10.4], 'gold'))
    e.append(cube([6.2, 3.6, 6.2], [9.8, 9.2, 9.8], 'prop_wax'))
    e.append(cube([5.9, 7.6, 6.4], [6.4, 9.4, 9.6], 'prop_wax'))
    e.append(cube([9.6, 8.0, 6.6], [10.1, 9.2, 8.8], 'prop_wax'))
    e.append(cube([7.8, 9.2, 7.8], [8.2, 9.8, 8.2], 'prop_coal'))
    e.append(cube([7.2, 9.8, 7.2], [8.8, 11.8, 8.8], 'prop_flame'))
    e.append(cube([7.5, 9.9, 7.5], [8.5, 11.0, 8.5], 'prop_flame_core'))
    return e


def candy_stick():
    e = []
    # chunky candy base
    e.append(cube([5.6, 0.0, 5.6], [10.4, 0.9, 10.4], 'prop_candy'))
    e.append(cube([5.3, 0.9, 5.3], [10.7, 1.35, 10.7], 'prop_candy'))
    # shaft is deliberately a hair wider than the hook so their side faces never
    # coincide (no z-fighting at the joint)
    e.append(cube([6.85, 1.2, 6.85], [9.15, 10.0, 9.15], 'prop_candy'))
    # smooth hook: arc from the shaft up and over, then down
    e += arc_tube(10.2, 10.0, 2.2, 2.2, 6.9, 9.1, 180, 0, 6, 'prop_candy')
    # descending tip, inset inside the hook's cross-section
    e.append(cube([11.4, 6.6, 6.95], [13.4, 10.0, 9.05], 'prop_candy'))
    e.append(cube([11.5, 6.0, 7.15], [13.3, 6.8, 8.85], 'prop_candy'))
    return e


def bell():
    e = []
    e.append(cube([5.8, 0.0, 5.8], [10.2, 1.4, 10.2], 'gold'))
    e.append(cube([6.3, 1.4, 6.3], [9.7, 3.0, 9.7], 'gold'))
    e.append(cube([6.9, 3.0, 6.9], [9.1, 4.4, 9.1], 'gold'))
    e.append(cube([7.4, 4.4, 7.4], [8.6, 5.0, 8.6], 'gold'))
    e.append(cube([7.6, 0.2, 7.6], [8.4, 1.0, 8.4], 'prop_coal'))
    e.append(cube([7.6, 5.0, 7.6], [8.4, 6.0, 8.4], 'gold'))
    # chunky bow
    e.append(cube([4.6, 5.4, 7.4], [6.8, 6.6, 8.6], 'prop_scarf', ('z', 17.5), [6.8, 6.0, 8.0]))
    e.append(cube([8.2, 5.4, 7.4], [10.4, 6.6, 8.6], 'prop_scarf', ('z', -17.5), [8.2, 6.0, 8.0]))
    e.append(cube([7.2, 5.2, 7.2], [8.8, 6.6, 8.8], 'prop_scarf'))
    e.append(cube([5.4, 4.2, 7.5], [7.2, 5.4, 8.5], 'prop_scarf', ('z', 12.5), [7.2, 5.4, 8.0]))
    e.append(cube([7.8, 4.2, 7.5], [9.6, 5.4, 8.5], 'prop_scarf', ('z', -12.5), [7.8, 5.4, 8.0]))
    return e


def stocking():
    e = []
    # folded cuff
    e.append(cube([3.9, 13.2, 13.0], [11.1, 16.2, 15.8], 'prop_knit'))
    # leg
    e.append(cube([4.8, 6.6, 13.3], [10.2, 13.2, 15.5], 'prop_knit'))
    # foot + rounded toe
    e.append(cube([4.8, 3.0, 13.3], [11.8, 6.6, 15.5], 'prop_knit'))
    e.append(cube([10.8, 3.6, 13.5], [12.8, 6.0, 15.3], 'prop_knit'))
    e.append(cube([5.0, 2.6, 13.5], [10.8, 3.2, 15.3], 'prop_knit'))
    # hanging loop
    e.append(cube([7.2, 16.2, 14.2], [8.8, 17.2, 15.2], 'prop_scarf'))
    # little gift peeking out
    e.append(cube([5.5, 13.8, 13.3], [8.1, 15.8, 14.7], 'prop_berry'))
    e.append(cube([7.1, 13.8, 13.3], [7.7, 15.8, 14.7], 'gold'))
    e.append(cube([6.2, 15.8, 13.7], [7.3, 16.4, 14.3], 'gold'))
    return e


BUILDERS = {
    'snowman': snowman,
    'snow_globe': snow_globe,
    'candle': candle,
    'candy_stick': candy_stick,
    'bell': bell,
    'stocking': stocking,
}

# per-prop texture keys used -> java texture map
PROP_TEX = {
    'snowman': ['prop_snow', 'prop_scarf', 'prop_hat',
                'prop_coal', 'prop_carrot', 'prop_wood'],
    'snow_globe': ['prop_wood', 'gold', 'prop_snow', 'prop_pine', 'prop_glass'],
    'candle': ['gold', 'prop_wax', 'prop_coal', 'prop_flame', 'prop_flame_core'],
    'candy_stick': ['prop_candy'],
    'bell': ['gold', 'prop_coal', 'prop_scarf'],
    'stocking': ['prop_knit', 'prop_scarf', 'prop_berry', 'gold'],
}

SPECS = [
    dict(name='snowman', ru='Снеговик', en='Snowman', wall=False),
    dict(name='snow_globe', ru='Снежный шар', en='Snow Globe', wall=False),
    dict(name='candle', ru='Праздничная свеча', en='Festive Candle', wall=False),
    dict(name='candy_stick', ru='Леденец-трость', en='Candy Cane', wall=False),
    dict(name='bell', ru='Золотой колокольчик', en='Golden Bell', wall=False),
    dict(name='stocking', ru='Новогодний носок', en='Christmas Stocking', wall=True),
]

for spec in SPECS:
    name = spec['name']
    elements = BUILDERS[name]()
    textures = {'particle': 'coint_blocks:block/' + PROP_TEX[name][0]}
    for key in PROP_TEX[name]:
        textures[key] = 'coint_blocks:block/' + key
    model = {'credit': 'COINT Blocks', 'textures': textures, 'elements': elements}
    write_json(os.path.join(ASSETS, 'models', 'block', name + '.json'), model)

    if spec['wall']:
        write_json(os.path.join(ASSETS, 'blockstates', name + '.json'), {
            'variants': {
                'facing=north': {'model': 'coint_blocks:block/' + name},
                'facing=east': {'model': 'coint_blocks:block/' + name, 'y': 90},
                'facing=south': {'model': 'coint_blocks:block/' + name, 'y': 180},
                'facing=west': {'model': 'coint_blocks:block/' + name, 'y': 270},
            },
        })
    else:
        write_json(os.path.join(ASSETS, 'blockstates', name + '.json'),
                   {'variants': {'': {'model': 'coint_blocks:block/' + name}}})

    write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'),
               {'parent': 'coint_blocks:block/' + name})
    write_json(os.path.join(DATA, 'loot_tables', 'blocks', name + '.json'), {
        'type': 'minecraft:block',
        'pools': [{
            'rolls': 1, 'bonus_rolls': 0,
            'entries': [{'type': 'minecraft:item', 'name': 'coint_blocks:' + name}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}],
        }],
    })
    print('prop', name, len(elements), 'elements')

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

# ------------------------------------------------------------------ 3D lineup for Blockbench preview
def lineup():
    tex = {'particle': 'coint_blocks:block/prop_snow'}
    els = []
    for i, spec in enumerate(SPECS):
        gx = (i % 3) * 20
        gz = (i // 3) * 20
        for el in BUILDERS[spec['name']]():
            el = json.loads(json.dumps(el))
            el['from'] = [round(el['from'][0] + gx, 3), el['from'][1], round(el['from'][2] + gz, 3)]
            el['to'] = [round(el['to'][0] + gx, 3), el['to'][1], round(el['to'][2] + gz, 3)]
            if 'rotation' in el:
                o = el['rotation']['origin']
                el['rotation']['origin'] = [round(o[0] + gx, 3), o[1], round(o[2] + gz, 3)]
            for face, fd in el['faces'].items():
                tex[fd['texture'][1:]] = 'coint_blocks:block/' + fd['texture'][1:]
            els.append(el)
    return {'credit': 'COINT Blocks', 'textures': tex, 'elements': els}


write_json(os.path.join(ROOT, 'source', 'blocks', '_props3d_lineup.json'), lineup())
print('lineup source/blocks/_props3d_lineup.json')

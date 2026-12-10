"""Full-tree alpha sprite (32x128) and crossed-plane block model for COINT Blocks."""
import json
import math
import os
import random

from PIL import Image

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b\src\main\resources\assets\coint_blocks'
TEX = os.path.join(ROOT, 'textures', 'block')
os.makedirs(TEX, exist_ok=True)

W, H = 32, 128
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()
rnd = random.Random(11)


def put(x, y, c):
    if 0 <= x < W and 0 <= y < H:
        px[x, y] = c


def rgb(v, a=255):
    return (v >> 16 & 255, v >> 8 & 255, v & 255, a)


# trunk
for y in range(104, H):
    for x in range(14, 18):
        shade = 0x5A3A22 if (x + y) % 5 else 0x462B19
        put(x, y, rgb(shade))
for x in range(13, 19):
    put(x, H - 1, rgb(0x33200F))

layers = [
    # (top y, height, half width)
    (88, 18, 15),
    (74, 16, 13),
    (60, 15, 11),
    (47, 14, 9),
    (35, 13, 7),
    (24, 12, 5),
]

for top, height, half in layers:
    for row in range(height):
        t = row / (height - 1)
        width = int(half * (0.35 + 0.65 * t))
        y = top + row
        for x in range(-width, width + 1):
            edge = abs(x) / max(1, width)
            # drooping jagged bottom edge
            if row > height - 4:
                if (x * 3 + row * 5) % (4 if row == height - 4 else 2) == 0:
                    continue
            shade = 0x1E5A2B
            if edge > 0.88:
                shade = 0x18491F
            elif (x * 7 + y * 3) % 11 == 0:
                shade = 0x247032
            if row % 5 == 0 and edge < 0.75 and (x + y) % 7 == 0:
                shade = 0x2E7A3C
            put(16 + x, y, rgb(shade))
    # snow line along the top row of the layer
    for x in range(-half, half + 1):
        if (x * 5) % 7 == 0:
            put(16 + x, top, rgb(0xE8F4FF))
            put(16 + x, top + 1, rgb(0xC9E0F5))

# ornaments
ornaments = [
    (22, 96, 0xC62C34), (9, 90, 0x3E78DC), (17, 78, 0xF0C446),
    (25, 66, 0x9656D2), (7, 60, 0xC62C34), (14, 47, 0x3E78DC),
    (19, 36, 0xF0C446), (12, 28, 0x9656D2),
]
for cx, cy, color in ornaments:
    for dx in range(-1, 2):
        for dy in range(-1, 2):
            if dx == 0 and dy == 0:
                put(cx + dx, cy + dy, rgb(0xFFFFFF))
            else:
                put(cx + dx, cy + dy, rgb(color))

# star
from PIL import ImageDraw
star = ImageDraw.Draw(img)
sx, sy = 16, 13
pts = []
for i in range(10):
    ang = -math.pi / 2 + i * math.pi / 5
    rr = 11 if i % 2 == 0 else 4.8
    pts.append((sx + math.cos(ang) * rr, sy + math.sin(ang) * rr))
star.polygon(pts, fill=(242, 199, 68, 255), outline=(190, 148, 34, 255))
star.point((sx - 1, sy - 2), fill=(255, 236, 170, 255))
star.point((sx, sy - 2), fill=(255, 236, 170, 255))

img.save(os.path.join(TEX, 'christmas_tree_sprite.png'))
print('sprite saved')


def plane(angle):
    return {
        "from": [0, 0, 7.94],
        "to": [16, 64, 8.06],
        "rotation": {"origin": [8, 0, 8], "axis": "y", "angle": angle},
        "faces": {
            "north": {"uv": [0, 0, 16, 16], "texture": "#sprite"},
            "south": {"uv": [0, 0, 16, 16], "texture": "#sprite"},
        },
    }


model = {
    "credit": "COINT Blocks",
    "textures": {
        "particle": "coint_blocks:block/christmas_tree_sprite",
        "sprite": "coint_blocks:block/christmas_tree_sprite",
        "trunk": "coint_blocks:block/tree_trunk",
    },
    "elements": [
        {"from": [7, 0, 7], "to": [9, 4, 9],
         "faces": {f: {"uv": [0, 0, 2, 4], "texture": "#trunk"}
                   for f in ("north", "south", "east", "west", "up", "down")}},
        plane(0), plane(45), plane(90), plane(135),
    ],
}

path = os.path.join(ROOT, 'models', 'block', 'christmas_tree.json')
with open(path, 'w', encoding='utf-8') as f:
    json.dump(model, f, indent=2)
print(path)

"""Thin-tier volumetric tree with alpha fringe sides (sprite elements, not a sprite base)."""
import json
import math
import os
import random

from PIL import Image

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b\src\main\resources\assets\coint_blocks'
TEX = os.path.join(ROOT, 'textures', 'block')
rnd = random.Random(23)

# ---------------------------------------------------------------- fringe texture
fringe = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
px = fringe.load()
for x in range(16):
    length = 6 + (x * 7) % 8          # ragged hanging needles
    for y in range(length):
        shade = 0x1E5A2B
        if (x * 5 + y * 3) % 9 == 0:
            shade = 0x247032
        if y > length - 2:
            shade = 0x18491F
        px[x, y] = (shade >> 16 & 255, shade >> 8 & 255, shade & 255, 255)
    if x % 4 == 0:
        px[x, 0] = (232, 244, 255, 255)
        px[x, 1] = (205, 226, 245, 255)
fringe.save(os.path.join(TEX, 'fir_fringe.png'))

# solid swatch for the plate volume
if os.path.exists(os.path.join(TEX, 'christmas_tree.png')):
    atlas = Image.open(os.path.join(TEX, 'christmas_tree.png')).convert('RGBA')
    atlas.crop((112, 0, 128, 16)).save(os.path.join(TEX, 'fir_solid.png'))

FACES = ("north", "south", "east", "west", "up", "down")


def solid(f, t, tex="#fir"):
    return {"from": f, "to": t,
            "faces": {face: {"uv": [0, 0, 16, 16], "texture": tex} for face in FACES}}


def fringe_plane(f, t):
    return {"from": f, "to": t,
            "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#fringe"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#fringe"},
                "east": {"uv": [0, 0, 1, 16], "texture": "#fringe"},
                "west": {"uv": [0, 0, 1, 16], "texture": "#fringe"},
                "up": {"uv": [0, 0, 16, 16], "texture": "#fringe"},
                "down": {"uv": [0, 0, 16, 16], "texture": "#fringe"},
            }}


elements = [solid([7, 0, 7], [9, 8, 9], "#trunk")]

TIERS = 12
for i in range(TIERS):
    y = 5 + i * 4.4
    half = 15.0 - i * 1.1
    elements.append(solid([8 - half, y, 8 - half], [8 + half, y + 2.2, 8 + half]))
    # alpha fringe wrapped around the tier (two crossed planes)
    w = half + 1.0
    elements.append(fringe_plane([8 - w, y - 3.0, 7.94], [8 + w, y + 2.4, 8.06]))
    elements.append(fringe_plane([7.94, y - 3.0, 8 - w], [8.06, y + 2.4, 8 + w]))

# volumetric star
STAR = "#gold"
elements += [
    solid([7, 59, 7], [9, 61.5, 9], STAR),
    solid([4, 59.6, 7.4], [12, 60.6, 8.6], STAR),
    solid([7.4, 59.6, 4], [8.6, 60.6, 12], STAR),
    {"from": [5.4, 59.8, 5.4], "to": [10.6, 60.4, 10.6],
     "rotation": {"origin": [8, 60.1, 8], "axis": "y", "angle": 45},
     "faces": {face: {"uv": [0, 0, 16, 16], "texture": STAR} for face in FACES}},
]

ornaments = [
    ([9.5, 10, 9], [11, 11.5, 10.5], "#orn_red"),
    ([6, 14, 10.5], [7.5, 15.5, 12], "#orn_blue"),
    ([9.5, 19, 8], [11, 20.5, 9.5], "#orn_gold"),
    ([7, 24, 10], [8.5, 25.5, 11.5], "#orn_purple"),
    ([9.5, 29, 8.5], [11, 30.5, 10], "#orn_red"),
    ([7.5, 34, 9.5], [9, 35.5, 11], "#orn_blue"),
    ([8, 39, 9], [9.5, 40.5, 10.5], "#orn_gold"),
]
for f, t, tex in ornaments:
    elements.append(solid(f, t, tex))

model = {
    "credit": "COINT Blocks",
    "textures": {
        "particle": "coint_blocks:block/fir_solid",
        "fir": "coint_blocks:block/fir_solid",
        "fringe": "coint_blocks:block/fir_fringe",
        "trunk": "coint_blocks:block/tree_trunk",
        "gold": "coint_blocks:block/gold",
        "orn_red": "coint_blocks:block/ornament_red",
        "orn_blue": "coint_blocks:block/ornament_blue",
        "orn_gold": "coint_blocks:block/ornament_gold",
        "orn_purple": "coint_blocks:block/ornament_purple",
    },
    "elements": elements,
}
path = os.path.join(ROOT, 'models', 'block', 'christmas_tree.json')
json.dump(model, open(path, 'w', encoding='utf-8'), indent=2)
print(path, len(elements), 'elements')

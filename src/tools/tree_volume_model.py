"""Volumetric Christmas tree: stacked plates + tilted edge details, no sprite base."""
import json
import os

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b\src\main\resources\assets\coint_blocks'
TEX = os.path.join(ROOT, 'textures', 'block')

# make sure the solid foliage texture exists
from PIL import Image

atlas_path = os.path.join(TEX, 'christmas_tree.png')
if os.path.exists(atlas_path):
    atlas = Image.open(atlas_path).convert('RGBA')
    atlas.crop((112, 0, 128, 16)).save(os.path.join(TEX, 'fir_solid.png'))

FACES = ("north", "south", "east", "west", "up", "down")


def faces(tex, u0=0, v0=0, u1=16, v1=16):
    return {f: {"uv": [u0, v0, u1, v1], "texture": tex} for f in FACES}


def element(f, t, tex, rotation=None):
    e = {"from": f, "to": t, "faces": faces(tex)}
    if rotation:
        e["rotation"] = rotation
    return e


elements = [element([7, 0, 7], [9, 10, 9], "#trunk")]

TIERS = 10
for i in range(TIERS):
    y0 = 5 + i * 5.5
    h = 6.0
    half = 15.0 - i * 1.45
    elements.append(element([8 - half, y0, 8 - half], [8 + half, y0 + h, 8 + half], "#fir"))
    if i < TIERS - 1:
        inner = half * 0.78
        elements.append(element([8 - inner, y0 + 1.5, 8 - inner],
                                [8 + inner, y0 + h + 1.5, 8 + inner],
                                "#fir", {"origin": [8, y0 + h / 2, 8], "axis": "y", "angle": 45}))
    # soft alpha detail planes on the tier edge
    w = half + 2.0
    elements.append({
        "from": [8 - w, y0 - 3, 7.94], "to": [8 + w, y0 + h - 1, 8.06],
        "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#branch"},
                  "south": {"uv": [0, 0, 16, 16], "texture": "#branch"},
                  "east": {"uv": [0, 0, 1, 16], "texture": "#branch"},
                  "west": {"uv": [0, 0, 1, 16], "texture": "#branch"},
                  "up": {"uv": [0, 0, 16, 1], "texture": "#branch"},
                  "down": {"uv": [0, 0, 16, 1], "texture": "#branch"}},
    })
    elements.append({
        "from": [7.94, y0 - 3, 8 - w], "to": [8.06, y0 + h - 1, 8 + w],
        "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#branch"},
                  "south": {"uv": [0, 0, 16, 16], "texture": "#branch"},
                  "east": {"uv": [0, 0, 1, 16], "texture": "#branch"},
                  "west": {"uv": [0, 0, 1, 16], "texture": "#branch"},
                  "up": {"uv": [0, 0, 16, 1], "texture": "#branch"},
                  "down": {"uv": [0, 0, 16, 1], "texture": "#branch"}},
    })

# volumetric star: core cube + four thin arms + a diagonal
STAR = "#gold"
elements += [
    element([7, 57, 7], [9, 60, 9], STAR),
    element([3.5, 58, 7.3], [12.5, 59.2, 8.7], STAR),
    element([7.3, 58, 3.5], [8.7, 59.2, 12.5], STAR),
    element([5.2, 58.2, 5.2], [10.8, 59.0, 10.8], STAR,
            {"origin": [8, 58.6, 8], "axis": "y", "angle": 45}),
    element([6.5, 60, 7.2], [9.5, 62, 8.8], STAR),
    element([7.2, 60, 6.5], [8.8, 62, 9.5], STAR),
]

ornaments = [
    ([9, 12, 8], [11, 14, 10], "#orn_red"),
    ([-10, 16, 9], [-8, 18, 11], "#orn_blue"),
    ([6, 22, 11], [8, 24, 13], "#orn_gold"),
    ([-6, 28, -10], [-4, 30, -8], "#orn_purple"),
    ([4, 34, 8], [6, 36, 10], "#orn_red"),
    ([-4, 40, 4], [-2, 42, 6], "#orn_blue"),
]
for f, t, tex in ornaments:
    elements.append(element(f, t, tex))

model = {
    "credit": "COINT Blocks",
    "textures": {
        "particle": "coint_blocks:block/fir_solid",
        "fir": "coint_blocks:block/fir_solid",
        "branch": "coint_blocks:block/fir_branch",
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
with open(path, 'w', encoding='utf-8') as f:
    json.dump(model, f, indent=2)
print(path, len(elements), 'elements')

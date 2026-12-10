"""Generates the Stargate controller/casing textures (16x16 pixel art, no external assets)."""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_ui", "textures", "block")

DARK = (12, 16, 22, 255)
PLATE = (24, 31, 42, 255)
PLATE2 = (31, 40, 54, 255)
LINE = (8, 11, 15, 255)
BLUE = (60, 140, 235, 255)
BLUE_HI = (120, 200, 255, 255)
RED = (150, 32, 46, 255)
RED_HI = (205, 60, 74, 255)
GOLD = (196, 158, 74, 255)
CYAN = (110, 220, 240, 255)


def plate(img, d):
    d.rectangle([0, 0, 15, 15], fill=PLATE)
    d.rectangle([1, 1, 14, 14], fill=PLATE2)
    d.rectangle([0, 0, 15, 15], outline=LINE)
    # rivets
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((x, y), fill=LINE)
        d.point((x + 1, y), fill=PLATE)


def casing():
    img = Image.new("RGBA", (16, 16), DARK)
    d = ImageDraw.Draw(img)
    plate(img, d)
    # glowing blue lattice squares, like the reference block
    for ox, oy in ((2, 2), (9, 2), (2, 9), (9, 9)):
        d.rectangle([ox, oy, ox + 4, oy + 4], outline=BLUE)
        d.rectangle([ox + 1, oy + 1, ox + 3, oy + 3], fill=DARK)
        d.rectangle([ox + 2, oy + 2, ox + 2, oy + 2], fill=BLUE_HI)
    img.save(os.path.join(TEX, "stargate", "casing.png"))
    print("casing")


def controller_base():
    img = Image.new("RGBA", (16, 16), DARK)
    d = ImageDraw.Draw(img)
    plate(img, d)
    d.rectangle([1, 1, 14, 14], outline=RED)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.rectangle([x, y, x + 1, y + 1], fill=GOLD)
    d.rectangle([4, 4, 11, 11], outline=RED_HI)
    d.rectangle([5, 5, 10, 10], fill=DARK)
    img.save(os.path.join(TEX, "stargate", "controller_base.png"))
    print("controller_base")


def overlay_front():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # event horizon: dark ring with a bright centre
    d.ellipse([1, 1, 14, 14], outline=DARK)
    d.ellipse([2, 2, 13, 13], fill=(10, 24, 40, 255))
    d.ellipse([4, 4, 11, 11], fill=(20, 70, 110, 255))
    d.ellipse([5, 5, 10, 10], fill=(60, 170, 220, 255))
    d.ellipse([6, 6, 9, 9], fill=CYAN)
    d.ellipse([7, 7, 8, 8], fill=(230, 250, 255, 255))
    # chevrons
    for x, y in ((7, 0), (7, 15), (0, 7), (15, 7), (2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((x, y), fill=GOLD)
    img.save(os.path.join(TEX, "block", "machines", "stargate_controller", "overlay_front.png"))
    print("overlay_front")


if __name__ == "__main__":
    os.makedirs(os.path.join(TEX, "stargate"), exist_ok=True)
    os.makedirs(os.path.join(TEX, "block", "machines", "stargate_controller"), exist_ok=True)
    casing()
    controller_base()
    overlay_front()

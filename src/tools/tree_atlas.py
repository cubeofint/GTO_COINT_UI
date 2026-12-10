"""Atlas for the GeckoLib Christmas tree: alpha fir skirts, star, ornaments."""
import math
import os

from PIL import Image, ImageDraw

ROOT = r'D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b\src\main\resources\assets\coint_blocks\textures\block'
os.makedirs(ROOT, exist_ok=True)

img = Image.new('RGBA', (128, 128), (0, 0, 0, 0))
d = ImageDraw.Draw(img)


def fir(x0, y0, w, h):
    """Layered fir skirt: jagged bottom edge, snow on the tips."""
    for y in range(h):
        t = y / (h - 1)
        half = int((w * 0.5) * (0.35 + 0.65 * t))
        row = []
        for x in range(-half, half + 1):
            edge = abs(x) / max(1, half)
            shade = 0x1E5A2B
            if edge > 0.92:
                shade = 0x18491F
            elif (x * 3 + y * 5) % 13 == 0:
                shade = 0x247032
            if y > h - 3 and (x + y) % 3 == 0:
                continue
            if (x + y * 2) % 19 == 0:
                shade = 0x2E7A3C
            row.append((x, shade))
        for x, shade in row:
            px = x0 + w // 2 + x
            py = y0 + y
            d.point((px, py), fill=(shade >> 16 & 255, shade >> 8 & 255, shade & 255, 255))
    for i in range(0, w, 3):
        if (i * 7) % 5 == 0:
            continue
        d.point((x0 + i, y0 + h - 1), fill=(226, 240, 255, 255))
        d.point((x0 + i, y0 + h - 2), fill=(198, 222, 245, 255))


fir(0, 0, 16, 16)

# trunk swatch
for x in range(16):
    for y in range(16):
        c = 0x5A3A22 if x % 4 else 0x462B19
        d.point((16 + x, y), fill=(c >> 16 & 255, c >> 8 & 255, c & 255, 255))

# star swatch
cx, cy, r = 32 + 8, 8, 7
pts = []
for i in range(10):
    ang = -math.pi / 2 + i * math.pi / 5
    rr = r if i % 2 == 0 else r * 0.45
    pts.append((cx + math.cos(ang) * rr, cy + math.sin(ang) * rr))
d.polygon(pts, fill=(242, 199, 68, 255), outline=(201, 158, 42, 255))
d.point((cx - 2, cy - 2), fill=(255, 236, 170, 255))


def ornament(x0, base, hi):
    d.ellipse((x0 + 4, 4, x0 + 11, 11), fill=base, outline=(0, 0, 0, 120))
    d.ellipse((x0 + 5, 5, x0 + 7, 7), fill=hi)


ornament(48, (198, 44, 52, 255), (255, 150, 150, 255))
ornament(64, (62, 120, 220, 255), (180, 210, 255, 255))
ornament(80, (240, 196, 70, 255), (255, 240, 180, 255))
ornament(96, (150, 86, 210, 255), (220, 185, 250, 255))

# solid fir swatch for the volume cubes
for x in range(112, 128):
    for y in range(16):
        c = 0x1E5A2B if (x * 3 + y * 5) % 7 else 0x247032
        if (x * 7 + y * 11) % 17 == 0:
            c = 0x18491F
        d.point((x, y), fill=(c >> 16 & 255, c >> 8 & 255, c & 255, 255))
for i in range(0, 16, 4):
    d.point((112 + i, 0), fill=(226, 240, 255, 255))
    d.point((113 + i, 1), fill=(205, 226, 245, 255))

path = os.path.join(ROOT, 'christmas_tree.png')
img.save(path)
print(path)

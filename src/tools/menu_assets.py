"""Generates the COINT title/loading artwork (wordmark, mark, subtitle, glow).

Run from the project root:  python src/tools/menu_assets.py
Everything is supersampled and downscaled so the splash stays crisp on 4K.
"""
import math
import os

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONTS = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_ui")
OUT = os.path.join(FONTS, "textures", "gui", "menu")
os.makedirs(OUT, exist_ok=True)

PALUE = os.path.join(FONTS, "font", "PaluiSPDemo-Bold.ttf")
INTER_SEMI = os.path.join(FONTS, "fonts", "Inter-SemiBold.ttf")
TEKTUR_SEMI = os.path.join(FONTS, "fonts", "Tektur-SemiBold.ttf")

WHITE = (240, 245, 255, 255)
BLUE = (65, 105, 245, 255)
CYAN = (98, 215, 255, 255)


def spaced(draw, xy, text, font, fill, spacing, anchor="la"):
    """Draw text with manual letter spacing; returns the end x."""
    x, y = xy
    for ch in text:
        draw.text((x, y), ch, font=font, fill=fill, anchor="la")
        x += draw.textlength(ch, font=font) + spacing
    return x - spacing


def spaced_width(draw, text, font, spacing):
    return sum(draw.textlength(ch, font=font) for ch in text) + spacing * (len(text) - 1)


def wordmark():
    """Clean COINT GTO wordmark: no baked glow, no dark edge, no shadow."""
    ss = 2
    font = ImageFont.truetype(PALUE, 400 * ss)
    spacing = 14 * ss
    tmp = Image.new("RGBA", (10, 10), (0, 0, 0, 0))
    d = ImageDraw.Draw(tmp)
    w = int(spaced_width(d, "COINT GTO", font, spacing))
    pad = 40 * ss
    img = Image.new("RGBA", (max(1, w + pad * 2), 400 * ss + pad * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    spaced(d, (pad, pad - 30 * ss), "COINT GTO", font, WHITE, spacing)

    bbox = img.split()[3].getbbox()
    out = img.crop(bbox)
    out = out.resize((out.width // ss, out.height // ss), Image.LANCZOS)
    out.save(os.path.join(OUT, "coint_wordmark.png"))
    print("wordmark", out.size)


def subtitle():
    ss = 2
    font = ImageFont.truetype(TEKTUR_SEMI, 64 * ss)
    spacing = 14 * ss
    tmp = Image.new("RGBA", (10, 10), (0, 0, 0, 0))
    d = ImageDraw.Draw(tmp)
    text = "CUBE OF INTEREST"
    w = int(spaced_width(d, text, font, spacing))
    pad = 30 * ss
    img = Image.new("RGBA", (w + pad * 2, 64 * ss + pad * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    spaced(d, (pad, pad), text, font, (168, 206, 255, 255), spacing)
    bbox = img.split()[3].getbbox()
    img = img.crop(bbox)
    img = img.resize((img.width // ss, img.height // ss), Image.LANCZOS)
    img.save(os.path.join(OUT, "coint_sub.png"))
    print("subtitle", img.size)


def mark():
    """The COINT atom mark as a transparent texture (white tile, two crossed rings, core)."""
    ss = 4
    size = 512 * ss
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    k = size / 100.0
    d.rounded_rectangle((0, 0, size, size), radius=24 * k, fill=(234, 240, 255, 255))

    big = int(size * 1.6)

    def ring(angle, squash, color, width):
        # Draw the ellipse already flattened, then tilt it. Rotating a circle is a no-op.
        layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        dl = ImageDraw.Draw(layer)
        cx = cy = big / 2
        rx = big * 0.44
        ry = rx * squash
        dl.ellipse((cx - rx, cy - ry, cx + rx, cy + ry),
                   outline=color, width=int(width))
        return layer.rotate(angle, resample=Image.BICUBIC, expand=False, center=(cx, cy))

    # Two ellipses tilted in opposite directions: together they read as the atom "X".
    rings = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    rings = Image.alpha_composite(rings, ring(-48, 0.42, (22, 35, 60, 255), 6.2 * k))
    rings = Image.alpha_composite(rings, ring(48, 0.42, (62, 99, 232, 255), 6.2 * k))

    # The tilted union is wider than the tile: fit it to 78% of the tile, then centre it.
    bbox = rings.split()[3].getbbox()
    rings = rings.crop(bbox)
    fit = size * 0.78
    scale = min(fit / rings.width, fit / rings.height)
    rings = rings.resize((max(1, int(rings.width * scale)), max(1, int(rings.height * scale))),
                         Image.LANCZOS)
    img.alpha_composite(rings, (int((size - rings.width) / 2), int((size - rings.height) / 2)))

    d = ImageDraw.Draw(img)
    core = 21 * k
    cx = cy = size / 2
    d.rounded_rectangle((cx - core / 2, cy - core / 2, cx + core / 2, cy + core / 2),
                        radius=4.5 * k, fill=(16, 26, 44, 255))

    # Clip the rings to the rounded tile, exactly like the real logo.
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size, size), radius=24 * k, fill=255)
    img.putalpha(ImageChops.multiply(img.getchannel("A"), mask))

    img = img.resize((512, 512), Image.LANCZOS)
    img.save(os.path.join(OUT, "coint_mark.png"))
    print("mark", img.size)


def glow():
    size = 512
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    c = size / 2.0
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - c, y - c) / c
            if r >= 1.0:
                continue
            a = int(255 * (1.0 - r) ** 2.2)
            px[x, y] = (255, 255, 255, a)
    img.save(os.path.join(OUT, "coint_glow.png"))
    print("glow", img.size)


def splash_bg():
    """Opaque 1920x1080 splash backdrop: gradient, two soft glows and a vignette.

    Baking the glows here is deliberate: the in-game overlay renders before Minecraft enables
    alpha blending for the GUI, so runtime alpha textures can show up as flat discs. One opaque
    texture is also one draw call instead of a dozen.
    """
    w, h = 1920, 1080
    img = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(img)

    top = (3, 6, 12)
    mid = (10, 20, 36)
    bottom = (5, 10, 20)
    for y in range(h):
        t = y / (h - 1)
        if t < 0.55:
            k = t / 0.55
            col = tuple(round(top[i] + (mid[i] - top[i]) * k) for i in range(3))
        else:
            k = (t - 0.55) / 0.45
            col = tuple(round(mid[i] + (bottom[i] - mid[i]) * k) for i in range(3))
        d.line([(0, y), (w, y)], fill=col + (255,))

    def soft_glow(size, color, intensity):
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        px = layer.load()
        c = size / 2.0
        for yy in range(size):
            dy = yy - c
            for xx in range(size):
                r = math.hypot(xx - c, dy) / c
                if r < 1.0:
                    px[xx, yy] = color + (int(255 * (1.0 - r) ** 2.2 * intensity),)
        return layer

    for cx, cy, diameter, color, intensity in (
        (0.16, 0.20, 0.62, (44, 91, 255), 0.55),
        (0.90, 0.84, 0.55, (56, 196, 255), 0.40),
        (0.50, 0.42, 0.50, (32, 74, 220), 0.30),
        # soft halo behind the splash logo; baked so it never depends on runtime alpha
        (0.50, 0.38, 0.62, (58, 102, 255), 0.38),
    ):
        size = int(max(w, h) * diameter)
        layer = soft_glow(size, color, intensity)
        img.alpha_composite(layer, (int(cx * w - size / 2), int(cy * h - size / 2)))

    # vignette: darken the outer ring
    vign = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    vp = vign.load()
    cxx, cyy = w / 2.0, h / 2.0
    maxr = math.hypot(cxx, cyy)
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - cxx, y - cyy) / maxr
            if r > 0.45:
                a = int(255 * min(1.0, (r - 0.45) / 0.55) ** 1.6 * 0.55)
                vp[x, y] = (0, 0, 0, a)
    img.alpha_composite(vign)

    img.convert("RGB").save(os.path.join(OUT, "coint_splash_bg.png"))
    print("splash bg", img.size)


def space_bg():
    """Deep-space backdrop: nebula, starfield, a blue planet limb, a moon and orbit arcs."""
    import random
    rnd = random.Random(20261208)
    w, h = 1920, 1080
    img = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(img)

    # base gradient
    top = (2, 4, 10)
    mid = (5, 12, 28)
    bottom = (2, 6, 14)
    for y in range(h):
        t = y / (h - 1)
        if t < 0.55:
            k = t / 0.55
            col = tuple(round(top[i] + (mid[i] - top[i]) * k) for i in range(3))
        else:
            k = (t - 0.55) / 0.45
            col = tuple(round(mid[i] + (bottom[i] - mid[i]) * k) for i in range(3))
        d.line([(0, y), (w, y)], fill=col + (255,))

    # nebula: a few big blurred colour clouds
    neb = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    nd = ImageDraw.Draw(neb)
    for _ in range(26):
        cx = rnd.uniform(-0.1, 1.1) * w
        cy = rnd.uniform(-0.1, 1.1) * h
        r = rnd.uniform(120, 420)
        col = rnd.choice([(40, 80, 220, 48), (30, 150, 230, 42), (90, 70, 220, 38), (120, 160, 255, 26)])
        nd.ellipse((cx - r, cy - r, cx + r, cy + r), fill=col)
    neb = neb.filter(ImageFilter.GaussianBlur(70))
    img.alpha_composite(neb)

    # diagonal milky way band
    band = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    bd = ImageDraw.Draw(band)
    for i in range(1600):
        t = rnd.random()
        x = t * w
        y = h * 0.15 + t * h * 0.55 + rnd.gauss(0, 55)
        a = rnd.randint(8, 26)
        bd.point((x, y), fill=(120, 160, 255, a))
    band = band.filter(ImageFilter.GaussianBlur(2.2))
    img.alpha_composite(band)

    # stars
    star_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(star_layer)
    for _ in range(420):
        x = rnd.uniform(0, w)
        y = rnd.uniform(0, h * 0.86)
        a = rnd.randint(60, 230)
        size = 1 if rnd.random() > 0.12 else 2
        sd.ellipse((x, y, x + size, y + size), fill=(230, 240, 255, a))
    for _ in range(8):
        x = rnd.uniform(0, w)
        y = rnd.uniform(0, h * 0.7)
        sd.ellipse((x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=(255, 255, 255, 255))
        sd.ellipse((x - 6, y - 6, x + 6, y + 6), outline=(120, 180, 255, 40), width=1)
    img.alpha_composite(star_layer)

    # planet (bottom-left limb)
    pcx, pcy = w * 0.18, h * 1.12
    pr = h * 0.72
    atmo = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ad = ImageDraw.Draw(atmo)
    for i in range(26, 0, -1):
        rr = pr + i * 9
        a = int(150 * (1 - i / 27.0) ** 1.7)
        ad.ellipse((pcx - rr, pcy - rr, pcx + rr, pcy + rr), outline=(90, 205, 255, a), width=4)
    atmo = atmo.filter(ImageFilter.GaussianBlur(7))
    img.alpha_composite(atmo)

    planet = Image.new("RGBA", (int(pr * 2.05), int(pr * 2.05)), (0, 0, 0, 0))
    pd = ImageDraw.Draw(planet)
    pc = int(pr * 1.025)
    for y in range(planet.height):
        t = (y - pc) / pr
        if abs(t) > 1:
            continue
        k = (t + 1) / 2
        col = (int(6 + 10 * k), int(22 + 30 * k), int(55 + 55 * k), 255)
        pd.line([(0, y), (planet.width, y)], fill=col)
    # cloud bands
    clouds = Image.new("RGBA", planet.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(clouds)
    for _ in range(90):
        x = rnd.uniform(0, planet.width)
        y = rnd.uniform(planet.height * 0.15, planet.height * 0.9)
        bw = rnd.uniform(30, 170)
        bh = rnd.uniform(4, 14)
        cd.ellipse((x, y, x + bw, y + bh), fill=(140, 190, 255, rnd.randint(10, 30)))
    clouds = clouds.filter(ImageFilter.GaussianBlur(8))
    planet.alpha_composite(clouds)
    mask = Image.new("L", planet.size, 0)
    ImageDraw.Draw(mask).ellipse((pc - pr, pc - pr, pc + pr, pc + pr), fill=255)
    planet.putalpha(mask)
    img.alpha_composite(planet, (int(pcx - pc), int(pcy - pc)))

    # bright atmosphere rim on the lit side
    rim = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    rd.arc((pcx - pr, pcy - pr, pcx + pr, pcy + pr), 195, 330, fill=(190, 245, 255, 235), width=6)
    rim = rim.filter(ImageFilter.GaussianBlur(2.4))
    img.alpha_composite(rim)
    glow = rim.filter(ImageFilter.GaussianBlur(14))
    img.alpha_composite(glow)

    # small moon
    mcx, mcy, mr = w * 0.62, h * 0.66, 46
    moon = Image.new("RGBA", (mr * 3, mr * 3), (0, 0, 0, 0))
    md = ImageDraw.Draw(moon)
    md.ellipse((mr, mr, mr * 2, mr * 2), fill=(12, 18, 30, 255))
    md.arc((mr, mr, mr * 2, mr * 2), 200, 20, fill=(110, 160, 220, 180), width=2)
    moon = moon.filter(ImageFilter.GaussianBlur(0.6))
    img.alpha_composite(moon, (int(mcx - mr * 1.5), int(mcy - mr * 1.5)))

    # orbit arcs
    arcs = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ard = ImageDraw.Draw(arcs)
    for box, a in (((-w * 0.3, -h * 0.8, w * 1.4, h * 1.6), 26),
                   ((w * 0.1, -h * 1.1, w * 1.6, h * 1.1), 20),
                   ((-w * 0.5, -h * 0.2, w * 1.2, h * 1.4), 16)):
        ard.arc(box, 200, 340, fill=(90, 150, 255, a), width=1)
    img.alpha_composite(arcs)

    # vignette
    vign = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    vp = vign.load()
    cxx, cyy = w / 2.0, h / 2.0
    maxr = math.hypot(cxx, cyy)
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - cxx, y - cyy) / maxr
            if r > 0.55:
                a = int(200 * min(1.0, (r - 0.55) / 0.45) ** 1.5)
                vp[x, y] = (0, 0, 0, a)
    img.alpha_composite(vign)

    img.convert("RGB").save(os.path.join(OUT, "coint_space.png"))
    print("space bg", img.size)


def bar_assets():
    """Rounded loading bar: dark track + blue/cyan fill, 4x supersampled."""
    ss = 4
    w, h = 1024, 44
    radius = 22

    def rounded(size, fill, stroke, stroke_w):
        img = Image.new("RGBA", (size[0] * ss, size[1] * ss), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.rounded_rectangle((0, 0, img.width, img.height), radius=radius * ss,
                            fill=fill, outline=stroke, width=stroke_w * ss)
        return img.resize(size, Image.LANCZOS)

    track = rounded((w, h), (8, 15, 28, 255), (35, 72, 126, 255), 2)
    d = ImageDraw.Draw(track)
    d.line([(radius, 3), (w - radius, 3)], fill=(60, 110, 180, 140), width=1)
    track.save(os.path.join(OUT, "coint_bar_track.png"))

    fill = Image.new("RGBA", (w * ss, h * ss), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fill)
    for x in range(fill.width):
        t = x / (fill.width - 1)
        col = (round(44 + (98 - 44) * t), round(107 + (215 - 107) * t),
               round(255 + (255 - 255) * t), 255)
        fd.line([(x, 0), (x, fill.height)], fill=col)
    mask = Image.new("L", (fill.width, fill.height), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, fill.width, fill.height),
                                           radius=radius * ss, fill=255)
    fill.putalpha(mask)
    fill = fill.resize((w, h), Image.LANCZOS)
    fd = ImageDraw.Draw(fill)
    fd.line([(radius, 4), (w - radius, 4)], fill=(210, 245, 255, 190), width=1)
    fill.save(os.path.join(OUT, "coint_bar_fill.png"))
    print("bar assets", track.size, fill.size)


if __name__ == "__main__":
    wordmark()
    subtitle()
    mark()
    glow()
    splash_bg()
    space_bg()
    bar_assets()

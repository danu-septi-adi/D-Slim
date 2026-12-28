import math
import os
import random
from PIL import Image, ImageDraw, ImageFilter

OUT_DIR = r"C:\project\D-Slim\app\src\main\res\drawable-nodpi"
W, H = 1080, 1920


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_color(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(len(c1)))


def make_base_gradient(top_col, mid_col, bot_col, glow_pos, glow_col, glow_r):
    # Low-res smooth gradient upscaled for zero banding
    gw, gh = 72, 128
    small = Image.new("RGBA", (gw, gh))
    px = small.load()
    for y in range(gh):
        ny = y / (gh - 1)
        if ny < 0.55:
            base_c = lerp_color(top_col, mid_col, ny / 0.55)
        else:
            base_c = lerp_color(mid_col, bot_col, (ny - 0.55) / 0.45)
        for x in range(gw):
            nx = x / (gw - 1)
            d = math.hypot((nx - glow_pos[0]) * 1.0, (ny - glow_pos[1]) * 1.55) / glow_r
            g_t = max(0.0, 1.0 - d) ** 2.2
            px[x, y] = lerp_color(base_c, glow_col, g_t * 0.72)
    return small.resize((W, H), Image.Resampling.BICUBIC)


def add_bokeh(img, seed, count=18, colors=None):
    rng = random.Random(seed)
    if colors is None:
        colors = [
            (255, 138, 42),
            (244, 106, 0),
            (255, 200, 148),
            (255, 255, 255),
        ]
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for _ in range(count):
        cx = rng.randint(-60, W + 60)
        cy = rng.randint(80, int(H * 0.76))
        r = rng.randint(18, 125)
        alpha = rng.randint(16, 48)
        col = rng.choice(colors)
        b = Image.new("RGBA", (r * 4, r * 4), (0, 0, 0, 0))
        bd = ImageDraw.Draw(b)
        bd.ellipse([r, r, r * 3, r * 3], fill=(col[0], col[1], col[2], alpha))
        b = b.filter(ImageFilter.GaussianBlur(rng.randint(16, 42)))
        layer.alpha_composite(b, (cx - r * 2, cy - r * 2))
    img.alpha_composite(layer)


def add_subtle_grain(img, seed, strength=6):
    rng = random.Random(seed)
    grain = Image.new("L", (W // 3, H // 3))
    gpx = grain.load()
    for y in range(grain.height):
        for x in range(grain.width):
            gpx[x, y] = 128 + rng.randint(-strength, strength)
    grain = grain.resize((W, H), Image.Resampling.BILINEAR)
    # Soft blend
    overlay = Image.merge("RGBA", (grain, grain, grain, Image.new("L", (W, H), 26)))
    img.alpha_composite(overlay)


def add_light_beam(img, pts, color, alpha, blur):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(layer).polygon(pts, fill=(color[0], color[1], color[2], alpha))
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    img.alpha_composite(layer)


def add_bottom_vignette(img):
    # Smooth dark scrim on lower 48% so white editorial text is ultra-legible
    gw, gh = 16, 128
    scrim = Image.new("RGBA", (gw, gh))
    px = scrim.load()
    for y in range(gh):
        ny = y / (gh - 1)
        if ny < 0.42:
            a = 0
        else:
            t = (ny - 0.42) / 0.58
            a = int(235 * (t ** 1.35))
        for x in range(gw):
            px[x, y] = (10, 9, 8, a)
    img.alpha_composite(scrim.resize((W, H), Image.Resampling.BICUBIC))


def build_bg_1():
    """100% Local & Private — Atmospheric vault rings & warm studio light."""
    img = make_base_gradient(
        (24, 18, 14, 255),
        (46, 26, 14, 255),
        (12, 10, 9, 255),
        glow_pos=(0.50, 0.34),
        glow_col=(244, 106, 0, 255),
        glow_r=0.58
    )
    add_light_beam(img, [(180, -40), (540, -40), (1120, 1260), (420, 1260)], (255, 140, 50), 34, 95)

    # Concentric precision lens / vault rings
    cx, cy = W // 2, int(H * 0.34)
    rings = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rings)
    for r, w, a in [(190, 4, 120), (280, 2, 85), (380, 3, 60), (490, 2, 38), (620, 2, 22)]:
        rd.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(255, 186, 120, a), width=w)
    rings = rings.filter(ImageFilter.GaussianBlur(1))
    img.alpha_composite(rings)

    # Luminous inner glass sphere
    core = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(core).ellipse([cx - 135, cy - 135, cx + 135, cy + 135], fill=(255, 130, 36, 75))
    core = core.filter(ImageFilter.GaussianBlur(36))
    img.alpha_composite(core)

    add_bokeh(img, seed=101, count=18)
    add_bottom_vignette(img)
    add_subtle_grain(img, seed=201)
    img.convert("RGB").save(os.path.join(OUT_DIR, "bg_disclaimer_1.png"), "PNG")


def build_bg_2():
    """Originals Stay Safe — Sleek frosted glass cards & protective amber halo."""
    img = make_base_gradient(
        (18, 16, 16, 255),
        (52, 28, 14, 255),
        (10, 9, 9, 255),
        glow_pos=(0.52, 0.36),
        glow_col=(236, 98, 10, 255),
        glow_r=0.62
    )
    add_light_beam(img, [(-120, 280), (420, -60), (1180, 880), (620, 1180)], (255, 162, 82), 30, 100)

    # Floating frosted glass stacked layers (representing original + safe staging copy)
    def draw_glass_card(angle, dx, dy, fill_a, border_a):
        card = Image.new("RGBA", (540, 680), (0, 0, 0, 0))
        cd = ImageDraw.Draw(card)
        cd.rounded_rectangle([40, 40, 500, 640], radius=56, fill=(255, 245, 236, fill_a), outline=(255, 178, 112, border_a), width=3)
        rot = card.rotate(angle, resample=Image.Resampling.BICUBIC, expand=True)
        sh = Image.new("RGBA", rot.size, (0, 0, 0, 0))
        alpha_ch = rot.split()[3]
        sh.paste((0, 0, 0, 95), (0, 24), alpha_ch)
        sh = sh.filter(ImageFilter.GaussianBlur(28))
        px = W // 2 - rot.width // 2 + dx
        py = int(H * 0.34) - rot.height // 2 + dy
        img.alpha_composite(sh, (px, py))
        img.alpha_composite(rot, (px, py))

    draw_glass_card(-14, -78, 22, 18, 65)
    draw_glass_card(10, 68, -10, 26, 85)
    draw_glass_card(-2, 0, -28, 38, 125)

    add_bokeh(img, seed=102, count=16)
    add_bottom_vignette(img)
    add_subtle_grain(img, seed=202)
    img.convert("RGB").save(os.path.join(OUT_DIR, "bg_disclaimer_2.png"), "PNG")


def build_bg_3():
    """Exclusions & Safety — Diagonal studio light prism & glowing amber seal."""
    img = make_base_gradient(
        (22, 16, 14, 255),
        (60, 30, 12, 255),
        (10, 9, 8, 255),
        glow_pos=(0.48, 0.33),
        glow_col=(244, 108, 8, 255),
        glow_r=0.56
    )

    # Dramatic Lightroom-style diagonal volumetric prism rays
    add_light_beam(img, [(60, -80), (340, -80), (980, 1480), (540, 1480)], (255, 148, 56), 42, 80)
    add_light_beam(img, [(620, -80), (880, -80), (420, 1420), (140, 1420)], (255, 204, 152), 24, 90)

    # Floating translucent octagon crest symbolizing e-Meterai / signature protection
    cx, cy = W // 2, int(H * 0.33)
    oct_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    od = ImageDraw.Draw(oct_layer)
    for r, fill_a, out_a, w in [(290, 18, 95, 4), (210, 26, 130, 3)]:
        pts = [
            (cx + r * math.cos(math.radians(22.5 + i * 45)),
             cy + r * math.sin(math.radians(22.5 + i * 45)))
            for i in range(8)
        ]
        od.polygon(pts, fill=(255, 232, 208, fill_a), outline=(255, 166, 92, out_a), width=w)
    oct_layer = oct_layer.filter(ImageFilter.GaussianBlur(1))
    img.alpha_composite(oct_layer)

    add_bokeh(img, seed=103, count=20)
    add_bottom_vignette(img)
    add_subtle_grain(img, seed=203)
    img.convert("RGB").save(os.path.join(OUT_DIR, "bg_disclaimer_3.png"), "PNG")


if __name__ == "__main__":
    os.makedirs(OUT_DIR, exist_ok=True)
    build_bg_1()
    build_bg_2()
    build_bg_3()
    print("Generated all 3 Lightroom-style disclaimer backgrounds.")

import math
import os
from PIL import Image, ImageDraw, ImageFont

OUT_PATH = r"C:\project\D-Slim\showcase\screenshots\09_effectiveness_ultra_max.png"
LOGO_PATH = r"C:\project\D-Slim\app_logo_master.png"
CG_PATH = r"C:\project\D-Slim\logo_CG_oktagon.png"

W, H = 1080, 1350


def load_font(size, bold=False):
    candidates = [
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
    ]
    for path in candidates:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


F_BRAND = load_font(38, bold=True)
F_EYEBROW = load_font(22, bold=True)
F_TITLE = load_font(46, bold=True)
F_SUB = load_font(24, bold=False)
F_CAT = load_font(27, bold=True)
F_VAL = load_font(24, bold=True)
F_SMALL = load_font(20, bold=False)
F_BIG = load_font(54, bold=True)


def make_bg():
    gw, gh = 48, 60
    small = Image.new("RGBA", (gw, gh))
    px = small.load()
    for y in range(gh):
        ny = y / (gh - 1)
        for x in range(gw):
            nx = x / (gw - 1)
            d = math.hypot(nx - 0.5, (ny - 0.14) * 1.4)
            glow = max(0.0, 1.0 - d / 0.78) ** 2.0
            r = int(16 + (255 - 16) * glow * 0.36)
            g = int(11 + (78 - 11) * glow * 0.30)
            b = int(10 + (4 - 10) * glow * 0.30)
            px[x, y] = (r, g, b, 255)
    return small.resize((W, H), Image.Resampling.BICUBIC)


def generate():
    img = make_bg()
    d = ImageDraw.Draw(img)

    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA").resize((64, 64), Image.Resampling.LANCZOS)
        lm = Image.new("L", (64, 64), 0)
        ImageDraw.Draw(lm).rounded_rectangle([0, 0, 64, 64], radius=16, fill=255)
        img.paste(logo, (68, 56), lm)
    d.text((150, 64), "D-Slim", font=F_BRAND, fill=(255, 255, 255, 255))

    d.text((68, 152), "MODE ULTRA MAKSIMAL (ESTIMASI)", font=F_EYEBROW, fill=(255, 162, 68, 255))
    d.text((68, 188), "Foto MB → KB  •  Video GB → MB", font=F_TITLE, fill=(255, 255, 255, 255))
    d.text((68, 252), "WebP 45% (1280px) • HEVC 720p • AAC 64 kbps • PDF 80 DPI", font=F_SUB, fill=(224, 214, 206, 215))

    cx0, cy0, cx1, cy1 = 56, 314, W - 56, 1020
    d.rounded_rectangle(
        [cx0, cy0, cx1, cy1],
        radius=30,
        fill=(30, 24, 22, 236),
        outline=(255, 138, 42, 110),
        width=2,
    )

    d.rounded_rectangle([96, 350, 122, 376], radius=6, fill=(108, 98, 92, 255))
    d.text((134, 348), "Ukuran Asli (100%)", font=F_SMALL, fill=(215, 208, 202, 230))
    d.rounded_rectangle([396, 350, 422, 376], radius=6, fill=(255, 118, 12, 255))
    d.text((434, 348), "Sesudah Ultra Maksimal", font=F_SMALL, fill=(255, 224, 196, 255))

    rows = [
        ("Foto (JPG 4.8 MB → KB)", "4.8 MB → 480 KB", 0.10, "-90%"),
        ("Video (1.2 GB → MB 720p)", "1.2 GB → 168 MB", 0.14, "-86%"),
        ("Audio (WAV/FLAC → 64k)", "32 MB → 4.8 MB", 0.15, "-85%"),
        ("PDF Scan (80 DPI / Q45)", "18 MB → 3.2 MB", 0.18, "-82%"),
        ("Office (Gambar 800px)", "24 MB → 6.7 MB", 0.28, "-72%"),
        ("Teks / Log / JSON (ZIP)", "10 MB → 1.8 MB", 0.18, "-82%"),
    ]

    bar_x0 = 96
    bar_max_w = W - 192
    y = 408

    for label, detail, ratio, pct in rows:
        d.text((bar_x0, y), label, font=F_CAT, fill=(255, 255, 255, 255))
        bbox = d.textbbox((0, 0), f"{detail}  ({pct})", font=F_VAL)
        tw = bbox[2] - bbox[0]
        d.text((bar_x0 + bar_max_w - tw, y + 3), f"{detail}  ({pct})", font=F_VAL, fill=(255, 162, 68, 255))

        by = y + 44
        d.rounded_rectangle([bar_x0, by, bar_x0 + bar_max_w, by + 16], radius=8, fill=(84, 76, 72, 220))
        aw = max(20, int(bar_max_w * ratio))
        d.rounded_rectangle([bar_x0, by, bar_x0 + aw, by + 16], radius=8, fill=(255, 118, 12, 255))
        y += 96

    sx0, sy0, sx1, sy1 = 56, 1052, W - 56, 1226
    d.rounded_rectangle(
        [sx0, sy0, sx1, sy1],
        radius=28,
        fill=(96, 34, 4, 244),
        outline=(255, 152, 52, 190),
        width=2,
    )
    d.text((96, 1084), "TOTAL SIMULASI ULTRA MAKSIMAL", font=F_EYEBROW, fill=(255, 204, 148, 255))
    d.text((96, 1124), "1.29 GB  →  185 MB", font=F_BIG, fill=(255, 255, 255, 255))

    badge_text = "HEMAT 85.7%"
    bb = d.textbbox((0, 0), badge_text, font=F_CAT)
    bw = bb[2] - bb[0] + 44
    bx0, by0 = sx1 - bw - 36, 1108
    d.rounded_rectangle([bx0, by0, bx0 + bw, by0 + 64], radius=32, fill=(244, 96, 0, 255))
    d.text((bx0 + 22, by0 + 13), badge_text, font=F_CAT, fill=(255, 255, 255, 255))

    d.text(
        (68, 1262),
        "*Estimasi benchmark; cocok untuk arsip / hemat darurat (detail halus berkurang).",
        font=F_SMALL,
        fill=(196, 188, 180, 185),
    )

    if os.path.exists(CG_PATH):
        cg = Image.open(CG_PATH).convert("RGBA")
        bbox = cg.getbbox()
        if bbox:
            cg = cg.crop(bbox)
        th = 42
        tw = int(th * (cg.width / cg.height))
        cg = cg.resize((tw, th), Image.Resampling.LANCZOS)
        px0 = W - tw - 84
        py0 = 56
        d.rounded_rectangle([px0 - 16, py0 - 8, px0 + tw + 16, py0 + th + 8], radius=28, fill=(248, 246, 244, 245))
        img.alpha_composite(cg, (px0, py0))

    img.convert("RGB").save(OUT_PATH, "PNG")
    print(f"Saved ultra max effectiveness infographic: {OUT_PATH}")


if __name__ == "__main__":
    generate()

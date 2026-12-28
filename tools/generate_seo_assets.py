import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = r"C:\project\D-Slim"
OUT_DIR = os.path.join(ROOT, "showcase")
LOGO_PATH = os.path.join(ROOT, "app_logo_master.png")
CG_PATH = os.path.join(ROOT, "logo_CG_oktagon.png")
SHOT_DASH = os.path.join(OUT_DIR, "screenshots", "06_dashboard.png")
SHOT_DISC = os.path.join(OUT_DIR, "screenshots", "01_disclaimer_privacy.png")


def load_font(size, bold=False):
    candidates = [
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
    ]
    for path in candidates:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def generate_favicons():
    os.makedirs(OUT_DIR, exist_ok=True)
    master = Image.open(LOGO_PATH).convert("RGBA")

    # 1. favicon.ico (multi-size 16, 32, 48)
    master.save(
        os.path.join(OUT_DIR, "favicon.ico"),
        format="ICO",
        sizes=[(16, 16), (32, 32), (48, 48)],
    )

    # 2. PNG favicons (exact 1:1 square)
    for size in (48, 192, 512):
        resized = master.resize((size, size), Image.Resampling.LANCZOS)
        resized.save(os.path.join(OUT_DIR, f"favicon-{size}x{size}.png"), "PNG")

    # 3. apple-touch-icon.png (180x180 full-bleed RGB PNG — no transparency for iOS)
    apple = master.resize((180, 180), Image.Resampling.LANCZOS).convert("RGB")
    apple.save(os.path.join(OUT_DIR, "apple-touch-icon.png"), "PNG")
    print("Generated favicon suite (ico, 48, 192, 512, apple-touch-icon).")


def generate_og_image():
    W, H = 1200, 630

    # Smooth dark studio gradient matching D-Slim theme
    gw, gh = 60, 32
    small = Image.new("RGBA", (gw, gh))
    px = small.load()
    for y in range(gh):
        ny = y / (gh - 1)
        for x in range(gw):
            nx = x / (gw - 1)
            d = math.hypot((nx - 0.72) * 1.15, (ny - 0.45) * 1.35)
            glow = max(0.0, 1.0 - d / 0.78) ** 2.0
            r = int(16 + (232 - 16) * glow * 0.34)
            g = int(13 + (93 - 13) * glow * 0.30)
            b = int(12 + (4 - 12) * glow * 0.28)
            px[x, y] = (r, g, b, 255)
    img = small.resize((W, H), Image.Resampling.BICUBIC)
    d = ImageDraw.Draw(img)

    # Left branding block
    logo = Image.open(LOGO_PATH).convert("RGBA").resize((92, 92), Image.Resampling.LANCZOS)
    lm = Image.new("L", (92, 92), 0)
    ImageDraw.Draw(lm).rounded_rectangle([0, 0, 92, 92], radius=22, fill=255)
    img.paste(logo, (68, 76), lm)

    f_brand = load_font(54, bold=True)
    f_eyebrow = load_font(20, bold=True)
    f_title = load_font(46, bold=True)
    f_sub = load_font(24, bold=False)
    f_pill = load_font(20, bold=True)

    d.text((180, 90), "D-Slim", font=f_brand, fill=(255, 255, 255, 255))
    d.text((68, 206), "ANDROID • 100% OFFLINE • PRIVASI AMAN", font=f_eyebrow, fill=(255, 154, 66, 255))
    d.text((68, 244), "Peramping Ruang", font=f_title, fill=(255, 255, 255, 255))
    d.text((68, 302), "Cerdas & Aman", font=f_title, fill=(255, 146, 48, 255))
    d.text((68, 378), "Foto MB → KB  •  Video GB → MB", font=f_sub, fill=(255, 229, 208, 240))
    d.text((68, 418), "PDF e-Meterai aman • Office • Audio • ZIP", font=f_sub, fill=(214, 204, 196, 210))

    # Pill badge
    d.rounded_rectangle([68, 492, 418, 548], radius=28, fill=(232, 93, 4, 255))
    d.text((98, 507), "d-slim.is-fast.my.id", font=f_pill, fill=(255, 255, 255, 255))

    # Right side: two sleek tilted phone mockups
    def paste_phone(path, x, y, w, angle):
        if not os.path.exists(path):
            return
        shot = Image.open(path).convert("RGBA")
        h = int(w * (shot.height / shot.width))
        shot = shot.resize((w, h), Image.Resampling.LANCZOS)
        mask = Image.new("L", (w, h), 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, w, h], radius=22, fill=255)
        pad = 9
        card = Image.new("RGBA", (w + pad * 2, h + pad * 2), (0, 0, 0, 0))
        ImageDraw.Draw(card).rounded_rectangle(
            [0, 0, card.width - 1, card.height - 1],
            radius=28,
            fill=(34, 28, 25, 255),
            outline=(255, 162, 84, 120),
            width=2,
        )
        card.paste(shot, (pad, pad), mask)
        rot = card.rotate(angle, resample=Image.Resampling.BICUBIC, expand=True)
        sh = Image.new("RGBA", rot.size, (0, 0, 0, 0))
        sh.paste((0, 0, 0, 140), (0, 18), rot.split()[3])
        sh = sh.filter(ImageFilter.GaussianBlur(18))
        img.alpha_composite(sh, (x, y))
        img.alpha_composite(rot, (x, y))

    paste_phone(SHOT_DISC, 706, 86, 200, -7)
    paste_phone(SHOT_DASH, 882, 48, 224, 5)

    # Save exact 1200x630 JPG (quality 92) for WhatsApp/FB/X/IG compatibility
    img.convert("RGB").save(os.path.join(OUT_DIR, "og-image.jpg"), "JPEG", quality=92, optimize=True)
    print("Generated og-image.jpg (1200x630 JPEG).")


if __name__ == "__main__":
    generate_favicons()
    generate_og_image()

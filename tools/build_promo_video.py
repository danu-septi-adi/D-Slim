import math
import os
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = r"C:\project\D-Slim"
SHOT_DIR = os.path.join(ROOT, "showcase", "screenshots")
OUT_VIDEO = os.path.join(ROOT, "showcase", "d-slim-intro.mp4")
LOGO_PATH = os.path.join(ROOT, "app_logo_master.png")
CG_PATH = os.path.join(ROOT, "logo_CG_oktagon.png")

W, H = 720, 1280  # Crisp 9:16 vertical promo video
FPS = 30


def load_font(size, bold=False):
    candidates = [
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
    ]
    for path in candidates:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


FONT_TITLE = load_font(48, bold=True)
FONT_SUB = load_font(26, bold=False)
FONT_PILL = load_font(22, bold=True)
FONT_BRAND = load_font(62, bold=True)


def make_bg():
    gw, gh = 36, 64
    small = Image.new("RGBA", (gw, gh))
    px = small.load()
    for y in range(gh):
        ny = y / (gh - 1)
        for x in range(gw):
            nx = x / (gw - 1)
            d = math.hypot(nx - 0.5, (ny - 0.28) * 1.45)
            glow = max(0.0, 1.0 - d / 0.85) ** 2.2
            r = int(16 + (232 - 16) * glow * 0.28)
            g = int(13 + (93 - 13) * glow * 0.28)
            b = int(12 + (4 - 12) * glow * 0.28)
            px[x, y] = (r, g, b, 255)
    return small.resize((W, H), Image.Resampling.BICUBIC)


BASE_BG = make_bg()


def make_phone_mockup(shot_path, target_w=430):
    shot = Image.open(shot_path).convert("RGBA")
    aspect = shot.height / shot.width
    sw, sh = target_w, int(target_w * aspect)
    if sh > 820:
        sh = 820
        sw = int(sh / aspect)
    shot = shot.resize((sw, sh), Image.Resampling.LANCZOS)

    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw, sh], radius=28, fill=255)

    pad = 12
    fw, fh = sw + pad * 2, sh + pad * 2
    frame = Image.new("RGBA", (fw + 48, fh + 48), (0, 0, 0, 0))
    # Soft drop shadow
    shadow = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [24, 34, 24 + fw, 34 + fh], radius=38, fill=(0, 0, 0, 150)
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(18))
    frame.alpha_composite(shadow)

    # Outer bezel
    ImageDraw.Draw(frame).rounded_rectangle(
        [24, 24, 24 + fw, 24 + fh],
        radius=38,
        fill=(34, 29, 26, 255),
        outline=(255, 160, 84, 95),
        width=3,
    )
    frame.paste(shot, (24 + pad, 24 + pad), mask)
    return frame


def draw_centered_text(draw, y, text, font, fill):
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    draw.text(((W - tw) // 2, y), text, font=font, fill=fill)


def render_intro_slide():
    img = BASE_BG.copy()
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA").resize((240, 240), Image.Resampling.LANCZOS)
        lm = Image.new("L", (240, 240), 0)
        ImageDraw.Draw(lm).rounded_rectangle([0, 0, 240, 240], radius=54, fill=255)
        img.paste(logo, ((W - 240) // 2, 340), lm)
    d = ImageDraw.Draw(img)
    draw_centered_text(d, 616, "D-Slim", FONT_BRAND, (255, 255, 255, 255))
    draw_centered_text(d, 704, "Peramping Ruang Offline & Aman", FONT_SUB, (255, 229, 208, 255))
    draw_centered_text(d, 754, "Foto • Video • Audio • PDF • Office • ZIP", FONT_PILL, (255, 154, 66, 255))
    return img


def render_feature_slide(shot_file, badge, title, subtitle):
    img = BASE_BG.copy()
    d = ImageDraw.Draw(img)
    draw_centered_text(d, 64, badge, FONT_PILL, (255, 154, 66, 255))
    draw_centered_text(d, 102, title, FONT_TITLE, (255, 255, 255, 255))
    draw_centered_text(d, 168, subtitle, FONT_SUB, (235, 228, 222, 225))

    path = os.path.join(SHOT_DIR, shot_file)
    if os.path.exists(path):
        phone = make_phone_mockup(path)
        px = (W - phone.width) // 2
        py = 240
        img.alpha_composite(phone, (px, py))
    return img


def render_outro_slide():
    img = BASE_BG.copy()
    d = ImageDraw.Draw(img)
    draw_centered_text(d, 380, "Zero Data Loss", FONT_TITLE, (255, 255, 255, 255))
    draw_centered_text(d, 452, "Privasi 100% Lokal di Android", FONT_SUB, (255, 229, 208, 255))
    draw_centered_text(d, 520, "Coba D-Slim Sekarang", FONT_BRAND, (255, 146, 48, 255))

    if os.path.exists(CG_PATH):
        cg = Image.open(CG_PATH).convert("RGBA")
        bbox = cg.getbbox()
        if bbox:
            cg = cg.crop(bbox)
        th = 90
        tw = int(th * (cg.width / cg.height))
        cg = cg.resize((tw, th), Image.Resampling.LANCZOS)
        bw, bh = tw + 48, th + 28
        bx, by = (W - bw) // 2, 680
        d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=bh // 2, fill=(248, 246, 244, 248))
        img.alpha_composite(cg, (bx + 24, by + 14))
    return img


def pil_to_bgr(pil_img):
    return cv2.cvtColor(np.array(pil_img.convert("RGB")), cv2.COLOR_RGB2BGR)


def build_video():
    slides = [
        (render_intro_slide(), 2.6),
        (render_feature_slide("01_disclaimer_privacy.png", "100% OFFLINE", "Privasi Sepenuhnya Aman", "Tanpa upload ke cloud atau server"), 2.4),
        (render_feature_slide("02_disclaimer_safety.png", "ZERO DATA LOSS", "File Asli Tetap Aman", "Tidak pernah dihapus otomatis"), 2.4),
        (render_feature_slide("03_disclaimer_emeterai.png", "PROTEKSI PDF", "e-Meterai Dilewati Otomatis", "Tanda tangan digital tetap valid"), 2.4),
        (render_feature_slide("04_live_tutorial_step1.png", "LIVE TUTORIAL", "Panduan Langsung di GUI", "Spotlight presisi & mudah dipahami"), 2.5),
        (render_feature_slide("06_dashboard.png", "DARK STUDIO UI", "Desain Elegan & Simetris", "Siap pakai untuk semua pengguna"), 2.6),
        (render_outro_slide(), 2.6),
    ]

    fourcc = cv2.VideoWriter_fourcc(*"mp4v")
    writer = cv2.VideoWriter(OUT_VIDEO, fourcc, FPS, (W, H))

    fade_frames = 12
    prev_bgr = None

    for pil_slide, duration in slides:
        total_frames = int(duration * FPS)
        curr_bgr = pil_to_bgr(pil_slide)

        for f in range(total_frames):
            # Subtle Ken Burns zoom (1.00 -> 1.035)
            z = 1.0 + 0.035 * (f / max(1, total_frames - 1))
            nw, nh = int(W * z), int(H * z)
            zoomed = cv2.resize(curr_bgr, (nw, nh), interpolation=cv2.INTER_LINEAR)
            x0, y0 = (nw - W) // 2, (nh - H) // 2
            frame = zoomed[y0 : y0 + H, x0 : x0 + W]

            # Smooth crossfade transition from previous slide
            if prev_bgr is not None and f < fade_frames:
                alpha = (f + 1) / float(fade_frames)
                frame = cv2.addWeighted(frame, alpha, prev_bgr, 1.0 - alpha, 0)

            writer.write(frame)

        prev_bgr = frame

    writer.release()
    size_mb = os.path.getsize(OUT_VIDEO) / (1024 * 1024)
    print(f"Saved promo video: {OUT_VIDEO} ({size_mb:.2f} MB)")


if __name__ == "__main__":
    build_video()

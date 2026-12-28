import asyncio
import math
import os
import re
import subprocess
import cv2
import edge_tts
import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = r"C:\project\D-Slim"
SHOT_DIR = os.path.join(ROOT, "showcase", "screenshots")
WORK_DIR = os.path.join(ROOT, "tools", "tts_segments")
RAW_VIDEO = os.path.join(WORK_DIR, "raw_video.mp4")
OUT_VIDEO = os.path.join(ROOT, "showcase", "d-slim-intro.mp4")
LOGO_PATH = os.path.join(ROOT, "app_logo_master.png")
CG_PATH = os.path.join(ROOT, "logo_CG_oktagon.png")

W, H = 720, 1280
FPS = 30
VOICE = "id-ID-ArdiNeural"  # Natural Indonesian neural narrator
FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()

# Humanized Indonesian narration (written for the ear: warm, direct, zero stiff sales jargon)
SCENES = [
    {
        "id": "01_intro",
        "kind": "intro",
        "text": "Penyimpanan HP sering penuh? Kenalan sama Di-Slim, peramping file yang jalan langsung di HP kamu.",
    },
    {
        "id": "02_privacy",
        "kind": "phone",
        "shot": "01_disclaimer_privacy.png",
        "badge": "100% LOKAL",
        "title": "Privasi Tetap Milikmu",
        "sub": "Semua proses di HP tanpa server",
        "text": "Semua prosesnya lokal, jadi foto dan dokumen kamu nggak pernah dikirim ke server mana pun.",
    },
    {
        "id": "03_safety",
        "kind": "phone",
        "shot": "02_disclaimer_safety.png",
        "badge": "AMAN",
        "title": "File Asli Tidak Dihapus",
        "sub": "Menunggu persetujuan kamu dulu",
        "text": "File asli juga nggak langsung dihapus. Kamu tetap bisa cek hasilnya dulu sebelum memutuskan.",
    },
    {
        "id": "04_emeterai",
        "kind": "phone",
        "shot": "03_disclaimer_emeterai.png",
        "badge": "PROTEKSI PDF",
        "title": "e-Meterai Otomatis Aman",
        "sub": "Dokumen bertanda tangan dilewati",
        "text": "Dokumen PDF yang punya tanda tangan digital atau e-Meterai otomatis dilewati biar tetap sah.",
    },
    {
        "id": "05_tutorial",
        "kind": "phone",
        "shot": "05_live_tutorial_step4.png",
        "badge": "MUDAH DIPAKAI",
        "title": "Panduan Langsung di Layar",
        "sub": "Jelas, rapi, tanpa bikin bingung",
        "text": "Saat pertama buka, ada panduan singkat langsung di layar yang nunjukin fungsi tiap tombol.",
    },
    {
        "id": "06_ultra",
        "kind": "chart",
        "shot": "09_effectiveness_ultra_max.png",
        "badge": "ULTRA MAKSIMAL",
        "title": "Foto MB Jadi KB",
        "sub": "Video GB pun bisa turun jadi MB",
        "text": "Kalau ruang sudah mepet, tinggal pilih mode Ultra Maksimal. Foto megabyte bisa jadi kilobyte, video gigabyte turun jadi megabyte.",
    },
    {
        "id": "07_outro",
        "kind": "outro",
        "text": "Di-Slim. Ringan, aman, dan tanpa ribet. Coba sekarang di HP Android kamu.",
    },
]


def load_font(size, bold=False):
    candidates = [
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
    ]
    for path in candidates:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


FONT_TITLE = load_font(46, bold=True)
FONT_SUB = load_font(25, bold=False)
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


def draw_centered_text(draw, y, text, font, fill):
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    draw.text(((W - tw) // 2, y), text, font=font, fill=fill)


def make_phone_mockup(shot_path, target_w=430):
    shot = Image.open(shot_path).convert("RGBA")
    aspect = shot.height / shot.width
    sw, sh = target_w, int(target_w * aspect)
    if sh > 860:
        sh = 860
        sw = int(sh / aspect)
    shot = shot.resize((sw, sh), Image.Resampling.LANCZOS)

    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw, sh], radius=28, fill=255)

    pad = 12
    fw, fh = sw + pad * 2, sh + pad * 2
    frame = Image.new("RGBA", (fw + 48, fh + 48), (0, 0, 0, 0))
    shadow = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [24, 34, 24 + fw, 34 + fh], radius=38, fill=(0, 0, 0, 150)
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(18))
    frame.alpha_composite(shadow)

    ImageDraw.Draw(frame).rounded_rectangle(
        [24, 24, 24 + fw, 24 + fh],
        radius=38,
        fill=(34, 29, 26, 255),
        outline=(255, 160, 84, 95),
        width=3,
    )
    frame.paste(shot, (24 + pad, 24 + pad), mask)
    return frame


def render_scene_image(scene):
    kind = scene["kind"]
    img = BASE_BG.copy()
    d = ImageDraw.Draw(img)

    if kind == "intro":
        if os.path.exists(LOGO_PATH):
            logo = Image.open(LOGO_PATH).convert("RGBA").resize((240, 240), Image.Resampling.LANCZOS)
            lm = Image.new("L", (240, 240), 0)
            ImageDraw.Draw(lm).rounded_rectangle([0, 0, 240, 240], radius=54, fill=255)
            img.paste(logo, ((W - 240) // 2, 340), lm)
        draw_centered_text(d, 616, "D-Slim", FONT_BRAND, (255, 255, 255, 255))
        draw_centered_text(d, 704, "Peramping Ruang Offline & Aman", FONT_SUB, (255, 229, 208, 255))
        draw_centered_text(d, 754, "Foto • Video • Audio • PDF • Office • ZIP", FONT_PILL, (255, 154, 66, 255))

    elif kind == "phone":
        draw_centered_text(d, 58, scene["badge"], FONT_PILL, (255, 154, 66, 255))
        draw_centered_text(d, 96, scene["title"], FONT_TITLE, (255, 255, 255, 255))
        draw_centered_text(d, 158, scene["sub"], FONT_SUB, (235, 228, 222, 225))
        phone = make_phone_mockup(os.path.join(SHOT_DIR, scene["shot"]))
        img.alpha_composite(phone, ((W - phone.width) // 2, 228))

    elif kind == "chart":
        draw_centered_text(d, 90, scene["badge"], FONT_PILL, (255, 154, 66, 255))
        draw_centered_text(d, 128, scene["title"], FONT_TITLE, (255, 255, 255, 255))
        draw_centered_text(d, 190, scene["sub"], FONT_SUB, (235, 228, 222, 225))
        chart = Image.open(os.path.join(SHOT_DIR, scene["shot"])).convert("RGBA")
        cw = W - 64
        ch = int(cw * (chart.height / chart.width))
        chart = chart.resize((cw, ch), Image.Resampling.LANCZOS)
        cm = Image.new("L", (cw, ch), 0)
        ImageDraw.Draw(cm).rounded_rectangle([0, 0, cw, ch], radius=24, fill=255)
        img.paste(chart, (32, 290), cm)

    elif kind == "outro":
        draw_centered_text(d, 380, "Ringan. Aman. Tanpa Ribet.", FONT_TITLE, (255, 255, 255, 255))
        draw_centered_text(d, 452, "100% Lokal di HP Android Kamu", FONT_SUB, (255, 229, 208, 255))
        draw_centered_text(d, 520, "Coba D-Slim Sekarang", FONT_BRAND, (255, 146, 48, 255))
        if os.path.exists(CG_PATH):
            cg = Image.open(CG_PATH).convert("RGBA")
            bbox = cg.getbbox()
            if bbox:
                cg = cg.crop(bbox)
            th = 86
            tw = int(th * (cg.width / cg.height))
            cg = cg.resize((tw, th), Image.Resampling.LANCZOS)
            bw, bh = tw + 48, th + 28
            bx, by = (W - bw) // 2, 680
            d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=bh // 2, fill=(248, 246, 244, 248))
            img.alpha_composite(cg, (bx + 24, by + 14))

    return img


def get_audio_duration(path):
    res = subprocess.run(
        [FFMPEG, "-i", path],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )
    m = re.search(r"Duration:\s*(\d+):(\d+):(\d+\.\d+)", res.stderr)
    if not m:
        return 3.0
    h, mn, s = int(m.group(1)), int(m.group(2)), float(m.group(3))
    return h * 3600 + mn * 60 + s


async def generate_tts_segments():
    os.makedirs(WORK_DIR, exist_ok=True)
    audio_info = []
    for scene in SCENES:
        mp3_path = os.path.join(WORK_DIR, f"{scene['id']}.mp3")
        comm = edge_tts.Communicate(scene["text"], VOICE, rate="+3%", pitch="-2Hz")
        await comm.save(mp3_path)
        dur = get_audio_duration(mp3_path)
        print(f"TTS {scene['id']}: {dur:.2f}s")
        audio_info.append((scene, mp3_path, dur))
    return audio_info


def pil_to_bgr(pil_img):
    return cv2.cvtColor(np.array(pil_img.convert("RGB")), cv2.COLOR_RGB2BGR)


def build_all():
    audio_info = asyncio.run(generate_tts_segments())

    # 1. Build concat audio track with gentle 0.45s breathing silence between scenes
    silence_path = os.path.join(WORK_DIR, "silence.wav")
    subprocess.run(
        [
            FFMPEG, "-y", "-f", "lavfi", "-i", "anullsrc=r=24000:cl=mono",
            "-t", "0.45", silence_path,
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=True,
    )

    concat_list_path = os.path.join(WORK_DIR, "concat.txt")
    scene_durations = []
    with open(concat_list_path, "w", encoding="utf-8") as f:
        for idx, (scene, mp3_path, dur) in enumerate(audio_info):
            wav_path = os.path.join(WORK_DIR, f"{scene['id']}.wav")
            subprocess.run(
                [FFMPEG, "-y", "-i", mp3_path, "-ar", "24000", "-ac", "1", wav_path],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
                check=True,
            )
            f.write(f"file '{wav_path.replace(os.sep, '/')}'\n")
            scene_total = dur + 0.45
            f.write(f"file '{silence_path.replace(os.sep, '/')}'\n")
            scene_durations.append(scene_total)

    combined_wav = os.path.join(WORK_DIR, "voiceover_full.wav")
    subprocess.run(
        [FFMPEG, "-y", "-f", "concat", "-safe", "0", "-i", concat_list_path, "-c", "copy", combined_wav],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=True,
    )

    # 2. Render synced video frames
    fourcc = cv2.VideoWriter_fourcc(*"mp4v")
    writer = cv2.VideoWriter(RAW_VIDEO, fourcc, FPS, (W, H))
    fade_frames = 10
    prev_bgr = None

    for (scene, _, _), duration in zip(audio_info, scene_durations):
        pil_slide = render_scene_image(scene)
        curr_bgr = pil_to_bgr(pil_slide)
        total_frames = max(1, int(round(duration * FPS)))

        for f in range(total_frames):
            z = 1.0 + 0.032 * (f / max(1, total_frames - 1))
            nw, nh = int(W * z), int(H * z)
            zoomed = cv2.resize(curr_bgr, (nw, nh), interpolation=cv2.INTER_LINEAR)
            x0, y0 = (nw - W) // 2, (nh - H) // 2
            frame = zoomed[y0 : y0 + H, x0 : x0 + W]

            if prev_bgr is not None and f < fade_frames:
                alpha = (f + 1) / float(fade_frames)
                frame = cv2.addWeighted(frame, alpha, prev_bgr, 1.0 - alpha, 0)

            writer.write(frame)
        prev_bgr = frame

    writer.release()

    # 3. Mux into universally playable H.264 + AAC MP4 with faststart
    subprocess.run(
        [
            FFMPEG, "-y",
            "-i", RAW_VIDEO,
            "-i", combined_wav,
            "-map", "0:v", "-map", "1:a",
            "-c:v", "libx264", "-preset", "medium", "-crf", "22", "-pix_fmt", "yuv420p",
            "-c:a", "aac", "-b:a", "128k",
            "-movflags", "+faststart",
            "-shortest",
            OUT_VIDEO,
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=True,
    )

    size_mb = os.path.getsize(OUT_VIDEO) / (1024 * 1024)
    total_dur = get_audio_duration(OUT_VIDEO)
    print(f"FINAL TTS VIDEO SAVED: {OUT_VIDEO} ({size_mb:.2f} MB, {total_dur:.2f}s)")


if __name__ == "__main__":
    build_all()


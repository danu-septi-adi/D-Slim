import math
import os
from PIL import Image, ImageDraw, ImageFilter

OUT_DIR = r"C:\project\D-Slim\app\src\main\res\drawable-nodpi"
S = 1024  # 2x supersample -> saved as 512x512 RGBA transparent PNG
CX = CY = S // 2


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_color(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(len(c1)))


def make_linear_gradient(w, h, c_top, c_bot, angle_deg=135):
    gw, gh = 48, 48
    small = Image.new("RGBA", (gw, gh))
    px = small.load()
    rad = math.radians(angle_deg)
    dx, dy = math.cos(rad), math.sin(rad)
    for y in range(gh):
        for x in range(gw):
            nx = x / (gw - 1) - 0.5
            ny = y / (gh - 1) - 0.5
            t = (nx * dx + ny * dy) + 0.5
            px[x, y] = lerp_color(c_top, c_bot, t)
    return small.resize((w, h), Image.Resampling.BICUBIC)


def paste_glass_shape(base, draw_mask_fn, c_top, c_bot, angle_deg=135, border_col=(255, 224, 192, 175), border_w=6, shadow_blur=28, shadow_alpha=125):
    mask = Image.new("L", (S, S), 0)
    draw_mask_fn(ImageDraw.Draw(mask))

    # Drop shadow
    if shadow_blur > 0:
        sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        sh_fill = Image.new("RGBA", (S, S), (0, 0, 0, shadow_alpha))
        sh.paste(sh_fill, (0, 26), mask)
        sh = sh.filter(ImageFilter.GaussianBlur(shadow_blur))
        base.alpha_composite(sh)

    # Gradient body
    grad = make_linear_gradient(S, S, c_top, c_bot, angle_deg=angle_deg)
    body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    body.paste(grad, (0, 0), mask)

    # Soft specular sheen on top-left corner
    sheen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(sheen).ellipse([CX - 340, CY - 420, CX + 220, CY + 60], fill=(255, 255, 255, 58))
    sheen = sheen.filter(ImageFilter.GaussianBlur(36))
    sheen_clipped = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sheen_clipped.paste(sheen, (0, 0), mask)
    body.alpha_composite(sheen_clipped)

    # Crisp rim border
    if border_w > 0:
        rim = Image.new("L", (S, S), 0)
        draw_mask_fn(ImageDraw.Draw(rim))
        # Inner shrink approximation via Gaussian contour edge
        inner = rim.filter(ImageFilter.MinFilter(border_w * 2 + 1))
        edge_mask = Image.eval(rim, lambda v: v)
        epx, ipx = edge_mask.load(), inner.load()
        for y in range(S):
            for x in range(S):
                epx[x, y] = max(0, epx[x, y] - ipx[x, y])
        rim_fill = Image.new("RGBA", (S, S), border_col)
        body.paste(rim_fill, (0, 0), edge_mask)

    base.alpha_composite(body)


def build_vault_icon():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    # Brushed metallic U-shackle behind padlock body
    shackle_mask = Image.new("L", (S, S), 0)
    sd = ImageDraw.Draw(shackle_mask)
    sd.rounded_rectangle([CX - 172, CY - 340, CX + 172, CY + 60], radius=172, fill=255)
    sd.rounded_rectangle([CX - 104, CY - 272, CX + 104, CY + 60], radius=104, fill=0)
    sh_grad = make_linear_gradient(S, S, (250, 246, 242, 255), (120, 112, 106, 255), angle_deg=110)
    shackle = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shackle.paste(sh_grad, (0, 0), shackle_mask)
    # Soft shadow under shackle
    sh_sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sh_sh.paste((0, 0, 0, 120), (0, 22), shackle_mask)
    sh_sh = sh_sh.filter(ImageFilter.GaussianBlur(24))
    img.alpha_composite(sh_sh)
    img.alpha_composite(shackle)

    # Rich 3D obsidian-amber padlock body
    def body_fn(d):
        d.rounded_rectangle([CX - 255, CY - 82, CX + 255, CY + 318], radius=82, fill=255)

    paste_glass_shape(
        img, body_fn,
        c_top=(255, 148, 54, 248),
        c_bot=(166, 58, 4, 252),
        angle_deg=135,
        border_col=(255, 224, 190, 185),
        border_w=6
    )

    # Subtle recessed dark glass inner plate
    def plate_fn(d):
        d.rounded_rectangle([CX - 190, CY - 24, CX + 190, CY + 260], radius=54, fill=255)

    paste_glass_shape(
        img, plate_fn,
        c_top=(46, 38, 34, 235),
        c_bot=(18, 15, 14, 245),
        angle_deg=135,
        border_col=(255, 178, 106, 120),
        border_w=4,
        shadow_blur=14,
        shadow_alpha=90
    )

    # Luminous crisp white keyhole
    kh_glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    kd = ImageDraw.Draw(kh_glow)
    kd.ellipse([CX - 48, CY + 42, CX + 48, CY + 138], fill=(255, 168, 86, 160))
    kh_glow = kh_glow.filter(ImageFilter.GaussianBlur(22))
    img.alpha_composite(kh_glow)

    draw = ImageDraw.Draw(img)
    draw.ellipse([CX - 40, CY + 50, CX + 40, CY + 130], fill=(255, 250, 245, 255))
    draw.polygon([(CX - 18, CY + 114), (CX + 18, CY + 114), (CX + 28, CY + 204), (CX - 28, CY + 204)], fill=(255, 244, 232, 255))

    img.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(OUT_DIR, "ic_disclaimer_vault.png"), "PNG")


def build_shield_icon():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    def outer_shield(d):
        pts = [
            (CX, CY - 340),
            (CX + 265, CY - 235),
            (CX + 240, CY + 45),
            (CX + 155, CY + 225),
            (CX, CY + 345),
            (CX - 155, CY + 225),
            (CX - 240, CY + 45),
            (CX - 265, CY - 235),
        ]
        d.polygon(pts, fill=255)

    def inner_shield(d):
        pts = [
            (CX, CY - 270),
            (CX + 205, CY - 185),
            (CX + 186, CY + 35),
            (CX + 118, CY + 182),
            (CX, CY + 276),
            (CX - 118, CY + 182),
            (CX - 186, CY + 35),
            (CX - 205, CY - 185),
        ]
        d.polygon(pts, fill=255)

    paste_glass_shape(
        img, outer_shield,
        c_top=(255, 152, 58, 250),
        c_bot=(156, 52, 4, 252),
        angle_deg=135,
        border_col=(255, 232, 204, 195),
        border_w=6
    )

    paste_glass_shape(
        img, inner_shield,
        c_top=(48, 40, 36, 238),
        c_bot=(18, 16, 15, 248),
        angle_deg=135,
        border_col=(255, 178, 106, 130),
        border_w=4,
        shadow_blur=14,
        shadow_alpha=90
    )

    # Soft glowing white checkmark
    ck_pts = [(CX - 94, CY + 8), (CX - 26, CY + 80), (CX + 108, CY - 78)]
    ck_glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(ck_glow).line(ck_pts, fill=(255, 158, 72, 165), width=56, joint="curve")
    ck_glow = ck_glow.filter(ImageFilter.GaussianBlur(22))
    img.alpha_composite(ck_glow)

    ImageDraw.Draw(img).line(ck_pts, fill=(255, 252, 248, 255), width=42, joint="curve")
    # Rounded end caps
    for px, py in [ck_pts[0], ck_pts[2]]:
        ImageDraw.Draw(img).ellipse([px - 21, py - 21, px + 21, py + 21], fill=(255, 252, 248, 255))

    img.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(OUT_DIR, "ic_disclaimer_shield.png"), "PNG")


def build_pdf_seal_icon():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    # Sleek frosted glass document sheet
    def doc_fn(d):
        d.rounded_rectangle([CX - 220, CY - 320, CX + 220, CY + 290], radius=48, fill=255)

    paste_glass_shape(
        img, doc_fn,
        c_top=(248, 244, 240, 238),
        c_bot=(196, 186, 178, 238),
        angle_deg=135,
        border_col=(255, 255, 255, 210),
        border_w=6
    )

    # Clean document text lines
    ld = ImageDraw.Draw(img)
    for y, w in [(CY - 190, 220), (CY - 122, 280), (CY - 54, 250), (CY + 14, 170)]:
        ld.rounded_rectangle([CX - 140, y, CX - 140 + w, y + 26], radius=13, fill=(56, 48, 42, 115))

    # Prominent glowing orange octagonal e-Meterai / signature seal at bottom-right
    sx, sy, sr = CX + 132, CY + 168, 152

    def seal_fn(d):
        pts = [
            (sx + sr * math.cos(math.radians(22.5 + i * 45)),
             sy + sr * math.sin(math.radians(22.5 + i * 45)))
            for i in range(8)
        ]
        d.polygon(pts, fill=255)

    paste_glass_shape(
        img, seal_fn,
        c_top=(255, 156, 62, 255),
        c_bot=(188, 66, 4, 255),
        angle_deg=135,
        border_col=(255, 236, 216, 210),
        border_w=6,
        shadow_blur=24,
        shadow_alpha=140
    )

    # Crisp white inner octagon ring + lock/star check inside seal
    ir = 96
    ipts = [
        (sx + ir * math.cos(math.radians(22.5 + i * 45)),
         sy + ir * math.sin(math.radians(22.5 + i * 45)))
        for i in range(8)
    ]
    ImageDraw.Draw(img).polygon(ipts, outline=(255, 248, 240, 210), width=6)

    ck = [(sx - 44, sy + 6), (sx - 10, sy + 40), (sx + 48, sy - 34)]
    ImageDraw.Draw(img).line(ck, fill=(255, 255, 255, 255), width=20, joint="curve")
    for px, py in [ck[0], ck[2]]:
        ImageDraw.Draw(img).ellipse([px - 10, py - 10, px + 10, py + 10], fill=(255, 255, 255, 255))

    img.resize((512, 512), Image.Resampling.LANCZOS).save(os.path.join(OUT_DIR, "ic_disclaimer_pdf_seal.png"), "PNG")


if __name__ == "__main__":
    os.makedirs(OUT_DIR, exist_ok=True)
    build_vault_icon()
    build_shield_icon()
    build_pdf_seal_icon()
    print("Generated all 3 realistic 3D glass disclaimer emblems.")

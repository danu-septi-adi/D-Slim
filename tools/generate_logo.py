import math
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = r"C:\project\D-Slim"
CG_PATH = os.path.join(ROOT, "logo_CG_oktagon.png")
OUT_MASTER = os.path.join(ROOT, "app_logo_master.png")
RES_DIR = os.path.join(ROOT, "app", "src", "main", "res")

S = 2048  # 2x supersample for ultra-smooth anti-aliasing
CX = S // 2
CY = int(S * 0.42)


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_color(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(len(c1)))


def octagon_points(cx, cy, r, rotation_deg=22.5):
    return [
        (cx + r * math.cos(math.radians(rotation_deg + i * 45)),
         cy + r * math.sin(math.radians(rotation_deg + i * 45)))
        for i in range(8)
    ]


def draw_radial_gradient_bg(size, center, inner_color, outer_color):
    g = 128
    small = Image.new("RGBA", (g, g))
    px = small.load()
    cx_n = center[0] / size
    cy_n = center[1] / size
    max_d = math.hypot(max(cx_n, 1.0 - cx_n), max(cy_n, 1.0 - cy_n))
    for y in range(g):
        for x in range(g):
            d = math.hypot(x / (g - 1) - cx_n, y / (g - 1) - cy_n) / max_d
            t = 1.0 - (1.0 - d) ** 1.55
            px[x, y] = lerp_color(inner_color, outer_color, t)
    return small.resize((size, size), Image.Resampling.BICUBIC)


def paste_gradient_polygon(base, pts, c_start, c_end, angle_deg=45, shadow_blur=0, shadow_offset=(0, 14), shadow_alpha=75):
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    pad = max(shadow_blur * 3, 24)
    x0 = max(0, int(min(xs)) - pad)
    y0 = max(0, int(min(ys)) - pad)
    x1 = min(base.width, int(max(xs)) + pad + abs(shadow_offset[0]))
    y1 = min(base.height, int(max(ys)) + pad + abs(shadow_offset[1]))
    w, h = x1 - x0, y1 - y0
    if w <= 2 or h <= 2:
        return

    local_pts = [(p[0] - x0, p[1] - y0) for p in pts]

    if shadow_blur > 0 and shadow_alpha > 0:
        sh = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        sh_pts = [(p[0] + shadow_offset[0], p[1] + shadow_offset[1]) for p in local_pts]
        ImageDraw.Draw(sh).polygon(sh_pts, fill=(0, 0, 0, shadow_alpha))
        sh = sh.filter(ImageFilter.GaussianBlur(shadow_blur))
        base.alpha_composite(sh, (x0, y0))

    grad_w, grad_h = 64, 64
    grad = Image.new("RGBA", (grad_w, grad_h))
    gpx = grad.load()
    rad = math.radians(angle_deg)
    dx, dy = math.cos(rad), math.sin(rad)
    for gy in range(grad_h):
        for gx in range(grad_w):
            nx = gx / (grad_w - 1) - 0.5
            ny = gy / (grad_h - 1) - 0.5
            t = (nx * dx + ny * dy) + 0.5
            gpx[gx, gy] = lerp_color(c_start, c_end, t)
    grad = grad.resize((w, h), Image.Resampling.BICUBIC)

    mask = Image.new("L", (w * 2, h * 2), 0)
    ImageDraw.Draw(mask).polygon([(p[0] * 2, p[1] * 2) for p in local_pts], fill=255)
    mask = mask.resize((w, h), Image.Resampling.LANCZOS)

    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    layer.paste(grad, (0, 0), mask)
    base.alpha_composite(layer, (x0, y0))


def create_master_logo():
    # 1. Warm Charcoal Studio Backdrop matching logo_CG_oktagon.png
    img = draw_radial_gradient_bg(
        S,
        center=(CX, int(S * 0.39)),
        inner_color=(56, 48, 42, 255),   # warm matte charcoal center
        outer_color=(16, 15, 14, 255),   # deep obsidian edges
    )

    # Soft warm orange ambient glow behind the mascot
    aura = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(aura).ellipse([CX - 560, CY - 560, CX + 560, CY + 560], fill=(244, 106, 0, 62))
    aura = aura.filter(ImageFilter.GaussianBlur(160))
    img.alpha_composite(aura)

    # Subtle octagonal frame echoing logo_CG_oktagon.png
    halo = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.polygon(
        octagon_points(CX, CY, 675),
        fill=(255, 255, 255, 10),
        outline=(244, 134, 48, 62),
        width=6
    )
    halo = halo.filter(ImageFilter.GaussianBlur(1.5))
    img.alpha_composite(halo)

    # Soft drop shadow under curled pangolin
    b_sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(b_sh).ellipse([CX - 445, CY - 390, CX + 445, CY + 455], fill=(0, 0, 0, 135))
    b_sh = b_sh.filter(ImageFilter.GaussianBlur(50))
    img.alpha_composite(b_sh)

    # 2. Smooth Shaded Faceted Armored Pangolin Scales (Orange -> Amber -> Matte Charcoal)
    scale_palettes = [
        ((176, 68, 4, 255),   (232, 98, 6, 255)),     # deep burnt orange
        ((204, 82, 4, 255),   (248, 126, 28, 255)),   # rich brand orange
        ((226, 98, 8, 255),   (255, 154, 64, 255)),   # warm luminous orange
        ((244, 114, 16, 255), (255, 178, 104, 255)),  # sunlit highlight orange
        ((232, 104, 10, 255), (255, 160, 74, 255)),   # golden orange
        ((72, 66, 62, 255),   (118, 108, 100, 255)),  # sleek matte charcoal accent
        ((210, 86, 6, 255),   (248, 132, 36, 255)),   # brand orange
        ((164, 62, 4, 255),   (218, 92, 6, 255)),     # warm shadow orange
    ]

    start_angles = [132, 167, 202, 237, 272, 307, 342, 17]
    outer_r = 458
    inner_r = 212

    for idx, deg in enumerate(start_angles):
        a0 = math.radians(deg)
        a1 = math.radians(deg + 44)
        amid = math.radians(deg + 22)

        r_out = outer_r - idx * 8
        r_tip = r_out + 46

        p_in1 = (CX + inner_r * math.cos(a0), CY + inner_r * math.sin(a0))
        p_out1 = (CX + r_out * math.cos(a0 + 0.04), CY + r_out * math.sin(a0 + 0.04))
        p_tip = (CX + r_tip * math.cos(amid), CY + r_tip * math.sin(amid))
        p_out2 = (CX + r_out * math.cos(a1 - 0.02), CY + r_out * math.sin(a1 - 0.02))
        p_in2 = (CX + (inner_r - 12) * math.cos(a1), CY + (inner_r - 12) * math.sin(a1))

        c_start, c_end = scale_palettes[idx % len(scale_palettes)]
        paste_gradient_polygon(
            img,
            [p_in1, p_out1, p_tip, p_out2, p_in2],
            c_start,
            c_end,
            angle_deg=deg + 35,
            shadow_blur=20,
            shadow_offset=(0, 12),
            shadow_alpha=90
        )

        # Soft 3D specular ridge on upper facet
        p_mid = (
            CX + (inner_r + (r_out - inner_r) * 0.56) * math.cos(amid),
            CY + (inner_r + (r_out - inner_r) * 0.56) * math.sin(amid),
        )
        hi = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(hi).polygon([p_in1, p_out1, p_tip, p_mid], fill=(255, 248, 238, 34))
        img.alpha_composite(hi)

    # 3. Clean Soft White Curled Belly Shield
    belly_sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(belly_sh).ellipse([CX - 238, CY - 232, CX + 238, CY + 244], fill=(0, 0, 0, 95))
    belly_sh = belly_sh.filter(ImageFilter.GaussianBlur(24))
    img.alpha_composite(belly_sh)

    belly_pts = [
        (CX + 234 * math.cos(math.radians(a)), CY + 234 * math.sin(math.radians(a)))
        for a in range(0, 360, 6)
    ]
    paste_gradient_polygon(
        img,
        belly_pts,
        (252, 250, 248, 255),
        (220, 212, 204, 255),
        angle_deg=115,
        shadow_blur=0
    )

    # 4. Curled Armored Tail (Matte Charcoal + Orange tip)
    tail_pts = [
        (CX - 210, CY + 54),
        (CX - 150, CY + 194),
        (CX - 10, CY + 234),
        (CX + 90, CY + 174),
        (CX + 46, CY + 96),
        (CX - 60, CY + 124),
        (CX - 122, CY + 64),
    ]
    paste_gradient_polygon(
        img,
        tail_pts,
        (46, 42, 40, 255),
        (88, 82, 76, 255),
        angle_deg=35,
        shadow_blur=14,
        shadow_offset=(0, 8),
        shadow_alpha=75
    )

    tail_tip = [
        (CX + 46, CY + 96),
        (CX + 90, CY + 174),
        (CX + 134, CY + 110),
    ]
    paste_gradient_polygon(
        img,
        tail_tip,
        (224, 96, 8, 255),
        (255, 160, 72, 255),
        angle_deg=25,
        shadow_blur=10,
        shadow_offset=(0, 6),
        shadow_alpha=60
    )

    # 5. Sleek Sculpted Pangolin Head (Clean White + Charcoal Brow + Orange Nose)
    head_pts = [
        (CX + 214, CY - 34),
        (CX + 144, CY - 148),
        (CX - 4, CY - 124),
        (CX - 140, CY - 20),
        (CX - 174, CY + 28),
        (CX - 94, CY + 56),
        (CX + 56, CY + 54),
        (CX + 184, CY + 30),
    ]
    paste_gradient_polygon(
        img,
        head_pts,
        (255, 255, 255, 255),
        (226, 218, 210, 255),
        angle_deg=105,
        shadow_blur=18,
        shadow_offset=(0, 10),
        shadow_alpha=70
    )

    brow_pts = [
        (CX + 214, CY - 34),
        (CX + 144, CY - 148),
        (CX - 4, CY - 124),
        (CX + 44, CY - 46),
    ]
    paste_gradient_polygon(
        img,
        brow_pts,
        (206, 84, 4, 255),
        (252, 146, 56, 255),
        angle_deg=140,
        shadow_blur=8,
        shadow_offset=(0, 4),
        shadow_alpha=45
    )

    ear_pts = [
        (CX + 144, CY - 134),
        (CX + 194, CY - 184),
        (CX + 204, CY - 94),
    ]
    paste_gradient_polygon(
        img,
        ear_pts,
        (46, 42, 40, 255),
        (92, 84, 78, 255),
        angle_deg=90,
        shadow_blur=6,
        shadow_offset=(0, 4),
        shadow_alpha=45
    )

    nose_pts = [
        (CX - 174, CY + 28),
        (CX - 130, CY + 8),
        (CX - 130, CY + 45),
    ]
    paste_gradient_polygon(
        img,
        nose_pts,
        (42, 38, 36, 255),
        (82, 74, 70, 255),
        angle_deg=45,
        shadow_blur=0
    )

    # Expressive glossy eye with dual soft catchlights
    draw = ImageDraw.Draw(img)
    ex, ey, er = CX - 22, CY - 28, 28
    draw.ellipse([ex - er, ey - er, ex + er, ey + er], fill=(20, 18, 18, 255))
    draw.ellipse([ex - 11, ey - 13, ex + 4, ey + 2], fill=(255, 255, 255, 255))
    draw.ellipse([ex + 6, ey + 6, ex + 12, ey + 12], fill=(255, 224, 196, 210))

    # 6. Composite user's exact logo_CG_oktagon.png small & crisp at the bottom
    if os.path.exists(CG_PATH):
        cg = Image.open(CG_PATH).convert("RGBA")
        bbox = cg.getbbox()
        if bbox:
            cg = cg.crop(bbox)

        target_h = 224
        aspect = cg.width / cg.height
        target_w = int(target_h * aspect)
        cg_resized = cg.resize((target_w, target_h), Image.Resampling.LANCZOS)

        pad_x, pad_y = 44, 28
        badge_w = target_w + pad_x * 2
        badge_h = target_h + pad_y * 2
        bx0 = CX - badge_w // 2
        by0 = int(S * 0.785)
        bx1 = bx0 + badge_w
        by1 = by0 + badge_h

        b_sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(b_sh).rounded_rectangle(
            [bx0, by0 + 16, bx1, by1 + 16],
            radius=badge_h // 2,
            fill=(0, 0, 0, 120)
        )
        b_sh = b_sh.filter(ImageFilter.GaussianBlur(24))
        img.alpha_composite(b_sh)

        badge = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(badge).rounded_rectangle(
            [bx0, by0, bx1, by1],
            radius=badge_h // 2,
            fill=(248, 246, 244, 248),
            outline=(244, 134, 48, 150),
            width=5
        )
        img.alpha_composite(badge)
        img.alpha_composite(cg_resized, (bx0 + pad_x, by0 + pad_y))

    master = img.resize((1024, 1024), Image.Resampling.LANCZOS)
    master.save(OUT_MASTER, "PNG")
    print(f"Saved refined brand-matched master logo: {OUT_MASTER}")

    drawable_dir = os.path.join(RES_DIR, "drawable")
    os.makedirs(drawable_dir, exist_ok=True)
    master.resize((512, 512), Image.Resampling.LANCZOS).save(
        os.path.join(drawable_dir, "logo_storage_slimmer.png"), "PNG"
    )

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, size in densities.items():
        out_dir = os.path.join(RES_DIR, folder)
        os.makedirs(out_dir, exist_ok=True)

        icon_sq = master.resize((size, size), Image.Resampling.LANCZOS)

        mask_sq = Image.new("L", (size * 2, size * 2), 0)
        ImageDraw.Draw(mask_sq).rounded_rectangle(
            [0, 0, size * 2, size * 2],
            radius=int(size * 2 * 0.22),
            fill=255
        )
        mask_sq = mask_sq.resize((size, size), Image.Resampling.LANCZOS)
        out_sq = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out_sq.paste(icon_sq, (0, 0), mask_sq)
        out_sq.save(os.path.join(out_dir, "ic_launcher.png"), "PNG")

        mask_rd = Image.new("L", (size * 2, size * 2), 0)
        ImageDraw.Draw(mask_rd).ellipse([0, 0, size * 2, size * 2], fill=255)
        mask_rd = mask_rd.resize((size, size), Image.Resampling.LANCZOS)
        out_rd = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out_rd.paste(icon_sq, (0, 0), mask_rd)
        out_rd.save(os.path.join(out_dir, "ic_launcher_round.png"), "PNG")

    print("All mipmap icons regenerated.")


if __name__ == "__main__":
    create_master_logo()

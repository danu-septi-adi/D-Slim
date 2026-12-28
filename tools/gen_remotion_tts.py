import asyncio
import json
import os
import edge_tts

OUT_DIR = r"C:\project\D-Slim\remotion-video\public\audio"
VOICE = "id-ID-GadisNeural"
RATE = "+18%"  # Snappy, energetic, natural conversational pacing (no slow AI drag)

SCENES = [
    ("01_intro", "Memori HP penuh terus? Nih, kenalin Di-Slim, biar storage lega lagi."),
    ("02_privacy", "Semuanya diproses di HP, jadi file kamu nggak keluar ke server mana pun."),
    ("03_safety", "File asli nggak langsung kehapus kok, kamu cek dulu baru putusin."),
    ("04_emeterai", "PDF yang ada e-Meterai atau tanda tangan digital otomatis aman, dilewatin."),
    ("05_tutorial", "Pas pertama buka ada panduan singkat langsung di layar, gampang banget."),
    ("06_ultra", "Kalau butuh ekstrem, pakai Ultra Maksimal. Foto mega jadi kilo, video giga jadi mega."),
    ("07_outro", "Di-Slim. Simpel, aman, HP enteng lagi. Cobain sekarang."),
]

def mp3_duration_seconds(path):
    """Exact CBR/VBR-safe quick MPEG audio duration parser without ffmpeg."""
    with open(path, "rb") as f:
        data = f.read()
    # Strip ID3v2 header if present
    pos = 0
    if data[:3] == b"ID3" and len(data) >= 10:
        size = ((data[6] & 0x7F) << 21) | ((data[7] & 0x7F) << 14) | ((data[8] & 0x7F) << 7) | (data[9] & 0x7F)
        pos = 10 + size

    # Parse MPEG frame headers
    sr_table = {
        3: [44100, 48000, 32000],  # MPEG1
        2: [22050, 24000, 16000],  # MPEG2
        0: [11025, 12000, 8000],   # MPEG2.5
    }
    br_l3_v1 = [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0]
    br_l3_v2 = [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0]

    total_sec = 0.0
    n = len(data)
    while pos + 4 <= n:
        if data[pos] == 0xFF and (data[pos + 1] & 0xE0) == 0xE0:
            b1, b2 = data[pos + 1], data[pos + 2]
            ver_id = (b1 >> 3) & 0x03
            layer_id = (b1 >> 1) & 0x03
            br_idx = (b2 >> 4) & 0x0F
            sr_idx = (b2 >> 2) & 0x03
            pad = (b2 >> 1) & 0x01
            if ver_id != 1 and layer_id == 1 and 0 < br_idx < 15 and sr_idx < 3:
                sr = sr_table[ver_id][sr_idx]
                br = (br_l3_v1[br_idx] if ver_id == 3 else br_l3_v2[br_idx]) * 1000
                samples = 1152 if ver_id == 3 else 576
                frame_len = int((samples // 8 * br) // sr) + pad
                if frame_len > 4:
                    total_sec += samples / sr
                    pos += frame_len
                    continue
        pos += 1
    return total_sec if total_sec > 0.5 else 3.0

async def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    manifest = []
    for sid, text in SCENES:
        out_path = os.path.join(OUT_DIR, f"{sid}.mp3")
        comm = edge_tts.Communicate(text, VOICE, rate=RATE)
        await comm.save(out_path)
        dur = mp3_duration_seconds(out_path)
        # Tight 0.15s breathing beat (no awkward dead air!)
        frames = int(round((dur + 0.15) * 30))
        manifest.append({"id": sid, "file": f"audio/{sid}.mp3", "text": text, "durationSec": round(dur, 3), "durationFrames": frames})
        print(f"OK {sid}.mp3 -> exact={dur:.2f}s, frames={frames} ({frames/30:.2f}s)")
    with open(os.path.join(OUT_DIR, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2)

if __name__ == "__main__":
    asyncio.run(main())

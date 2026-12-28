import asyncio
import json
import os
import edge_tts

OUT_DIR = r"C:\project\D-Slim\remotion-video\public\audio"
VOICE = "id-ID-ArdiNeural"
RATE = "+10%"   # Tenang, mantap, tidak lambat & tidak terburu-buru
PITCH = "-6Hz"  # Lebih dalam, berwibawa, namun hangat dan mengayomi

SCENES = [
    ("01_intro", "Memori HP penuh terus? Tenang, ada D-Slim. Solusi rapi biar ruang penyimpananmu lega lagi."),
    ("02_privacy", "Semua prosesnya jalan langsung di HP kamu. Jadi file pribadi tetap aman, nggak pernah keluar ke server mana pun."),
    ("03_safety", "File asli nggak bakal langsung hilang. Kamu selalu bisa cek hasilnya dulu sebelum mutusin hapus."),
    ("04_emeterai", "Dokumen PDF penting dengan e-Meterai atau tanda tangan digital otomatis dilewati biar tetap sah."),
    ("05_tutorial", "Begitu pertama dibuka, ada panduan singkat langsung di layar. Jelas, nggak bikin bingung."),
    ("06_ultra", "Kalau ruang sudah mepet banget, aktifin Ultra Maksimal. Foto megabyte turun jadi kilobyte, video gigabyte jadi megabyte."),
    ("07_outro", "D-Slim. Tenang, aman, dan bikin HP enteng lagi. Cobain sekarang."),
]

def mp3_duration_seconds(path):
    with open(path, "rb") as f:
        data = f.read()
    pos = 0
    if data[:3] == b"ID3" and len(data) >= 10:
        size = ((data[6] & 0x7F) << 21) | ((data[7] & 0x7F) << 14) | ((data[8] & 0x7F) << 7) | (data[9] & 0x7F)
        pos = 10 + size
    sr_table = {3: [44100, 48000, 32000], 2: [22050, 24000, 16000], 0: [11025, 12000, 8000]}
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

async def synth(sid, text, out_path):
    last_err = None
    for attempt in range(4):
        try:
            comm = edge_tts.Communicate(text, VOICE, rate=RATE, pitch=PITCH)
            await comm.save(out_path)
            if os.path.exists(out_path) and os.path.getsize(out_path) > 1024:
                return
        except Exception as e:
            last_err = e
            await asyncio.sleep(1.5 + attempt)
    raise RuntimeError(f"Failed {sid}: {last_err}")

async def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    manifest = []
    for sid, text in SCENES:
        out_path = os.path.join(OUT_DIR, f"{sid}.mp3")
        await synth(sid, text, out_path)
        dur = mp3_duration_seconds(out_path)
        frames = int(round((dur + 0.16) * 30))
        manifest.append({"id": sid, "file": f"audio/{sid}.mp3", "voice": VOICE, "rate": RATE, "pitch": PITCH, "durationSec": round(dur, 3), "durationFrames": frames})
        print(f"OK {sid}.mp3 -> {VOICE} exact={dur:.2f}s frames={frames}")
    with open(os.path.join(OUT_DIR, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2)

if __name__ == "__main__":
    asyncio.run(main())

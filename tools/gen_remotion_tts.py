import asyncio
import json
import os
import edge_tts

OUT_DIR = r"C:\project\D-Slim\remotion-video\public\audio"
VOICES = ["id-ID-GadisNeural", "id-ID-ArdiNeural"]

SCENES = [
    ("01_intro", "Penyimpanan HP sering penuh? Kenalan sama Di-Slim, peramping file yang jalan langsung di HP kamu."),
    ("02_privacy", "Semua prosesnya lokal, jadi foto dan dokumen kamu nggak pernah dikirim ke server mana pun."),
    ("03_safety", "File asli juga nggak langsung dihapus. Kamu tetap bisa cek hasilnya dulu sebelum memutuskan."),
    ("04_emeterai", "Dokumen PDF yang punya tanda tangan digital atau e-Meterai otomatis dilewati biar tetap sah."),
    ("05_tutorial", "Saat pertama buka, ada panduan singkat langsung di layar yang nunjukin fungsi tiap tombol."),
    ("06_ultra", "Kalau ruang sudah mepet, pilih mode Ultra Maksimal. Foto megabyte bisa jadi kilobyte, video gigabyte turun jadi megabyte."),
    ("07_outro", "Di-Slim. Ringan, aman, dan tanpa ribet. Coba sekarang di HP Android kamu."),
]

async def synth_one(sid, text, out_path):
    last_err = None
    for voice in VOICES:
        for attempt in range(2):
            try:
                comm = edge_tts.Communicate(text, voice)
                await comm.save(out_path)
                if os.path.exists(out_path) and os.path.getsize(out_path) > 1024:
                    return voice
            except Exception as e:
                last_err = e
                await asyncio.sleep(1.2)
    raise RuntimeError(f"TTS failed for {sid}: {last_err}")

async def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    manifest = []
    for sid, text in SCENES:
        out_path = os.path.join(OUT_DIR, f"{sid}.mp3")
        used_voice = await synth_one(sid, text, out_path)
        size_kb = os.path.getsize(out_path) / 1024.0
        est_sec = max(2.8, round((os.path.getsize(out_path) * 8) / 48000.0 + 0.55, 2))
        manifest.append({"id": sid, "file": f"audio/{sid}.mp3", "voice": used_voice, "text": text, "durationSec": est_sec})
        print(f"OK {sid}.mp3 ({used_voice}, {size_kb:.1f} KB, ~{est_sec:.2f}s)")
    with open(os.path.join(OUT_DIR, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=2)

if __name__ == "__main__":
    asyncio.run(main())

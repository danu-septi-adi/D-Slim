<p align="center">
  <img src="app_logo_master.png" width="128" alt="D-Slim Logo" />
</p>

<h1 align="center">D-Slim</h1>
<p align="center">
  <strong>Peramping Ruang Cerdas &amp; Aman untuk Android (100% Offline, Tanpa Server)</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/github/downloads/danu-septi-adi/D-Slim/total?color=E85D04&style=for-the-badge" alt="Total Downloads" />
  <img src="https://img.shields.io/github/v/release/danu-septi-adi/D-Slim?color=1F1A17&style=for-the-badge" alt="Latest Release" />
</p>

---

## Fitur Utama

- **100% Offline &amp; Privasi Aman**: Seluruh proses berjalan langsung di HP Android tanpa mengirim file ke server/cloud.
- **Zero Data Loss**: File asli tidak pernah dihapus otomatis. Hasil disimpan dulu di staging, diverifikasi lebih kecil, lalu menunggu konfirmasi pengguna melalui dialog resmi Android (`MediaStore.createDeleteRequest`).
- **Multi-Format**:
  - **Foto** (`JPG/PNG/BMP/WebP/HEIC/AVIF/TIFF`) → WebP native (EXIF & GPS terjaga).
  - **Video** (`MP4/MOV/MKV/AVI/3GP/WebM`) → H.265/HEVC (AndroidX Media3 Transformer).
  - **Audio** (`WAV/FLAC/MP3/OGG/AMR/AIFF`) → AAC (`.m4a`).
  - **PDF** → Deteksi otomatis tanda tangan digital / e-Meterai (`/ByteRange`, `/Sig`) + adapter opsional `qpdf` lossless.
  - **Dokumen Office, eBook &amp; Komik ZIP** (`DOCX/XLSX/PPTX/ODT/EPUB/CBZ/KMZ/ORA`).
  - **Arsip &amp; Teks/Data** (`ZIP/TXT/CSV/JSON/XML/LOG/SVG/MD/HTML/SQL/YAML`).
- **3 Mode Penghematan**:
  - **Aman / Seimbang** — Kualitas tajam seperti asli.
  - **Hemat Maksimal** — Ukuran lebih kecil (WebP 75%, HEVC 1080p).
  - **Ultra Maksimal** — Kompresi ekstrem (Foto MB → KB, Video GB → MB / 720p HEVC).
- **Pencari File Kembar (SHA-256)** — 3-tahap cepat (ukuran → 64 KB → full SHA-256), selalu menyimpan 1 file tertua.
- **Multi-Language Otomatis** — Mengikuti bahasa sistem Android (Bahasa Indonesia & English).
- **True Full-Screen &amp; Live Spotlight Tutorial** — Panduan interaktif langsung di atas GUI asli.

## Preview Aplikasi

<p align="center">
  <img src="showcase/screenshots/01_disclaimer_privacy.png" width="180" />
  <img src="showcase/screenshots/02_disclaimer_safety.png" width="180" />
  <img src="showcase/screenshots/03_disclaimer_emeterai.png" width="180" />
  <img src="showcase/screenshots/06_dashboard.png" width="180" />
</p>

## Dokumentasi

- [BUSINESS_PROCESS.md](BUSINESS_PROCESS.md) — Alur bisnis lengkap, aturan keamanan (BR-01 s/d BR-10), dan state machine.
- [QPDF_INTEGRATION.md](QPDF_INTEGRATION.md) — Panduan integrasi opsional `qpdf` native C++ untuk optimasi PDF teks lossless.
- `remotion-video/` — Project video pengenalan berbasis **Remotion** lengkap dengan voiceover TTS Indonesia (`id-ID-GadisNeural`).
- `showcase/` — Landing page produk D-Slim (terhubung otomatis ke GitHub Releases).

## Laporan Bug &amp; Request Fitur

Gunakan tab **[Issues](https://github.com/danu-septi-adi/D-Slim/issues)** untuk melaporkan bug atau mengajukan fitur baru.

## Lisensi &amp; Kredit

Dikembangkan secara kolaboratif oleh **danu-septi-adi** &amp; **examinis-heaven**.

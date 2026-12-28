<div align="center">

<img src="app_logo_master.png" width="118" alt="D-Slim Logo" />

# D-Slim

**Peramping ruang penyimpanan Android — 100% offline, tanpa server, dan file asli tetap aman.**

<p>
  <a href="https://d-slim.is-fast.my.id/"><img src="https://img.shields.io/badge/Website-d--slim.is--fast.my.id-E85D04?style=for-the-badge" alt="Website" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases/latest"><img src="https://img.shields.io/github/v/release/danu-septi-adi/D-Slim?color=1F1A17&style=for-the-badge" alt="Latest Release" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases"><img src="https://img.shields.io/github/downloads/danu-septi-adi/D-Slim/total?color=E85D04&style=for-the-badge" alt="Total Downloads" /></a>
</p>

<p>
  <a href="#kenapa-saya-membuat-d-slim">Cerita</a> ·
  <a href="#preview-aplikasi">Preview UI</a> ·
  <a href="#efektivitas--benchmark">Benchmark</a> ·
  <a href="#bisnis-proses--alur-kerja">Bisnis Proses</a> ·
  <a href="#hasil-pengujian">Hasil Test</a> ·
  <a href="https://github.com/danu-septi-adi/D-Slim/issues">Lapor Bug / Fitur</a>
</p>

</div>

---

## Kenapa Saya Membuat D-Slim

Jujur, aplikasi ini lahir dari kondisi nyata yang saya alami sendiri.

Lagi nganggur, uang tipis, dan HP cuma satu. HP itu dipakai buat semuanya: nyimpan CV, PDF lamaran, foto KTP dan dokumen, chat HRD, aktivitas harian, sampai hiburan nge-game biar pikiran tetap waras.

Masalahnya satu: **storage cepat banget penuh**. Mau hapus file lamaran nggak berani karena masih dibutuhin. Mau beli HP baru atau langganan cloud jelas belum ada dananya. Dan kalau memori HP sudah mentok merah, HP ikut lemot — apalagi buat nge-game, patah-patah terus.

Dari situ kepikiran: *gimana caranya ngecilin ukuran foto, video, PDF, dan dokumen langsung di HP tanpa internet, tanpa kirim file ke server orang, dan tanpa risiko file penting hilang?*

Jadilah **D-Slim**. Dibuat buat diri sendiri dulu, lalu dibagikan gratis biar siapa pun yang punya masalah serupa bisa lega lagi ruang penyimpanannya.

---

## Preview Aplikasi

<div align="center">
<table>
  <tr>
    <td align="center"><img src="showcase/screenshots/01_disclaimer_privacy.png" width="165" alt="Privasi Lokal" /><br/><sub><b>Privasi 100% Lokal</b></sub></td>
    <td align="center"><img src="showcase/screenshots/02_disclaimer_safety.png" width="165" alt="File Asli Aman" /><br/><sub><b>File Asli Aman</b></sub></td>
    <td align="center"><img src="showcase/screenshots/03_disclaimer_emeterai.png" width="165" alt="Proteksi e-Meterai" /><br/><sub><b>Proteksi e-Meterai</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="showcase/screenshots/04_live_tutorial_step1.png" width="165" alt="Panduan Langkah 1" /><br/><sub><b>Panduan Langsung (1)</b></sub></td>
    <td align="center"><img src="showcase/screenshots/05_live_tutorial_step4.png" width="165" alt="Panduan Langkah 2" /><br/><sub><b>Panduan Anti-Tertindih</b></sub></td>
    <td align="center"><img src="showcase/screenshots/06_dashboard.png" width="165" alt="Dashboard Utama" /><br/><sub><b>Beranda D-Slim</b></sub></td>
  </tr>
</table>
</div>

---

## Efektivitas &amp; Benchmark

> Angka di bawah adalah **simulasi benchmark rata-rata** per mode. Hasil nyata bergantung pada karakteristik file sumber. Jika hasil kompresi tidak lebih kecil, D-Slim otomatis menghapus file sementara dan mempertahankan file asli.

| Mode | Tujuan | Estimasi Foto | Estimasi Video | Estimasi Audio | Estimasi PDF Scan | Total Simulasi |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Aman / Seimbang** | Kualitas tajam seperti asli | `-50%` | `-55%` | `-73%` | `-56%` | `208.8 MB → 88.5 MB (-57.6%)` |
| **Hemat Maksimal** | Ruang lebih lega | `-60%` | `-65%` | `-78%` | `-65%` | `208.8 MB → 70.5 MB (-66.2%)` |
| **Ultra Maksimal** | Arsip / ruang hampir penuh | **MB → KB** (`-90%`) | **GB → MB** (`-86%`) | `-85%` | `-82%` | `1.29 GB → 185 MB (-85.7%)` |

<details>
<summary><b>📊 Klik untuk melihat 3 Grafik Visualisasi Lengkap</b></summary>
<br/>
<div align="center">
  <img src="showcase/screenshots/07_effectiveness_chart.png" width="280" alt="Mode Aman" />
  <img src="showcase/screenshots/08_effectiveness_max_saver.png" width="280" alt="Mode Hemat Maksimal" />
  <img src="showcase/screenshots/09_effectiveness_ultra_max.png" width="280" alt="Mode Ultra Maksimal" />
</div>
</details>

---

## Bisnis Proses &amp; Alur Kerja

```mermaid
flowchart TD
    A["Buka D-Slim"] --> B["Disclaimer 3-Step (Wajib Setuju)"]
    B --> C["Izin Media &amp; Notifikasi Android"]
    C --> D["Panduan Interaktif Langsung di Layar (Bisa Dilewati)"]
    D --> E{"Pilih Aksi"}
    E -->|"Pilih Folder / File"| F["Scan Cepat via DocumentsContract"]
    F --> G["Pilih Mode: Aman / Hemat / Ultra Maksimal"]
    G --> H["CompressionWorker (Foreground Service)"]
    H --> I{"Cek Keamanan\n(e-Meterai / Hasil >= Asli?)"}
    I -->|"Ya"| J["Hapus Staging &amp; Pertahankan Asli"]
    I -->|"Tidak"| K["Salin EXIF &amp; Simpan ke MediaStore"]
    K --> L["Layar Tinjau (Bandingkan Asli vs Baru)"]
    L --> M{"Keputusan User"}
    M -->|"Simpan Asli"| N["Status: KEPT_ORIGINAL"]
    M -->|"Hapus Asli"| O["Konfirmasi Resmi Android (Delete API)"]
```

<details>
<summary><b>🛡️ Lihat Aturan Keamanan (Zero Data Loss) &amp; Format Didukung</b></summary>

### Aturan Keamanan
1. **100% Offline**: Tidak ada upload foto, video, dokumen, atau metadata ke server.
2. **Staging Terlebih Dahulu**: File asli tidak pernah disentuh sebelum hasil tervalidasi lebih kecil.
3. **Proteksi Dokumen Resmi**: PDF yang mengandung tanda tangan digital atau e-Meterai (`/ByteRange`, `/Sig`, `/DocMDP`, `/adbe.pkcs7`, `/ETSI.CAdES`) otomatis dilewati.
4. **Metadata Terjaga**: Tanggal pengambilan, GPS, orientasi EXIF, serta urutan galeri (`DATE_TAKEN`/`DATE_MODIFIED`) tetap utuh.
5. **Pencari File Kembar (SHA-256)**: Filter cepat 3 tahap (`size` → `64 KB` → `full SHA-256`), selalu menyimpan **1 file tertua**.
6. **Daftar Hitam**: `.apk`, `.aab`, `.xapk`, database terenkripsi (`.crypt14/.crypt15`), dan file sistem tidak pernah diproses.

### Format Didukung
- **Gambar**: `JPG, JPEG, PNG, BMP, WebP, HEIC, HEIF, AVIF, TIF, TIFF` → WebP native.
- **Video**: `MP4, MOV, MKV, AVI, 3GP, WMV, WebM, FLV, M4V, TS` → H.265/HEVC (Media3 Transformer).
- **Audio**: `WAV, FLAC, MP3, AAC, M4A, OGG, Opus, WMA, AMR, AIFF` → AAC (`.m4a`).
- **PDF**: `.pdf` (proteksi e-Meterai + adapter opsional `qpdf` lossless).
- **Dokumen &amp; eBook ZIP**: `DOCX, XLSX, PPTX, ODT, ODS, ODP, EPUB, CBZ, KMZ, ORA`.
- **Arsip &amp; Teks/Data**: `ZIP, TXT, CSV, JSON, XML, LOG, SVG, MD, HTML, SQL, YAML`.

Dokumen bisnis proses lengkap tersedia di [BUSINESS_PROCESS.md](BUSINESS_PROCESS.md).

</details>

---

## Hasil Pengujian

Diujikan langsung pada perangkat Android fisik (`720×1612`, Android 13+) melalui ADB:

| Pengujian | Status | Catatan |
| :--- | :---: | :--- |
| Build Gradle Debug (`assembleDebug`, Kotlin 2.0 + KSP + Compose) | ✅ Lulus | `0 error`, APK debug `~19.98 MB` |
| Disclaimer 3-Step (Full-screen + Animasi Tersinkronisasi) | ✅ Lulus | Checkbox wajib aktif sebelum dialog izin |
| Izin Runtime &amp; Multi-Language (`values/` EN + `values-in/` ID) | ✅ Lulus | Mengikuti bahasa sistem Android |
| Live Spotlight Tutorial (Auto-scroll + Anti-tertindih) | ✅ Lulus | Tooltip pindah otomatis ke atas saat target di bawah |
| Mode Full-Screen (*Immersive Sticky*) | ✅ Lulus | Status bar &amp; nav bar tersembunyi sampai ditarik |
| Pemindai Folder Cepat (`DocumentsContract`) | ✅ Lulus | Menggantikan `DocumentFile` (1 query/folder) |
| Deploy Landing Page + SEO (`Googlebot-Image/1.0`) | ✅ Lulus | `11/11` endpoint `HTTP 200`, Cloudflare purged |
| Rilis GitHub + API Live Download Count | ✅ Lulus | `v0.1.0` aktif (`D-Slim-v0.1.0.apk`) |

---

## Unduh &amp; Kontribusi

- 🌐 **Website Resmi**: https://d-slim.is-fast.my.id/
- 📦 **Unduh APK Terbaru**: https://github.com/danu-septi-adi/D-Slim/releases/latest
- 🐞 **Laporkan Bug**: [Buat Laporan Bug](https://github.com/danu-septi-adi/D-Slim/issues/new?template=bug_report.md&labels=bug)
- ✨ **Request Fitur Baru**: [Ajukan Fitur](https://github.com/danu-septi-adi/D-Slim/issues/new?template=feature_request.md&labels=enhancement)

<details>
<summary><b>🎬 Info Video Pengenalan (Remotion + Voiceover TTS)</b></summary>

Project video berada di folder `remotion-video/` (`720×1280`, 30 FPS) lengkap dengan 7 klip narasi Indonesia natural (`id-ID-GadisNeural`) di `remotion-video/public/audio/`.

```bash
cd remotion-video
npm install
npm run render
```

</details>

---

<div align="center">
  <img src="logo_CG_oktagon.png" height="28" alt="CG Logo" /><br/>
  <sub>Dibuat oleh <b>danu-septi-adi</b> berkolaborasi dengan <b>examinis-heaven</b></sub>
</div>

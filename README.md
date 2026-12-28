<div align="center">

<img src="app_logo_master.png" width="112" alt="Logo D-Slim" />

# D-Slim

Aplikasi Android untuk mengecilkan ukuran file langsung di HP, tanpa internet dan tanpa menghapus file asli secara otomatis.

<p>
  <strong>Bahasa Indonesia</strong> · <a href="README.en.md">English</a>
</p>

<p>
  <a href="https://d-slim.is-fast.my.id/"><img src="https://img.shields.io/badge/Website-d--slim.is--fast.my.id-E85D04?style=for-the-badge" alt="Website" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases/latest"><img src="https://img.shields.io/github/v/release/danu-septi-adi/D-Slim?color=1F1A17&style=for-the-badge" alt="Rilis Terbaru" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases"><img src="https://img.shields.io/github/downloads/danu-septi-adi/D-Slim/total?color=E85D04&style=for-the-badge" alt="Total Unduhan" /></a>
</p>

<p>
  <a href="#kenapa-saya-bikin-d-slim">Cerita</a> ·
  <a href="#tampilan-aplikasi">Tampilan</a> ·
  <a href="#perkiraan-penghematan">Benchmark</a> ·
  <a href="#alur-kerja">Alur Kerja</a> ·
  <a href="#hasil-pengujian">Hasil Test</a> ·
  <a href="https://github.com/danu-septi-adi/D-Slim/issues">Lapor Bug</a>
</p>

</div>

---

## Kenapa saya bikin D-Slim

Awalnya dari masalah sederhana di HP sendiri. Satu HP dipakai buat semua kebutuhan: dokumen penting, foto dan video harian, chat kerjaan, sampai main game buat selingan. Lama-lama memori mulai mepet, aplikasi terasa lebih berat, dan hapus file pun serba bingung karena sebagian masih dibutuhkan.

Saya yakin bukan cuma saya yang pernah mengalami ini. Dari ngecek isi storage sendiri dan ngobrol dengan beberapa orang di sekitar, penyebab terbesar memori cepat penuh hampir selalu sama: **video dan foto** beresolusi besar, disusul PDF scan, lampiran dokumen kerja, dan file kembar yang nggak sadar numpuk dari chat.

Solusi paling aman menurut saya bukan langsung beli HP baru atau bayar cloud, melainkan merapikan dan mengecilkan ukuran file langsung di perangkat. Dari situ saya bikin **D-Slim**: jalan sepenuhnya offline, nggak ngirim file ke server mana pun, dan nggak pernah menghapus file asli sebelum kamu sendiri yang setuju. Semoga bisa bantu orang lain yang punya kendala serupa.

---

## Tampilan aplikasi

<div align="center">
<table>
  <tr>
    <td align="center"><img src="showcase/screenshots/01_disclaimer_privacy.png" width="165" alt="Privasi Lokal" /><br/><sub>Privasi lokal</sub></td>
    <td align="center"><img src="showcase/screenshots/02_disclaimer_safety.png" width="165" alt="File Asli Aman" /><br/><sub>File asli aman</sub></td>
    <td align="center"><img src="showcase/screenshots/03_disclaimer_emeterai.png" width="165" alt="Proteksi e-Meterai" /><br/><sub>Proteksi e-Meterai</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="showcase/screenshots/04_live_tutorial_step1.png" width="165" alt="Panduan Langkah 1" /><br/><sub>Panduan langsung (1)</sub></td>
    <td align="center"><img src="showcase/screenshots/05_live_tutorial_step4.png" width="165" alt="Panduan Langkah 2" /><br/><sub>Panduan langsung (2)</sub></td>
    <td align="center"><img src="showcase/screenshots/06_dashboard.png" width="165" alt="Beranda D-Slim" /><br/><sub>Beranda D-Slim</sub></td>
  </tr>
</table>
</div>

---

## Perkiraan penghematan

Angka di bawah ini adalah simulasi rata-rata per mode. Hasil di HP kamu bisa berbeda tergantung isi dan ukuran file aslinya. Kalau hasil kompresi ternyata sama besar atau lebih besar, file sementara langsung dibuang dan file asli tetap utuh.

| Mode | Cocok untuk | Foto | Video | Audio | PDF scan | Total simulasi |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Aman / Seimbang** | Pemakaian harian, tampilan tetap tajam | `-50%` | `-55%` | `-73%` | `-56%` | `208.8 MB -> 88.5 MB (-57.6%)` |
| **Hemat Maksimal** | Saat memori mulai sempit | `-60%` | `-65%` | `-78%` | `-65%` | `208.8 MB -> 70.5 MB (-66.2%)` |
| **Ultra Maksimal** | Arsip atau kondisi darurat | `MB -> KB` (`-90%`) | `GB -> MB` (`-86%`) | `-85%` | `-82%` | `1.29 GB -> 185 MB (-85.7%)` |

<details>
<summary><b>Lihat grafik perbandingan 3 mode</b></summary>
<br/>
<div align="center">
  <img src="showcase/screenshots/07_effectiveness_chart.png" width="280" alt="Mode Aman" />
  <img src="showcase/screenshots/08_effectiveness_max_saver.png" width="280" alt="Mode Hemat Maksimal" />
  <img src="showcase/screenshots/09_effectiveness_ultra_max.png" width="280" alt="Mode Ultra Maksimal" />
</div>
</details>

---

## Alur kerja

```mermaid
flowchart TD
    A["Buka D-Slim"] --> B["Disclaimer 3 slide"]
    B --> C["Izin media dan notifikasi"]
    C --> D["Panduan singkat di layar (bisa dilewati)"]
    D --> E{"Pilih menu"}
    E -->|"Pilih folder atau file"| F["Scan cepat (DocumentsContract)"]
    F --> G["Pilih mode kompresi"]
    G --> H["Proses di background (WorkManager)"]
    H --> I{"PDF bertanda tangan atau hasil >= asli?"}
    I -->|"Ya"| J["Buang hasil sementara, simpan asli"]
    I -->|"Tidak"| K["Salin EXIF, simpan ke MediaStore"]
    K --> L["Layar Tinjau (bandingkan sebelum dan sesudah)"]
    L --> M{"Pilihan kamu"}
    M -->|"Simpan asli"| N["Status: KEPT_ORIGINAL"]
    M -->|"Hapus asli"| O["Dialog konfirmasi Android (Delete API)"]
```

<details>
<summary><b>Aturan keamanan dan format yang didukung</b></summary>

### Aturan keamanan
- Semua proses jalan lokal di perangkat, tidak ada file yang dikirim keluar.
- File hasil ditulis ke folder sementara (staging) dulu sampai ukurannya dipastikan lebih kecil.
- PDF yang memuat tanda tangan digital atau e-Meterai (`/ByteRange`, `/Sig`, `/DocMDP`, `/adbe.pkcs7`, `/ETSI.CAdES`) otomatis dilewati.
- Metadata tanggal foto, GPS, orientasi EXIF, dan urutan galeri (`DATE_TAKEN`, `DATE_MODIFIED`) ikut disalin.
- Fitur cari file kembar memakai hash SHA-256 tiga tahap (ukuran, 64 KB pertama, lalu hash penuh) dan selalu menyisakan satu file tertua.
- File `.apk`, `.aab`, `.xapk`, database terenkripsi (`.crypt14`, `.crypt15`), dan file sistem dilewati.

### Format yang didukung
- **Gambar**: `JPG, JPEG, PNG, BMP, WebP, HEIC, HEIF, AVIF, TIF, TIFF` ke WebP.
- **Video**: `MP4, MOV, MKV, AVI, 3GP, WMV, WebM, FLV, M4V, TS` ke H.265/HEVC (Media3 Transformer).
- **Audio**: `WAV, FLAC, MP3, AAC, M4A, OGG, Opus, WMA, AMR, AIFF` ke AAC (`.m4a`).
- **PDF**: `.pdf` (cek e-Meterai otomatis, siap pakai adapter opsional `qpdf` lossless).
- **Dokumen & eBook berbasis ZIP**: `DOCX, XLSX, PPTX, ODT, ODS, ODP, EPUB, CBZ, KMZ, ORA`.
- **Arsip & teks**: `ZIP, TXT, CSV, JSON, XML, LOG, SVG, MD, HTML, SQL, YAML`.

Rincian lengkap ada di [BUSINESS_PROCESS.md](BUSINESS_PROCESS.md).

</details>

---

## Hasil pengujian

Diuji di HP Android fisik (`720x1612`, Android 13+) lewat ADB:

| Pengujian | Status | Catatan |
| :--- | :---: | :--- |
| Build Gradle debug (`assembleDebug`) | Lulus | Tanpa error compile, APK debug `~19.98 MB` |
| Disclaimer 3 slide (full-screen) | Lulus | Tombol lanjut aktif setelah checkbox dicentang |
| Izin runtime & bahasa otomatis (`values/` EN, `values-in/` ID) | Lulus | Ikut bahasa sistem Android |
| Panduan interaktif langsung di layar | Lulus | Kotak penjelasan otomatis pindah agar tidak menutupi kartu target |
| Layar penuh (*immersive sticky*) | Lulus | Status bar dan navigation bar sembunyi sampai ditarik |
| Scan folder via `DocumentsContract` | Lulus | Jauh lebih cepat dibanding `DocumentFile` |
| Web landing page + SEO (`Googlebot-Image/1.0`) | Lulus | 11/11 URL merespons `HTTP 200`, cache Cloudflare sudah di-purge |
| Rilis GitHub + hitung unduhan otomatis | Lulus | `v0.1.0` aktif (`D-Slim-v0.1.0.apk`) |

---

## Unduh dan masukan

- Website: https://d-slim.is-fast.my.id/
- Unduh APK terbaru: https://github.com/danu-septi-adi/D-Slim/releases/latest
- Video pengenalan (dengan suara narator): https://d-slim.is-fast.my.id/d-slim-intro.mp4
- [Laporkan bug](https://github.com/danu-septi-adi/D-Slim/issues/new?template=bug_report.md&labels=bug)
- [Usulkan fitur baru](https://github.com/danu-septi-adi/D-Slim/issues/new?template=feature_request.md&labels=enhancement)

<details>
<summary><b>Catatan video Remotion</b></summary>

File sumber video ada di `remotion-video/` (`720x1280`, 30 FPS) memakai 7 klip narasi bahasa Indonesia (`id-ID-GadisNeural`) di `remotion-video/public/audio/`.

```bash
cd remotion-video
npm install
npm run render
```

</details>

---

<div align="center">
  <img src="logo_CG_oktagon.png" height="28" alt="Logo CG" /><br/>
  <sub>Dibuat oleh <b>danu-septi-adi</b> bersama <b>examinis-heaven</b></sub>
</div>

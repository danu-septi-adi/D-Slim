# Bisnis Proses Lengkap — Storage Slimmer

Dokumen ini mendefinisikan alur bisnis, aturan keamanan (*business rules*), state machine, penanganan error, serta metrik keberhasilan untuk aplikasi Native Android **Storage Slimmer** (offline-first, tanpa server).

---

## 1. Tujuan Bisnis & Value Proposition

- **Masalah**: Ruang penyimpanan smartphone cepat penuh oleh foto/video beresolusi tinggi, audio lossless, PDF scan berat, dokumen Office berisi gambar besar, serta file duplikat.
- **Solusi**: Aplikasi Android lokal yang secara otomatis mengecilkan ukuran file dan mendeteksi duplikat identik dengan prinsip **Zero Data Loss** dan **100% Privasi (Offline-First)**.
- **Nilai Utama**:
  - Tidak mengirim file ke cloud/server → **privasi aman & hemat kuota**.
  - File asli **tidak pernah dihapus otomatis** sebelum hasil terverifikasi lebih kecil dan disetujui pengguna.
  - Tidak merusak struktur dokumen penting (proteksi e-Meterai/tanda tangan PDF, daftar hitam file sistem/APK).

---

## 2. Aktor & Peran Sistem

| Aktor / Komponen | Peran |
|---|---|
| **Pengguna (User)** | Memilih file/folder, memilih mode kompresi, meninjau hasil, dan menyetujui/membatalkan penghapusan file asli. |
| **Android OS (MediaStore & SAF)** | Penyedia akses Scoped Storage, indeks galeri, notifikasi Foreground Service, dan konfirmasi penghapusan aman (`MediaStore.createDeleteRequest`). |
| **MediaScannerRepository** | Memindai dan mengklasifikasikan file berdasarkan MIME type & ekstensi. |
| **DuplicateFinder** | Mendeteksi file 100% bit-identik via size → 64 KB hash → full SHA-256. |
| **CompressionWorker** | Eksekutor proses batch di latar belakang (WorkManager + Foreground Service `dataSync`). |
| **Core Engines** | `ImageCompressor`, `VideoCompressor`, `AudioCompressor`, `PdfCompressor` (+ `QpdfLosslessOptimizer`), `ZipDocumentCompressor`, `ArchiveCompressor`. |
| **MetadataHelper** | Menyalin tag EXIF (tanggal, GPS, orientasi) dan menjaga `DATE_TAKEN`/`DATE_MODIFIED` di MediaStore. |
| **Room Database** | Menyimpan riwayat kompresi dan antrean *review* secara offline. |

---

## 3. Diagram Alur Bisnis End-to-End

```mermaid
flowchart TD
    Start(["User Membuka Aplikasi"]) --> BP01["BP-01: Cek & Minta Izin Media/Notifikasi"]
    BP01 --> BP02["BP-02: Pilih Sumber File (SAF Folder / Photo Picker / Dokumen)"]
    BP02 --> Scan["Klasifikasi Tipe File & Filter Format Didukung"]
    Scan --> Empty{"Ada File Didukung?"}
    Empty -- "Tidak" --> InfoEmpty["Tampilkan Pesan Tidak Ada File Valid"]
    InfoEmpty --> BP02
    Empty -- "Ya" --> BP03["BP-03: Pilih Mode (Balanced / Max Saver) & Lihat Estimasi Hemat"]

    BP03 --> Action{"Aksi User"}
    Action -- "Cari Duplikat" --> BP04["BP-04: DuplicateFinder (Size → 64KB → Full SHA-256)"]
    BP04 --> HasDup{"Ada Duplikat?"}
    HasDup -- "Tidak" --> InfoNoDup["Tampilkan Tidak Ada Duplikat"]
    HasDup -- "Ya" --> ConfirmDup["Simpan 1 File Tertua & Minta Hapus Sisanya"]
    ConfirmDup --> SafeDelDup["MediaStore Delete API"]

    Action -- "Mulai Kompresi" --> BP05["BP-05: CompressionWorker (Foreground Service + Notifikasi)"]
    BP05 --> Engine["Pilih Engine Sesuai Tipe File"]
    Engine --> Stage["Simpan Hasil ke Folder Staging Cache"]
    Stage --> Guard{"Lolos Safety Guard?\n(Bukan e-Meterai, Valid, Ukuran < Asli)"}
    Guard -- "Tidak" --> Skip["Hapus Staging → Catat SKIPPED_LARGER / FAILED"]
    Guard -- "Ya" --> BP06["BP-06: Salin EXIF & Publish ke MediaStore (DATE_TAKEN Utuh)"]
    BP06 --> LogRoom["Simpan Antrean READY_FOR_REVIEW di Room DB"]
    Skip --> More{"Masih Ada File?"}
    LogRoom --> More
    More -- "Ya" --> BP05
    More -- "Tidak" --> Report["Tampilkan Laporan: Sebelum → Sesudah (Hemat Z / W%)"]

    Report --> BP07["BP-07: User Buka ReviewScreen"]
    BP07 --> Decision{"Keputusan Per File / Semua"}
    Decision -- "Simpan Asli" --> Kept["Update Status: KEPT_ORIGINAL"]
    Decision -- "Hapus Asli" --> DeleteReq["Konfirmasi Sistem Android (createDeleteRequest)"]
    DeleteReq -- "Disetujui" --> Deleted["Update Status: DELETED_ORIGINAL"]
    DeleteReq -- "Dibatalkan" --> Pending["Tetap READY_FOR_REVIEW"]
```

---

## 4. Rincian Tahapan Proses Bisnis (BP-01 s/d BP-07)

### BP-01: Onboarding & Manajemen Izin
- **Input**: Aplikasi diluncurkan (`MainActivity`).
- **Proses**: Meminta izin sesuai versi Android (11–14+):
  - Android 13+: `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, `POST_NOTIFICATIONS`.
  - Android 10+: `ACCESS_MEDIA_LOCATION` (agar metadata GPS EXIF tidak disamarkan OS).
  - Android ≤ 12: `READ_EXTERNAL_STORAGE`.
- **Output**: Aplikasi siap memindai file; jika izin notifikasi ditolak, proses tetap berjalan namun notifikasi progres tidak tampil.

### BP-02: Akuisisi & Klasifikasi File
- **Input**: User memilih salah satu dari 3 jalur:
  1. **Scan Folder** (`OpenDocumentTree`) — rekursif ke seluruh subfolder.
  2. **Foto / Video** (`PickMultipleVisualMedia`, maksimal 100 item sekali pilih).
  3. **PDF, Dokumen, Audio & Arsip** (`OpenMultipleDocuments`).
- **Proses**: `MediaScannerRepository` membaca metadata (`DISPLAY_NAME`, `SIZE`, `DATE_TAKEN`, `DATE_MODIFIED`, `RELATIVE_PATH`) dan mengklasifikasikan melalui `FormatUtils.detectMediaType()`.
- **Output**: Daftar `MediaItem` valid (ukuran > 0 dan termasuk format yang didukung).

### BP-03: Estimasi Penghematan & Konfigurasi Mode
- **Input**: Daftar `MediaItem` + pilihan `CompressionMode`.
- **Mode**:
  - **Aman / Seimbang (`BALANCED`)**: Kualitas visual/audio identik di mata manusia (WebP 84%, HEVC resolusi asli, AAC 128 kbps, PDF 150 DPI/Q80, gambar dokumen 1920px/Q82).
  - **Hemat Maksimal (`MAX_SAVER`)**: Prioritas ukuran terkecil (WebP 75%, HEVC maks 1080p, AAC 96 kbps, PDF 110 DPI/Q65, gambar dokumen 1280px/Q70).
- **Output**: Estimasi *sebelum vs sesudah* dan potensi ruang hemat yang langsung ter-update saat toggle diubah.

### BP-04: Deduplikasi File Identik (SHA-256)
- **Trigger**: User menekan **Cari File Duplikat (0% Risiko Kualitas)** (tersedia bila ≥ 2 file terpilih).
- **Proses 3 Tahap**:
  1. Kelompokkan file berdasarkan `sizeBytes` identik persis.
  2. Hitung hash SHA-256 pada **64 KB pertama** untuk eliminasi cepat.
  3. Hitung **full SHA-256** hanya pada kandidat yang lolos tahap 2.
- **Aturan Retensi**: Urutkan berdasarkan waktu modifikasi paling lama → **file tertua (index 0) selalu dipertahankan**, sisanya ditandai sebagai salinan berlebih.
- **Output**: Kartu ringkasan duplikat + tombol hapus aman via `MediaStore.createDeleteRequest()`.

### BP-05: Kompresi Background Multi-Engine & Safety Guard
- **Trigger**: User menekan **Mulai Kompresi**.
- **Proses**: `CompressionWorker` berjalan dengan `ForegroundInfo` (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`) agar tidak di-kill OS saat aplikasi diminimalkan/layar mati.
- **Pemilihan Engine**:
  - `IMAGE` (`.jpg/.jpeg/.png/.bmp/.webp/.heic/.heif/.avif/.tif/.tiff`) → `ImageCompressor` (WebP native).
  - `VIDEO` (`.mp4/.mov/.mkv/.avi/.3gp/.wmv/.webm/.flv/.m4v/.ts`) → `VideoCompressor` (Media3 Transformer HEVC).
  - `AUDIO` (`.wav/.flac/.mp3/.aac/.m4a/.ogg/.opus/.wma/.amr/.aiff`) → `AudioCompressor` (Media3 Transformer AAC).
  - `PDF` (`.pdf`) → `PdfCompressor` (cek tanda tangan digital → `QpdfLosslessOptimizer` jika tersedia → fallback `PdfRenderer`/`PdfDocument`).
  - `DOCUMENT` (`.docx/.xlsx/.pptx/.odt/.ods/.odp/.epub/.cbz/.kmz/.ora`) → `ZipDocumentCompressor` (optimasi gambar raster > 48 KB + re-pack `BEST_COMPRESSION`, teks/rumus 100% utuh).
  - `ARCHIVE` (`.zip/.txt/.csv/.json/.xml/.log/.svg/.md/.html/.htm/.sql/.yaml/.yml`) → `ArchiveCompressor` (re-pack ZIP atau arsipkan teks ke `.zip`).
- **Safety Guard**:
  - PDF bertanda tangan digital / e-Meterai → otomatis di-skip.
  - Hasil `<= 0` atau `>= ukuran asli` → file staging dihapus, file asli dipertahankan.

### BP-06: Metadata Preservation & Publikasi ke MediaStore
- **Proses**:
  - Untuk gambar: `MetadataHelper.copyExifMetadata()` menyalin tanggal pengambilan, koordinat GPS, orientasi, dan info kamera ke file staging.
  - File terverifikasi ditulis ke MediaStore menggunakan `IS_PENDING = 1` → salin stream → `IS_PENDING = 0` dengan mempertahankan `DATE_TAKEN` & `DATE_MODIFIED` agar urutan galeri tidak berubah.
  - Lokasi publikasi:
    - Gambar → `Pictures/StorageSlimmer/`
    - Video → `Movies/StorageSlimmer/`
    - Audio → `Music/StorageSlimmer/`
    - PDF / Dokumen / Arsip → `Downloads/StorageSlimmer/`
  - Setelah publikasi sukses, file sementara di `cacheDir/staging_compressed` langsung dibersihkan.
- **Output**: Entri `CompressionHistoryEntity` tersimpan di Room dengan status `READY_FOR_REVIEW`.

### BP-07: Review, Perbandingan & Penghapusan Aman
- **Input**: User membuka `ReviewScreen` melalui tombol ber-badge pada Dashboard.
- **Proses**:
  - Menampilkan preview perbandingan **Asli vs Baru** berdampingan untuk gambar, atau ringkasan ukuran untuk format lain.
  - Opsi per item: **Simpan Asli** (`KEPT_ORIGINAL`) atau **Hapus Asli**.
  - Opsi massal: **Hapus Semua File Asli (Bebaskan X)**.
- **Eksekusi Hapus**:
  - Android 11+ (MediaStore): Memicu dialog sistem resmi `MediaStore.createDeleteRequest()`.
  - Jika user menyetujui → status diperbarui menjadi `DELETED_ORIGINAL`.
  - Jika user membatalkan → status tetap `READY_FOR_REVIEW` dan file asli tetap utuh.

---

## 5. Sequence Diagram Interaksi Komponen

```mermaid
sequenceDiagram
    actor User
    participant UI as Dashboard/Review UI
    participant VM as StorageSlimmerViewModel
    participant WK as CompressionWorker
    participant ENG as Core Engine
    participant MS as MediaStore/SAF
    participant DB as Room Database

    User->>UI: Pilih File & Klik Mulai Kompresi
    UI->>VM: startCompression()
    VM->>WK: enqueue(uris, mode)
    WK->>MS: setForeground (Notifikasi Progres)
    loop Setiap File
        WK->>ENG: compress(item, mode, stagingDir)
        ENG-->>WK: CompressionResult
        alt Lebih Kecil & Valid
            WK->>MS: publishToMediaStore (IS_PENDING, DATE_TAKEN)
            WK->>DB: insert(READY_FOR_REVIEW)
        else Lebih Besar / Signed PDF / Gagal
            WK->>DB: insert(SKIPPED_LARGER / FAILED)
        end
        WK-->>VM: Progress Update (current/total)
        VM-->>UI: Update LinearProgressIndicator
    end
    WK-->>VM: WorkInfo SUCCEEDED (SavingsReport)
    UI->>User: Tampil Laporan Hasil + Badge Review
    User->>UI: Klik Hapus Asli di ReviewScreen
    UI->>VM: buildDeleteRequest()
    VM->>MS: MediaStore.createDeleteRequest()
    MS-->>User: Dialog Konfirmasi Sistem Android
    User-->>MS: Setujui
    VM->>DB: updateStatus(DELETED_ORIGINAL)
```

---

## 6. Aturan Bisnis (*Business Rules*)

| Kode | Aturan Bisnis |
|---|---|
| **BR-01** | **Offline-First**: Tidak ada transmisi file atau metadata pengguna ke jaringan/server eksternal. |
| **BR-02** | **Never Delete Before Verify**: File asli dilarang dihapus sebelum proses konversi selesai, file hasil valid (`> 0 byte`), dan tersimpan di MediaStore. |
| **BR-03** | **Anti-Pembengkakan**: Jika ukuran hasil kompresi `>=` ukuran asli, hasil dibuang dan file asli dipertahankan (`SKIPPED_LARGER`). |
| **BR-04** | **Proteksi PDF Resmi**: PDF yang mengandung marker `/ByteRange`, `/Type /Sig`, `/FT /Sig`, `/adbe.pkcs7`, `/ETSI.CAdES`, atau `/DocMDP` wajib dilewati. |
| **BR-05** | **Daftar Hitam Format**: Aplikasi tidak boleh memproses `.apk`, `.aab`, `.xapk`, `.apks`, database terenkripsi (`.crypt14/.crypt15`), file berpassword, dan arsip terkompresi maksimal (`.rar`, `.7z`, `.gz`, `.zst`). |
| **BR-06** | **Integritas Metadata**: Tag EXIF (tanggal, GPS, orientasi) serta `DATE_TAKEN`/`DATE_MODIFIED` wajib dipertahankan agar urutan galeri tidak berantakan. |
| **BR-07** | **Retensi Duplikat**: Pada penghapusan file duplikat identik (SHA-256), minimal **1 salinan (file tertua)** wajib selalu dipertahankan. |
| **BR-08** | **Persetujuan Eksplisit**: Penghapusan file asli/duplikat hanya terjadi atas aksi sadar pengguna melalui mekanisme aman Android (`MediaStore.createDeleteRequest`). |
| **BR-09** | **Pembersihan Staging**: File cache di `staging_compressed/` wajib dihapus setelah dipublikasikan ke MediaStore, dibatalkan, atau gagal. |
| **BR-10** | **Minimum Ambang Gambar Dokumen**: Gambar di dalam kontainer ZIP/Office di bawah 48 KB dilewati untuk menghindari overhead dan kerusakan ikon vektor/UI dokumen. |

---

## 7. State Machine Siklus Hidup File

```mermaid
stateDiagram-v2
    [*] --> PENDING: File dipilih user
    PENDING --> COMPRESSING: Worker mulai memproses
    COMPRESSING --> READY_FOR_REVIEW: Valid & ukuran lebih kecil
    COMPRESSING --> SKIPPED_LARGER: Hasil >= asli atau PDF e-Meterai
    COMPRESSING --> FAILED: Codec tidak didukung / OOM / korup
    READY_FOR_REVIEW --> KEPT_ORIGINAL: User pilih "Simpan Asli"
    READY_FOR_REVIEW --> DELETED_ORIGINAL: User setujui "Hapus Asli"
    SKIPPED_LARGER --> [*]
    FAILED --> [*]
    KEPT_ORIGINAL --> [*]
    DELETED_ORIGINAL --> [*]
```

---

## 8. Penanganan Error & Edge Cases

| Skenario | Respons Sistem |
|---|---|
| Aplikasi diminimalkan / layar mati | WorkManager + Foreground Service menjaga proses tetap berjalan dengan notifikasi progres. |
| Gambar/PDF resolusi sangat tinggi (`OutOfMemoryError`) | Ditangkap per-file, file staging dihapus, status `FAILED`, worker tetap melanjutkan file berikutnya. |
| PDF dilindungi kata sandi (`SecurityException`) | Dilewati aman tanpa crash; pesan error tercatat di `CompressionHistoryEntity`. |
| Codec video/audio lama tidak didukung `MediaCodec` | Ditangkap oleh `Transformer.Listener.onError()`, file sementara dihapus, asli tetap aman. |
| User membatalkan dialog hapus Android | Status tetap `READY_FOR_REVIEW`; tidak ada file yang terhapus. |
| File hasil kompresi lebih besar dari asli | Dibuang otomatis, dihitung pada statistik `skippedCount` di laporan hasil. |

---

## 9. KPI & Metrik Keberhasilan Produk

- **Total Ruang Dibebaskan (GB)**: Akumulasi `originalSizeBytes - compressedSizeBytes` untuk item berstatus `DELETED_ORIGINAL` + duplikat terhapus.
- **Rasio Penghematan Rata-rata (%)**: Target ≥ 35–50% untuk mode *Balanced* dan ≥ 50–65% untuk *Max Saver*.
- **Zero Data Loss Rate**: **0%** kasus file rusak/terhapus tanpa persetujuan.
- **Completion Rate Worker**: Persentase batch kompresi yang selesai tanpa ter-kill OS.
- **Skip Safety Accuracy**: Jumlah file PDF e-Meterai/sudah optimal yang berhasil terlindungi otomatis.

---

## 10. Roadmap Pengembangan Lanjutan

1. **Penghapusan Langsung SAF (`OpenDocumentTree`)**: Menghubungkan `DocumentFile.fromSingleUri(context, uri)?.delete()` saat user menghapus file asli non-MediaStore.
2. **Aktivasi `qpdf` Native C++**: Mengaktifkan build NDK sesuai [QPDF_INTEGRATION.md](file:///c:/project/D-Slim/QPDF_INTEGRATION.md) agar optimasi PDF teks lossless tetap *searchable*.
3. **Dukungan Encoding AVIF / JPEG XL**: Menambahkan JNI `libavif` atau `libjxl` (transcode JPEG reversibel 100% lossless) sebagai opsi lanjutan.
4. **Filter Ukuran Minimum & Jadwal Otomatis**: Opsi *hanya kompres file > X MB* serta penjadwalan berkala WorkManager saat perangkat sedang di-charge & idle.
5. **Riwayat & Statistik Visual**: Layar riwayat penuh dari Room Database dengan total penghematan sepanjang masa.

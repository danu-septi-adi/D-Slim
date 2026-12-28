<div align="center">

<img src="app_logo_master.png" width="112" alt="D-Slim Logo" />

# D-Slim

An Android app that shrinks files directly on your phone, works offline, and never deletes original files without asking.

<p>
  <a href="README.md">Bahasa Indonesia</a> · <strong>English</strong>
</p>

<p>
  <a href="https://d-slim.is-fast.my.id/"><img src="https://img.shields.io/badge/Website-d--slim.is--fast.my.id-E85D04?style=for-the-badge" alt="Website" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases/latest"><img src="https://img.shields.io/github/v/release/danu-septi-adi/D-Slim?color=1F1A17&style=for-the-badge" alt="Latest Release" /></a>
  <a href="https://github.com/danu-septi-adi/D-Slim/releases"><img src="https://img.shields.io/github/downloads/danu-septi-adi/D-Slim/total?color=E85D04&style=for-the-badge" alt="Total Downloads" /></a>
</p>

<p>
  <a href="#why-i-built-d-slim">Story</a> ·
  <a href="#app-preview">Preview</a> ·
  <a href="#estimated-savings">Benchmarks</a> ·
  <a href="#how-it-works">Workflow</a> ·
  <a href="#test-results">Test Results</a> ·
  <a href="https://github.com/danu-septi-adi/D-Slim/issues">Report a Bug</a>
</p>

</div>

---

## Why I built D-Slim

It started with an everyday problem on my own phone. One phone has to handle everything: important documents, daily photos and videos, work chats, and games during downtime. Over time, storage fills up, the phone slows down, and deleting files gets stressful because you still need a lot of them.

Chances are plenty of other people run into the same thing. Looking through my own storage and talking with people around me, the biggest space hogs are almost always the same: large **videos and photos**, followed by scanned PDFs, work document attachments, and duplicate files piling up from chats.

Buying a bigger phone or paying for cloud storage isn't always practical, so I built **D-Slim** as a simpler option. Everything runs offline on your phone, nothing gets sent to a server, and original files stay put until you approve removing them. If you're dealing with the same storage crunch, I hope this helps.

---

## App preview

<div align="center">
<table>
  <tr>
    <td align="center"><img src="showcase/screenshots/01_disclaimer_privacy.png" width="165" alt="Local Privacy" /><br/><sub>Local privacy</sub></td>
    <td align="center"><img src="showcase/screenshots/02_disclaimer_safety.png" width="165" alt="Originals Stay Safe" /><br/><sub>Originals stay safe</sub></td>
    <td align="center"><img src="showcase/screenshots/03_disclaimer_emeterai.png" width="165" alt="e-Meterai Protection" /><br/><sub>e-Meterai protection</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="showcase/screenshots/04_live_tutorial_step1.png" width="165" alt="Guided Tour Step 1" /><br/><sub>Live guide (1)</sub></td>
    <td align="center"><img src="showcase/screenshots/05_live_tutorial_step4.png" width="165" alt="Guided Tour Step 2" /><br/><sub>Live guide (2)</sub></td>
    <td align="center"><img src="showcase/screenshots/06_dashboard.png" width="165" alt="Main Dashboard" /><br/><sub>Main dashboard</sub></td>
  </tr>
</table>
</div>

---

## Estimated savings

These numbers are average simulations per mode. Your results depend on the source files. If a compressed file turns out equal to or larger than the original, D-Slim discards the temp file and keeps the original untouched.

| Mode | Best for | Photos | Video | Audio | Scanned PDF | Simulated total |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Safe / Balanced** | Everyday use, sharp visuals | `-50%` | `-55%` | `-73%` | `-56%` | `208.8 MB -> 88.5 MB (-57.6%)` |
| **Max Saver** | Getting tight on space | `-60%` | `-65%` | `-78%` | `-65%` | `208.8 MB -> 70.5 MB (-66.2%)` |
| **Ultra Max** | Archiving or low-storage emergencies | `MB -> KB` (`-90%`) | `GB -> MB` (`-86%`) | `-85%` | `-82%` | `1.29 GB -> 185 MB (-85.7%)` |

<details>
<summary><b>Open comparison charts for all 3 modes</b></summary>
<br/>
<div align="center">
  <img src="showcase/screenshots/07_effectiveness_chart.png" width="280" alt="Balanced Mode" />
  <img src="showcase/screenshots/08_effectiveness_max_saver.png" width="280" alt="Max Saver Mode" />
  <img src="showcase/screenshots/09_effectiveness_ultra_max.png" width="280" alt="Ultra Max Mode" />
</div>
</details>

---

## How it works

```mermaid
flowchart TD
    A["Open D-Slim"] --> B["3-slide disclaimer"]
    B --> C["Media and notification permissions"]
    C --> D["On-screen guided tour (skippable)"]
    D --> E{"Pick action"}
    E -->|"Pick folder or files"| F["Fast scan (DocumentsContract)"]
    F --> G["Choose compression mode"]
    G --> H["Background worker (WorkManager)"]
    H --> I{"Signed PDF or result >= original?"}
    I -->|"Yes"| J["Delete staging copy, keep original"]
    I -->|"No"| K["Copy EXIF, publish to MediaStore"]
    K --> L["Review screen (before vs after)"]
    L --> M{"Your choice"}
    M -->|"Keep original"| N["Status: KEPT_ORIGINAL"]
    M -->|"Delete original"| O["Android confirmation dialog (Delete API)"]
```

<details>
<summary><b>Safety rules and supported formats</b></summary>

### Safety rules
- Processing stays local on the device; no files leave your phone.
- Output goes to a staging folder first and is checked to be smaller than the source.
- PDFs containing digital signatures or e-Meterai markers (`/ByteRange`, `/Sig`, `/DocMDP`, `/adbe.pkcs7`, `/ETSI.CAdES`) are skipped automatically.
- Capture date, GPS tags, EXIF orientation, and gallery order (`DATE_TAKEN`, `DATE_MODIFIED`) are preserved.
- Duplicate scanning uses 3-step SHA-256 matching (file size, first 64 KB, then full hash) and always keeps the oldest copy.
- System files, `.apk`, `.aab`, `.xapk`, and encrypted databases (`.crypt14`, `.crypt15`) are never touched.

### Supported formats
- **Images**: `JPG, JPEG, PNG, BMP, WebP, HEIC, HEIF, AVIF, TIF, TIFF` to WebP.
- **Video**: `MP4, MOV, MKV, AVI, 3GP, WMV, WebM, FLV, M4V, TS` to H.265/HEVC (Media3 Transformer).
- **Audio**: `WAV, FLAC, MP3, AAC, M4A, OGG, Opus, WMA, AMR, AIFF` to AAC (`.m4a`).
- **PDF**: `.pdf` (automatic e-Meterai skip, optional lossless `qpdf` adapter).
- **ZIP-based docs & eBooks**: `DOCX, XLSX, PPTX, ODT, ODS, ODP, EPUB, CBZ, KMZ, ORA`.
- **Archives & text**: `ZIP, TXT, CSV, JSON, XML, LOG, SVG, MD, HTML, SQL, YAML`.

Full process details are in [BUSINESS_PROCESS.md](BUSINESS_PROCESS.md).

</details>

---

## Test results

Tested on a physical Android phone (`720x1612`, Android 13+) over ADB:

| Test | Status | Notes |
| :--- | :---: | :--- |
| Debug Gradle build (`assembleDebug`) | Pass | Zero compile errors, debug APK `~19.98 MB` |
| 3-slide full-screen disclaimer | Pass | Continue button unlocks after checking agreement |
| Runtime permissions & auto-locale (`values/` EN, `values-in/` ID) | Pass | Follows Android system language |
| On-screen spotlight guide | Pass | Tooltip repositions away from the highlighted card |
| Immersive sticky full-screen | Pass | Status and navigation bars hide until swiped |
| Folder scan via `DocumentsContract` | Pass | Faster than `DocumentFile` traversal |
| Landing page + SEO (`Googlebot-Image/1.0`) | Pass | 11/11 URLs return `HTTP 200`, Cloudflare cache purged |
| GitHub release + live download counter | Pass | `v0.1.0` live (`D-Slim-v0.1.0.apk`) |

---

## Download and feedback

- Website: https://d-slim.is-fast.my.id/
- Latest APK: https://github.com/danu-septi-adi/D-Slim/releases/latest
- Intro video (with Indonesian voiceover): https://d-slim.is-fast.my.id/d-slim-intro.mp4
- [Report a bug](https://github.com/danu-septi-adi/D-Slim/issues/new?template=bug_report.md&labels=bug)
- [Request a feature](https://github.com/danu-septi-adi/D-Slim/issues/new?template=feature_request.md&labels=enhancement)

<details>
<summary><b>Remotion video source</b></summary>

The promo video project lives in `remotion-video/` (`720x1280`, 30 FPS) using 7 Indonesian narration clips (`id-ID-GadisNeural`) under `remotion-video/public/audio/`.

```bash
cd remotion-video
npm install
npm run render
```

</details>

---

<div align="center">
  <img src="logo_CG_oktagon.png" height="28" alt="CG Logo" /><br/>
  <sub>Built by <b>danu-septi-adi</b> with <b>examinis-heaven</b></sub>
</div>

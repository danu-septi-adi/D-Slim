# D-Slim Promo Video (Remotion)

Project video pengenalan **D-Slim** berbasis **Remotion** (`720×1280`, 30 FPS) lengkap dengan:
- Screenshot **full-screen asli** dari perangkat Android (`public/img/`)
- Grafik efektivitas **Mode Ultra Maksimal** (`Foto MB → KB`, `Video GB → MB`)
- Voiceover **Indonesia natural** per scene (`public/audio/*.mp3`)
- Caption animasi lembut & transisi *spring* + *Ken Burns zoom*

## Cara Preview (Remotion Studio)
```bash
cd remotion-video
npm install
npm run studio
```

## Cara Render ke MP4 Ringan (H.264)
```bash
npm run render
```
Output otomatis disimpan ke `../showcase/d-slim-intro.mp4`.

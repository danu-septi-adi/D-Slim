import React from "react";
import {
  AbsoluteFill,
  Audio,
  Img,
  Sequence,
  interpolate,
  spring,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from "remotion";

type SceneKind = "intro" | "phone" | "chart" | "outro";

interface SceneConfig {
  id: string;
  kind: SceneKind;
  durationFrames: number;
  audio: string;
  caption: string;
  badge?: string;
  title?: string;
  sub?: string;
  img?: string;
}

// Exact frame lengths matched to generated edge-tts clips (+0.15s tight beat, zero awkward delay)
const SCENES: SceneConfig[] = [
  {
    id: "01_intro",
    kind: "intro",
    durationFrames: 198,
    audio: "audio/01_intro.mp3",
    caption: "Memori HP penuh terus? Kenalin D-Slim.",
  },
  {
    id: "02_privacy",
    kind: "phone",
    durationFrames: 162,
    audio: "audio/02_privacy.mp3",
    badge: "100% LOKAL",
    title: "Privasi Tetap Aman",
    sub: "Tanpa kirim file ke server",
    img: "img/01_disclaimer_privacy.png",
    caption: "Semua proses di HP, nggak keluar ke server mana pun.",
  },
  {
    id: "03_safety",
    kind: "phone",
    durationFrames: 151,
    audio: "audio/03_safety.mp3",
    badge: "AMAN",
    title: "File Asli Tetap Utuh",
    sub: "Cek dulu sebelum hapus",
    img: "img/02_disclaimer_safety.png",
    caption: "File asli nggak langsung kehapus, kamu cek dulu.",
  },
  {
    id: "04_emeterai",
    kind: "phone",
    durationFrames: 182,
    audio: "audio/04_emeterai.mp3",
    badge: "PROTEKSI PDF",
    title: "e-Meterai Dilewatin",
    sub: "Dokumen resmi tetap sah",
    img: "img/03_disclaimer_emeterai.png",
    caption: "PDF bertanda tangan & e-Meterai otomatis aman.",
  },
  {
    id: "05_tutorial",
    kind: "phone",
    durationFrames: 150,
    audio: "audio/05_tutorial.mp3",
    badge: "MUDAH DIPAKAI",
    title: "Panduan di Layar",
    sub: "Jelas dan gampang diikuti",
    img: "img/05_live_tutorial_step4.png",
    caption: "Ada panduan singkat langsung di layar saat buka.",
  },
  {
    id: "06_ultra",
    kind: "chart",
    durationFrames: 246,
    audio: "audio/06_ultra.mp3",
    badge: "ULTRA MAKSIMAL",
    title: "Foto MB Jadi KB",
    sub: "Video GB turun jadi MB",
    img: "img/09_effectiveness_ultra_max.png",
    caption: "Foto MB jadi KB, video GB turun jadi MB.",
  },
  {
    id: "07_outro",
    kind: "outro",
    durationFrames: 219,
    audio: "audio/07_outro.mp3",
    caption: "D-Slim. Simpel, aman, HP enteng lagi.",
  },
];

export const TOTAL_DURATION_FRAMES = SCENES.reduce(
  (sum, s) => sum + s.durationFrames,
  0
);

const StudioBackground: React.FC = () => (
  <AbsoluteFill
    style={{
      background:
        "radial-gradient(circle at 50% 28%, rgba(232,93,4,0.24), transparent 56%), linear-gradient(180deg, #19130f 0%, #0e0c0b 65%, #090808 100%)",
    }}
  />
);

const SceneView: React.FC<{ scene: SceneConfig }> = ({ scene }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 18, stiffness: 140 },
  });

  const fadeIn = interpolate(frame, [0, 8], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const fadeOut = interpolate(
    frame,
    [scene.durationFrames - 8, scene.durationFrames],
    [1, 0],
    { extrapolateLeft: "clamp", extrapolateRight: "clamp" }
  );
  const opacity = Math.min(fadeIn, fadeOut);

  const subtleScale = interpolate(frame, [0, scene.durationFrames], [0.99, 1.015]);

  return (
    <AbsoluteFill style={{ opacity, fontFamily: "system-ui, -apple-system, sans-serif" }}>
      <StudioBackground />
      <Audio src={staticFile(scene.audio)} />

      {/* Strict 3-zone vertical flex layout: header / media / caption — ZERO overlap, ZERO crop */}
      <AbsoluteFill
        style={{
          display: "flex",
          flexDirection: "column",
          justifyContent: "space-between",
          alignItems: "center",
          padding: "46px 36px 40px 36px",
          boxSizing: "border-box",
        }}
      >
        {scene.kind === "intro" && (
          <>
            <div style={{ height: 24 }} />
            <div
              style={{
                display: "flex",
                flexDirection: "column",
                alignItems: "center",
                transform: `scale(${interpolate(enter, [0, 1], [0.9, 1])})`,
              }}
            >
              <Img
                src={staticFile("img/logo.png")}
                style={{
                  width: 210,
                  height: 210,
                  borderRadius: 48,
                  boxShadow: "0 20px 56px rgba(232,93,4,0.34)",
                }}
              />
              <div style={{ marginTop: 28, fontSize: 64, fontWeight: 800, color: "#FFFFFF" }}>
                D-Slim
              </div>
              <div style={{ marginTop: 8, fontSize: 25, color: "#FFE5D0", fontWeight: 500 }}>
                Peramping Ruang Offline &amp; Aman
              </div>
              <div style={{ marginTop: 14, fontSize: 19, color: "#FF9A42", fontWeight: 700 }}>
                Foto • Video • Audio • PDF • Office • ZIP
              </div>
            </div>
          </>
        )}

        {scene.kind === "phone" && scene.img && (
          <>
            {/* Zone 1: Clean Top Header */}
            <div style={{ textAlign: "center", width: "100%" }}>
              <div style={{ fontSize: 18, fontWeight: 700, color: "#FF9A42", letterSpacing: 1.6 }}>
                {scene.badge}
              </div>
              <div style={{ marginTop: 6, fontSize: 42, fontWeight: 800, color: "#FFFFFF", lineHeight: 1.15 }}>
                {scene.title}
              </div>
              <div style={{ marginTop: 6, fontSize: 21, color: "rgba(255,245,238,0.78)" }}>
                {scene.sub}
              </div>
            </div>

            {/* Zone 2: Full Uncropped Phone Mockup (contain inside strict height budget) */}
            <div
              style={{
                flex: 1,
                width: "100%",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                paddingTop: 18,
                paddingBottom: 18,
                minHeight: 0,
              }}
            >
              <div
                style={{
                  height: "100%",
                  maxHeight: 820,
                  aspectRatio: "720 / 1612",
                  padding: 9,
                  borderRadius: 34,
                  background: "linear-gradient(160deg, #332c28, #141211)",
                  border: "2px solid rgba(255,160,84,0.45)",
                  boxShadow: "0 24px 56px rgba(0,0,0,0.6)",
                  boxSizing: "border-box",
                  transform: `translateY(${interpolate(enter, [0, 1], [32, 0])}px) scale(${subtleScale})`,
                }}
              >
                <Img
                  src={staticFile(scene.img)}
                  style={{
                    width: "100%",
                    height: "100%",
                    objectFit: "contain",
                    borderRadius: 24,
                    display: "block",
                    backgroundColor: "#0e0c0b",
                  }}
                />
              </div>
            </div>
          </>
        )}

        {scene.kind === "chart" && scene.img && (
          <>
            <div style={{ textAlign: "center", width: "100%" }}>
              <div style={{ fontSize: 18, fontWeight: 700, color: "#FF9A42", letterSpacing: 1.6 }}>
                {scene.badge}
              </div>
              <div style={{ marginTop: 6, fontSize: 42, fontWeight: 800, color: "#FFFFFF", lineHeight: 1.15 }}>
                {scene.title}
              </div>
              <div style={{ marginTop: 6, fontSize: 21, color: "rgba(255,245,238,0.78)" }}>
                {scene.sub}
              </div>
            </div>

            <div
              style={{
                flex: 1,
                width: "100%",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                paddingTop: 18,
                paddingBottom: 18,
                minHeight: 0,
              }}
            >
              <Img
                src={staticFile(scene.img)}
                style={{
                  maxWidth: "100%",
                  maxHeight: "100%",
                  objectFit: "contain",
                  borderRadius: 24,
                  border: "1.5px solid rgba(255,136,38,0.45)",
                  boxShadow: "0 20px 52px rgba(0,0,0,0.55)",
                  transform: `scale(${subtleScale})`,
                }}
              />
            </div>
          </>
        )}

        {scene.kind === "outro" && (
          <>
            <div style={{ height: 24 }} />
            <div
              style={{
                display: "flex",
                flexDirection: "column",
                alignItems: "center",
                textAlign: "center",
                transform: `scale(${interpolate(enter, [0, 1], [0.92, 1])})`,
              }}
            >
              <div style={{ fontSize: 42, fontWeight: 800, color: "#FFFFFF" }}>
                Simpel. Aman. Enteng.
              </div>
              <div style={{ marginTop: 12, fontSize: 24, color: "#FFE5D0" }}>
                100% Lokal di HP Android Kamu
              </div>
              <div style={{ marginTop: 22, fontSize: 48, fontWeight: 800, color: "#FF9230" }}>
                Cobain D-Slim Sekarang
              </div>
              <div style={{ marginTop: 16, fontSize: 22, color: "rgba(255,245,238,0.76)" }}>
                d-slim.is-fast.my.id
              </div>
              <div
                style={{
                  marginTop: 36,
                  backgroundColor: "rgba(248,246,244,0.96)",
                  borderRadius: 999,
                  padding: "12px 30px",
                }}
              >
                <Img src={staticFile("img/cg.png")} style={{ height: 48, display: "block" }} />
              </div>
            </div>
          </>
        )}

        {/* Zone 3: Dedicated Bottom Caption Pill (never overlaps phone or chart) */}
        <div
          style={{
            width: "100%",
            backgroundColor: "rgba(22, 18, 16, 0.88)",
            border: "1px solid rgba(255, 136, 38, 0.34)",
            borderRadius: 16,
            padding: "13px 18px",
            textAlign: "center",
            color: "#FFE5D0",
            fontSize: 21,
            fontWeight: 600,
            lineHeight: 1.32,
            boxSizing: "border-box",
          }}
        >
          {scene.caption}
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

export const DSlimPromo: React.FC = () => {
  let start = 0;
  return (
    <AbsoluteFill style={{ backgroundColor: "#0e0c0b" }}>
      {SCENES.map((scene) => {
        const from = start;
        start += scene.durationFrames;
        return (
          <Sequence
            key={scene.id}
            from={from}
            durationInFrames={scene.durationFrames}
          >
            <SceneView scene={scene} />
          </Sequence>
        );
      })}
    </AbsoluteFill>
  );
};

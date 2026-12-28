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

const SCENES: SceneConfig[] = [
  {
    id: "01_intro",
    kind: "intro",
    durationFrames: 210, // matches TTS clip cleanly
    audio: "audio/01_intro.mp3",
    caption: "Penyimpanan HP sering penuh? Kenalan sama D-Slim.",
  },
  {
    id: "02_privacy",
    kind: "phone",
    durationFrames: 185,
    audio: "audio/02_privacy.mp3",
    badge: "100% LOKAL",
    title: "Privasi Tetap Milikmu",
    sub: "Semua proses di HP tanpa server",
    img: "img/01_disclaimer_privacy.png",
    caption: "Foto dan dokumenmu nggak pernah dikirim ke server mana pun.",
  },
  {
    id: "03_safety",
    kind: "phone",
    durationFrames: 205,
    audio: "audio/03_safety.mp3",
    badge: "AMAN",
    title: "File Asli Tidak Dihapus",
    sub: "Menunggu persetujuan kamu dulu",
    img: "img/02_disclaimer_safety.png",
    caption: "Cek hasilnya dulu sebelum kamu memutuskan hapus file asli.",
  },
  {
    id: "04_emeterai",
    kind: "phone",
    durationFrames: 190,
    audio: "audio/04_emeterai.mp3",
    badge: "PROTEKSI PDF",
    title: "e-Meterai Otomatis Aman",
    sub: "Dokumen bertanda tangan dilewati",
    img: "img/03_disclaimer_emeterai.png",
    caption: "PDF bertanda tangan digital dan e-Meterai otomatis dilewati.",
  },
  {
    id: "05_tutorial",
    kind: "phone",
    durationFrames: 185,
    audio: "audio/05_tutorial.mp3",
    badge: "MUDAH DIPAKAI",
    title: "Panduan Langsung di Layar",
    sub: "Jelas, rapi, tanpa bikin bingung",
    img: "img/05_live_tutorial_step4.png",
    caption: "Ada panduan singkat langsung di layar saat pertama buka.",
  },
  {
    id: "06_ultra",
    kind: "chart",
    durationFrames: 275,
    audio: "audio/06_ultra.mp3",
    badge: "ULTRA MAKSIMAL",
    title: "Foto MB Jadi KB",
    sub: "Video GB pun bisa turun jadi MB",
    img: "img/09_effectiveness_ultra_max.png",
    caption: "Mode Ultra Maksimal: foto MB jadi KB, video GB turun jadi MB.",
  },
  {
    id: "07_outro",
    kind: "outro",
    durationFrames: 220,
    audio: "audio/07_outro.mp3",
    caption: "D-Slim. Ringan, aman, dan tanpa ribet.",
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
        "radial-gradient(circle at 50% 24%, rgba(232,93,4,0.28), transparent 58%), linear-gradient(180deg, #1a1410 0%, #0e0c0b 65%, #090808 100%)",
    }}
  />
);

const CaptionBar: React.FC<{ text: string }> = ({ text }) => {
  const frame = useCurrentFrame();
  const opacity = interpolate(frame, [0, 12], [0, 1], {
    extrapolateRight: "clamp",
  });
  return (
    <div
      style={{
        position: "absolute",
        bottom: 46,
        left: 36,
        right: 36,
        opacity,
        backgroundColor: "rgba(22, 18, 16, 0.86)",
        border: "1px solid rgba(255, 136, 38, 0.35)",
        borderRadius: 16,
        padding: "14px 20px",
        textAlign: "center",
        color: "#FFE5D0",
        fontFamily: "system-ui, -apple-system, sans-serif",
        fontSize: 22,
        fontWeight: 600,
        lineHeight: 1.35,
      }}
    >
      {text}
    </div>
  );
};

const SceneView: React.FC<{ scene: SceneConfig }> = ({ scene }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 120 },
  });

  const fadeOut = interpolate(
    frame,
    [scene.durationFrames - 12, scene.durationFrames],
    [1, 0],
    { extrapolateLeft: "clamp", extrapolateRight: "clamp" }
  );

  const scale = interpolate(frame, [0, scene.durationFrames], [0.98, 1.03]);

  return (
    <AbsoluteFill style={{ opacity: fadeOut }}>
      <StudioBackground />
      <Audio src={staticFile(scene.audio)} />

      {scene.kind === "intro" && (
        <AbsoluteFill
          style={{
            alignItems: "center",
            justifyContent: "center",
            transform: `scale(${interpolate(enter, [0, 1], [0.88, 1])})`,
            fontFamily: "system-ui, -apple-system, sans-serif",
          }}
        >
          <Img
            src={staticFile("img/logo.png")}
            style={{
              width: 220,
              height: 220,
              borderRadius: 52,
              boxShadow: "0 24px 60px rgba(232,93,4,0.35)",
            }}
          />
          <div
            style={{
              marginTop: 28,
              fontSize: 66,
              fontWeight: 800,
              color: "#FFFFFF",
              letterSpacing: -1,
            }}
          >
            D-Slim
          </div>
          <div
            style={{
              marginTop: 10,
              fontSize: 26,
              color: "#FFE5D0",
              fontWeight: 500,
            }}
          >
            Peramping Ruang Offline &amp; Aman
          </div>
          <div
            style={{
              marginTop: 16,
              fontSize: 20,
              color: "#FF9A42",
              fontWeight: 700,
            }}
          >
            Foto • Video • Audio • PDF • Office • ZIP
          </div>
        </AbsoluteFill>
      )}

      {scene.kind === "phone" && scene.img && (
        <AbsoluteFill
          style={{
            alignItems: "center",
            paddingTop: 58,
            fontFamily: "system-ui, -apple-system, sans-serif",
          }}
        >
          <div
            style={{
              fontSize: 20,
              fontWeight: 700,
              color: "#FF9A42",
              letterSpacing: 1.5,
            }}
          >
            {scene.badge}
          </div>
          <div
            style={{
              marginTop: 6,
              fontSize: 44,
              fontWeight: 800,
              color: "#FFFFFF",
              textAlign: "center",
            }}
          >
            {scene.title}
          </div>
          <div
            style={{
              marginTop: 6,
              fontSize: 22,
              color: "rgba(255,245,238,0.78)",
            }}
          >
            {scene.sub}
          </div>
          <div
            style={{
              marginTop: 28,
              padding: 10,
              borderRadius: 34,
              background: "linear-gradient(160deg, #332c28, #141211)",
              border: "2px solid rgba(255,160,84,0.45)",
              boxShadow: "0 28px 64px rgba(0,0,0,0.65)",
              transform: `translateY(${interpolate(enter, [0, 1], [48, 0])}px) scale(${scale})`,
            }}
          >
            <Img
              src={staticFile(scene.img)}
              style={{
                width: 390,
                height: 820,
                objectFit: "cover",
                borderRadius: 24,
                display: "block",
              }}
            />
          </div>
        </AbsoluteFill>
      )}

      {scene.kind === "chart" && scene.img && (
        <AbsoluteFill
          style={{
            alignItems: "center",
            paddingTop: 72,
            paddingLeft: 32,
            paddingRight: 32,
            fontFamily: "system-ui, -apple-system, sans-serif",
          }}
        >
          <div
            style={{
              fontSize: 20,
              fontWeight: 700,
              color: "#FF9A42",
              letterSpacing: 1.5,
            }}
          >
            {scene.badge}
          </div>
          <div
            style={{
              marginTop: 6,
              fontSize: 44,
              fontWeight: 800,
              color: "#FFFFFF",
              textAlign: "center",
            }}
          >
            {scene.title}
          </div>
          <div
            style={{
              marginTop: 6,
              fontSize: 22,
              color: "rgba(255,245,238,0.78)",
            }}
          >
            {scene.sub}
          </div>
          <Img
            src={staticFile(scene.img)}
            style={{
              marginTop: 34,
              width: "100%",
              borderRadius: 24,
              border: "1px solid rgba(255,136,38,0.45)",
              boxShadow: "0 24px 60px rgba(0,0,0,0.55)",
              transform: `scale(${scale})`,
            }}
          />
        </AbsoluteFill>
      )}

      {scene.kind === "outro" && (
        <AbsoluteFill
          style={{
            alignItems: "center",
            justifyContent: "center",
            transform: `scale(${interpolate(enter, [0, 1], [0.92, 1])})`,
            fontFamily: "system-ui, -apple-system, sans-serif",
          }}
        >
          <div style={{ fontSize: 42, fontWeight: 800, color: "#FFFFFF" }}>
            Ringan. Aman. Tanpa Ribet.
          </div>
          <div style={{ marginTop: 12, fontSize: 24, color: "#FFE5D0" }}>
            100% Lokal di HP Android Kamu
          </div>
          <div
            style={{
              marginTop: 22,
              fontSize: 52,
              fontWeight: 800,
              color: "#FF9230",
            }}
          >
            Coba D-Slim Sekarang
          </div>
          <div
            style={{
              marginTop: 36,
              backgroundColor: "rgba(248,246,244,0.96)",
              borderRadius: 999,
              padding: "14px 32px",
              display: "flex",
              alignItems: "center",
              gap: 14,
            }}
          >
            <Img src={staticFile("img/cg.png")} style={{ height: 52 }} />
          </div>
        </AbsoluteFill>
      )}

      <CaptionBar text={scene.caption} />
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

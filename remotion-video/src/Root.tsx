import React from "react";
import { Composition } from "remotion";
import { DSlimPromo, TOTAL_DURATION_FRAMES } from "./DSlimPromo";

export const RemotionRoot: React.FC = () => {
  return (
    <Composition
      id="DSlimPromo"
      component={DSlimPromo}
      durationInFrames={TOTAL_DURATION_FRAMES}
      fps={30}
      width={720}
      height={1280}
    />
  );
};

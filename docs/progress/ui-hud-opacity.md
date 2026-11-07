## UI 2.2e (2 of 2): the HUD backgrounds' opacity (2026-11-06)
- New client option `hud.backgroundOpacity` ("HUD background opacity", 0 to 1, 1 by default): the HUD's backgrounds get see-through. They are the bars' empty tracks (the dust meter's, the health bar's, the Dust Sensor's, the pinned objective's), the box behind the signal map and the planetary grid's backdrop. A bar's fill and outline, the text and the marks stay solid.
- New `client/hud/HudBackground`: `of(argb)` scales a fill's alpha by the option; `fade` is the pure part. A fill carries its alpha in the vertex colour, so ImmediatelyFast's batching draws it the same.
- `HealthBarLayer` draws its outline as a frame (`renderOutline`) instead of a fill under the track, so a see-through track shows the world behind it. At opacity 1 it looks as before (the track pixel is still `#2A1A1C`).
- `DustMeterLayer.drawRows` takes the track's colour: the HUD passes it at the opacity, and the inventory screen keeps the solid track (`DustMeterLayer.TRACK`).
- `docs/design/ui.md`: the "Config" comfort paragraph describes the option; the plan line marks 2.2e done.
- Tests: `HudBackgroundTest` (3): at 1 the colour is kept and at 0 it is cleared, between those only the alpha scales, and out-of-range values are clamped. Fault-checked: with the opacity ignored, all three fail.
- **Seen in the client** (vrui1, 1280 x 720 at GUI 3): at 0 the dust meter's tracks, the pinned objective's track, the Dust Sensor's track and the map's box are gone, and the fills, the map's frame and the text stay. At 0.5, after `/damage`, the health bar's empty track blends with the block behind it (`(37,30,37)`, against `(42,26,28)` at 1). The option reloads live. Set back to 1 afterwards, and the world back to creative.
- **In-game checklist:** Config, HUD, "HUD background opacity" at 0, 0.5 and 1. Watch the dust meter, the health bar after damage, the Dust Sensor's bar, the pinned objective, the signal map (with a Signal Mapper) and the planetary grid on Earth.

## Decisions pending (for the owner)
- **What counts as a background** (my call): the bars' empty tracks and the boxes behind the map and the planetary grid. These stay solid:
  - the attitude box's rim, a 1 px frame around the instrument;
  - the busy tool module's dimming over its icon, which means "busy";
  - the signal bars' unlit bars, which show how many bars there are;
  - the hint card, a kit card whose layered fills would show through each other;
  - vanilla's chat background, which has its own vanilla option.

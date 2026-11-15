## The top left corner fits a datapack's extra dust kinds (2026-11-15)
- The HUD's top left corner (the dust meter and the pinned objective) grows with config `hud.hudScale` only as far as its quarter of the screen, but measured the meter with the four built-in dust kinds. A datapack with more kinds makes the meter taller, so a big top left could reach past half the screen's height (a known issue from UI 2.2e). It now measures the meter with a row for every dust kind there is (`HudScale.topLeft(..., kinds)`, `topLeftHeight`, `DustMeterLayer.rows`; `HudCorners.topLeftScale` passes the count). At 1080p at GUI 2 a meter of twelve kinds grows to half as big again, not three times.
- Tests: unit `HudScaleTest.aMeterWithADatapacksExtraKindsStillStaysInItsQuarter` (4 to 16 kinds, four screens, GUI 1 to 4, every setting).
- Docs: `docs/design/ui.md` (the comfort options' `hudScale`).

## Known issues
- This replaces the known issue "The quarter assumes the four built-in dust kinds".
- Not seen in the client: no datapack with more dust kinds was loaded; the built-in meter's size is unchanged.

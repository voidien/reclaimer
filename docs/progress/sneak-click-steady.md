## 2026-12-23: Shift at a Station Anchor no longer flies you off it (`sneak-click-steady`)
- With an empty hand, Shift pressed in flight while aiming at a block made for a sneaking click (Station Anchor, Station Core, Launch Controller, Docking Clamp, Holo Projector, Spire, Dust Tank, Asteroid Tug, Blueprint Printer, Matter Extractor) is only the sneak until it is let go. Before, it was also thrust down: joining a first ship at its Anchor takes two such clicks, and the body flew six blocks off between them (play run 27).
- The same rule the Plate Carver has since `carver-steady`. Pressed while aiming elsewhere, or with a block in hand, Shift flies down as before, and a press that began as a descent stays one.
- `FlightSneakUse.sneakClicks`. No numbers, saves or networking changed. Decided alone: row `n1223e-da-sneak-click-steady`.
- Tests: `LaunchComplexGameTests.anEmptyHandAtAStationAnchorSneaksAndDoesNotDive`. Seen to fail: 3 of 3 faults.
- Client look: play27-joined: two Shift + clicks on the Anchor, the preview and then the joined vessel, the body at the same place to the hundredth after each; without the change it was 4 blocks off after the first (play27-anchor).

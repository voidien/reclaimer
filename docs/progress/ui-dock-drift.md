## Docking mode shows sideways drift (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (since-dock-drift, "Add a drift row"): docking mode's block under the crosshair (UI 5.3b, `client/hud/DockingLayer`) has a fifth row, third from the top, under the closing speed: "DRIFT RIGHT 0.3 DOWN 0.1 b/s". It reads the approach's `drift`, right then up in the Helm's frame, the same numbers CC's `getApproach()` gives; each way is named and its speed unsigned.
- Where the words don't fit (under 382 x 304 GUI px, where the attitude rows stand beside the block), the row names the ways by the pilot's own short forms, "DRIFT R 0.3 D 0.1 b/s", so it fits the 136 px at 320 x 240 without a cut. "NO SIDEWAYS DRIFT" while both ways are under 0.05 b/s.
- With five rows the block is 10 px taller, so the small-screen layout (since-dock-small, kept as built) now starts under 304 GUI px tall rather than 288, and the block starts 12 px under the middle rather than 14: on a 240 px tall screen with a huge health bar (600 health and up) the fifth row met vanilla's armour row (`HudSlotsTest`). It is 4 px under the crosshair now.
- Tests: `DockingLayerTest.theDriftRowSaysWhichWayAndHowFast` (the ways, the unsigned speeds, the short forms, the dead band) and the two fit tests now include the drift row at its widest (full form within 188 px, short form within the smallest screen's room). `HudSlotsTest` measures the block at its new height.

## Decisions pending (for the owner)
Made by the T14 on `reclaimer`'s brief, 2026-11-07:
- **Right and up only:** the row leaves out `drift`'s forward part, since the closing row already says how fast the hull nears the face. Other way: all three ("DRIFT F 0.8 R 0.3 U 0.1"), at the cost of a longer row.
- **Words, not signs:** "RIGHT 0.3", "LEFT 0.3" rather than "+0.3" or "-0.3", so the row says which way the vessel is going without a sign convention to learn. Other way: signed numbers, as CC gives them.
- **Its place:** third, under the closing speed, so the two speeds read together. Other way: last, under the verdict.
- **Always cyan:** the clamp doesn't check drift, so the row never turns amber. Other way: amber past some sideways speed (a new number the clamp would then have to enforce too, or the HUD would warn of something that doesn't refuse).
- **"NO SIDEWAYS DRIFT"** under 0.05 b/s both ways, the same dead band as "BACKING OFF", rather than "RIGHT 0.0 UP 0.0".

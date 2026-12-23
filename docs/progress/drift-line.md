## 2026-12-23: the HUD Link Mk II draws where your drift takes you (`drift-line`)
- The second piece of the Mk II's navigation (`docs/design/ui.md`, "HUD Link Mk II: navigation"; the page row `n1215b-drift-line`, "Where you will be in 5, 10 and 30 s, drawn in the world").
- Cyan dashes run from the body's feet along its drift, with "5 s", "10 s" and "30 s" where it will be then (`client/render/DriftLineRenderer`, the maths in `DriftPath`). It starts at the feet, not the eyes, so that looking ahead it runs out in front of you instead of being one dot. A text that would lie over the one before it is left out.
- It is momentum alone, with no pull in it: where the Orbital Computer draws its curved path, only that shows. It shows and hides with the drift marks ("Drift marks" on the HUD screen).
- `OrbitPathRenderer.draw` is the dash drawing taken out of its render stage, shared by both lines; the orbit path's look is unchanged.
- Client only: no saves, networking or gameplay.
- Tests: `DriftPathTest` (5).
- Seen to fail: 3 of 3 faults (a drift taken for blocks a tick; every text shown; a stop past the far plane kept).
- Client look: seen on 2026-12-23: dashes run from under the crosshair to "5 s" when drifting ahead, and out to the side in third person. "10 s" and "30 s" were not seen apart: ahead they lie behind the first and are left out, as they should be.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-drift-line) The drift line starts at the feet, hides while the Orbital Computer draws its path, and has no switch of its own.

## 2026-12-23: the HUD Link Mk II marks your drift and the way to stop (`drift-marks`)
- The first piece of the Mk II's navigation, which the owner picked on 2026-12-19 (`n1219c-pick-mk2`; the page rows `n1215b-velocity-marker`, "Velocity and stop markers on the HUD"). A piloted vessel had a prograde marker; a body flying by itself had only its speed as a number.
- With a HUD Link Mk II fitted, the prograde ring shows where the body drifts and the crossed ring, straight opposite, the way to thrust to stop (`client/hud/DriftLayer`, layer `void_reclaimer:drift`). They are measured against what the speed line is measured against: the vessel that frames the body, else the world. Hidden while seated, standing or held, and under 0.1 blocks a second. "Drift marks" on the HUD screen turns them off.
- Client only: no saves, networking or gameplay. The plan for the rest: `docs/design/ui.md`, "HUD Link Mk II: navigation".
- Tests: `DriftLayerTest` (4), and the gate and piece lists in `HudGateTest` and `HudPiecesTest`.
- Seen to fail: 3 of 3 faults (both marks the same way; the vessel's speed left in; shown without a Link that draws AR).
- Client look: seen on 2026-12-23, a Drone at 7.5 and 4.2 b/s: none with the Mk I; with the Mk II the ring stands on the crosshair when it drifts ahead and at the screen's edge when it goes sideways, the crossed ring always opposite, in first and third person.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-drift-marks) The drift marks need the Mk II, reuse the Helm's two rings in the same cyan, and show both at once, the one off the screen dim at its edge.

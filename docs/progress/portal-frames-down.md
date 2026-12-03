## Tests: the ship-portal tests take their deep space frames down (2026-12-03, portal-frames-down)
- From row(s): n1201d-portal-frames-left-lit (answered Later; built under the standing yes for test helpers while the Control Panel's plan was being written)
- Closes: n1201d-portal-frames-left-lit
- **Why:** nine of `ShipPortalGameTests`' tests left their lit frames on the deep space portal list (288 panes after the default batch, `VR_LEFT_PORTAL_PANES`), which every ship's look reads every 2 ticks for the rest of the run.
- **What changed:** each calls `takeDownFrame(space.getServer(), space, origin)` just before `helper.succeed()`, as the tilted, side-gate and clamp tests already did; `heldOnTheWall` now takes the frame's origin, as `heldOnTheTiltedStern` and `crewThroughTheSideGate` do. Test code only.
- **Checked:** `tools/gametest.sh aero ShipPortalGameTests`: all 15 passed, and the one `VR_LEFT_PORTAL_PANES` line left names the Earth side's gate (72 panes at `ruined_earth`, lit once after `ship_portal_tilted` and shared by the batches after), not a deep space frame.
- **Seen to fail:** not fault-checked: no test asserts the leftovers; the run's own `VR_LEFT_PORTAL_PANES` report is the check.
- Not seen in a client: test code only.

## Decisions pending (for the owner)
- (n1203f-da-portal-frames-down) Decided alone (a test fix): nine ship-portal tests take their deep space frames down at the end, from an idea answered Later, under the standing yes for test helpers. The Earth side's shared gate stays lit. Why: test code only; ships' looks stop reading 288 dead panes for the rest of a run.

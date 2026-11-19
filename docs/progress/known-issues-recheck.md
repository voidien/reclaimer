## 2026-11-19: seven known issues rechecked from the code
Seven lines in `docs/known-issues.md` said "not rechecked". On 2026-11-19 each was read against the code on main (c889e005b), and all seven are still true. Each line now says "checked 2026-11-19" and gives the reason:
- **Thruster trails, local player only:** only `ClientBodyController.spawnTrail(LocalPlayer)` makes them.
- **Cross-dimension `/tp` still prints "Teleported ...":** `DimensionLock` cancels `EntityTravelToDimensionEvent`, but vanilla's `TeleportCommand` sends its line whatever `teleportTo` returned. A fix needs a mixin into the vanilla command, and the value is low, so this PR doesn't make one.
- **Pointed dripstone detaches:** `FallingBlockMixin` holds only `FallingBlock.tick`, and `PointedDripstoneBlock` is no `FallingBlock`.
- **Orbit roll order:** `HeldCamera` and `OrbitCamera` both listen to `ComputeCameraAngles` at the default priority.
- **Held mobs and ladders:** `Holds.climbing` is asked only from `climbSweep`, which only a player's walk runs.
- **`GravityFields.fields` builds every field:** it rebuilds them once a game tick, on the first ask.
- **Sneak + scroll for the Nanite range:** `ClientNaniteController.onScroll` cancels only the scroll, so Shift still thrusts down.

Not seen in a client: docs only, nothing in the game changes.

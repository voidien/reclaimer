## CC: getGravity() on the Helm (2026-12-09, cc-gravity-helm)
IDEA-004 (row `n1207a-gravity-readout`; the owner's answer in chat: a CC readout on both the Cortex and the Helm).
- The Helm's `getGravity()` (`compat/cc/HelmPeripheral`): the gravity at the Helm where its vessel has carried it (`HelmBlockEntity.worldSpot`), read by `space/GravityAt.at` with no body (so no Mag Boots), in the Cortex's table (`CortexReadings.gravity`, cc-gravity-cortex). Nil where the Helm has no place in the world, as `getPosition()`. Read only.
- Tests: `CCGravityGameTests.theHelmReadsItsSpinningShipsPull` (a Helm two blocks off the axis of a walled deck reads nothing while it is still, and once it spins at 2.5 rad/s one `spin` source from its own vessel, at `w^2 r` within 5%, pointing outward).
- Seen to fail (`tools/fault.py`): the GameTest's two faults (the spin source left out of `GravityAt`; the Helm read at the world's origin, not its spot) run in the landing's own heavy job just before `tools/ship.sh`, which runs only once both are caught (the heavy queue ran 30 to 70 minutes a job that night); their log is in the lane's report.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's table), `docs/design/ships-and-stations.md`, `docs/design/world-and-dust.md` ("Seeing gravity").
- Not seen in a client: no player text; a CC function's table.
- Known issues: none.

## Decisions pending (for the owner)
- None.

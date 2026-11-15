## CC item 18, part 2b: the Sky readout tells how much of the Dyson shell is built (cc-display-sky-shell, 2026-11-14)

The owner's answer on the CC track ("the sky readout adds the Dyson build percentage", `docs/approved-ideas.md`, n1113v) is built. `SkyReadings.lines`, the lines a Display Link takes from a Sky Sensor, gains a fourth: `Dyson shell <n>%`, after `Dyson tier <n>`. It is `DysonSphereData.shellProgress()` (trusses built over the shell's total, 0 to 1) as a whole percentage, worded as the Holo Projector's Dyson page words it (`Readouts.dyson`: "Shell 37%"), so a pack that shows both reads the same number the same way. The sensor's computer already told the share (`shellProgress` in its Dyson table); nothing changes there.

- **Tests:** `SkyReadingsTest` (the two line lists now have four lines; a new test: a quarter-built shell reads 25% and tier 3, a full one 100%, a swarm of 500 satellites with no truss 0%) and `DisplaySourceGameTests.aSkyReadoutGoesToADisplayLink` (through a real Display Link into a Holo Projector: 0% beside tier 2, then 75% beside tier 3 once three quarters of the configured shell total is launched).
- **Docs:** `docs/design/plans.md` ("Sky readout"), `docs/design/extension-points.md` (the `void_reclaimer:sky` row) and `docs/design/ships-and-stations.md` (item 18).

## Decisions pending (for the owner)

- **Which "build percentage" the Sky readout shows (defaulted):** the shell's share, which stays 0% through the swarm (tiers 1 and 2) and fills from the first truss to tier 4. It is always shown, so a display's rows do not shift when the shell starts. If you meant the swarm's too (satellites over 500, the sky's density), say so: it would be a fifth line or one combined figure. Reversible: one line in `SkyReadings.lines`.

## 2026-11-18: what a vessel's blocks feel, measured (block wear PR 9a)
The first part of PR 9, `wear-g`: the reading per ship that counts its spin, which the plan said comes first and is measured before anything wears by it.

- `ship/motion/ShipG` (new): once a tick, right after `ShipHistory` takes its sample, each loaded ship's reading is the most any of its blocks is pulled over that tick, in g (1 g is vanilla's gravity, 32 blocks a second squared):
  - `ShipKinematics.furthestPull` (pure): what pushed its centre of mass, less what a field gave every block alike, plus, at the reach of its furthest block, its spin squared and how fast its spin changed. The three are added as if they pointed the same way, so this is the most any block can feel, and exact for a ship that only speeds up or only spins.
  - The reach is the furthest corner of the ship's plot box from its centre of mass, measured once a second.
  - A black hole's pull, and the test black hole's, is taken out: `BlackHolePull.pull` and `DebugAttractor.pull` now return the change in speed they gave, and the ship layer hands it to `ShipG.fieldPulled`. A ship orbiting or falling into one feels nothing, as a body does. Earth's gravity (Sable's, 11 blocks a second squared, about a third of a g) is not taken out.
  - The load follows the reading as a body's does (`GForce.load`, config `gforce.riseSeconds` 2 and `fallSeconds` 3): a crash's one tick barely moves it, a long hard turn does.
  - Kept while the ship is loaded, never saved.
- `debug gforce ship` (`docs/debug-commands.md`): the vessel nearest you within 64 blocks: its reach, reading, load, and the peaks since it was first read.
- Each ship's peak reading and peak load are logged at debug level as it goes (`[shipg] ship 1a2b3c4d (name) left ...`), so a test run measures every ship it flies.
- Tests:
  - Unit test `ShipKinematicsTest.theFurthestBlocksPullCountsThePushTheSpinAndItsChangeButNotAField`.
  - GameTest `ShipGGameTests.aSpinningVesselsRimFeelsItsSpinAndOneFallingWithAFieldNothing`: a line of nine iron blocks with a tenth beside one end (so its far side, a block past its last corners, is the furthest) spun at 2 radians a second reads spin squared times its reach (5.12 blocks), 0.64 g, and its load climbs toward that; a plate 20 blocks from the test black hole (half a g of pull) falls toward it and reads nothing.
- Docs: `docs/design/plans.md` (PR 9 in two parts, 9a done), `docs/design/ships-and-stations.md` (the ship layer), `docs/debug-commands.md`.

Not seen in a client: it adds no text a player reads but a debug command's.

## Decisions pending (for the owner)
- **The reading is the most any block can feel** (Running row `n1118c-g-reading-most`): the push on the centre plus what spin and its change add at the furthest corner, added as if aligned. Cheap, and never reads a hard turn as safe; a ship speeding up while spinning reads a little high. The other ways: worked out exactly at each block; or the centre only, spin left out.
- **Black holes' pull is taken out, Earth's gravity is not** (Running row `n1118c-g-fields`). Earth's is about a third of a g, small beside any limit worth setting, and taking it out means reading Sable's gravity. The other way: Earth's out too.
- **The load builds up as a body's does, with the body's numbers** (Running row `n1118c-g-load`, `gforce.riseSeconds` 2, `fallSeconds` 3). One rule for bodies and vessels; a crash already wears blocks by itself. The other ways: numbers of its own for vessels; or no build-up.

## Ideas for the owner
- (n1118c-helm-getg) **The Helm's computer reads its vessel's G-force**: a `getG()` giving the reading, the load and the limit, so an autopilot or docking script can ease off before its blocks wear (CC is a main pillar). Small: `ShipG.of` has it all.
- (n1118c-hud-ship-g) **The Helm's HUD warns as the vessel's load nears its limit**, as a body's G-force meter warns: a pilot sees the wear coming. Client work, a plan step of its own.

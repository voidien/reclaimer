## 2026-11-18: G-force wears a vessel's blocks (block wear PR 9b)
The second part of PR 9, `wear-g`, on by default (the owner's answer of 2026-11-18, the stretch's briefing): a vessel moved harder than its blocks can hold wears them, its furthest blocks first. 9a's readings were measured over both full GameTest suites first, and the limit set above what normal flight, docking and the autopilot pull.

- `blockwear/ShipGWear` (new): four times a second, at the end of the server's tick, outside the physics step (as the black hole's tides break blocks), each loaded vessel whose load (`ShipG`, the most any of its blocks is pulled, built up as a body's load is) is over `blockWear.gLimit` wears its blocks that wear:
  - `blockWear.gWearsPerSecond` (4) blocks a stage each second at twice the limit, in step with how far over it the load is (10% over wears a tenth of that), at most 20 a second; what is under one wear is carried to the next look.
  - The furthest from its centre of mass first. A block G-force wore waits a second before it wears again, so the wear spreads over the outer blocks as cracks before any of them breaks.
  - The cause is `void_reclaimer:g_force` (`BlockWearStage.G_FORCE`), so an addon can stop or change it through `BlockWearEvent`. A wear an addon refused still rests its block, so the wear does not creep inward past it.
- Config `blockWear.gLimit` (5 g; 0 turns G-force wear off) and `blockWear.gWearsPerSecond` (4).
- `debug gforce ship` ends with a line on G-force wear: the limit, how many blocks a second the vessel's load wears now, and how many of its blocks are resting (`docs/debug-commands.md`).
- `ShipG` now logs each ship's peaks as its level unloads too, not only as the ship goes, with where its centre of mass was at its highest load (`[shipg] ... peak load 2.23 g at tick T at x y z`), which is how a ship's peak was put to its test.
- **Measured** (both suites, 209 aero and 1,608 main tests, with G-force wear on at a trial 4 g: every test passed). The highest load of each kind:
  - docking by a Mag Clamp 2.23 g (its lock's snap read 18.8 g for a tick); a script's approach dock 0.19 g;
  - the autopilot 0.24 g;
  - piloted flight 1.48 g (the Helm flying Create Propulsion's thrusters; about 2.1 g held steady, from how far its load had risen in the 2.5 s it flew); a seated pilot's yaw 1.27 g, the roll keys 0.35 g;
  - over these, only crashes and their bounces (up to 12 g), ships set going at up to 280 blocks a second in one tick by a test (up to 8.5 g), and a Creative Thruster pushing a small ship through vacuum (46.6 g; it read 140 g).
  - The limit, 5 g, is 2.2 times the highest of normal flight, docking and the autopilot, and half a body's `gforce.heldLimit` of 10 g.
- Tests:
  - Unit test `ShipGWearTest`: the rate (none at or under the limit, a tenth at 10% over, the rate at twice it, at most 20, none at a limit or rate of 0 or for a load that is not a number) and the order (furthest first, past the resting ones).
  - GameTest `ShipGWearGameTests.aVesselSpunPastItsLimitWearsItsEndsFirstAndSpreadsTheWear` (batch `ship_g_wear`): a line of nine hull plating spun at 3 radians a second with a limit of 0.3 g wears an end block first, never its middle first, no block twice in the second after the first wear, at least two blocks in that second, each by `void_reclaimer:g_force` as an addon's listener hears it (`TestEventListeners.WEAR_CAUSES`, new, beside `MEND_CAUSES`).
  - `WarmRuns.SESSION_STATE` lists `ShipGWear`, whose resting blocks are cleared at a server's stop.
- Docs: `docs/design/plans.md` (PR 9b done), `docs/design/extension-points.md` (the `BlockWearStage` row: the G-force cause), `docs/debug-commands.md`, `docs/known-issues.md` (the three below).

Seen to fail (`tools/fault.py`, 5 of 5 caught): the furthest sorted nearest first (the first wear was the middle block); no rest after a wear (a block wore twice within 5 ticks); wear under the limit (the rate came out -1); no cap of 20 (396); the cause `crash` for `g_force` (the GameTest heard `void_reclaimer:crash`).

Seen in a client on 2026-11-18 (`drone-waiting-for`): a five-block hull spun at 720 degrees a second wore from its ends at 3.6 blocks a second and lost all five in about five seconds.

## Known issues
- `debug shipspeed` sets a vessel's speed in one tick, and that reads as G: 200 blocks a second at once is 125 g for a tick, a load of 3.1 g, under the limit alone, but two such sets close together wear its blocks.
- "Furthest" is from the centre of mass, not from the spin's axis: on a spinning vessel a block far along the axis wears before one on the rim that feels more. Exact for a vessel that only speeds up.
- A vessel's load is not saved: a vessel unloaded mid-turn starts again at none.

## Decisions pending (for the owner)
- **`blockWear.gLimit` 5 g** (Running row `n1118c-g-limit`), 2.2 times the highest load measured in normal flight, docking and the autopilot (2.23 g, a Mag Clamp's dock), so only a violent move wears a vessel: a hard crash's bounces, a Creative Thruster on a small hull, a racer with far more thrust than mass. Half a body's 10 g, so a vessel's blocks wear before its pilot is hurt. The other ways: 10 g, the body's own limit, so hull and pilot give out together; or 3 g, harsher, where a long hard burn wears a light vessel.
- **The rate copies the body's G-force harm rule** (Running row `n1118c-g-rate`): 4 blocks a second at twice the limit, in step with how far over (10% over wears a tenth of it), at most 20 a second. The other ways: faster (10 at twice the limit), or slower (1).
- **The wear spreads before anything breaks** (Running row `n1118c-g-spread`): the furthest blocks from the centre of mass first, one stage each, then each rests a second, so a vessel shows cracks along its outside first and the pilot has time to ease off. An addon's refusal still rests its block. The other ways: the furthest block wears until it breaks, then the next; or blocks at random among those far out.

## Spin gravity 5.2b: held to the rim (2026-11-10)
Held bodies plan, Phase 5, the last part: where no field and no boots hold a body, a spinning ship's pull takes it into the ship's frame with its up toward the axis, so it stands on the rim. Behind config `gravity.holdBodies`, as every hold by rule.

- `SpinFields.at` and `Spun`: each spinning ship's pull at a place, apart (`pull` adds them up as before). `Holds.spinPulls`: a `HoldRule.Pull` per ship, its up the ship's face nearest "toward the axis", its exact up toward the axis.
- `Holds.decide` asks the spin third: a field's rule, then Mag Boots, then the spin. Boots come first so a booted Mech stays on a spinning deck's floor (`aMechsBootsHoldItToASpinningDeckUntilItJumps` still passes). `Holds.refreshUp` reads the spin's pull where no field of the frame reaches the body; `wouldHoldWalking` accepts a spin frame.
- No saved data, no packet, no new extension point: the hold carries no mark that it is the spin's.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinFields`, `space/hold/Holds`, `gametest/SpinGravityGameTests`, `gametest/HeldHandoffGameTests`, `docs/design/world-and-dust.md`, `HANDOFF.md` (the merge counter).
- Tests: `SpinGravityGameTests.aSpinningShipHoldsAPigToItsRim` (X 335_800): a walled deck spun at 1.5 rad/s takes a floating pig, which ends standing on a wall, and lets it go when spun down. The first version failed for a true reason, not a bug: a pig at rest in the world moves against the spin in the ship's frame (0.15 blocks a tick at 2 blocks out), so with walls on two edges only it slid out between them. The deck now has four walls and the test takes whichever wall the pig meets.
- `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked` now raises the spin threshold for its run: its deck spins at 0.15 rad/s, over the default, so the spin took the let-go pig again the next tick.

## Known issues (held to the rim)
- **Not seen in the client.** No body has walked a ring yet; there is no command to spin a ship (the `debug spin` idea).
- A body let go inside a spinning ship (`Holds.release`, a jump off boots) is taken again by the spin the next tick, as a field would take it.
- A body at rest in the world is taken with the speed it has, so it slides round the rim against the spin until a wall or friction stops it. True to physics, but a ring with no walls across it may feel like a treadmill.
- Off the middle of a flat wall the exact up tilts toward the axis, so a body's box meets the wall corner first and it stands a few hundredths of a block over it (0.06 in the test at 0.35 aside); the test allows half the body's width by the tilt, which is a little more than was measured to need.
- A hold by the spin cannot be told from a field's in `debug held`.

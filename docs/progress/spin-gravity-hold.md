## Spin gravity 5.2b: held to the rim (2026-11-10)
Held bodies plan, Phase 5, the last part: where no field and no boots hold a body, a spinning ship's pull takes it into the ship's frame with its up toward the axis, so it stands on the rim. Behind config `gravity.holdBodies`, as every hold by rule.

- `SpinFields.at` and `Spun`: each spinning ship's pull at a place, apart (`pull` adds them up as before). `Holds.spinPulls`: a `HoldRule.Pull` per ship, its up the ship's face nearest "toward the axis", its exact up toward the axis.
- `Holds.decide` asks the spin third: a field's rule, then Mag Boots, then the spin. Boots come first so a booted Mech stays on a spinning deck's floor (`aMechsBootsHoldItToASpinningDeckUntilItJumps` still passes). `Holds.refreshUp` reads the spin's pull where no field of the frame reaches the body; `wouldHoldWalking` accepts a spin frame.
- **Only a real spin takes hold:** config `gravity.spinHoldShare` (0.1 of normal gravity; `HoldRule.spinHolds`, a held body kept down to 0.8 of it). Under it the pull only pushes, so a ship turning to steer does not stand its crew on a wall. **A held body keeps its face** while "toward the axis" is within 55 degrees of it (`HoldRule.spinUp`), so it does not flip between faces in a corner.
- No saved data, no packet, no new extension point: the hold carries no mark that it is the spin's.
- **Reviewed once** (the reviewer agent, on the hold rule). Fixed from it: a slowly turning ship took everything aboard (the share above); a body in a corner could change face every tick (the kept face); the spin was looked up for every entity each tick (now only where the rule may take the thing and no field or boots did); a body taken from the disk could go to the spin's face before its field was back (the spin waits out `fieldGrace`). Not fixed: see the client's up below.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinFields`, `space/hold/Holds`, `gametest/SpinGravityGameTests`, `gametest/HeldHandoffGameTests`, `docs/design/world-and-dust.md`, `HANDOFF.md` (the merge counter).
- Tests: `SpinGravityGameTests.aSpinningShipHoldsAPigToItsRim` (X 335_800): a walled deck spun at 1.5 rad/s takes a floating pig, which ends standing on a wall, and lets it go when spun down. The first version failed for a true reason, not a bug: a pig at rest in the world moves against the spin in the ship's frame (0.15 blocks a tick at 2 blocks out), so with walls on two edges only it slid out between them. The deck now has four walls and the test takes whichever wall the pig meets.
- `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked` is unchanged and is the test for the share: its deck turns at 0.15 rad/s, over the push threshold, and without the share the spin took the let-go pig again the next tick. `HoldRuleTest.aSpinTakesABodyOnlyWhereItPullsEnough`, `aBodyInACornerOfTheRimKeepsItsFace`.
- Faults caught, five of five: the share off (the let-go test fails), the kept face off (the unit test fails), and the spin branch of `decide` off (the pig is not held), the spin beating the boots (the booted Mech's test fails), the up pointing away from the axis (the pig never stands on a wall). The Gravity, Held, MagBoots and SpinGravity GameTests pass together, 94.

## Known issues (held to the rim)
- **Not seen in the client.** No body has walked a ring yet; there is no command to spin a ship (the `debug spin` idea).
- A body let go inside a ship that spins hard enough (`Holds.release`, a jump off boots) is taken again by the spin the next tick, as a field would take it.
- **The client's up (the reviewer's fifth, open):** `Holds.refreshUp` falls back to the spin's up whenever no field of the body's frame reaches it. On a spinning ship with a Gravity Generator, a client that misses the field at its very edge would tilt a field-held body toward the axis until the next sync. A mark on the hold that it is the spin's would end it; that mark would have to reach the client, a packet change, so it was left.
- In a square room the drift carries a body into a corner, the furthest place from the axis, where it stands tilted 45 degrees against both walls, half a block over its own wall (the test allows it). A round rim has no corner.
- A body at rest in the world is taken with the speed it has, so it slides round the rim against the spin until a wall or friction stops it. True to physics, but a ring with no walls across it may feel like a treadmill.
- Off the middle of a flat wall the exact up tilts toward the axis, so a body's box meets the wall corner first and it stands a few hundredths of a block over it (0.06 in the test at 0.35 aside); the test allows half the body's width by the tilt and 0.05.
- A hold by the spin cannot be told from a field's in `debug held`.

## Decisions pending (for the owner)
- **How hard a spin must pull to hold a body:** `gravity.spinHoldShare` is 0.1 of normal gravity (my default). At one turn in 8 seconds that is 5 blocks from the axis; a ship turning to steer stays far under it. Lower, and gentle rings hold; higher, and only fast ones do.
- **The kept face, 55 degrees:** how far "toward the axis" may lean before a body on a spinning ship changes face (my default).

## Ideas for the owner
- **`debug held` could say which rule holds a body** (a field, the boots or the spin) with the spin's pull and face; today a spin hold reads "by the hold rule". The reviewer raised it too.
- **A hold's own mark for the spin**, sent to the client, would close the open client's-up issue and feed that readout; it is a packet change, so it waits for a yes.

## Spin gravity 5.2b: held to the rim (WORK IN PROGRESS, not landed)
Held bodies plan, Phase 5, the last part: where no field and no boots hold a body, a spinning ship's pull takes it into the ship's frame with its up toward the axis, so it stands on the rim.

- Written: `SpinFields.at` and `Spun` (each ship's pull apart), `Holds.spinPulls`, the third place in `Holds.decide` (a field's rule, then boots, then spin), `Holds.refreshUp` and `wouldHoldWalking`. Compiles; `fastTest` passes.
- **Failing:** `SpinGravityGameTests.aSpinningShipHoldsAPigToItsRim` (X 335_800): after 100 ticks at 1.5 rad/s the pig is "not held" and seems not to have moved. Not yet looked into. First things to check: whether `SpinFields.at` gives a pull at the pig (is it inside the ship's bounds, is the spin what `setMoving` asked), whether `Holds.eligible` takes a pig with no field, and whether `decide` runs for it at all.
- Before landing: the Gravity, Held and MagBoots GameTests (a booted Mech on a spinning deck must stay on its spot), fault checks, the design text in `docs/design/world-and-dust.md`, and one reviewer run (it changes the hold rule).

## Ships: the Helm steers a multiblock Propulsion thruster from its cube's middle (2026-12-16, helm-push-point)
- **Why:** the known issue the `balance-data` review found: the Helm counted a multiblock Create Propulsion thruster as pushing from its controller block, the cube's lowest corner, not the cube's middle where Propulsion pushes, so its lever arms were off by up to `(width - 1) / 2` blocks a side (about 1.4 for a 3-cube) and it trimmed and turned a ship by the wrong arms.
- **What changed:** `ThrusterLike.pushPoint()` (default: the block's middle), which `PropulsionThrusters`' adapter answers with its cube's middle (`PropulsionThrusters.middle`, the point `balanceRead` already used, now shared). `HelmBlockEntity.modelOf(thruster)` builds the steering's `ThrustAllocator.Thruster` from it, in all three places that built one by hand from the block (the flight model, the readout's `look`, `acceleration`). Our own thrusters are single blocks: unchanged. `PropulsionThrusters.asFlown` gives a test the Helm's view of a thruster without taking it from redstone.
- Tests: `ShipBalanceGameTests.propulsionThrustersAreReadFromTheirCubesMiddleAndLeftAsTheyWere` also checks the Helm's model of the 2-cube pushes from its middle and the single thruster from its block's middle.
- Seen to fail: 2 faults, both caught by that test (`tools/fault.py`, through `tools/ship.sh --faults`): the adapter's push point put back on the controller block, and `modelOf` built from the block instead of the push point.
- Review: none (a bug fix of about 40 lines, the fix the known issue named).
- Not seen in a client: nothing a player reads changes; a Helm-flown ship with a multiblock Propulsion thruster off its centre line should now trim with less sideways drift.
- Known issues: fixed, `docs/known-issues/balance-data.md` deleted.

## Decisions pending (for the owner)
- None.

## CC: the Gravity Generator's setOn returns the switch's state (2026-12-05, generator-seton-returns)
- The owner's answer to `n1205c-generator-switch-q2` (2026-12-05, every recommended answer taken): `setOn(on)` on the Gravity Generator's peripheral returns the switch's state after the call, as its other setters (`setMode`, `setRadius`, `setShape`, `setBox`, `setStrength`) return what they set (`compat/cc/GravityGeneratorPeripheral`; `docs/CC_PERIPHERALS.md`). A script that ignored the old nil reads the same.
- **Tests:** `CCPeripheralGameTests.aScriptSwitchesTheGravityGeneratorOffAndOn` checks `setOn(false)` returns false and `setOn(true)` returns true. Faults: 2 of 2 caught (always true; always false).
- Left: the Ship Light's and the Mag Clamp's `setOn` still return nothing; the answer covered the generator only.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205d-da-generator-seton-returns-1: it returns the switch's state read back after the call (`isOn()`), not the argument. Why: what it set, as `setRadius` returns the kept radius; the two are the same today.

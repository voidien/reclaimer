## CC: a Railgun Catcher is not offered a gun's functions (2026-11-13)
A test-only change: the `dispatch` program tells a gun from a Catcher by the gun's `fire`, and nothing tested that a computer beside a Catcher is really not offered it.

- **`CCPeripheralGameTests.listeningComputersHearARailgunShotAndItsArrival`:** a new `forbidMethods` helper (the reverse of `requireMethods`) asserts that the peripheral CC offers for a Railgun Catcher, through CC's own generic provider, lists none of `fire`, `canFire`, `getRange` and `getTarget`; and that the Cargo Railgun is offered `canFire`, `getRange` and `getTarget` (it already was asked for `fire`). `RailgunPeripheral` types those four on `CargoRailgunBlockEntity` and CC filters generic methods by the block entity's class; this is the first test that relies on that filter.
- **Fault check (`tools/fault.py`):** `canFire` made to take a `RailgunEnd` and cast inside, so the Catcher is offered it: the test failed with "the Railgun Catcher peripheral offers canFire, a function for the other end" (1 caught of 1), and the plain run passes (`tools/gametest.sh main listeningComputersHearARailgun`, 1 of 1).
- No game code changed.

### Decisions pending (for the owner; defaults taken alone)
- None.

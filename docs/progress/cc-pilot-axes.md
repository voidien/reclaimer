## CC item 2, PR A: the six analog axes (`PilotAxes`) (2026-11-11)

The first PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"). No behaviour changes: a pilot flies exactly as before.

- **`ship/PilotAxes`** (new, pure): surge, sway, heave, roll, pitch and yaw as doubles from -1 to 1, with `PilotInput`'s signs. A value outside the range is held to it, and one that is not a number counts as 0. `PilotAxes.of(PilotInput)` gives a pilot's keys as -1, 0 or 1; `moves()`, `turns()` and `isActive()` say what is touched (an axis is touched when it is not exactly 0).
- **`ThrustAllocator.throttles`, `keyForce` and `holdRequest`** take `PilotAxes`; the `PilotInput` forms stay and hand over to them. Half an axis asks for half the force; an axis touched at all is left alone by the dampener and the RCS lock, as a held key is.
- **`AimController.Request`** holds `PilotAxes` (its `PilotInput` constructors stay). Part of a turn axis asks for that part of the key rate, or with no rate, that part of the torque.
- **`HelmBlockEntity.serverTick`** turns the pilot's keys into axes once and steers from them. `PilotInput` itself, its packet and its attachment are untouched: it is still what the client sends.

**Tests:** `PilotAxesTest` (7): all 4,096 key combinations give the same throttles, force and holds through `PilotInput` and through its axes; the range and not-a-number; half and quarter axes through the allocator; a touched axis against the dampener and the lock; half a turn axis against the key rate. The older `ThrustAllocatorTest`, `AimControllerTest` and `KeyRotationTest` pass unchanged, which is the proof that nothing moved.

**Fault checks:** 5 of 5 caught (`tools/fault.py`, `PilotAxesTest`): the range not held, pitch and yaw swapped in `PilotAxes.of`, a lightly touched axis taken by the dampener, a part turn axis asking the whole key rate, a part surge asking the whole force.

**No reviewer agent** (rule 9): pure code, and the older tests passing unchanged is the proof.

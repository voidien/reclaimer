## The hold's arrival and damping, set in a running server (2026-11-15, tests only)
- Closes the known issue of "The hold's numbers are the server's (n1112l)" (2026-11-12): "No GameTest sets `helmHoldArrived` or `helmHoldDamping` in a running server: the Helm handing them over is one line beside the three that are tested, and the maths is in the unit test."
- Two aero GameTests beside `theServersTopSpeedHoldsAScriptsHoldPositionDown`, each in a batch of its own (every Helm reads the numbers) and setting its number back when it ends. Each sends the rig's ship to a spot six blocks north with `holdPosition(x, y, z)`, its script's dampener off:
  - `theServersArrivedDistanceLetsAScriptsHoldRestShort` (X 378,000, batch `helmHoldArrived`): `ship.helmHoldArrived` at its most, a block. 150 ticks on, the Helm rests 0.662 blocks short of its spot (the test wants 0.25 to 1.25, going under 0.1 blocks a second), where by the code's own number it is on it.
  - `theServersDampingSlowsAScriptsHold` (X 379,000, batch `helmHoldDamping`): `ship.helmHoldDamping` at its most, 64. 150 ticks on, the Helm is 4.626 blocks off (the test wants 2 to 5.5: on its way, and slower than by the code's own number).
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): the Helm handing over the code's own arrival (the Helm ends 0.038 blocks past its spot) and the code's own damping (0.063 blocks off). Probes of the same runs read 0.662 blocks short with the arrival at a block, and 4.626 blocks off with the damping at 64.
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR G's numbers, names both.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.

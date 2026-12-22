## 2026-12-21: A Shield Pylon whose shaft is too slow says so (`pylon-too-slow`)

Found by reading the code in the known-issues sweep.

- A Shield Pylon charges only at `earth.pylonMinRpm` (64) or faster. One driven by a Quantum Receiver but geared down below that, which is what a player short of the Receiver's stress does, stood still at its charge, and its goggles and its right-click gave no reason.
- Both now say in gold "too slow: it charges from 64 RPM up", with the setting's own number. Create's own lines show the speed.
- When it charges is as before.
- Docs: `docs/design/earth.md`, the pylon's lines.
- Test: `ClimateShieldGameTests.onlyAReceiverChargesAPylon` reads both lines at the Receiver's speed and with the slowest speed raised over it.
- A row on the Running page (decided alone, yours to undo): `n1221m-da-pylon-too-slow`.

Not seen in a client: the test reads both lines; they show where the pylon's other lines already do.

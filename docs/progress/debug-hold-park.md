## `debug hold <targets> park` (2026-11-11)

The owner's yes on the "Stretch Calls 11-11" page: a debug command that parks a body without the thruster switch or a deck's field.

- `ModCommands`: `debug hold <targets> park` calls `Holds.holdParked` in the nearest ship's frame, up being the ship's up, at normal gravity. It says "Parked N".
- It does not ask whether the size class parks or whether the body fits, so a Ship or Titan can be seen parked before the rule allows it.
- `HeldPlayerGameTests.debugHoldParkParksABigBody`; fault-checked by sending `park` down the plain hold.
- Listed in `docs/debug-commands.md`.
- This is the fifth code merge since the last full CI: the full run on `main` follows it.

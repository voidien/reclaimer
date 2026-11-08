## Debug switches reset on server stop (approved idea i114, 2026-11-08)
- `debug sweep passes` (`ShipSweeper.passes`) and the speed-limit bench's `ShipSpeedLimit.measuring` go back to their usual values when the server stops, so a world opened next in the same game starts with the sweep and the limit as they ship. `docs/debug-commands.md` says so; i114 is struck from `docs/approved-ideas.md`.
- Unit test `DebugSwitchResetTest`; both resets fault-checked (caught).

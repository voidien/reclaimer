## Debug: a control-input history (2026-12-08, control-input-history)
The owner's go of 2026-12-08 on row `n1207a-physics-tools` (the ideas file's IDEA-001/003/004; `docs/design/world-and-dust.md`, "Gravity ideas"): the client now keeps the last 10 seconds of control input, read with `/vrclient inputs` or `/vrclient inputs <seconds>` (1 to 10), in chat and the log (`[inputs]`).
- `client/debug/ControlHistory`: a ring of fixed-size primitive arrays (game tick, key bits, flight input bits, yaw, pitch, roll), written in place, so a tick allocates nothing. No game classes. Its dump goes oldest first, each tick named by age (`t-12`), with the keys held, the flight input the body was given and the view with each angle's change since the tick before (yaw and roll wrapped to ±180°); a run of ticks repeating the one before (same keys and input, the view still within 0.005°) is one line.
- `client/debug/ControlHistoryClient`: fills it each client tick with a world open and the game not paused (W/S/A/D, Space, Shift, Sprint, the body's roll keys, Free Look, and whether a screen had the keys; `FLIGHT_INPUT` and `FLIGHT_ROLL` from the player's attachments), answers the command, and registers with `ClientResets`, so leaving a world empties it (`/vrclient statics`: "control input history"). Wired into `/vrclient` in `ClientResetEvents`.
- Not kept with `debug crash` or `debug sweep`: both are server-side ship traces with no client hook, and joining them would need a payload, which this task ruled out.
- Read only: no payload, no save, no gameplay effect.
- Tests: `ControlHistoryTest` (keeps the last N and dumps them oldest first; a shorter dump takes the newest; repeats fold into one line and a change breaks the run; a turn across ±180° reads as small; clear empties it).
- `debug/FrameCost`: the recorder's tick is timed as `debug/ControlHistoryClient tick` (`FrameCostCoveredTest` asks every tick handler for a probe).
- Faults caught (`tools/fault.py`, 4 of 4): keeping one tick fewer than the capacity, never folding repeats, a dump that starts at the oldest kept tick instead of the newest N, and a yaw change past +180° left unwrapped (missed at first, caught after the test gained a turn back across the seam).
- Docs: `docs/debug-commands.md`, the `/vrclient inputs` row.
- Not seen in a client: a debug command's chat lines only, no HUD or screen; its text is checked by the unit test.

## Decisions pending (for the owner)
- (n1208d-input-history-length) The control-input history keeps 10 seconds (200 ticks), so the whole of a slow tumble fits; `/vrclient inputs <seconds>` asks for fewer. Decided alone, a debug tool.
- (n1208d-input-history-command) It is read with `/vrclient inputs`, beside the other client readouts, rather than a command of its own. Decided alone, a debug tool.
- (n1208d-input-history-no-crash-join) It is not added to `debug crash` and `debug sweep`, which run on the server: that would need a payload, which the task ruled out. Decided alone, a debug tool.

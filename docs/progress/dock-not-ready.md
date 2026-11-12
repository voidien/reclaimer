
## CC: `approachDock()` gives up after 30 seconds off a clamp that stays not ready (2026-11-12)

An `approachDock()` that came to a clamp which would not take the vessel (no redstone signal, its face blocked, the vessel not lined up) waited three blocks out for as long as the script kept the command, and the script heard nothing. Now the wait has an end, and the end has a word.

- **New reason word `not_ready`** (`HelmAutopilotEndedEvent.NOT_READY`, mirrored on `ship/Autopilot`): `approachDock` waited 600 ticks on end off its clamp and the clamp was never ready. Told on the game bus and as `vr_autopilot_done approachDock not_ready` to a listening computer. The script still has the Helm afterwards, as after `refused`.
- **What counts as waiting** (`Autopilot.ApproachDock.waiting`): a tick with the clamp not ready and the hull within 1 block (`WAITING_WITHIN`) of its waiting spot, three blocks out. A slow flight in is not counted.
- **The count** is the Helm's (`HelmBlockEntity.approachWaited`), handed to the command each tick as `Autopilot.Dock.waited`. A ready clamp sets it to 0; a new approach starts at 0; the same command given again (a renewal) keeps it. It is not saved: a command is never saved.
- **Order of ends** (`ApproachDock.ended`): `out_of_range`, then `refused`, then `not_ready`.
- `Autopilot.Dock` gained a last component `waited`; the old 7-argument constructor stands (waited 0).
- Docs: `docs/CC_PERIPHERALS.md` (`approachDock()`, `vr_autopilot_done`), `docs/design/extension-points.md` (the event's row), `docs/design/ships-and-stations.md` ("The autopilot", step I, the owed game checks), the javadoc of `HelmPeripheral.approachDock` and `CCEventBridge.AUTOPILOT_DONE`.

**Tests:**
- Unit, `AutopilotTest.approachDockGivesUpAfterWaitingThirtySecondsOffAClampThatWouldNotTakeIt`.
- GameTest (aero), `AeronauticsGameTests.aScriptsApproachDockGivesUpOnAClampThatStaysNotReady` (X 369_000): a ship flies to an unpowered clamp, waits, and after 30 seconds the bus and the listening computer are told `approachDock not_ready`. The `approachDock` rig now takes how long to watch (480 ticks as before; 800 here).

**Seen to fail** (`tools/fault.py`, cold): three faults, three caught: `ApproachDock.ended` never answering `not_ready` (the GameTest: "waiting from tick 18 off a clamp with no signal, the game bus was told []"; and the unit test), and the Helm never counting a waiting tick (the GameTest).

**In-game check still owed (client):** `approachDock()` from a real computer off an unpowered clamp, ending `not_ready` after 30 seconds.

## Known issues
- A vessel that hangs more than a block from its waiting spot for good (too little thrust to get there, pushed off by something) is never counted and waits without end, as before.
- No test covers the count returning to 0 when the clamp turns ready for a moment, or a renewal keeping the count; the unit test covers the end only.

## Decisions pending (for the owner)
- **What counts as waiting for `not_ready`.** Built: only a tick with the clamp not ready and the hull within 1 block of its waiting spot. The other choice: every not-ready tick since the command was given, which would also end a long flight in to an unpowered clamp before the ship is even there.
- **The count goes back to 0 whenever the clamp is ready**, so a clamp that flickers (a redstone clock, a vessel that lines up and slips) never ends `not_ready`. The other choice: a count that only pauses.
- **A renewal keeps the count.** A script that gives `approachDock()` again every few seconds still hears `not_ready` after 30 seconds in all. The other choice (a renewal starts again) would make the end unreachable for such scripts.
- **600 ticks is a constant, not config** (`ApproachDock.NOT_READY_TICKS`). Say so if a server should set it.

## Ideas for the owner
- **`getApproach()` could say why the clamp is not ready** (`reason = "no_signal" | "blocked" | "misaligned"`), so a script that hears `not_ready` can tell the player what to fix. The clamp already knows which check failed.
- **`getAutopilot()` could carry `waited`** for `approachDock`, the ticks counted so far, so a script can show a countdown.

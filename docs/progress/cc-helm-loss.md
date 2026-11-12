## CC item 2, PR C: a Helm that loses its script (2026-11-11)

The third PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"; the owner's answer of 2026-11-11: what happens next is a setting on the Helm).

- **The Helm asks.** A CC generic source is never told that a computer detached, so once a second (`SCRIPT_TICKS`) the Helm asks its script's computer whether it is still attached (`IComputerAccess.getAttachmentName()`, which throws `NotAttachedException` when it is not). The ship package still knows nothing of CC: it sees a `HelmBlockEntity.Computer` with one question, `attached()`.
- **Lost, the script's input is dropped and the setting acts:** `hold`, the default, holds the vessel as the parking hold would (the dampener and the RCS lock, no input) until a pilot sits or a script takes the Helm again; `coast` leaves an empty Helm. The parking hold's own switch is not touched.
- **The dead man's switch (the owner's answer of 2026-11-11, relayed by reclaimer from the Running Decisions page; the first plan let the last input stand).** A script that calls none of `setInput`, `setDampener` and `setRcsLock` for `helmScriptTimeout` ticks has lost the Helm exactly as if its computer had gone: a program that crashed or ended does not fly on. The number is config (`Config.HELM_SCRIPT_TIMEOUT`, 100 ticks = 5 seconds, 0 turns the switch off); `getScriptTimeout()` reads it in seconds. **The 5 seconds are mine to pick, the owner said: say if it should be another number.** A script that only holds a vessel must renew too (`setDampener(true)` every few seconds).
- **New Lua functions:** `setOnScriptLoss("hold" | "coast")`, `getOnScriptLoss()`, `isHoldingAfterScriptLoss()`, `getScriptTimeout()`.
- **Saved on the Helm** (new, both optional, so an older Helm reads as "hold" and not holding): `script_loss_coast`, and `script_loss_hold`, which is also written while a script flies a Helm set to hold. A computer forgets its hold on the Helm over a restart, so a vessel saved under a script comes back held (or coasting, by its setting) until the computer's startup script takes it again.
- **Goggles:** "A computer has the Helm" and "Its computer was lost: holding still".

**Known limits**
- A Helm is written out and read back when its vessel docks or is let go (it moves between plots), so docking takes the Helm from its script as a loss does: after the clamp lets go, a Helm set to hold holds until the script sets its input again. `hasControl()` says so.
- `debug helm` does not name who flies (the plan had it here): the goggles line does. It needs a way to name a Helm with no pilot: an idea in PR E's note.
- **Not tested:** that a pilot taking the seat ends the hold after a loss (two lines in the tick); the saved flag over a real restart (the plan asked for a restart test; the tag's write and read are tested in one run).

**Tests** (`AeronauticsGameTests`, the aero suite, on the parking hold's rig): `aHelmThatLostItsScriptHoldsItsShip` (a shoved, spinning ship under a script with its dampener off; the computer goes; the Helm stops the ship, says so on its goggles and in Lua, leaves the parking switch alone; the saved tag says hold while the script flies and reads back as holding; told to coast it lets go; a new script ends the hold) and `aHelmSetToCoastLetsItsShipGoWhenItsScriptIsLost` (the same ship keeps its speed and its spin, the script's RCS lock being off; a mode that is neither is refused; what is saved), and `aScriptThatStopsRenewingLosesTheHelm` (a script that speaks again at 60 ticks still has the Helm 105 ticks after it took it; 105 ticks after it last spoke the Helm has no script and holds). The goggles are read as the state the client is sent, since the rig's ship is gone by then. `theHelmIsAPeripheral` lists the new functions.

**Fault checks** (`tools/fault.py`, 2026-11-11): 10 of 10 faults caught. The first run caught 9: with the once-a-second question taken out, the dead man's switch found the lost computer in time and the test passed, so `lostScriptShip` now also asks that the script is gone 25 ticks after its computer. `AeronauticsGameTests` passes whole, and `theHelmIsAPeripheral` in the main suite.

**Reviewer agent** (rule 9; Opus, on B, C and D together): no blocking bug in this PR. It read CC's own classes: a shut-down computer does detach, beside the Helm and through a wired modem, and one computer's calls by one route carry the same `IComputerAccess`, so the Helm knows its script's computer; a computer rebooted beside the Helm is attached again as the same object (the dead man's switch covers that).

**Still owed in the game:** a computer broken in flight under each setting; a script that errors, to see the switch take the ship.

## Ideas for the owner
- **`clearInput()` could end the hold after a loss, or `setParked(false)` could** (the reviewer's). Today the only way out from Lua without changing the saved setting is to take the Helm again (`setDampener(false)`), then `clearInput()`. Not built.

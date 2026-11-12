## CC item 2, PR C: a Helm that loses its script (2026-11-11)

The third PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"; the owner's answer of 2026-11-11: what happens next is a setting on the Helm).

- **The Helm asks.** A CC generic source is never told that a computer detached, so once a second (`SCRIPT_TICKS`) the Helm asks its script's computer whether it is still attached (`IComputerAccess.getAttachmentName()`, which throws `NotAttachedException` when it is not). The ship package still knows nothing of CC: it sees a `HelmBlockEntity.Computer` with one question, `attached()`.
- **Lost, the script's input is dropped and the setting acts:** `hold`, the default, holds the vessel as the parking hold would (the dampener and the RCS lock, no input) until a pilot sits or a script takes the Helm again; `coast` leaves an empty Helm. The parking hold's own switch is not touched.
- **New Lua functions:** `setOnScriptLoss("hold" | "coast")`, `getOnScriptLoss()`, `isHoldingAfterScriptLoss()`.
- **Saved on the Helm** (new, both optional, so an older Helm reads as "hold" and not holding): `script_loss_coast`, and `script_loss_hold`, which is also written while a script flies a Helm set to hold. A computer forgets its hold on the Helm over a restart, so a vessel saved under a script comes back held (or coasting, by its setting) until the computer's startup script takes it again.
- **Goggles:** "A computer has the Helm" and "Its computer was lost: holding still".

**Known limits**
- A Helm is written out and read back when its vessel docks or is let go (it moves between plots), so docking takes the Helm from its script as a loss does: after the clamp lets go, a Helm set to hold holds until the script sets its input again. `hasControl()` says so.
- A script that ends or errors with its computer still on is not a loss: its last input stands (a decision pending, in the plan's note).
- `debug helm` does not yet name who flies (the plan had it here): the goggles line does. It can ride with PR E.

**Tests** (`AeronauticsGameTests`, the aero suite, on the parking hold's rig): `aHelmThatLostItsScriptHoldsItsShip` (a shoved, spinning ship under a script with its dampener off; the computer goes; the Helm stops the ship, says so on its goggles and in Lua, leaves the parking switch alone; the saved tag says hold while the script flies and reads back as holding; told to coast it lets go; a new script ends the hold) and `aHelmSetToCoastLetsItsShipGoWhenItsScriptIsLost` (the same ship keeps its speed and spin; a mode that is neither is refused; what is saved).

**Still owed in the game:** that a real computer which is shut down (not broken) detaches, so the Helm sees it go; a computer broken in flight under each setting.

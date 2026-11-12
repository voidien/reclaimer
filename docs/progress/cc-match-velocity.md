## CC item 2, PR H: `matchVelocity` under a script, `HelmAutopilotEndedEvent` (2026-11-11)

The third autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot"). The first of H's two PRs, as D and E were split: the command and its end on the game bus here, the CC event `vr_autopilot_done` next.

- **`Autopilot.MatchVelocity`**, the fourth command. Its velocity is the matched vessel's, which `Autopilot.Situation` now carries (`matched`, null with none in range). A command's velocity already puts the Helm's dampener on for the tick (PR G), so the match works with no pilot, with the ship not parked and with the script's own dampener off.
- **Another vessel's velocity is kept exactly** (`Autopilot.keepsPace`): PR G's rule lets the Helm take the last of a slow drift off for nothing only where a command wants no speed; `matchVelocity` names a real vessel's velocity and keeps the pilot's own Match Speed rule, the last tenth of a block a second taken off exactly.
- **A command can end by itself:** `Autopilot.ended(Situation)` answers a word, or null while the command stands. `matchVelocity` ends `out_of_range` when the matched vessel is too far off or gone. The Helm's tick then drops the command, keeps the script (its axes, its holds) and posts **`HelmAutopilotEndedEvent`** (`api.event`: the level, the Helm's block, the ship's id, the command's name, the reason). Told only.
- **Not told:** a command the script ended or replaced, and one that went with a pilot taking the seat, a clamp taking the vessel or the script's loss. Those are not the command's own end.
- **The match is the command's.** `matchVelocity()` picks the nearest vessel as `matchNearestVessel()` does; the match goes with the command however the command goes: `clearAutopilot()`, another command in its place, another computer taking the Helm, `clearInput()`, the script's loss, and the command's own end. And the command goes, untold, with a match ended by hand (`clearMatchedVessel()`, a `matchNearestVessel()` that finds none). A refused `matchVelocity()` touches nothing (`HelmBlockEntity.nearestVessel` looks without assigning) and still renews the dead man's switch for the Helm's own script.
- **The reason's word is in the API:** `HelmAutopilotEndedEvent.OUT_OF_RANGE`.
- **New Lua function:** `matchVelocity()`. False with no vessel in range (a command the script had before stands), on no ship, and when a command is not kept.
- `docs/design/extension-points.md` has the event's row and `matchVelocity` in the `Autopilot` line of "Fixed sets".

**Tests:** `AutopilotTest.matchVelocityAsksForTheMatchedVesselsVelocityAndEndsWithoutOne` (unit). `AeronauticsGameTests.aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` (aero), on the autopilot's rig with a block of stone assembled beside it and sent north at 2 blocks a second: false with nothing beside it; kept beside the stone, the Helm naming the command and the vessel; `clearAutopilot` and `faceVelocity` in its place each end the match; 80 ticks on the ship goes north at the stone's own speed to a thousandth (the exact take-off) and no end was told; a match cleared by hand takes the command with it; the stone removed, the command and the match are gone, the game bus heard `matchVelocity out_of_range` once, and the script still has the Helm. `theHelmIsAPeripheral` lists the function.

**Seen to fail:** 13 of 13 faults caught (`tools/fault.py`): the command's velocity and its end (unit and GameTest), the event's post, the refusal with no vessel, the match going with a cleared and a replaced command, the command dropped at its end, the matched velocity reaching the command, `keepsPace` (unit, and unused in the tick), and the command going with a match cleared by hand.

**Known limits**
- A script that called `matchNearestVessel()` and then `matchVelocity()` loses that match when the command ends or is replaced: the two share the Helm's one matched vessel.
- A pilot who takes the seat while `matchVelocity` runs finds the Helm still matched to that vessel (the pilot's own Match Speed key takes it off).
- The command keeps the vessel's velocity, not a place beside it: the gap left when it was given stays, and drifts with any error.
- The end is told a tick after the vessel leaves range or goes, when the Helm's tick sees it.
- **A free tow, as a pilot's Match Speed is:** under the Helm's dead band no thruster fires and the last of the drift is taken off for nothing each tick, so a ship under `matchVelocity` follows a vessel that speeds up slowly (to about a block a second each second) with every thruster shut. A script makes that automatic. The fix belongs to the take-off rule for pilots and scripts alike (an idea below).
- A listener of `HelmAutopilotEndedEvent` that throws stops the Helm's tick (`ShipRestedEvent` logs and goes on; this one does not yet).
- If a bearing's or hinge's moving part is a vessel of its own, the nearest vessel can be the ship's own part (the pilot's Match Speed has the same hole); not checked.
- No GameTest for a pilot taking the seat under `matchVelocity` telling nothing, nor for a refused `matchVelocity()` leaving a match that is past the picking range and inside the keeping one.

**Still owed in the game:** a real computer calling `matchVelocity()` beside a moving station, and the command ending as the station leaves range.

## Decisions pending (for the owner)
- **The reason is a word, not an enum** (`out_of_range` today; `docked` and `refused` come with `approachDock`). Default taken: a word, so an addon's listener and a Lua script read the same thing and a new command can add its own. Say if you want a fixed set.
- **An end is told only when it is the command's own.** A command the script cleared or replaced, or one a pilot, a clamp or a lost script took, tells nothing. Default taken: quiet, as the plan's table reads ("Ends"). Say if a script should hear of those too (a reason `replaced` or `overridden`).

## Ideas for the owner
- **`matchVelocity(name)`**: keep pace with a vessel by name, not only the nearest.
- **A matched vessel's place, not only its speed**: with `holdPosition` in the matched vessel's frame a ship would keep station beside a moving station (PR G's idea, from the other side).
- **The end told to the pilot too**: a line on the Helm's HUD when a match ends out of range; today it ends silently for a pilot as well.
- **The Helm's script and match state as a pure class** (the reviewer's): script, command, match, loss hold and timer change from about ten places in `HelmBlockEntity`; a pure class with transition methods would let a unit test check "told once, only for its own end, the match goes with the command" over every way a command goes. The reviewer's four findings here were all of that kind.
- **`debug helm` for scripts** (the reviewer's, and asked before): the script's computer, its command, the matched vessel and whether it is in the picking or the keeping range, the ticks left on the dead man's switch, the last end told; and `debug helm command <name>` to give a Helm a command with no computer.
- **Charge fuel for the free take-off** (the reviewer's): closes the free tow for pilots and scripts alike.
- **`getAutopilot()` naming `matchVelocity`'s vessel**, and the event carrying the vessel's id, so a listener knows which one left.
- **`MatchVelocity` owning its target** (a vessel's id in the command, not the Helm's one matched slot): a script's `matchNearestVessel()` match and its command would then no longer share a slot.

**Reviewer:** the reviewer agent (Opus) read the diff. No blocking finding. Taken: a match cleared by hand (`clearMatchedVessel()`, a pick that finds none) told a false `out_of_range`, and now takes the command with it untold; a refused `matchVelocity()` wiped the match, and now touches nothing; the GameTest could not fail with `keepsPace` unused in the tick, and now compares the two velocities to a thousandth; the match outlived the command on a takeover, `clearInput()`, a loss and an end by an invalid handle; the reason's constant moved into the API; a refused call renews the switch. Not taken, under "Known limits": the free tow, a throwing listener, a ship's own moving part, two GameTest cases.

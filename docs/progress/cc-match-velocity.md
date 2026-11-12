## CC item 2, PR H: `matchVelocity` under a script, `HelmAutopilotEndedEvent` (2026-11-11)

The third autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot"). The first of H's two PRs, as D and E were split: the command and its end on the game bus here, the CC event `vr_autopilot_done` next.

- **`Autopilot.MatchVelocity`**, the fourth command. Its velocity is the matched vessel's, which `Autopilot.Situation` now carries (`matched`, null with none in range). A command's velocity already puts the Helm's dampener on for the tick (PR G), so the match works with no pilot, with the ship not parked and with the script's own dampener off.
- **Another vessel's velocity is kept exactly** (`Autopilot.keepsPace`): PR G's rule lets the Helm take the last of a slow drift off for nothing only where a command wants no speed; `matchVelocity` names a real vessel's velocity and keeps the pilot's own Match Speed rule, the last tenth of a block a second taken off exactly.
- **A command can end by itself:** `Autopilot.ended(Situation)` answers a word, or null while the command stands. `matchVelocity` ends `out_of_range` when the matched vessel is too far off or gone. The Helm's tick then drops the command, keeps the script (its axes, its holds) and posts **`HelmAutopilotEndedEvent`** (`api.event`: the level, the Helm's block, the ship's id, the command's name, the reason). Told only.
- **Not told:** a command the script ended or replaced, and one that went with a pilot taking the seat, a clamp taking the vessel or the script's loss. Those are not the command's own end.
- **The match is the command's.** `matchVelocity()` picks the nearest vessel as `matchNearestVessel()` does; `clearAutopilot()` and another command in its place end the match too.
- **New Lua function:** `matchVelocity()`. False with no vessel in range (a command the script had before stands), on no ship, and when a command is not kept.
- `docs/design/extension-points.md` has the event's row and `matchVelocity` in the `Autopilot` line of "Fixed sets".

**Tests:** `AutopilotTest.matchVelocityAsksForTheMatchedVesselsVelocityAndEndsWithoutOne` (unit). `AeronauticsGameTests.aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` (aero), on the autopilot's rig with a block of stone assembled beside it and sent north at 2 blocks a second: false with nothing beside it; kept beside the stone, the Helm naming the command and the vessel; `clearAutopilot` and `faceVelocity` in its place each end the match; 80 ticks on the ship goes north within 0.1 of that speed and no end was told; the stone removed, the command and the match are gone, the game bus heard `matchVelocity out_of_range` once, and the script still has the Helm. `theHelmIsAPeripheral` lists the function.

**Known limits**
- A script that called `matchNearestVessel()` and then `matchVelocity()` loses that match when the command ends or is replaced: the two share the Helm's one matched vessel.
- A pilot who takes the seat while `matchVelocity` runs finds the Helm still matched to that vessel (the pilot's own Match Speed key takes it off).
- The command keeps the vessel's velocity, not a place beside it: the gap left when it was given stays, and drifts with any error.
- The end is told a tick after the vessel leaves range or goes, when the Helm's tick sees it.

**Still owed in the game:** a real computer calling `matchVelocity()` beside a moving station, and the command ending as the station leaves range.

## Decisions pending (for the owner)
- **The reason is a word, not an enum** (`out_of_range` today; `docked` and `refused` come with `approachDock`). Default taken: a word, so an addon's listener and a Lua script read the same thing and a new command can add its own. Say if you want a fixed set.
- **An end is told only when it is the command's own.** A command the script cleared or replaced, or one a pilot, a clamp or a lost script took, tells nothing. Default taken: quiet, as the plan's table reads ("Ends"). Say if a script should hear of those too (a reason `replaced` or `overridden`).

## Ideas for the owner
- **`matchVelocity(name)`**: keep pace with a vessel by name, not only the nearest.
- **A matched vessel's place, not only its speed**: with `holdPosition` in the matched vessel's frame a ship would keep station beside a moving station (PR G's idea, from the other side).
- **The end told to the pilot too**: a line on the Helm's HUD when a match ends out of range; today it ends silently for a pilot as well.

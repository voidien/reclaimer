## CC: every end of an autopilot command is told, with its cause (n1112l, 2026-11-12)

`HelmAutopilotEndedEvent`, and `vr_autopilot_done` to a computer listening to the Helm, were told only for a command's own end (`out_of_range`, `refused`, `docked` for `approachDock`). A script that lost its command to a pilot, to another computer or to its own crash heard nothing. Now every end is told once.

- **New reason words** (constants on the event, mirrored on `ship/Autopilot`):
  - `cleared`: the script ended the command (`clearAutopilot`), let go of the Helm (`clearInput`), or the match `matchVelocity` kept pace with was ended by hand (`clearMatchedVessel`, a `matchNearestVessel` that found none).
  - `replaced`: a command of another name from the same computer took its place, or another computer took the Helm, with a command or without (`setInput`, `setDampener`, `setRcsLock`).
  - `pilot`: a player took the chair.
  - `script_lost`: the computer was cut off, or silent past `helmScriptTimeout`.
  - `docked` now also for a clamp that takes the vessel under any command, not only `approachDock`'s own clamp.
- **A renewal is no end.** A command of the same name given again by the same computer goes on and tells nothing: scripts renew `faceDirection` and `holdPosition` that way, with new numbers, every few seconds.
- **Where they are posted** (`ship/HelmBlockEntity`): `tellEnded` from `scriptAutopilot`, the three input setters (`tellTaken`), `clearAutopilot`, `clearScript`, `dropPaceCommand`, `scriptLost` and the tick that idles a script which cannot fly. Each posts after the Helm's state is set, so a listener that reads the Helm sees it as it now is.
- **`ship/DockingAutopilots`** now follows every Helm under any command, keyed by ship and Helm block (it was one Helm a ship), and a command says it stands from the call that gives it (`scriptAutopilot`), not from the Helm's next tick: a clamp can take the vessel in between.
- `getShip()` on the event can be null: a Helm on no ship keeps a command and can have it ended.
- **Not told:** a command that goes with its Helm, the block broken, its chunk unloaded or the server stopped.
- Docs: `docs/CC_PERIPHERALS.md` (`vr_autopilot_done`), `docs/design/extension-points.md` (the event's row), `docs/design/ships-and-stations.md` ("The autopilot").

**Tests** (`AeronauticsGameTests`, aero suite):
- `aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` now expects the five ends in order (`cleared`, `replaced` twice, `cleared` for the match ended by hand, `out_of_range`), on the bus and at the listening computer.
- `aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd` now expects `approachDock cleared` and no `docked`.
- New: `aClampTakingAShipUnderAnotherCommandEndsThatCommandDocked` (X 365_000), `aPilotTakingTheSeatEndsAScriptsCommandAndTellsOfIt` (362_000), `aLostScriptsCommandIsToldAsEnded` (363_000), `aCommandGivenAgainGoesOnAndOneTakenAwayIsToldReplaced` (364_000).

- New after the review: `aClampTakingAShipThatHeldAWhileEndsItsHoldDocked` (367_000; the hold stands ten ticks before the dock, so only the Helm's tick has spoken for it) and `anotherComputersMatchVelocityKeepsItsMatchUntilAPilotSits` (368_000).

**Review** (the reviewer agent, Opus; nothing blocking). Three fixes came of it, two for bugs older than this change that it would now have told scripts of:
- Another computer's `matchVelocity()` answered true and lost its match in the same call (the takeover dropped it), so it ended `out_of_range` a tick later. The match is now set after the takeover.
- A pilot taking the seat from a script's `matchVelocity` left the match behind, so the pilot's dampener kept pace with the script's vessel. The match now goes with the command.
- A Helm that is gone (its vessel docked, its block broken) tells nothing more: a computer's call that still reaches the old block entity can no longer tell a second end after `docked`. No test covers this one (the test listener does not record an end with no ship).
- Docs made exact: where each reason is posted from, what stands after `replaced`, and that a vessel taken apart by something other than a clamp is not told.

**Seen to fail** (`tools/fault.py`, cold): ten faults, ten caught, and after the review three more, three caught: the tick speaking to `DockingAutopilots` for `approachDock` only (the held-a-while test: "the game bus was told [approachDock cleared]"), the match set before the takeover, and the match left behind under a pilot. No `pilot` tell from the tick; no `script_lost` tell; the same-name rule dropped both ways (every new command an end; no end for a command of another name); no tell when another computer takes the Helm; `DockingAutopilots` back to `approachDock` only; no word to `DockingAutopilots` from the call that gives a command (the first form of the dock test did not catch this one, the approach's own line was still fresh, so the test now ends the approach six ticks before the hold); no `cleared` from `clearAutopilot`, from `clearInput`, from a match ended by hand.

**In-game check still owed (client):** a real computer running `os.pullEvent("vr_autopilot_done")` while a player sits down at its Helm, and while its own program calls `clearAutopilot()`.

## Known issues
- Not covered by a test (the reviewer's list): `pilot` told from a script's own call while a pilot sits; a ship with two Helms taken by a clamp; a Helm on no ship (an end with no ship); a gone Helm telling nothing.
- `aLostScriptsCommandIsToldAsEnded`'s lost computer never listened, so "it hears nothing" is not checked there.

## Decisions pending (for the owner)
- **The reason words for an autopilot command's end (n1112l).** Built with `cleared`, `replaced`, `pilot`, `script_lost`, and `docked` reused for a clamp taking the vessel under any command (the command's name says which). Other choices: a word of its own for the clamp under another command; a word of its own for another computer taking the Helm (now `replaced`). Words are strings, so a rename is one constant and the docs, but scripts written meanwhile would break.
- **A script hears its own `clearAutopilot()` as `vr_autopilot_done ... cleared`.** The assignment said every end. If that is noise for scripts, the default to fall back to is: told on the game bus, not queued to the computer that made the call.
- **A renewal is not an end.** `faceDirection` or `holdPosition` given again with new numbers by the same computer tells nothing, and so does `matchVelocity` given again even when it picks another vessel. The other choice, an end whenever the numbers change, would tell `replaced` every time a script renews `holdPosition()`.
- **A command that goes with its Helm (block broken, chunk unloaded) is still not told.** The script is not saved, so an unload ends the command silently, as before. Telling it would need the Helm's removal to tell breaking from unloading.

## Ideas for the owner
- **A serial number for each command** (the reviewer's): each command call returns a rising id, carried in `vr_autopilot_done` and on the event. Why: `replaced` is told after the new command stands and CC events arrive late, so a script cannot tell whether an end is about the command it just gave or the one before.
- **A "self" flag on the end** (the reviewer's): a third argument saying the Helm's own script caused it (`clearAutopilot`, a command of another name). Why: it answers the pending question about a script hearing its own clear as noise, without taking the end off the game bus.
- **The script's state as a pure class with a table-driven unit test** (already in "Ideas for the owner"; the review adds weight): ends are now told from about ten places, and both older bugs found were "the match goes with the command" transitions such a test would have caught.
- **`DockingAutopilots.flying` prunes its map on every call**, now for every Helm under any command: fine today, worth one prune a tick if scripted fleets grow.
- **`getAutopilot()` could say how the last command ended** (`lastEnd = { command, reason }`), for a script that polls and does not listen. Small, server only.

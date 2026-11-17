## 2026-11-17: each autopilot command has a number, and an end says how it ended and who caused it (`n1116z-ap-command-serial`, `-last-end`, `-self-flag`)
The owner answered three of the Running page's autopilot rows "Build it" (2026-11-17): a rising number for each command, how the last command ended, and a flag when the Helm's own script caused an end. They share one small record at the Helm, so one PR.

- **`ship/CommandLog` (pure, tested without a world):** the Helm keeps one, not saved. `give(renewal)` takes the next number for a new command and keeps the standing number for a renewal (the same computer giving the same name again); `end(serial, command, reason, own)` remembers the last end and clears the standing command only when it is the one that ended (a replaced command's end, told after its replacement was numbered, leaves the new one standing). Numbers never repeat while the Helm stays loaded; they start again after a load, like the dead man's switch and the loss hold.
- **A number (ap-command-serial):** `getAutopilot()` gains `serial`.
- **How the last command ended (ap-last-end):** a new `getLastAutopilotEnd()` returns `{ serial, command, reason, byScript }`, or nil when no command has ended since the Helm loaded. It is there when `getAutopilot()` is nil, which is when a script wants it.
- **Who caused it (ap-self-flag):** `byScript` is true for `cleared` (`clearAutopilot()`, `clearInput()`, ending the match a `matchVelocity` kept pace with) and for a command that another command of the same script took the place of; it is false for every end the world makes (`out_of_range`, `docked`, `refused`, `not_ready`, `pilot`), for another computer taking the Helm, and for `script_lost`.
- **The end event:** `HelmAutopilotEndedEvent` (`api.event`) gains `getSerial()` and `isByScript()`; the older constructors still work and say 0 and "a `cleared` end is the script's". The dock's end (`ship/DockingAutopilots`) is told through the Helm's own log, so `getLastAutopilotEnd()` reads it. `vr_autopilot_done` carries the two as two values after the reason (`command, reason, serial, byScript`), so a script that reads the first two reads what it always did. The Lua number is a double.
- **Tests:** `CommandLogTest` (unit); `AeronauticsGameTests.aCommandHasANumberAndItsEndSaysWhoCausedIt` steps one Helm through a renewal, another command, a clear, a take-over by another computer and a letting go, and checks `getAutopilot().serial`, `getLastAutopilotEnd()`, the game bus and a listening computer for each end. Tests that print `getAutopilot()` now print it through `unnumbered(...)`, which drops `serial`; the tests that pinned `vr_autopilot_done`'s exact values pin its five now.
- **Docs:** `docs/CC_PERIPHERALS.md` (`getAutopilot()`, `getLastAutopilotEnd()`, `vr_autopilot_done`), `docs/design/extension-points.md` (the event's row) and `docs/design/ships-and-stations.md`.
- **Client look:** none needed; no screen or player text changed.

### Decisions pending (for the owner)
- **Where "how the last command ended" is read.** The row said "`getAutopilot()` says how the last command ended". `getAutopilot()` is nil when no command stands, which is when a script asks, and a script may test it for nil; so the default is a separate `getLastAutopilotEnd()`. The reverse is cheap: also put `lastEnd` into `getAutopilot()` while a command stands.
- **`script_lost` is not the script's own doing.** The default says `byScript` false when the Helm lost its script (the computer shut down or went silent), because the script did not choose that end. The reverse is one line in `CommandLog.ownByReason`.
- **The flag's name** is `byScript`, in the event, the CC event and the table. A rename is mechanical.

### Ideas for the owner
- None.

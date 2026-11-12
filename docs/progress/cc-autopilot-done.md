## CC item 2, PR H, second half: `vr_autopilot_done` (2026-11-11)

The CC event for a command's own end (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The autopilot"), on `HelmAutopilotEndedEvent` from the first half.

- **`CCEventBridge.onHelmAutopilotEnded`** queues **`vr_autopilot_done`** on the computers listening to that Helm (`listen()`), with the command's name and how it ended: today `"matchVelocity"`, `"out_of_range"`. To that one Helm, as the pilot's events are: the command was its own.
- A script that gave the command hears it only if it also called `listen()`, as with every `vr_` event (the owner's answer of 2026-11-11: events stay `listen()`).
- Rows in `docs/CC_PERIPHERALS.md` ("Events" of the Helm) and the events table of the design doc.

**Test:** `AeronauticsGameTests.aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` (aero): its computer now listens, and hears `vr_autopilot_done`, `matchVelocity`, `out_of_range` exactly once after the matched vessel is removed, and none while the command stands or when the script cleared or replaced it.

**Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): with the bridge's `ListeningComputers.queue` line gone the test fails, "the matched vessel gone, the listening computer heard []".

**Still owed in the game:** a real computer in `os.pullEvent("vr_autopilot_done")` beside a station that moves out of range.

## Ideas for the owner
- **`vr_autopilot_done` for a command that was taken** (a pilot sat down, a clamp took the vessel): today a script learns of those from `vr_pilot_seated` and `vr_docked`, or by `getAutopilot()` reading nil.

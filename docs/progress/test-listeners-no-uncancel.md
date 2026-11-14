## Test listeners never clear a cancel (2026-11-14)
A defect from the stretch's ideas list, so it went straight to a PR.
- `gametest/TestEventListeners.java`: seven test listeners (railgun fired, probe fired, log decoded, body apart and together, hint shown, vessel pushed) set the event's cancel from a condition, so for every event they did not mean to refuse they wrote `false`, clearing a cancel the mod's own listener or an addon's had set before them. Each now cancels only when its condition holds, as the rest of the class already did, and the class doc says so.
- Nothing in the mod cancels these events before the test listener today, so no test changes its result: the fix stops a later listener, or one of a pack's, from being undone in a GameTest run.
- No new test: the listeners are test code, and the GameTests that use them (the railgun, probe, log, separation, hint and vessel-push refusals) run in `tools/verify.sh` as before.
